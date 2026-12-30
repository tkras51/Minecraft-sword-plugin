package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The weapon shop.
 *
 * <p>Layout, prices, currency, filler and every line of text come from config.yml, so a
 * server can re-price or re-arrange the menu without touching code. Three currency
 * modes are supported: {@code item} (pay in a material, no plugin needed), {@code vault}
 * (any Vault-compatible economy) and {@code free} (pure give-a-ways).</p>
 */
public final class ShopGui implements Listener {

    private final CustomWeapons plugin;
    private final WeaponItems items;
    private record Quote(WeaponType type,double price,String mode,String item) {}
    private static final class Menu implements InventoryHolder {
        final java.util.UUID viewer;
        final Map<Integer,WeaponType> slots=new HashMap<>();
        final Quote quote;
        final int page;
        int pages=1;
        Inventory inventory;
        boolean busy;
        Menu(Player viewer,Quote quote,int page){this.viewer=viewer.getUniqueId();this.quote=quote;this.page=page;}
        public Inventory getInventory(){return inventory;}
    }
    ShopGui(CustomWeapons plugin, WeaponItems items, Economy economy) {
        this.plugin=plugin; this.items=items;
    }
    // --------------------------------------------------------------- building

    /** Re-reads config.yml and rebuilds the inventory; also called after a reload. */
    public void rebuild() {}

    private Menu build(Player viewer,int requestedPage) {
        int rows = Math.max(2, Math.min(6, plugin.getConfig().getInt("shop.rows", 6)));
        int size=rows*9, nav=size-9;
        String title=plugin.getConfig().getString("shop.title","<gradient:#6a11cb:#2575fc><bold>Weapon Shop</bold></gradient>");
        if(title.equals("<gradient:#6a11cb:#2575fc><bold>Weapon Shop</bold></gradient>")||title.equals("<dark_aqua>Weapon Shop"))title=plugin.theme().title("shop","Weapon Shop");
        List<Map<Integer,WeaponType>> pages=new ArrayList<>();
        Map<Integer,WeaponType> slots=new java.util.LinkedHashMap<>(); pages.add(slots);
        for(WeaponType type:WeaponType.values()){
            if(!plugin.getConfig().getBoolean("shop.items."+type.id()+".enabled",true))continue;
            if(slots.size()>=nav){slots=new java.util.LinkedHashMap<>();pages.add(slots);}
            int slot=plugin.getConfig().getInt("shop.items."+type.id()+".slot",-1);
            if(slot<0||slot>=nav||slots.containsKey(slot)){
                slot=rows>=3?10:0;
                if(slot>=nav)slot=0;
                while(slots.containsKey(slot))slot=(slot+1)%nav;
            }
            slots.put(slot,type);
        }
        int page=Math.max(0,Math.min(requestedPage,pages.size()-1));
        Menu menu=new Menu(viewer,null,page);menu.pages=pages.size();
        Inventory inventory=menu.inventory=Bukkit.createInventory(menu,size,Text.item(title+(pages.size()>1?" <gray>"+(page+1)+"/"+pages.size():"")));
        String fill=plugin.getConfig().getString("shop.filler.material","BLACK_STAINED_GLASS_PANE");
        if(fill.equalsIgnoreCase("BLACK_STAINED_GLASS_PANE"))plugin.theme().frame(inventory);
        else {ItemStack filler=filler();if(filler!=null)for(int i=0;i<size;i++)inventory.setItem(i,filler);}
        menu.slots.putAll(pages.get(page));
        menu.slots.forEach((slot,type)->inventory.setItem(slot,display(type,viewer)));
        if(page>0)inventory.setItem(nav,button(Material.ARROW,plugin.theme().accent("previous","Previous page")));
        if(page+1<pages.size())inventory.setItem(size-1,button(Material.ARROW,plugin.theme().accent("next","Next page")));
        inventory.setItem(nav+4,button(Material.BARRIER,plugin.theme().accent("close","Close")));
        return menu;
    }

    private ItemStack display(WeaponType type,Player viewer) {

        ItemStack display = new ItemStack(items.material(type));
        ItemMeta meta = display.getItemMeta();
        if (meta == null) return display;

        String override = plugin.getConfig().getString("shop.items." + type.id() + ".display-name", "");
        meta.displayName(Text.item(override != null && !override.isBlank() ? override : items.rawName(type)));

        List<String> lore = new ArrayList<>(items.rawLore(type));
        lore.add("");
        lore.add(Text.replace(
                plugin.getConfig().getString("shop.price-line", "<dark_gray>\u2503 <gray>Price: <gold>%price%</gold>"),
                "%price%", priceLabel(type)));
        int required=requiredLevel(type);
        int current=plugin.progression().level(viewer.getUniqueId(),type.id());
        if(required>1)lore.add("<gray>Mastery requirement: "+(current>=required?"<green>":"<red>")+required);
        lore.add(current<required?"<red>Mastery level too low":affordable(viewer,type)?"<green>Affordable":"<red>Insufficient currency");
        lore.add(plugin.getConfig().getString("shop.purchase-line", "<green><bold>Click to buy</bold></green>"));
        lore.addAll(plugin.getConfig().getStringList("shop.items." + type.id() + ".lore"));

        meta.lore(Text.itemLines(lore));

        int model = plugin.getConfig().getInt("weapons." + type.id() + ".custom-model-data", 0);
        if (model > 0) meta.setCustomModelData(model);

        display.setItemMeta(meta);
        return display;
    }

    private ItemStack filler() {

        String configured = plugin.getConfig().getString("shop.filler.material", "BLACK_STAINED_GLASS_PANE");
        if (configured == null || configured.isBlank()
                || configured.equalsIgnoreCase("AIR") || configured.equalsIgnoreCase("NONE")) {
            return null;
        }

        Material material = Material.matchMaterial(configured);
        if (material == null || material.isAir()) return null;

        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();

        if (meta != null) {
            meta.displayName(Text.item(plugin.getConfig().getString("shop.filler.name", " ")));
            filler.setItemMeta(meta);
        }

        return filler;
    }

    /** Weapons without a configured slot go on the second row, starting from the left. */
    private int autoSlot(int index, int rows) {
        return rows >= 3 ? 10 + index : index;
    }

    // ---------------------------------------------------------------- opening

    public void open(Player player) {open(player,0);}
    private void open(Player player,int page) {

        if (!plugin.getConfig().getBoolean("shop.enabled", true)) {
            player.sendMessage(Text.message(plugin, "messages.shop-disabled",
                    "%prefix%<red>The shop is disabled on this server."));
            return;
        }

        if (plugin.getConfig().getBoolean("shop.require-permission", false)
                && !player.hasPermission("customweapons.shop")) {
            player.sendMessage(Text.message(plugin, "messages.no-permission",
                    "%prefix%<red>You do not have permission to open the shop."));
            return;
        }

        // Rebuilt on every open so /weapon reload takes effect without a restart.
        player.openInventory(build(player,page).inventory);

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.7f, 1.5f);
        }
    }

    // --------------------------------------------------------------- clicking

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {

        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !menu.viewer.equals(player.getUniqueId())
            || event.getClick()!=org.bukkit.event.inventory.ClickType.LEFT || event.getRawSlot()<0
            || event.getRawSlot()>=menu.inventory.getSize() || menu.busy) return;
        int slot=event.getRawSlot();
        if(menu.quote==null && !menu.slots.containsKey(slot)){
            int size=menu.inventory.getSize(),nav=size-9;
            if(slot!=nav&&slot!=nav+4&&slot!=size-1)return;
            if(slot==nav&&menu.page==0||slot==size-1&&menu.page+1>=menu.pages)return;
            menu.busy=true;
            player.getScheduler().run(plugin,t->{if(player.getOpenInventory().getTopInventory()!=menu.inventory)return;
                plugin.theme().click(player);
                if(slot==nav+4)player.closeInventory();else open(player,menu.page+(slot==nav?-1:1));},null);
            return;
        }
        if(menu.quote!=null && slot!=11 && slot!=15) return;
        menu.busy=true;
        player.getScheduler().run(plugin,task->{
            if(player.getOpenInventory().getTopInventory()!=menu.inventory)return;
            plugin.theme().click(player);
            if(menu.quote==null) {
                WeaponType type=menu.slots.get(slot);
                Menu confirm=new Menu(player,new Quote(type,price(type),currencyMode(),currencyItemName()),menu.page);
                confirm.inventory=Bukkit.createInventory(confirm,27,Text.item(plugin.theme().title("confirm","Confirm purchase")));
                plugin.theme().frame(confirm.inventory);
                confirm.inventory.setItem(13,display(type,player));
                confirm.inventory.setItem(11,button(Material.LIME_CONCRETE,plugin.theme().accent("confirm","Confirm")));
                confirm.inventory.setItem(15,button(Material.ARROW,plugin.theme().accent("back","Back")));
                player.openInventory(confirm.inventory);
            } else if(slot==15) open(player,menu.page);
            else {
                Quote q=menu.quote;
                if(q.price!=price(q.type)||!q.mode.equals(currencyMode())||!q.item.equals(currencyItemName())) {
                    player.sendMessage(Text.parse("<red>Price or currency changed. Please review the new price.")); open(player,menu.page); return;
                }
                purchase(player,q.type);
                if(!plugin.getConfig().getBoolean("shop.close-on-buy",false)) open(player,menu.page);
                else if(player.getOpenInventory().getTopInventory()==menu.inventory)player.closeInventory();
            }
        },null);
    }
    private ItemStack button(Material material,String name){
        ItemStack item=new ItemStack(material); ItemMeta meta=item.getItemMeta();meta.displayName(Text.item(name));item.setItemMeta(meta);return item;
    }
    private int requiredLevel(WeaponType type){return Math.max(1,plugin.getConfig().getInt("shop.items."+type.id()+".required-mastery-level",1));}
    private boolean affordable(Player player,WeaponType type){
        double p=price(type);if(!Double.isFinite(p)||p<0||p>Integer.MAX_VALUE)return false;
        String mode=currencyMode();if(p==0||mode.equals("free"))return true;
        if(mode.equals("vault")){Economy e=Economy.hook(plugin);return e!=null&&e.available()&&e.has(player,p);}
        Material currency=Material.matchMaterial(currencyItemName());
        return mode.equals("item")&&currency!=null&&!currency.isAir()&&count(player,currency)>=Math.ceil(p);
    }
    private double price(WeaponType type){return plugin.getConfig().getDouble("shop.items."+type.id()+".price",96);}
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    // -------------------------------------------------------------- purchasing

    private void purchase(Player player, WeaponType type) {

        double price = price(type);
        if (!plugin.getConfig().getBoolean("shop.enabled",true)
            || !plugin.getConfig().getBoolean("shop.items."+type.id()+".enabled",true)
            || plugin.getConfig().getBoolean("shop.require-permission",false)&&!player.hasPermission("customweapons.shop")
            || !Double.isFinite(price)||price<0||price>Integer.MAX_VALUE) { deny(player,type); return; }
        if(plugin.progression().level(player.getUniqueId(),type.id())<requiredLevel(type)){
            player.sendMessage(Text.parse("<red>Mastery level "+requiredLevel(type)+" required."));denySound(player);return;
        }
        String mode = currencyMode();

        String permission = plugin.getConfig().getString("shop.items." + type.id() + ".permission", "");
        if (permission != null && !permission.isBlank() && !player.hasPermission(permission)) {
            player.sendMessage(Text.message(plugin, "messages.no-permission",
                    "%prefix%<red>You do not have permission to buy that weapon."));
            denySound(player);
            return;
        }

        if (price > 0 && !mode.equals("free") && !charge(player, type, price, mode)) return;

        ItemStack weapon = items.create(type);
        plugin.progression().purchase(player.getUniqueId(),type.id());
        boolean dropped = false;

        for (ItemStack leftover : player.getInventory().addItem(weapon).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            dropped = true;
        }

        String priceText = price > 0 && !mode.equals("free") ? priceLabel(type) : "free";

        player.sendMessage(Text.message(plugin, "messages.bought",
                "%prefix%<green>You bought %weapon% <gray>for <gold>%price%<gray>.",
                "%weapon%", items.rawName(type), "%price%", priceText));

        if (dropped) {
            player.sendMessage(Text.message(plugin, "messages.inventory-full",
                    "%prefix%<yellow>Your inventory was full, so the weapon landed at your feet."));
        }

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.6f, 1.6f);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.2f);
        }

        if (plugin.getConfig().getBoolean("shop.close-on-buy", false)) player.closeInventory();
    }

    /** @return {@code true} when the player paid and the purchase should continue. */
    private boolean charge(Player player, WeaponType type, double price, String mode) {

        if (mode.equals("vault")) {
            Economy economy=Economy.hook(plugin);
            if (economy == null || !economy.available()) {
                player.sendMessage(Text.message(plugin, "messages.no-economy",
                        "%prefix%<red>No Vault economy is installed, so the shop cannot charge for weapons."));
                denySound(player);
                return false;
            }

            if (!economy.has(player, price) || !economy.withdraw(player, price)) {
                deny(player, type);
                return false;
            }

            return true;
        }

        if(!mode.equals("item")) { deny(player,type); return false; }
        Material currency = Material.matchMaterial(currencyItemName());

        if (currency == null || currency.isAir()) {
            player.sendMessage(Text.message(plugin, "messages.no-economy",
                    "%prefix%<red>shop.currency.item is not a valid material, so the shop cannot charge."));
            denySound(player);
            return false;
        }

        int needed = (int) Math.ceil(price);

        if (count(player, currency) < needed) {
            deny(player, type);
            return false;
        }

        take(player, currency, needed);
        return true;
    }

    private void deny(Player player, WeaponType type) {
        player.sendMessage(Text.message(plugin, "messages.cannot-afford",
                "%prefix%<red>You cannot afford %weapon%<gray> (<gold>%price%<gray>).",
                "%weapon%", items.rawName(type), "%price%", priceLabel(type)));
        denySound(player);
    }

    private void denySound(Player player) {
        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, SoundCategory.PLAYERS, 0.8f, 1.0f);
        }
    }

    private int count(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.isSimilar(new ItemStack(material))) total += stack.getAmount();
        }
        return total;
    }

    private void take(Player player, Material material, int amount) {

        int remaining = amount;

        ItemStack[] contents=player.getInventory().getStorageContents();
        for(int i=0;i<contents.length&&remaining>0;i++){
            ItemStack stack=contents[i];
            if(stack==null||!stack.isSimilar(new ItemStack(material)))continue;
            int taken=Math.min(stack.getAmount(),remaining);
            if(taken==stack.getAmount())contents[i]=null;
            else stack.setAmount(stack.getAmount()-taken);
            remaining-=taken;
        }
        player.getInventory().setStorageContents(contents);
    }

    // --------------------------------------------------------------- currency

    private String currencyMode() {
        return plugin.getConfig().getString("shop.currency.mode", "item").toLowerCase(Locale.ROOT);
    }

    private String currencyItemName() {
        return plugin.getConfig().getString("shop.currency.item", "DIAMOND");
    }

    /** Human-readable price for lore and chat, e.g. "64x Diamond" or "$500". */
    private String priceLabel(WeaponType type) {

        double price = price(type);
        String mode = currencyMode();

        if (!Double.isFinite(price)||price<0||price>Integer.MAX_VALUE) return "<red>Invalid price";
        if (price == 0 || mode.equals("free")) {
            return plugin.getConfig().getString("shop.free-label", "<green>Free</green>");
        }

        if (mode.equals("vault")) {
            return Text.replace(plugin.getConfig().getString("shop.vault-format", "$%amount%"),
                    "%amount%", trim(price));
        }

        return Text.replace(plugin.getConfig().getString("shop.item-format", "%amount%x %item%"),
                "%amount%", String.valueOf((int) Math.ceil(price)),
                "%item%", pretty(currencyItemName()));
    }

    private String trim(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    /** "BLACK_STAINED_GLASS_PANE" becomes "Black Stained Glass Pane". */
    private String pretty(String materialName) {

        Material material = Material.matchMaterial(materialName);
        String base = material != null ? material.name() : materialName;

        StringBuilder out = new StringBuilder();

        for (String part : base.split("_")) {
            if (part.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(part.charAt(0)).append(part.substring(1).toLowerCase(Locale.ROOT));
        }

        return out.toString();
    }
}
