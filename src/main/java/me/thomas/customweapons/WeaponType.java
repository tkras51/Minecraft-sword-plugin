package me.thomas.customweapons;

import org.bukkit.Material;

import java.util.List;

/**
 * Every weapon the plugin knows about, with everything that differs between them in
 * one place: id, base item, default cooldown, ability wording and the default
 * MiniMessage templates for its name and lore.
 *
 * <p>Servers override any of the text in config.yml under {@code weapons.<id>}; these
 * strings are only the fallbacks used when a key is missing.</p>
 */
public enum WeaponType {

    FLAME("flame", Material.NETHERITE_SWORD, 60,
            "Fireball",
            "Sneak + Right-Click",
            "Hurls a ghast fireball that scorches what it hits but never breaks blocks.",
            "<gradient:#ff3d00:#ffab00><bold>Flame Sword</bold></gradient>"),

    ZEUS("zeus", Material.NETHERITE_SWORD, 0,
            "Chain Lightning",
            "Hit an enemy",
            "Every hit has a chance to call down lightning for heavy bonus damage.",
            "<gradient:#fff59d:#f9a825><bold>Zeus Sword</bold></gradient>"),

    CHAIN("chain", Material.NETHERITE_SWORD, 20,
            "Grapple",
            "Sneak + Right-Click",
            "Reels the nearest player in close, slowing them where they land.",
            "<gradient:#84ffff:#2979ff><bold>Chain Sword</bold></gradient>"),

    LIFESTEAL("lifesteal", Material.NETHERITE_SWORD, 60,
            "Life Drain",
            "Sneak + Right-Click",
            "Drains life from the air around you, healing instantly and regenerating.",
            "<gradient:#ff5252:#7b1fa2><bold>Life Stealer</bold></gradient>"),

    AXE("axe", Material.NETHERITE_AXE, 30,
            "Shockwave",
            "Sneak + Right-Click",
            "Slams the ground, sending out a shockwave that knocks foes away.",
            "<gradient:#ffe082:#ef6c00><bold>Shockwave Axe</bold></gradient>"),

    WARDEN("warden", Material.CROSSBOW, 60,
            "Sonic Boom",
            "Shoot the crossbow",
            "Fires a sonic boom that blinds and weakens everything nearby.",
            "<gradient:#64ffda:#004d40><bold>Warden Crossbow</bold></gradient>"),

    ICEBOW("icebow", Material.BOW, 60,
            "Frost Burst",
            "Hit with an arrow",
            "An arrow that shatters into frost, freezing the ground and everything on it.",
            "<gradient:#e1f5fe:#4fc3f7><bold>Ice Bow</bold></gradient>"),
    DASH("dash", Material.NETHERITE_SWORD, 15, "Dash", "Sneak + Right-Click", "Surge forward.", "<gradient:#64ffda:#00b8ff><bold>Dash Sword</bold></gradient>"),
    POISON("poison", Material.NETHERITE_SWORD, 25, "Venom", "Sneak + Right-Click", "Prepare your next successful hit.", "<gradient:#b2ff59:#388e3c><bold>Poison Sword</bold></gradient>"),
    TELEPORT("teleport", Material.NETHERITE_SWORD, 30, "Blink", "Sneak + Right-Click", "Teleport to a safe spot ahead.", "<gradient:#e040fb:#651fff><bold>Teleport Sword</bold></gradient>"),
    SHIELD("shield", Material.NETHERITE_SWORD, 45, "Barrier", "Sneak + Right-Click", "Temporarily reduce incoming damage.", "<gradient:#b0bec5:#607d8b><bold>Shield Sword</bold></gradient>"),
    SPEED("speed", Material.NETHERITE_SWORD, 30, "Haste", "Sneak + Right-Click", "Temporarily move faster.", "<gradient:#ffffff:#80cbc4><bold>Speed Sword</bold></gradient>"),
    EXPLOSIVEBOW("explosivebow", Material.BOW, 45, "Blast Arrow", "Shoot", "An arrow that bursts on impact.", "<gradient:#ff7043:#d50000><bold>Explosive Bow</bold></gradient>");

    private final String id;
    private final Material material;
    private final int defaultCooldown;
    private final String ability;
    private final String keybind;
    private final String description;
    private final String defaultName;

    WeaponType(String id, Material material, int defaultCooldown,
               String ability, String keybind, String description, String defaultName) {
        this.id = id;
        this.material = material;
        this.defaultCooldown = defaultCooldown;
        this.ability = ability;
        this.keybind = keybind;
        this.description = description;
        this.defaultName = defaultName;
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

    /** Short ability name, e.g. "Fireball". */
    public String ability() {
        return ability;
    }

    /** How the player triggers the ability, e.g. "Sneak + Right-Click". */
    public String keybind() {
        return keybind;
    }

    public String description() {
        return description;
    }

    /** Default MiniMessage name; config.yml normally overrides it. */
    public String defaultName() {
        return defaultName;
    }

    /**
     * Default lore, as MiniMessage templates. {@code %description%}, {@code %ability%},
     * {@code %keybind%} and {@code %cooldown%} are filled in before parsing.
     */
    public List<String> defaultLore() {
        return List.of(
                "<gray><italic>%description%",
                "",
                "<dark_gray>\u2503 <gray>Ability: <white>%ability%",
                "<dark_gray>\u2503 <gray>Trigger: <font:minecraft:uniform><aqua>%keybind%</aqua></font>",
                "<dark_gray>\u2503 <gray>Cooldown: <red>%cooldown%s");
    }

    /** @return the weapon with this id, or {@code null} when the id is unknown. */
    public static WeaponType byId(String id) {
        if (id == null) return null;
        for (WeaponType type : values()) {
            if (type.id.equalsIgnoreCase(id)) return type;
        }
        return null;
    }
}
