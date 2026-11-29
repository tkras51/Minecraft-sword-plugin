package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;

/**
 * Every weapon the plugin knows about, with everything that differs between them
 * in one place: id, material, name colour and default cooldown.
 */
public enum WeaponType {

    FLAME("flame", "Flame Sword", NamedTextColor.RED, Material.NETHERITE_SWORD, 60),
    ZEUS("zeus", "Zeus Sword", NamedTextColor.YELLOW, Material.NETHERITE_SWORD, 0),
    CHAIN("chain", "Chain Sword", NamedTextColor.AQUA, Material.NETHERITE_SWORD, 20),
    LIFESTEAL("lifesteal", "Life Stealer Sword", NamedTextColor.DARK_RED, Material.NETHERITE_SWORD, 60),
    AXE("axe", "Shockwave Axe", NamedTextColor.GOLD, Material.NETHERITE_AXE, 30),
    WARDEN("warden", "Warden Crossbow", NamedTextColor.DARK_AQUA, Material.CROSSBOW, 60),
    ICEBOW("icebow", "Ice Bow", NamedTextColor.BLUE, Material.BOW, 60);

    private final String id;
    private final String plainName;
    private final NamedTextColor color;
    private final Material material;
    private final int defaultCooldown;

    WeaponType(String id, String plainName, NamedTextColor color, Material material, int defaultCooldown) {
        this.id = id;
        this.plainName = plainName;
        this.color = color;
        this.material = material;
        this.defaultCooldown = defaultCooldown;
    }

    public String id() {
        return id;
    }

    public Material material() {
        return material;
    }

    public int defaultCooldown() {
        return defaultCooldown;
    }

    /** Item names are not italic by default: the italic style would look wrong in inventories. */
    public Component displayName() {
        return Component.text(plainName, color).decoration(TextDecoration.ITALIC, false);
    }

    public Component lore() {
        return Component.text("Custom Weapon", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    /** @return the weapon with this id, or {@code null} when the id is unknown. */
    public static WeaponType byId(String id) {
        for (WeaponType type : values()) {
            if (type.id.equalsIgnoreCase(id)) return type;
        }
        return null;
    }
}
