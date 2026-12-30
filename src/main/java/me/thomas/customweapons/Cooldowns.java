package me.thomas.customweapons;

import org.bukkit.entity.Player;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

/** Canonical, independent timers. Inventory identity is deliberately irrelevant. */
public final class Cooldowns implements AutoCloseable {
    record Key(UUID player, String weapon) {}
    private final ConcurrentMap<Key, Long> readyAt = new ConcurrentHashMap<>();
    private final Set<Key> pending = ConcurrentHashMap.newKeySet();
    private final LongSupplier clock;
    private final Path path;
    private final Logger logger;
    private final ScheduledExecutorService writer;
    private final Object lock = new Object();
    private volatile boolean dirty;
    Cooldowns(Path path, LongSupplier clock, Logger logger) throws IOException {
        this.path = path; this.clock = clock; this.logger = logger;
        if (Files.exists(path)) {
            Properties data = new Properties();
            try (var in = Files.newInputStream(path)) { data.load(in); }
            for (String key : data.stringPropertyNames()) {
                int sep = key.indexOf('/');
                try {
                    Key id = new Key(UUID.fromString(key.substring(0, sep)), key.substring(sep+1));
                    long end = Long.parseLong(data.getProperty(key));
                    if (end > clock.getAsLong()) readyAt.put(id, end);
                } catch (RuntimeException ex) { throw new IOException("Invalid cooldown record " + key, ex); }
            }
        }
        writer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "SkiesWeapons-cooldowns"); thread.setDaemon(true); return thread;
        });
        writer.scheduleWithFixedDelay(this::flush, 1, 1, TimeUnit.SECONDS);
    }
    public long remaining(UUID player, String weapon) {
        return Math.max(0, readyAt.getOrDefault(new Key(player, weapon), 0L) - clock.getAsLong());
    }
    public boolean reserve(UUID player, String weapon) {
        Key key = new Key(player, weapon);
        synchronized (lock) {
            return remaining(player, weapon) == 0 && pending.add(key);
        }
    }
    public void finish(UUID player, String weapon, int seconds, boolean success) {
        Key key = new Key(player, weapon);
        synchronized (lock) {
            if (!pending.remove(key)) return;
            if (success && seconds > 0) {
                readyAt.put(key, clock.getAsLong() + seconds * 1000L); dirty = true;
            }
        }
    }
    public boolean start(UUID player, String weapon, int seconds) {
        if (!reserve(player, weapon)) return false;
        finish(player, weapon, seconds, true); return true;
    }
    public boolean blocked(Player player, WeaponType type, int seconds) {
        if (player.hasPermission("skiesweapons.cooldown.bypass")) return false;
        if (start(player.getUniqueId(), type.id(), seconds)) return false;
        player.sendMessage(Text.parse("<red>Ability on cooldown: " + ((remaining(player.getUniqueId(),type.id())+999)/1000) + "s"));
        return true;
    }
    public void reset(UUID player, String weapon) {
        synchronized (lock) {
            readyAt.keySet().removeIf(k -> k.player.equals(player) && (weapon == null || k.weapon.equals(weapon)));
            dirty = true;
        }
    }
    private void flush() {
        Properties data = new Properties();
        synchronized (lock) {
            readyAt.entrySet().removeIf(e -> e.getValue() <= clock.getAsLong());
            if (!dirty) return;
            readyAt.forEach((k,v) -> data.setProperty(k.player + "/" + k.weapon, Long.toString(v)));
            dirty = false;
        }
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            Path tmp = path.resolveSibling(path.getFileName()+".tmp");
            try (var out = Files.newOutputStream(tmp)) { data.store(out, "Absolute cooldown expiry in milliseconds"); }
            try { Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException ex) {
            dirty = true; logger.severe("Cooldown save failed: " + ex.getMessage());
        }
    }
    @Override public void close() {
        writer.submit(this::flush); writer.shutdown();
        try { if (!writer.awaitTermination(15,TimeUnit.SECONDS)) logger.severe("Cooldown writer did not finish"); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
    }
}
