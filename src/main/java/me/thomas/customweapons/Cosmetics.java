package me.thomas.customweapons;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.io.File;
import java.util.*;

public final class Cosmetics {
    private final CustomWeapons plugin;
    private final NamespacedKey skin,baseModel;
    private volatile YamlConfiguration config;
    Cosmetics(CustomWeapons plugin){this.plugin=plugin;skin=new NamespacedKey(plugin,"cosmetic");baseModel=new NamespacedKey(plugin,"original_model");reload();}
    void reload(){File file=new File(plugin.getDataFolder(),"cosmetics.yml");if(!file.exists())plugin.saveResource("cosmetics.yml",false);config=YamlConfiguration.loadConfiguration(file);}
    public Set<String> ids(){var section=config.getConfigurationSection("cosmetics");return section==null?Set.of():Set.copyOf(section.getKeys(false));}
    boolean enabled(String id){return config.getBoolean("cosmetics."+id+".enabled",false);}
    ItemStack preview(String id){
        WeaponType type=config.getStringList("cosmetics."+id+".weapons").stream().map(WeaponType::byId).filter(Objects::nonNull).findFirst().orElse(null);
        ItemStack item=type==null?new ItemStack(org.bukkit.Material.AMETHYST_SHARD):plugin.items().create(type);
        // Preview is not a usable weapon: strip all PDC from its cloned metadata.
        var meta=item.getItemMeta();var data=meta.getPersistentDataContainer();
        for(var key:data.getKeys())data.remove(key);
        meta.displayName(Text.item(config.getString("cosmetics."+id+".display-name",id)));
        int model=config.getInt("cosmetics."+id+".custom-model-data",0);
        if(enabled(id)&&model>0)meta.setCustomModelData(model);
        item.setItemMeta(meta);return item;
    }
    public boolean apply(Player player,String id){
        if(!ids().contains(id)||!config.getBoolean("cosmetics."+id+".enabled",false)||!plugin.progression().owns(player.getUniqueId(),id))return false;
        ItemStack item=player.getInventory().getItemInMainHand();WeaponType type=plugin.items().typeOf(item).orElse(null);
        if(type==null||!config.getStringList("cosmetics."+id+".weapons").contains(type.id()))return false;
        int model=config.getInt("cosmetics."+id+".custom-model-data",0);if(model<=0)return false;
        var meta=item.getItemMeta();var data=meta.getPersistentDataContainer();
        if(!data.has(baseModel,PersistentDataType.INTEGER))data.set(baseModel,PersistentDataType.INTEGER,meta.hasCustomModelData()?meta.getCustomModelData():-1);
        data.set(skin,PersistentDataType.STRING,id);meta.setCustomModelData(model);item.setItemMeta(meta);return true;
    }
    public boolean remove(Player player){
        ItemStack item=player.getInventory().getItemInMainHand();if(plugin.items().typeOf(item).isEmpty())return false;
        var meta=item.getItemMeta();var data=meta.getPersistentDataContainer();Integer original=data.get(baseModel,PersistentDataType.INTEGER);
        if(original==null)return false;
        meta.setCustomModelData(original<0?null:original);data.remove(skin);data.remove(baseModel);item.setItemMeta(meta);return true;
    }
}
