package me.thomas.customweapons;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;
class CooldownsTest {
    @TempDir Path dir;
    final UUID player=UUID.randomUUID();
    final AtomicLong now=new AtomicLong(10000);
    Cooldowns open() throws Exception {return new Cooldowns(dir.resolve("cooldowns.properties"),now::get,Logger.getAnonymousLogger());}
    @Test void independentCanonicalTimersAndRestart() throws Exception {
        try(var c=open()){
            assertTrue(c.start(player,"dash",15));
            assertTrue(c.start(player,"chain",20));
            assertTrue(c.start(player,"flame",60));
            assertFalse(c.start(player,"dash",15));
            assertEquals(15000,c.remaining(player,"dash"));
        }
        now.addAndGet(15000);
        try(var c=open()){
            assertEquals(0,c.remaining(player,"dash"));
            assertEquals(5000,c.remaining(player,"chain"));
            assertEquals(45000,c.remaining(player,"flame"));
            assertTrue(c.start(player,"dash",15));
        }
    }
    @Test void failedReservationDoesNotConsumeCooldown() throws Exception {
        try(var c=open()){
            assertTrue(c.reserve(player,"teleport")); assertFalse(c.reserve(player,"teleport"));
            c.finish(player,"teleport",30,false); assertEquals(0,c.remaining(player,"teleport"));
            assertTrue(c.start(player,"teleport",30)); assertEquals(30000,c.remaining(player,"teleport"));
        }
    }
    @Test void concurrentRequestsOnlyOneWins() throws Exception {
        try(var c=open();var pool=Executors.newFixedThreadPool(8)){
            AtomicInteger count=new AtomicInteger();
            for(int i=0;i<100;i++)pool.submit(()->{if(c.start(player,"dash",15))count.incrementAndGet();});
            pool.shutdown(); assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));assertEquals(1,count.get());
        }
    }
    @Test void playerAndWeaponScopedReset() throws Exception {
        try(var c=open()) {
            UUID other=UUID.randomUUID();
            c.start(player,"dash",15);c.start(player,"chain",20);c.start(other,"dash",15);
            c.reset(player,"dash");
            assertEquals(0,c.remaining(player,"dash"));assertEquals(20000,c.remaining(player,"chain"));assertEquals(15000,c.remaining(other,"dash"));
        }
    }
}
