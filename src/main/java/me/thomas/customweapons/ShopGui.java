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
public final class ShopGui implements InventoryHolder, Listener {

    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final Economy economy;
    private final Map<Integer, WeaponType> slotWeapons = new HashMap<>();

    private Inventory inventory;

    ShopGui(CustomWeapons plugin, WeaponItems items, Economy economy) {
        this.plugin = plugin;
        this.items = items;
        this.economy = economy;
        rebuild();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    // --------------------------------------------------------------- building

    /** Re-reads config.yml and rebuilds the inventory; also called after a reload. */
    public void rebuild() {

        int rows = Math.max(1, Math.min(6, plugin.getConfig().getInt("shop.rows", 6)));
        int size = rows * 9;

        String title = plugin.getConfig().getString("shop.title",
                "<gradient:#6a11cb:#2575fc><bold>Weapon Shop</bold></gradient>");

        inventory = Bukkit.createInventory(this, size, Text.item(title));
        slotWeapons.clear();

        ItemStack filler = filler();
        if (filler != null) {
            for (int slot = 0; slot < size; slot++) inventory.setItem(slot, filler);
        }

        int auto = 0;

        for (WeaponType type : WeaponType.values()) {

            if (!plugin.getConfig().getBoolean("shop.items." + type.id() + ".enabled", true)) continue;

            int slot = plugin.getConfig().getInt("shop.items." + type.id() + ".slot", -1);
            if (slot < 0) slot = autoSlot(auto++, rows);

            if (slot < 0 || slot >= size) {
                plugin.getLogger().warning("shop.items." + type.id() + ".slot is " + slot
                        + ", which is outside this " + size + "-slot menu; skipping that entry.");
                continue;
            }

            inventory.setItem(slot, display(type));
            slotWeapons.put(slot, type);
        }
    }

    private ItemStack display(WeaponType type) {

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

    public void open(Player player) {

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
        rebuild();
        player.openInventory(inventory);

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.7f, 1.5f);
        }
    }

    // --------------------------------------------------------------- clicking

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {

        if (!(event.getView().getTopInventory().getHolder() instanceof ShopGui shop)) return;

        // Nothing in a shop menu is ever movable, including the player's own inventory.
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null) return;
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;

        WeaponType type = shop.slotWeapons.get(event.getRawSlot());
        if (type == null) return;

        purchase(player, type);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ShopGui) event.setCancelled(true);
    }

    // -------------------------------------------------------------- purchasing

    private void purchase(Player player, WeaponType type) {

        double price = Math.max(0, plugin.getConfig().getDouble("shop.items." + type.id() + ".price", 0));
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
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) total += stack.getAmount();
        }
        return total;
    }

    private void take(Player player, Material material, int amount) {

        int remaining = amount;

        for (ItemStack stack : player.getInventory().getContents()) {

            if (remaining <= 0) break;
            if (stack == null || stack.getType() != material) continue;

            int taken = Math.min(stack.getAmount(), remaining);
            stack.setAmount(stack.getAmount() - taken);
            remaining -= taken;
        }

        // The inventory snapshot is not always live, so it is written back explicitly.
        player.updateInventory();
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

        double price = plugin.getConfig().getDouble("shop.items." + type.id() + ".price", 0);
        String mode = currencyMode();

        if (price <= 0 || mode.equals("free")) {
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
