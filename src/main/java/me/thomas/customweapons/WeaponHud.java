package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

public final class WeaponHud implements Listener {
    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final Cooldowns cooldowns;
    private final Map<UUID, ScheduledTask> tasks = new ConcurrentHashMap<>();
    private final Set<UUID> suppressed = ConcurrentHashMap.newKeySet();
    private volatile YamlConfiguration config;
    WeaponHud(CustomWeapons plugin, WeaponItems items, Cooldowns cooldowns) {
        this.plugin=plugin; this.items=items; this.cooldowns=cooldowns; reload();
    }
    void reload() {
        File file = new File(plugin.getDataFolder(),"hud.yml");
        if (!file.exists()) plugin.saveResource("hud.yml",false);
        config = YamlConfiguration.loadConfiguration(file);
    }
    /** Call from the player's owning thread. */
    public void enabled(Player player, boolean enabled) {
        if (enabled) suppressed.remove(player.getUniqueId()); else suppressed.add(player.getUniqueId());
    }
    @EventHandler public void join(PlayerJoinEvent event) { track(event.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent event) {
        ScheduledTask task=tasks.remove(event.getPlayer().getUniqueId()); if(task!=null)task.cancel();
        suppressed.remove(event.getPlayer().getUniqueId());
    }
    public void track(Player player) {
        UUID id=player.getUniqueId();
        if(tasks.containsKey(id)) return;
        State state=new State();
        ScheduledTask task=player.getScheduler().runAtFixedRate(plugin,t -> tick(player,state), () -> tasks.remove(id),1,5);
        if(task!=null) { ScheduledTask existing=tasks.putIfAbsent(id,task); if(existing!=null)task.cancel(); }
    }
    private static final class State {
        List<WeaponType> weapons=List.of();
        int nextScan=0;
        int nextRender=0;
        boolean visible;
        String previous="";
        final EnumMap<WeaponType,Boolean> previousReady=new EnumMap<>(WeaponType.class);
        Component rendered=Component.empty();
    }
    private void tick(Player player,State state) {
        var c=config;
        if(!c.getBoolean("enabled",true)||suppressed.contains(player.getUniqueId())) {
            if(state.visible)player.sendActionBar(Component.empty()); state.visible=false; return;
        }
        if(state.nextScan<=0) {
            List<WeaponType> unique=new ArrayList<>();
            var inv=player.getInventory();
            var storage=inv.getStorageContents();
            for(int i=0;i<storage.length;i++) {
                if(i<9&&!c.getBoolean("display.include-hotbar",true) || i>=9&&!c.getBoolean("display.include-main-inventory",true))continue;
                items.typeOf(storage[i]).ifPresent(unique::add);
            }
            if(c.getBoolean("display.include-offhand",true))items.typeOf(inv.getItemInOffHand()).ifPresent(unique::add);
            state.weapons=HudFormatting.inventoryOrder(unique,c.getString("display.ordering","inventory").equalsIgnoreCase("fixed"),Comparator.naturalOrder());
            state.nextScan=Math.max(5,c.getInt("inventory-reconciliation-ticks",20));
        }
        state.nextScan-=5;
        if(state.weapons.isEmpty()) {
            if(state.visible) player.sendActionBar(Component.empty());
            state.visible=false; return;
        }
        if (state.nextRender>0 && state.visible) {state.nextRender-=5; return;}
        state.nextRender=Math.max(5,Math.min(30,c.getInt("refresh-interval-ticks",5)))-5;
        List<String> segments=new ArrayList<>(state.weapons.size());
        for(WeaponType type:state.weapons) {
            long ms=cooldowns.remaining(player.getUniqueId(),type.id());
            int decimals=Math.max(0,Math.min(2,c.getInt("format.decimal-places",0)));
            String seconds=HudFormatting.seconds(ms,decimals);
            Boolean wasReady=state.previousReady.put(type,ms==0);
            if(ms==0 && Boolean.FALSE.equals(wasReady) && c.getBoolean("sounds.ability-ready.enabled",false)){
                try {player.playSound(player.getLocation(),org.bukkit.Sound.valueOf(c.getString("sounds.ability-ready.sound","ENTITY_EXPERIENCE_ORB_PICKUP")), (float)c.getDouble("sounds.ability-ready.volume",.5),(float)c.getDouble("sounds.ability-ready.pitch",1.2));}catch(IllegalArgumentException ignored){}
            }
            String ready=c.getString("weapons."+type.id()+".ready","<green><bold>READY</bold></green>");
            String segment=ms==0?ready:c.getString("format.cooldown-text","<red><bold>%seconds%s</bold></red>");
            segments.add(Text.replace(segment,"%weapon%",items.rawName(type),"%weapon_id%",type.id(),"%seconds%",seconds,"%remaining_ms%",Long.toString(ms),"%cooldown%",Integer.toString(items.cooldown(type)),"%ready%",ready));
        }
        state.previousReady.keySet().retainAll(state.weapons);
        String raw=HudFormatting.join(segments,c.getString("format.separator"," <dark_gray>|</dark_gray> "),c.getString("format.compact-separator","<dark_gray>|</dark_gray>"));
        if(!raw.equals(state.previous)){state.previous=raw;state.rendered=Text.parse(raw);}
        player.sendActionBar(state.rendered); state.visible=true;
    }
}
