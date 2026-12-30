package me.thomas.customweapons;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Source-water-only frost with a durable write-ahead record before modifying any block. */
final class TemporaryIce implements Listener {
    record Position(UUID world,int x,int y,int z){}
    record Entry(Position pos,String original,long expires){}
    private final CustomWeapons plugin;
    private final String jdbc;
    private final Map<Position,Entry> entries=new ConcurrentHashMap<>();
    private final Set<Position> restored=ConcurrentHashMap.newKeySet();
    TemporaryIce(CustomWeapons plugin)throws SQLException{
        this.plugin=plugin;jdbc="jdbc:sqlite:"+new java.io.File(plugin.getDataFolder(),"temporary-ice.db").getAbsolutePath();
        try(Connection c=connect();Statement s=c.createStatement()){
            s.execute("CREATE TABLE IF NOT EXISTS ice(world TEXT,x INTEGER,y INTEGER,z INTEGER,original TEXT,expires INTEGER,PRIMARY KEY(world,x,y,z))");
            try(ResultSet r=s.executeQuery("SELECT * FROM ice")){while(r.next()){
                Position p=new Position(UUID.fromString(r.getString(1)),r.getInt(2),r.getInt(3),r.getInt(4));
                // Recovery entries are due immediately, even if the server crashed during the ability.
                entries.put(p,new Entry(p,r.getString(5),0));
            }}
        }
        Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin,t->tick(),20,20);
    }
    private Connection connect()throws SQLException{
        Connection c=DriverManager.getConnection(jdbc);try(Statement s=c.createStatement()){s.execute("PRAGMA busy_timeout=1000");s.execute("PRAGMA synchronous=FULL");}return c;
    }
    private static Position position(Block b){return new Position(b.getWorld().getUID(),b.getX(),b.getY(),b.getZ());}
    private void tick(){
        for(Entry e:entries.values()){
            if(e.expires>System.currentTimeMillis()||restored.contains(e.pos))continue;
            World world=Bukkit.getWorld(e.pos.world);if(world==null)continue;
            Location at=new Location(world,e.pos.x,e.pos.y,e.pos.z);
            Bukkit.getRegionScheduler().execute(plugin,at,()->restore(e,world));
        }
    }
    private void restore(Entry e,World world){
        if(entries.get(e.pos)!=e||restored.contains(e.pos)||!world.isChunkLoaded(e.pos.x>>4,e.pos.z>>4))return;
        Block block=world.getBlockAt(e.pos.x,e.pos.y,e.pos.z);
        // Never replace a different block placed by another system.
        boolean hadIce=block.getType()==Material.FROSTED_ICE;
        if(hadIce)block.setBlockData(Bukkit.createBlockData(e.original),false);
        // Keep the journal until a subsequent boot observes the restored block.
        // This covers a crash before Minecraft writes the restored chunk to disk.
        if(e.expires==0&&!hadIce){
            // A loaded chunk no longer contains our frost. Retire the recovery record.
            try(Connection c=connect();PreparedStatement p=c.prepareStatement("DELETE FROM ice WHERE world=? AND x=? AND y=? AND z=?")){
                p.setString(1,e.pos.world.toString());p.setInt(2,e.pos.x);p.setInt(3,e.pos.y);p.setInt(4,e.pos.z);p.executeUpdate();
                entries.remove(e.pos,e);return;
            }catch(SQLException ex){plugin.getLogger().warning("Could not retire ice record: "+ex);}
        }
        restored.add(e.pos);
    }
    private boolean write(Entry e){
        try(Connection c=connect();PreparedStatement p=c.prepareStatement("INSERT OR REPLACE INTO ice VALUES (?,?,?,?,?,?)")){
            p.setString(1,e.pos.world.toString());p.setInt(2,e.pos.x);p.setInt(3,e.pos.y);p.setInt(4,e.pos.z);p.setString(5,e.original);p.setLong(6,e.expires);p.executeUpdate();return true;
        }catch(SQLException ex){plugin.getLogger().warning("Temporary ice journal write failed; placement skipped: "+ex);return false;}
    }
    void freeze(Player actor,Location impact){
        if(!plugin.getConfig().getBoolean("icebow.temporary-ice.enabled",false))return;
        int radius=Math.max(0,Math.min(1,plugin.getConfig().getInt("icebow.temporary-ice.radius",1)));
        long expires=System.currentTimeMillis()+Math.max(1,Math.min(120,plugin.getConfig().getInt("icebow.temporary-ice.seconds",10)))*1000L;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            Location at=impact.clone().add(dx,0,dz);
            if(!Threads.owned(at)||!Threads.owned(actor)||!at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4))continue;
            Block block=at.getBlock();if(block.getType()!=Material.WATER)block=block.getRelative(BlockFace.DOWN);
            if(!Threads.owned(block.getLocation())||block.getType()!=Material.WATER||!(block.getBlockData() instanceof Levelled water)||water.getLevel()!=0)continue;
            if(!plugin.protection().allowed(block.getLocation())||!plugin.protection().worldGuard(actor,block.getLocation(),"BUILD")||!plugin.protection().worldGuard(actor,block.getLocation(),"PVP"))continue;
            Position pos=position(block);if(entries.containsKey(pos)&&!restored.contains(pos))continue;
            Entry e=new Entry(pos,block.getBlockData().getAsString(),expires);
            if(!write(e))continue;
            var original=block.getState();block.setType(Material.FROSTED_ICE,false);
            BlockPlaceEvent probe=new BlockPlaceEvent(block,original,block.getRelative(BlockFace.DOWN),new ItemStack(Material.ICE),actor,true,EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(probe);
            if(probe.isCancelled()||!probe.canBuild()){block.setBlockData(Bukkit.createBlockData(e.original),false);restored.add(pos);entries.put(pos,e);continue;}
            entries.put(pos,e);restored.remove(pos);
        }
    }
    @EventHandler(ignoreCancelled=true) public void breakIce(BlockBreakEvent e){if(entries.containsKey(position(e.getBlock()))&&!restored.contains(position(e.getBlock())))e.setCancelled(true);}
    @EventHandler public void load(ChunkLoadEvent e){
        int cx=e.getChunk().getX(),cz=e.getChunk().getZ();UUID world=e.getWorld().getUID();
        for(Entry entry:entries.values())if(entry.pos.world.equals(world)&&(entry.pos.x>>4)==cx&&(entry.pos.z>>4)==cz&&entry.expires<=System.currentTimeMillis())restore(entry,e.getWorld());
    }
}
