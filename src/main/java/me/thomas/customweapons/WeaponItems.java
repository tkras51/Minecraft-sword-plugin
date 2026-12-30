package me.thomas.customweapons;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Creates custom weapons and recognises them again by tag rather than by name.
 *
 * <p>Names and lore are MiniMessage templates from config.yml, so a server can give a
 * weapon its own gradient, font and wording without a code change.</p>
 */
public final class WeaponItems {

    private final CustomWeapons plugin;
    private final NamespacedKey weaponKey;

    WeaponItems(CustomWeapons plugin) {
        this.plugin = plugin;
        this.weaponKey = new NamespacedKey("customweapons", "weapon");
    }

    public ItemStack create(WeaponType type) {

        ItemStack item = new ItemStack(material(type));
        ItemMeta meta = item.getItemMeta();

        if (meta == null) return item;

        meta.displayName(Text.item(rawName(type)));
        meta.lore(Text.itemLines(rawLore(type)));
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, type.id());

        int model = plugin.getConfig().getInt("weapons." + type.id() + ".custom-model-data", 0);
        if (model > 0) meta.setCustomModelData(model);

        meta.setEnchantmentGlintOverride(
                plugin.getConfig().getBoolean("weapons." + type.id() + ".glint", true));

        item.setItemMeta(meta);
        return item;
    }

    /** The base item, unless config.yml overrides it with {@code weapons.<id>.material}. */
    public Material material(WeaponType type) {

        String configured = plugin.getConfig().getString("weapons." + type.id() + ".material", "");

        if (configured != null && !configured.isBlank()) {
            Material parsed = Material.matchMaterial(configured);
            if (parsed != null && parsed.isItem() && !parsed.isAir()) return parsed;
        }

        return type.material();
    }

    /** The weapon's name template with its placeholders filled in, still unparsed. */
    public String rawName(WeaponType type) {
        String template = plugin.getConfig().getString("weapons." + type.id() + ".display-name", type.defaultName());
        return fill(template, type);
    }

    /** The weapon's lore lines with their placeholders filled in, still unparsed. */
    public List<String> rawLore(WeaponType type) {

        List<String> lines = plugin.getConfig().getStringList("weapons." + type.id() + ".lore");
        if (lines.isEmpty()) lines = type.defaultLore();

        List<String> filled = new ArrayList<>(lines.size());
        for (String line : lines) filled.add(fill(line, type));
        return filled;
    }

    public String fill(String template, WeaponType type) {
        return Text.replace(template,
                "%id%", type.id(),
                "%cooldown%", String.valueOf(cooldown(type)),
                "%ability%", type.ability(),
                "%keybind%", type.keybind(),
                "%description%", type.description());
    }

    public int cooldown(WeaponType type) {
        return plugin.getConfig().getInt("cooldowns." + type.id(), type.defaultCooldown());
    }

    /**
     * Reads the weapon type out of an item's persistent data.
     *
     * <p>Display-name matching used to be the only way to tell weapons apart, which meant
     * an anvil rename silently disabled a weapon, and any item with meta but no custom
     * name crashed the listener.</p>
     */
    public Optional<WeaponType> typeOf(ItemStack item) {

        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return Optional.empty();

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return Optional.empty();

        String id = meta.getPersistentDataContainer().get(weaponKey, PersistentDataType.STRING);
        if (id == null) id = meta.getPersistentDataContainer().get(new NamespacedKey("skiesweapons", "weapon"), PersistentDataType.STRING);
        if (id == null) return Optional.empty();

        return Optional.ofNullable(WeaponType.byId(id));
    }
}
