package me.thomas.customweapons;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;

/** Cached progression; database writes are serialized on a dedicated worker. */
public final class Progression implements Listener, AutoCloseable {
    public record Key(UUID player,String weapon){}
    public record Stats(long kills,long deaths,long assists,double damage,long activations,long hits,long abilityKills,long streak,long best,long xp,long purchases){
        static Stats empty(){ return new Stats(0,0,0,0,0,0,0,0,0,0,0); }
    }
    private record Hit(Key attacker,long time,boolean ability){}
    private final CustomWeapons plugin;
    private final Map<Key,Stats> cache=new ConcurrentHashMap<>();
    private final Map<UUID,Map<UUID,Hit>> hits=new ConcurrentHashMap<>();
    private final Map<String,Long> lastKill=new ConcurrentHashMap<>();
    private final Set<String> rewardDirty=ConcurrentHashMap.newKeySet();
    private final Set<String> owned=ConcurrentHashMap.newKeySet();
    private final Set<String> cosmeticDirty=ConcurrentHashMap.newKeySet();
    private final Set<Key> dirty=ConcurrentHashMap.newKeySet();
    private final Set<Key> discovered=ConcurrentHashMap.newKeySet();
    private final Set<Key> discoveryDirty=ConcurrentHashMap.newKeySet();
    private final Map<UUID,String> names=new ConcurrentHashMap<>();
    private final Set<UUID> nameDirty=ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService writer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"SkiesWeapons-storage");t.setDaemon(true);return t;});
    private final String jdbc;
    private final Object lock=new Object();
    Progression(CustomWeapons plugin) throws SQLException,ClassNotFoundException{
        this.plugin=plugin;
        Class.forName("org.sqlite.JDBC");
        jdbc="jdbc:sqlite:"+new java.io.File(plugin.getDataFolder(),"progression.db").getAbsolutePath();
        try(Connection c=connect();Statement s=c.createStatement()){
            s.execute("CREATE TABLE IF NOT EXISTS weapon_stats(player TEXT NOT NULL, weapon TEXT NOT NULL, kills INTEGER NOT NULL, deaths INTEGER NOT NULL, assists INTEGER NOT NULL, damage REAL NOT NULL, activations INTEGER NOT NULL, hits INTEGER NOT NULL, ability_kills INTEGER NOT NULL, streak INTEGER NOT NULL, best INTEGER NOT NULL, xp INTEGER NOT NULL, purchases INTEGER NOT NULL, PRIMARY KEY(player, weapon))");
            s.execute("CREATE INDEX IF NOT EXISTS stats_weapon_kills ON weapon_stats(weapon,kills DESC)");
            s.execute("CREATE TABLE IF NOT EXISTS cosmetic_ownership(player TEXT NOT NULL, cosmetic TEXT NOT NULL, PRIMARY KEY(player,cosmetic))");
            try(ResultSet r=s.executeQuery("SELECT player, cosmetic FROM cosmetic_ownership")){while(r.next())owned.add(r.getString(1)+"/"+r.getString(2));}
            s.execute("CREATE TABLE IF NOT EXISTS mastery_rewards(pair TEXT PRIMARY KEY, rewarded_at INTEGER NOT NULL)");
            try(ResultSet r=s.executeQuery("SELECT pair,rewarded_at FROM mastery_rewards")){while(r.next())lastKill.put(r.getString(1),r.getLong(2));}
            s.execute("CREATE TABLE IF NOT EXISTS discovered_weapons(player TEXT NOT NULL, weapon TEXT NOT NULL, PRIMARY KEY(player,weapon))");
            s.execute("CREATE TABLE IF NOT EXISTS player_names(player TEXT PRIMARY KEY, name TEXT NOT NULL)");
            s.execute("INSERT OR IGNORE INTO discovered_weapons SELECT player,weapon FROM weapon_stats WHERE purchases>0 OR activations>0 OR kills>0 OR hits>0 OR damage>0");
            try(ResultSet r=s.executeQuery("SELECT player,weapon FROM discovered_weapons")){while(r.next())discovered.add(new Key(UUID.fromString(r.getString(1)),r.getString(2)));}
            try(ResultSet r=s.executeQuery("SELECT player,name FROM player_names")){while(r.next())names.put(UUID.fromString(r.getString(1)),r.getString(2));}
            s.execute("PRAGMA user_version=3");
            try(ResultSet r=s.executeQuery("SELECT * FROM weapon_stats")){
                while(r.next()) cache.put(new Key(UUID.fromString(r.getString(1)),r.getString(2)),new Stats(r.getLong(3),r.getLong(4),r.getLong(5),r.getDouble(6),r.getLong(7),r.getLong(8),r.getLong(9),r.getLong(10),r.getLong(11),r.getLong(12),r.getLong(13)));
            }
        }
        writer.scheduleWithFixedDelay(this::flush,2,2,TimeUnit.SECONDS);
    }
    private Connection connect()throws SQLException{Connection c=DriverManager.getConnection(jdbc);try(Statement s=c.createStatement()){s.execute("PRAGMA busy_timeout=5000");}return c;}
    public boolean owns(UUID id,String cosmetic){return owned.contains(id+"/"+cosmetic);}
    public void ownership(UUID id,String cosmetic,boolean grant){synchronized(lock){String k=id+"/"+cosmetic;if(grant)owned.add(k);else owned.remove(k);cosmeticDirty.add(k);}}
    public boolean discovered(UUID player,String weapon){return discovered.contains(new Key(player,weapon));}
    void discover(UUID player,String weapon){Key k=new Key(player,weapon);if(discovered.contains(k))return;synchronized(lock){if(discovered.add(k))discoveryDirty.add(k);}}
    void remember(Player player){UUID id=player.getUniqueId();String name=player.getName();if(name.equals(names.get(id)))return;synchronized(lock){names.put(id,name);nameDirty.add(id);}}
    String displayName(UUID id){return names.getOrDefault(id,id.toString().substring(0,8));}
    @EventHandler public void join(org.bukkit.event.player.PlayerJoinEvent e){remember(e.getPlayer());}
    public Stats stats(UUID player,String weapon){return cache.getOrDefault(new Key(player,weapon),Stats.empty());}
    private void update(Key key,java.util.function.UnaryOperator<Stats> op){
        int before,after;
        synchronized(lock){
            Stats previous=cache.getOrDefault(key,Stats.empty());
            Stats next=op.apply(previous);cache.put(key,next);dirty.add(key);
            before=levelFor(previous.xp);after=levelFor(next.xp);
            if(after>before)for(int level=before+1;level<=after;level++){
                for(String cosmetic:plugin.getConfig().getStringList("mastery.rewards."+key.weapon+"."+level)){
                    if(plugin.cosmetics()!=null&&plugin.cosmetics().ids().contains(cosmetic))ownership(key.player,cosmetic,true);
                }
            }
        }
        if(after>before)org.bukkit.Bukkit.getGlobalRegionScheduler().execute(plugin,()->{
            org.bukkit.Bukkit.getPluginManager().callEvent(new me.thomas.customweapons.event.MasteryLevelUpEvent(key.player,key.weapon,before,after));
            Player player=org.bukkit.Bukkit.getPlayer(key.player);
            if(player!=null)Threads.runOn(plugin,player,()->{
                if(plugin.getConfig().getBoolean("mastery.level-up-message",true))player.sendMessage(Text.parse("<light_purple><bold>Mastery level up!</bold> <gray>"+key.weapon+" <white>"+before+" → "+after));
                if(plugin.getConfig().getBoolean("sounds.enabled",true))player.playSound(player.getLocation(),org.bukkit.Sound.ENTITY_PLAYER_LEVELUP,.65f,1.4f);
            });
        });
    }
    public void xp(UUID id,String weapon,long amount){if(amount<0)throw new IllegalArgumentException("negative XP");update(new Key(id,weapon),v->new Stats(v.kills,v.deaths,v.assists,v.damage,v.activations,v.hits,v.abilityKills,v.streak,v.best,Math.min(Long.MAX_VALUE-amount,v.xp)+amount,v.purchases));}
    public int level(UUID id,String weapon){return levelFor(stats(id,weapon).xp);}
    private List<Integer> thresholds(){var levels=plugin.getConfig().getIntegerList("mastery.thresholds");return levels.isEmpty()?List.of(0,100,250,500,1000,1750,2750,4000,6000,10000):levels;}
    long nextThreshold(UUID id,String weapon){var levels=thresholds();int level=level(id,weapon);return level>=levels.size()?-1:levels.get(level);}
    long currentThreshold(UUID id,String weapon){var levels=thresholds();return levels.get(Math.min(levels.size()-1,Math.max(0,level(id,weapon)-1)));}
    private int levelFor(long value){return MasteryRules.level(value,plugin.getConfig().getIntegerList("mastery.thresholds"));}
    public void purchase(UUID id,String weapon){discover(id,weapon);update(new Key(id,weapon),v->new Stats(v.kills,v.deaths,v.assists,v.damage,v.activations,v.hits,v.abilityKills,v.streak,v.best,v.xp,v.purchases+1));}
    public void activation(UUID id,String weapon){discover(id,weapon);update(new Key(id,weapon),v->new Stats(v.kills,v.deaths,v.assists,v.damage,v.activations+1,v.hits,v.abilityKills,v.streak,v.best,v.xp,v.purchases));}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e){
        if(!(e.getEntity() instanceof org.bukkit.entity.LivingEntity victim)||e.getFinalDamage()<=0)return;
        Player attacker;WeaponType type;boolean ability=false;
        CombatContext.Source source = CombatContext.source(e);
        if(e.getDamager() instanceof Player p&&Threads.owned(p)){attacker=p; type=source != null && source.player().equals(p.getUniqueId()) ? source.weapon() : plugin.items().typeOf(p.getInventory().getItemInMainHand()).orElse(null); ability=source!=null;}
        else if(e.getDamager() instanceof Projectile projectile&&projectile.getShooter() instanceof Player p){
            attacker=p;
            String id=projectile.getPersistentDataContainer().get(new NamespacedKey(plugin,"fired_weapon"),PersistentDataType.STRING);
            type=WeaponType.byId(id);ability=projectile.getPersistentDataContainer().has(new NamespacedKey(plugin,"ability_arrow"),PersistentDataType.STRING)||projectile.getPersistentDataContainer().has(new NamespacedKey(plugin,"no_block_damage"),PersistentDataType.BYTE);
        }else return;
        if(type==null){Map<UUID,Hit> previous=hits.get(victim.getUniqueId()); if(previous!=null)previous.remove(attacker.getUniqueId()); return;}
        if(attacker.equals(victim)||!Threads.owned(attacker)||(victim instanceof Player vp&&vp.getGameMode()!=org.bukkit.GameMode.SURVIVAL)||attacker.getGameMode()!=org.bukkit.GameMode.SURVIVAL)return;
        long now=System.currentTimeMillis(); Key key=new Key(attacker.getUniqueId(),type.id());
        boolean wasAbility=ability;
        discover(attacker.getUniqueId(),type.id());
        update(key,v->new Stats(v.kills,v.deaths,v.assists,v.damage+e.getFinalDamage(),v.activations,v.hits+(wasAbility?1:0),v.abilityKills,v.streak,v.best,v.xp,v.purchases));
        if(victim instanceof Player)hits.computeIfAbsent(victim.getUniqueId(),k->new ConcurrentHashMap<>()).put(attacker.getUniqueId(),new Hit(key,now,ability));
    }
    @EventHandler public void death(PlayerDeathEvent event){
        Player victim=event.getEntity(); UUID id=victim.getUniqueId();long now=System.currentTimeMillis();
        WeaponType held=plugin.items().typeOf(victim.getInventory().getItemInMainHand()).orElse(null);
        if(held!=null)update(new Key(id,held.id()),v->new Stats(v.kills,v.deaths+1,v.assists,v.damage,v.activations,v.hits,v.abilityKills,0,v.best,v.xp,v.purchases));
        // A death ends all active weapon streaks, even if the player switched to a different item.
        for(WeaponType type:WeaponType.values())if(type!=held&&stats(id,type.id()).streak>0)
            update(new Key(id,type.id()),v->new Stats(v.kills,v.deaths,v.assists,v.damage,v.activations,v.hits,v.abilityKills,0,v.best,v.xp,v.purchases));
        Map<UUID,Hit> credited=hits.remove(id); Player killer=victim.getKiller();
        if(credited==null||killer==null)return; Hit h=credited.get(killer.getUniqueId());
        long window=Math.max(0,plugin.getConfig().getLong("mastery.assist-window-seconds",20))*1000;
        synchronized(lock){
            if(h!=null&&now-h.time<=window){
                boolean reward=claimReward(killer.getUniqueId(),id,now);
                update(h.attacker,v->new Stats(v.kills+1,v.deaths,v.assists,v.damage,v.activations,v.hits,v.abilityKills+(h.ability?1:0),v.streak+1,Math.max(v.best,v.streak+1),addXp(v.xp,reward?Math.max(0,plugin.getConfig().getInt("mastery.kill-xp",50)):0),v.purchases));
            }
            for(Hit assist:credited.values())if(!assist.attacker.player.equals(killer.getUniqueId())&&now-assist.time<=window){
                boolean assistReward=claimReward(assist.attacker.player,id,now);
                update(assist.attacker,v->new Stats(v.kills,v.deaths,v.assists+1,v.damage,v.activations,v.hits,v.abilityKills,v.streak,v.best,addXp(v.xp,assistReward?Math.max(0,plugin.getConfig().getInt("mastery.assist-xp",15)):0),v.purchases));
            }
        }
    }
    private static long addXp(long xp,long reward){return MasteryRules.addXp(xp,reward);}
    private boolean claimReward(UUID attacker, UUID victim, long now) {
        long interval=Math.max(0, plugin.getConfig().getLong("mastery.repeat-kill-seconds",180))*1000;
        synchronized(lock) {
            String pair=MasteryRules.pair(attacker,victim);
            Long previous=lastKill.get(pair);
            if(!MasteryRules.eligible(previous,now,interval))return false;
            lastKill.put(pair,now); rewardDirty.add(pair); return true;
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e){hits.remove(e.getPlayer().getUniqueId());}
    public List<Map.Entry<Key,Stats>> leaderboard(String weapon){return cache.entrySet().stream().filter(e->e.getKey().weapon.equals(weapon)).sorted(Comparator.<Map.Entry<Key,Stats>>comparingLong(e->e.getValue().kills).reversed()).limit(10).map(e->Map.entry(e.getKey(),e.getValue())).toList();}
    private void flush(){
        Map<Key,Stats> batch=new HashMap<>();
        Map<String,Boolean> cosmetics=new HashMap<>();
        Map<String,Long> rewards=new HashMap<>();
        Set<Key> discoveries=new HashSet<>();
        Map<UUID,String> playerNames=new HashMap<>();
        synchronized(lock){
            for(Key k:dirty)batch.put(k,cache.get(k));dirty.clear();
            for(String k:cosmeticDirty)cosmetics.put(k,owned.contains(k));cosmeticDirty.clear();
            for(String k:rewardDirty)rewards.put(k,lastKill.get(k));rewardDirty.clear();
            discoveries.addAll(discoveryDirty);discoveryDirty.clear();
            for(UUID id:nameDirty)playerNames.put(id,names.get(id));nameDirty.clear();
        }
        long cutoff=System.currentTimeMillis()-Math.max(1000,plugin.getConfig().getLong("mastery.assist-window-seconds",20)*1000);
        hits.values().forEach(map->map.entrySet().removeIf(e->e.getValue().time<cutoff));
        if(batch.isEmpty() && cosmetics.isEmpty() && rewards.isEmpty()&&discoveries.isEmpty()&&playerNames.isEmpty())return;
        try(Connection c=connect();PreparedStatement p=c.prepareStatement("INSERT OR REPLACE INTO weapon_stats VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)")){
            c.setAutoCommit(false);
            for(var e:batch.entrySet()){
                Key k=e.getKey();Stats v=e.getValue();p.setString(1,k.player.toString());p.setString(2,k.weapon);p.setLong(3,v.kills);p.setLong(4,v.deaths);p.setLong(5,v.assists);p.setDouble(6,v.damage);p.setLong(7,v.activations);p.setLong(8,v.hits);p.setLong(9,v.abilityKills);p.setLong(10,v.streak);p.setLong(11,v.best);p.setLong(12,v.xp);p.setLong(13,v.purchases);p.addBatch();
            }p.executeBatch();
            try(PreparedStatement grant=c.prepareStatement("INSERT OR IGNORE INTO cosmetic_ownership VALUES(?,?)");PreparedStatement revoke=c.prepareStatement("DELETE FROM cosmetic_ownership WHERE player=? AND cosmetic=?")){
                for(var entry:cosmetics.entrySet()){String[] fields=entry.getKey().split("/",2);PreparedStatement q=entry.getValue()?grant:revoke;q.setString(1,fields[0]);q.setString(2,fields[1]);q.addBatch();}
                grant.executeBatch();revoke.executeBatch();
            }
            try(PreparedStatement reward=c.prepareStatement("INSERT OR REPLACE INTO mastery_rewards VALUES (?,?)")){
                for(var entry:rewards.entrySet()){reward.setString(1,entry.getKey());reward.setLong(2,entry.getValue());reward.addBatch();}
                reward.executeBatch();
            }
            try(PreparedStatement found=c.prepareStatement("INSERT OR IGNORE INTO discovered_weapons VALUES (?,?)");PreparedStatement name=c.prepareStatement("INSERT OR REPLACE INTO player_names VALUES (?,?)")){
                for(Key k:discoveries){found.setString(1,k.player.toString());found.setString(2,k.weapon);found.addBatch();}
                for(var e:playerNames.entrySet()){name.setString(1,e.getKey().toString());name.setString(2,e.getValue());name.addBatch();}
                found.executeBatch();name.executeBatch();
            }c.commit();
        }catch(SQLException ex){dirty.addAll(batch.keySet());cosmeticDirty.addAll(cosmetics.keySet());rewardDirty.addAll(rewards.keySet());discoveryDirty.addAll(discoveries);nameDirty.addAll(playerNames.keySet());plugin.getLogger().log(Level.SEVERE,"Progression save failed",ex);}
        
    }
    @Override public void close(){writer.submit(this::flush);writer.shutdown();try{if(!writer.awaitTermination(15,TimeUnit.SECONDS))plugin.getLogger().severe("Progression flush timed out");}catch(InterruptedException ex){Thread.currentThread().interrupt();}}
}
