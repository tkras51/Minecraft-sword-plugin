package me.thomas.customweapons;

import org.bukkit.entity.Player;
import java.io.IOException;
import java.sql.*;
import java.util.function.BiConsumer;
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
    private volatile BiConsumer<UUID,String> observer=(id,weapon)->{};
    Cooldowns(Path path, LongSupplier clock, Logger logger) throws IOException {
        this.path = path; this.clock = clock; this.logger = logger;
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            Class.forName("org.sqlite.JDBC");
            try(Connection connection=connect(); Statement statement=connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS cooldowns(player TEXT NOT NULL, weapon TEXT NOT NULL, expires INTEGER NOT NULL, PRIMARY KEY(player,weapon))");
                statement.execute("PRAGMA user_version=1");
                try(ResultSet rows=statement.executeQuery("SELECT player,weapon,expires FROM cooldowns")){
                    while(rows.next()) {
                        long expiry=rows.getLong(3);
                        if(expiry>clock.getAsLong())readyAt.put(new Key(UUID.fromString(rows.getString(1)),rows.getString(2)),expiry);
                    }
                }
            }
            Path legacy=path.resolveSibling("cooldowns.properties");
            if(!legacy.equals(path)&&Files.exists(legacy)&&readyAt.isEmpty()){
                Properties data=new Properties();
                try(var input=Files.newInputStream(legacy)){data.load(input);}
                for(String key:data.stringPropertyNames()){
                    int sep=key.indexOf('/');long end=Long.parseLong(data.getProperty(key));
                    if(end>clock.getAsLong())readyAt.put(new Key(UUID.fromString(key.substring(0,sep)),key.substring(sep+1)),end);
                }
                dirty=true;flush();if(dirty)throw new IOException("Cooldown migration could not be saved");Files.move(legacy,legacy.resolveSibling("cooldowns.properties.migrated"),StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (SQLException|ClassNotFoundException|RuntimeException ex) {throw new IOException("Cannot open cooldown database",ex);}
        writer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "SkiesWeapons-cooldowns"); thread.setDaemon(true); return thread;
        });
        writer.scheduleWithFixedDelay(this::flush, 1, 1, TimeUnit.SECONDS);
    }
    private Connection connect()throws SQLException {
        Connection c=DriverManager.getConnection("jdbc:sqlite:"+path.toAbsolutePath());
        try(Statement s=c.createStatement()){s.execute("PRAGMA busy_timeout=5000");}
        return c;
    }
    void activationObserver(BiConsumer<UUID,String> observer){this.observer=observer;}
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
        if(success)observer.accept(player,weapon);
    }
    public boolean start(UUID player, String weapon, int seconds) {
        if (!reserve(player, weapon)) return false;
        finish(player, weapon, seconds, true); return true;
    }
    public boolean blocked(Player player, WeaponType type, int seconds) {
        if (player.hasPermission("skiesweapons.cooldown.bypass")) {observer.accept(player.getUniqueId(),type.id());return false;}
        if (start(player.getUniqueId(), type.id(), seconds)) return false;
        // Persistent HUD already reports the cooldown; avoid chat spam from held right-click.
        return true;
    }
    public void reset(UUID player, String weapon) {
        synchronized (lock) {
            readyAt.keySet().removeIf(k -> k.player.equals(player) && (weapon == null || k.weapon.equals(weapon)));
            dirty = true;
        }
    }
    private void flush() {
        Map<Key,Long> data=new HashMap<>();
        synchronized(lock){
            if(readyAt.entrySet().removeIf(e->e.getValue()<=clock.getAsLong()))dirty=true;
            if(!dirty)return;
            data.putAll(readyAt);dirty=false;
        }
        try(Connection connection=connect(); Statement clear=connection.createStatement();
            PreparedStatement insert=connection.prepareStatement("INSERT INTO cooldowns(player,weapon,expires) VALUES(?,?,?)")){
            connection.setAutoCommit(false);
            clear.executeUpdate("DELETE FROM cooldowns");
            for(var row:data.entrySet()){
                insert.setString(1,row.getKey().player.toString());insert.setString(2,row.getKey().weapon);insert.setLong(3,row.getValue());insert.addBatch();
            }
            insert.executeBatch();connection.commit();
        }catch(SQLException ex){dirty=true;logger.severe("Cooldown save failed: "+ex.getMessage());}
    }
    @Override public void close() {
        writer.submit(this::flush); writer.shutdown();
        try { if (!writer.awaitTermination(15,TimeUnit.SECONDS)) logger.severe("Cooldown writer did not finish"); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
    }
}
