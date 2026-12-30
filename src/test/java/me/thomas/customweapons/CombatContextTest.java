package me.thomas.customweapons;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;

class CombatContextTest {
    @Test void sourceIsScopedAndNotLeakedToOtherThreads(){
        var first=new CombatContext.Source(UUID.randomUUID(),WeaponType.AXE);
        var second=new CombatContext.Source(UUID.randomUUID(),WeaponType.CHAIN);
        CombatContext.run(first,()->{
            assertEquals(first,CombatContext.source(null));
            assertNull(CompletableFuture.supplyAsync(()->CombatContext.source(null)).join());
            CombatContext.run(second,()->assertEquals(second,CombatContext.source(null)));
            assertEquals(first,CombatContext.source(null));
        });
        assertNull(CombatContext.source(null));
    }
    @Test void failureClearsContext(){
        var first=new CombatContext.Source(UUID.randomUUID(),WeaponType.ICEBOW);
        assertThrows(IllegalStateException.class,()->CombatContext.run(first,()->{throw new IllegalStateException();}));
        assertNull(CombatContext.source(null));
    }
}
