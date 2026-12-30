package me.thomas.customweapons;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Bukkit service. Item/inventory methods require the owning entity thread.
 * Cached UUID methods may be called from other threads. */
public final class SkiesWeaponsApi {
    private final CustomWeapons plugin;
    SkiesWeaponsApi(CustomWeapons plugin){this.plugin=plugin;}
    public List<String> weapons(){return Arrays.stream(WeaponType.values()).map(WeaponType::id).toList();}
    public Optional<String> identify(ItemStack item){return plugin.items().typeOf(item).map(WeaponType::id);}
    public ItemStack create(String id){return plugin.items().create(Objects.requireNonNull(WeaponType.byId(id),"Unknown weapon"));}
    public void grant(Player player,String id){Threads.runOn(plugin,player,()->player.getInventory().addItem(create(id)).values().forEach(item->player.getWorld().dropItemNaturally(player.getLocation(),item)));}
    public long remaining(UUID player,String id){return plugin.cooldowns().remaining(player,id);}
    public void reset(UUID player,String id){plugin.cooldowns().reset(player,id);}
    public Progression.Stats stats(UUID player,String id){return plugin.progression().stats(player,id);}
    public int mastery(UUID player,String id){return plugin.progression().level(player,id);}
    public void awardXp(UUID player,String id,long xp){if(WeaponType.byId(id)==null)throw new IllegalArgumentException("Unknown weapon");plugin.progression().xp(player,id,xp);}
    public boolean discovered(UUID player,String id){return plugin.progression().discovered(player,id);}
    public boolean ownsCosmetic(UUID player,String id){return plugin.progression().owns(player,id);}
    public boolean applyCosmetic(Player player,String id){return plugin.cosmetics().apply(player,id);}
    public boolean removeCosmetic(Player player){return plugin.cosmetics().remove(player);}
    public void hudEnabled(Player player,boolean enabled){Threads.runOn(plugin,player,()->plugin.hud().enabled(player,enabled));}
}
