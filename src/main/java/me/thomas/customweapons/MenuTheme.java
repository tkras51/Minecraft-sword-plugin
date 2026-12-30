package me.thomas.customweapons;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.util.List;

/** Shared resource-pack-free palette for every CW inventory. Weapon name gradients stay independent. */
final class MenuTheme {
    private final CustomWeapons plugin;
    private volatile YamlConfiguration config;
    MenuTheme(CustomWeapons plugin){this.plugin=plugin;reload();}
    void reload(){
        File file=new File(plugin.getDataFolder(),"menus.yml");
        if(!file.exists())plugin.saveResource("menus.yml",false);
        config=YamlConfiguration.loadConfiguration(file);
    }
    String title(String key,String fallback){
        return Text.replace(config.getString("titles."+key,"<gradient:#a855f7:#d8b4fe><bold>%title%</bold></gradient>"),"%title%",fallback);
    }
    String accent(String key,String fallback){return config.getString("labels."+key,"<light_purple><bold>"+fallback+"</bold>");}
    ItemStack icon(Material material,String name,String... lines){
        ItemStack item=new ItemStack(material);var meta=item.getItemMeta();
        meta.displayName(Text.item(name));meta.lore(Text.itemLines(List.of(lines)));item.setItemMeta(meta);return item;
    }
    private Material material(String key,Material fallback){
        Material m=Material.matchMaterial(config.getString(key,fallback.name()));
        return m!=null&&m.isItem()&&!m.isAir()?m:fallback;
    }
    void frame(Inventory inventory){
        ItemStack border=icon(material("frame.border",Material.PURPLE_STAINED_GLASS_PANE)," ");
        ItemStack background=icon(material("frame.background",Material.BLACK_STAINED_GLASS_PANE)," ");
        int size=inventory.getSize();
        for(int slot=0;slot<size;slot++){
            boolean edge=slot<9||slot>=size-9||slot%9==0||slot%9==8;
            inventory.setItem(slot,edge?border:background);
        }
    }
    void click(Player p){
        if(plugin.getConfig().getBoolean("sounds.enabled",true)&&config.getBoolean("sounds.click",true))
            p.playSound(p.getLocation(),Sound.BLOCK_AMETHYST_BLOCK_CHIME,.35f,1.5f);
    }
}
