package me.thomas.customweapons;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Persistent inventory-wide HUD, with optional boss bars when action bars conflict or overflow. */
public final class WeaponHud implements Listener {
    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final Cooldowns cooldowns;
    private final NamespacedKey preference;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final Set<UUID> suppressed = ConcurrentHashMap.newKeySet();
    private volatile YamlConfiguration config;
    WeaponHud(CustomWeapons plugin, WeaponItems items, Cooldowns cooldowns) {
        this.plugin=plugin; this.items=items; this.cooldowns=cooldowns;
        preference=new NamespacedKey(plugin,"hud_mode");reload();
    }
    void reload() {
        File file = new File(plugin.getDataFolder(),"hud.yml");
        if (!file.exists()) plugin.saveResource("hud.yml",false);
        var loaded=YamlConfiguration.loadConfiguration(file);
        try(var stream=plugin.getResource("hud.yml")){
            if(stream!=null)loaded.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(stream,StandardCharsets.UTF_8)));
        }catch(java.io.IOException ex){plugin.getLogger().warning("Could not load packaged HUD defaults: "+ex.getMessage());}
        config=loaded;
    }
    /** Call from the player's owning thread. API suppression is temporary; player mode persists. */
    public void enabled(Player player, boolean enabled) {
        if(enabled)suppressed.remove(player.getUniqueId());else suppressed.add(player.getUniqueId());
    }
    String preference(Player player){
        String saved=player.getPersistentDataContainer().get(preference,PersistentDataType.STRING);
        return saved==null?"default":saved;
    }
    boolean setMode(Player player,String mode){
        if(!Set.of("default","auto","actionbar","bossbar","off").contains(mode))return false;
        if(mode.equals("default"))player.getPersistentDataContainer().remove(preference);
        else player.getPersistentDataContainer().set(preference,PersistentDataType.STRING,mode);
        suppressed.remove(player.getUniqueId());
        track(player);return true;
    }
    boolean globallyEnabled(){return config.getBoolean("enabled",true);}
    @EventHandler public void join(PlayerJoinEvent event) { track(event.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID id=event.getPlayer().getUniqueId();
        State state=states.remove(id);
        if(state!=null){if(state.task!=null)state.task.cancel();clear(event.getPlayer(),state);}
        suppressed.remove(id);
    }
    public void track(Player player) {
        UUID id=player.getUniqueId();
        State state=new State();
        if(states.putIfAbsent(id,state)!=null)return;
        ScheduledTask task=player.getScheduler().runAtFixedRate(plugin,t -> {
            if(states.get(id)==state)tick(player,state);
        }, () -> states.remove(id,state),1,5);
        state.task=task;
        if(task==null)states.remove(id,state);
        else if(states.get(id)!=state)task.cancel();
    }
    private static final class State {
        volatile ScheduledTask task;
        List<WeaponType> weapons=List.of();
        int nextScan;
        int nextRender;
        boolean actionVisible;
        String previous="";
        final EnumMap<WeaponType,Boolean> previousReady=new EnumMap<>(WeaponType.class);
        Component rendered=Component.empty();
        final List<BossBar> bars=new ArrayList<>();
    }
    private void clear(Player player,State state){
        if(state.actionVisible){player.sendActionBar(Component.empty());state.actionVisible=false;}
        clearBars(player,state);
    }
    private void clearBars(Player player,State state){
        for(BossBar bar:state.bars)player.hideBossBar(bar);
        state.bars.clear();
    }
    private void tick(Player player,State state) {
        var c=config;
        String mode=preference(player);
        if(mode.equals("default"))mode=c.getString("display.mode","auto").toLowerCase(Locale.ROOT);
        if(!c.getBoolean("enabled",true)||mode.equals("off")||suppressed.contains(player.getUniqueId())) {
            clear(player,state);state.nextScan=0;state.nextRender=0;return;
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
            plugin.progression().remember(player);
            state.weapons.forEach(type->plugin.progression().discover(player.getUniqueId(),type.id()));
            state.nextScan=Math.max(5,Math.min(20,c.getInt("inventory-reconciliation-ticks",5)));
        }
        state.nextScan-=5;
        if(state.weapons.isEmpty()) {clear(player,state);state.previousReady.clear();state.nextRender=0;return;}
        if (state.nextRender>0) {state.nextRender-=5;return;}
        state.nextRender=Math.max(5,Math.min(20,c.getInt("refresh-interval-ticks",5)))-5;
        List<String> segments=new ArrayList<>(state.weapons.size());
        for(WeaponType type:state.weapons) {
            long ms=cooldowns.remaining(player.getUniqueId(),type.id());
            int decimals=Math.max(0,Math.min(2,c.getInt("format.decimal-places",0)));
            String seconds=HudFormatting.seconds(ms,decimals);
            Boolean wasReady=state.previousReady.put(type,ms==0);
            if(ms==0 && Boolean.FALSE.equals(wasReady) && c.getBoolean("sounds.ability-ready.enabled",false)){
                try {player.playSound(player.getLocation(),org.bukkit.Sound.valueOf(c.getString("sounds.ability-ready.sound","ENTITY_EXPERIENCE_ORB_PICKUP")), (float)c.getDouble("sounds.ability-ready.volume",.5),(float)c.getDouble("sounds.ability-ready.pitch",1.2));}catch(IllegalArgumentException ignored){}
            }
            String base="weapons."+type.id()+".";
            String ready=c.getString(base+"ready","<green><bold>READY</bold></green>");
            String status=ms==0?ready:c.getString(base+"cooldown",c.getString("format.cooldown-text","<red><bold>%seconds%s</bold></red>"));
            String label=c.getString(base+"label",HudFormatting.label(type));
            String template=c.getString("format.segment","<gray>%label%</gray> %status%");
            segments.add(Text.replace(template,"%label%",label,"%status%",status,"%weapon%",items.rawName(type),"%weapon_id%",type.id(),"%seconds%",seconds,"%remaining_ms%",Long.toString(ms),"%cooldown%",Integer.toString(items.cooldown(type)),"%ready%",ready));
        }
        state.previousReady.keySet().retainAll(state.weapons);
        String separator=c.getString("format.separator"," <dark_gray>|</dark_gray> ");
        String compact=c.getString("format.compact-separator","<dark_gray>|</dark_gray>");
        int max=Math.max(1,Math.min(5,c.getInt("display.weapons-per-line",4)));
        // All weapon timers stay visible; auto falls back to stacked boss bars for wide inventories.
        boolean boss=mode.equals("bossbar")||mode.equals("auto")&&segments.size()>max;
        if(boss){
            if(state.actionVisible){player.sendActionBar(Component.empty());state.actionVisible=false;}
            List<List<String>> groups=HudFormatting.groups(segments,max);
            while(state.bars.size()>groups.size())player.hideBossBar(state.bars.removeLast());
            for(int i=0;i<groups.size();i++){
                Component name=Text.parse(HudFormatting.join(groups.get(i),separator,compact));
                if(i>=state.bars.size()){
                    BossBar bar=BossBar.bossBar(name,1f,BossBar.Color.PURPLE,BossBar.Overlay.PROGRESS);
                    state.bars.add(bar);player.showBossBar(bar);
                }else state.bars.get(i).name(name);
            }
        }else{
            clearBars(player,state);
            String raw=HudFormatting.join(segments,separator,compact);
            if(!raw.equals(state.previous)){state.previous=raw;state.rendered=Text.parse(raw);}
            player.sendActionBar(state.rendered);state.actionVisible=true;
        }
    }
}
