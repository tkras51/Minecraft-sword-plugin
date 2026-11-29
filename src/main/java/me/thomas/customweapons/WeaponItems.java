package me.thomas.customweapons;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Optional;

/** Creates custom weapons and recognises them again by tag rather than by name. */
public final class WeaponItems {

    private final NamespacedKey weaponKey;

    WeaponItems(CustomWeapons plugin) {
        this.weaponKey = new NamespacedKey(plugin, "weapon");
    }

    public ItemStack create(WeaponType type) {

        ItemStack item = new ItemStack(type.material());
        ItemMeta meta = item.getItemMeta();

        if (meta == null) return item;

        meta.displayName(type.displayName());
        meta.lore(List.of(type.lore()));
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, type.id());

        item.setItemMeta(meta);
        return item;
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
        if (id == null) return Optional.empty();

        return Optional.ofNullable(WeaponType.byId(id));
    }
}
