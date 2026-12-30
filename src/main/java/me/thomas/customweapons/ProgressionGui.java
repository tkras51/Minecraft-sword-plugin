package me.thomas.customweapons;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import java.util.*;

/** Viewer-bound read-only inventories: only explicit left clicks can navigate or apply skins. */
final class ProgressionGui implements Listener {
    private final CustomWeapons plugin;
    private enum View { COLLECTION, MASTERY, STATS, LEADERBOARD, COSMETICS }
    private static final class Menu implements InventoryHolder {
        final UUID owner;
        final Map<Integer,Runnable> actions=new HashMap<>();
        Inventory inventory;
        boolean busy;
        Menu(Player p){owner=p.getUniqueId();}
        public Inventory getInventory(){return inventory;}
    }
    ProgressionGui(CustomWeapons plugin){this.plugin=plugin;}
    private ItemStack icon(Material material,String name,String... lines){
        ItemStack item=new ItemStack(material);
        var meta=item.getItemMeta();
        meta.displayName(Text.item(name));meta.lore(Text.itemLines(List.of(lines)));item.setItemMeta(meta);
        return item;
    }
    private Menu menu(Player player,String key,String title){
        Menu m=new Menu(player);m.inventory=Bukkit.createInventory(m,54,Text.item(plugin.theme().title(key,title)));
        plugin.theme().frame(m.inventory);
        return m;
    }
    private void button(Menu m,int slot,ItemStack item,Runnable action){m.inventory.setItem(slot,item);if(action!=null)m.actions.put(slot,action);}
    void open(Player p,String view,WeaponType weapon){
        View selected=View.valueOf(view.toUpperCase(Locale.ROOT));
        if(selected==View.COSMETICS){cosmetics(p,0);return;}
        Menu m=menu(p,selected.name().toLowerCase(Locale.ROOT), switch(selected){case COLLECTION->"Weapon Collection";case MASTERY->"Weapon Mastery";case STATS->"Weapon Statistics";case LEADERBOARD->"Weapon Leaderboard";default->throw new IllegalStateException();});
        if(selected==View.LEADERBOARD&&weapon!=null){
            int index=0;
            for(var row:plugin.progression().leaderboard(weapon.id())){
                String id=plugin.progression().displayName(row.getKey().player());
                button(m,10+(index/7)*9+index++%7,icon(Material.PLAYER_HEAD,"<white>"+id,"<gray>Kills: <green>"+row.getValue().kills(),"<gray>XP: <light_purple>"+row.getValue().xp()),null);
            }
        }else{
            int index=0;
            for(WeaponType type:WeaponType.values()){
                if(weapon!=null&&weapon!=type)continue;
                var s=plugin.progression().stats(p.getUniqueId(),type.id());
                ItemStack stack=plugin.items().create(type);var meta=stack.getItemMeta();
                for(var key:meta.getPersistentDataContainer().getKeys())meta.getPersistentDataContainer().remove(key);
                List<String> lore=new ArrayList<>();
                lore.add("<gray>Mastery <light_purple>"+plugin.progression().level(p.getUniqueId(),type.id())+" <dark_gray>• <white>"+s.xp()+" XP");
                if(selected==View.COLLECTION){
                    boolean carrying=Arrays.stream(p.getInventory().getContents()).anyMatch(item->plugin.items().typeOf(item).orElse(null)==type);
                    lore.add(carrying?"<green>In your inventory":plugin.progression().discovered(p.getUniqueId(),type.id())?"<light_purple>Discovered":"<gray>Not discovered");
                }
                if(selected==View.MASTERY){
                    long next=plugin.progression().nextThreshold(p.getUniqueId(),type.id());
                    long base=plugin.progression().currentThreshold(p.getUniqueId(),type.id());
                    if(next<0)lore.add("<light_purple><bold>MAX LEVEL</bold>");
                    else {int dots=(int)Math.max(0,Math.min(10,Math.floor((s.xp()-base)*10.0/Math.max(1,next-base))));
                        lore.add("<light_purple>"+"■".repeat(dots)+"<dark_gray>"+"■".repeat(10-dots));
                        lore.add("<gray>"+s.xp()+" / <white>"+next+" XP");
                    }
                }
                lore.add("<gray>Kills <white>"+s.kills()+" <gray>Assists <white>"+s.assists());
                if(selected==View.STATS){lore.add("<gray>Deaths <white>"+s.deaths()+" <gray>Damage <white>"+String.format(Locale.ROOT,"%.1f",s.damage()));lore.add("<gray>Ability hits <white>"+s.hits()+" <gray>Activations <white>"+s.activations());lore.add("<gray>Ability kills <white>"+s.abilityKills()+" <gray>Best streak <white>"+s.best());}
                if(selected==View.LEADERBOARD)lore.add("<yellow>View top players");
                meta.lore(Text.itemLines(lore));stack.setItemMeta(meta);
                button(m,10+(index/7)*9+index%7,stack,selected==View.LEADERBOARD?()->open(p,"leaderboard",type):null);index++;
            }
        }
        button(m,45,icon(Material.BOOK,plugin.theme().accent("collection","Collection")),()->open(p,"collection",null));
        button(m,46,icon(Material.EXPERIENCE_BOTTLE,plugin.theme().accent("mastery","Mastery")),()->open(p,"mastery",null));
        button(m,47,icon(Material.PAPER,plugin.theme().accent("stats","Statistics")),()->open(p,"stats",null));
        button(m,48,icon(Material.GOLD_INGOT,plugin.theme().accent("leaderboard","Leaderboard")),()->open(p,"leaderboard",null));
        button(m,49,icon(Material.AMETHYST_SHARD,plugin.theme().accent("cosmetics","Cosmetics")),()->cosmetics(p,0));
        button(m,52,icon(Material.ENDER_CHEST,plugin.theme().accent("shop","Shop")),()->plugin.shop().open(p));
        button(m,53,icon(Material.BARRIER,plugin.theme().accent("close","Close")),p::closeInventory);
        p.openInventory(m.inventory);
    }
    private void cosmetics(Player p,int page){
        List<String> ids=plugin.cosmetics().ids().stream().sorted().toList();
        int pages=Math.max(1,(ids.size()+20)/21);int current=Math.max(0,Math.min(page,pages-1));
        Menu m=menu(p,"cosmetics","Cosmetics – "+(current+1)+"/"+pages);
        for(int i=current*21;i<Math.min(ids.size(),(current+1)*21);i++){
            String id=ids.get(i);boolean owned=plugin.progression().owns(p.getUniqueId(),id);
            ItemStack preview=plugin.cosmetics().preview(id);
            var meta=preview.getItemMeta();
            meta.lore(Text.itemLines(List.of(owned?"<green>Owned":"<red>Locked",plugin.cosmetics().enabled(id)?"<gray>Click to apply to held weapon":"<gray>Resource pack model disabled")));
            preview.setItemMeta(meta);int n=i-current*21;
            button(m,10+n/7*9+n%7,preview,()->{boolean applied=plugin.cosmetics().apply(p,id);p.sendMessage(Text.parse(applied?"<green>Cosmetic applied.":"<red>Cosmetic unavailable or incompatible with held weapon."));cosmetics(p,current);});
        }
        button(m,45,icon(Material.ARROW,plugin.theme().accent("back","Back")),()->open(p,"collection",null));
        if(current>0)button(m,47,icon(Material.ARROW,plugin.theme().accent("previous","Previous")),()->cosmetics(p,current-1));
        button(m,49,icon(Material.MILK_BUCKET,"<yellow>Remove held skin"),()->{p.sendMessage(Text.parse(plugin.cosmetics().remove(p)?"<green>Skin removed.":"<gray>No skin on held weapon."));cosmetics(p,current);});
        if(current+1<pages)button(m,51,icon(Material.ARROW,plugin.theme().accent("next","Next")),()->cosmetics(p,current+1));
        button(m,53,icon(Material.BARRIER,plugin.theme().accent("close","Close")),p::closeInventory);
        p.openInventory(m.inventory);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu m))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||!m.owner.equals(p.getUniqueId())||e.getClick()!=ClickType.LEFT||m.busy)return;
        Runnable action=m.actions.get(e.getRawSlot());if(action==null)return;m.busy=true;
        p.getScheduler().run(plugin,t->{if(p.getOpenInventory().getTopInventory()==m.inventory){plugin.theme().click(p);action.run();}},null);
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}
