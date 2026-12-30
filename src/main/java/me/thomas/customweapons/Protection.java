package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/** Optional WorldGuard 7 bridge; errors deny instead of silently bypassing an installed guard. */
final class Protection {
    private final CustomWeapons plugin;
    private final AtomicBoolean warned=new AtomicBoolean();
    Protection(CustomWeapons plugin){this.plugin=plugin;}
    boolean allowed(Location at){
        for(java.util.Map<?,?> region:plugin.getConfig().getMapList("protected-regions")){
            if(!at.getWorld().getName().equals(region.get("world")))continue;
            try{
                double x=at.getX(),y=at.getY(),z=at.getZ();
                if(x>=num(region,"min-x")&&x<=num(region,"max-x")&&y>=num(region,"min-y")&&y<=num(region,"max-y")&&z>=num(region,"min-z")&&z<=num(region,"max-z"))return false;
            }catch(RuntimeException ex){return false;}
        }
        return true;
    }
    private double num(java.util.Map<?,?> region,String key){return ((Number)region.get(key)).doubleValue();}
    boolean worldGuard(Player actor, Location location,String flag){
        var guard=Bukkit.getPluginManager().getPlugin("WorldGuard");
        if(guard==null)return true;
        if(!guard.isEnabled()||!Threads.owned(actor)||!Threads.owned(location))return false;
        try {
            ClassLoader loader=guard.getClass().getClassLoader();
            Class<?> wg=Class.forName("com.sk89q.worldguard.WorldGuard",true,loader);
            Object instance=wg.getMethod("getInstance").invoke(null);
            Object platform=wg.getMethod("getPlatform").invoke(instance);
            Object container=platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Object query=container.getClass().getMethod("createQuery").invoke(container);
            Object local=guard.getClass().getMethod("wrapPlayer",Player.class).invoke(guard,actor);
            Class<?> adapter=Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter",true,loader);
            Object loc=adapter.getMethod("adapt",Location.class).invoke(null,location);
            Class<?> flags=Class.forName("com.sk89q.worldguard.protection.flags.Flags",true,loader);
            Class<?> stateFlag=Class.forName("com.sk89q.worldguard.protection.flags.StateFlag",true,loader);
            Object values=Array.newInstance(stateFlag,1);Array.set(values,0,flags.getField(flag).get(null));
            for(Method method:query.getClass().getMethods()){
                if(method.getName().equals("testState")&&method.getParameterCount()==3&&method.getParameterTypes()[2].isInstance(values))
                    return Boolean.TRUE.equals(method.invoke(query,loc,local,values));
            }
            throw new NoSuchMethodException("RegionQuery.testState");
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            if(warned.compareAndSet(false,true))plugin.getLogger().warning("WorldGuard bridge failed; guarded abilities denied: "+ex);
            return false;
        }
    }
}
