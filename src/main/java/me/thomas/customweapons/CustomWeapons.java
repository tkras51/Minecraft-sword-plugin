package me.thomas.customweapons;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Custom weapons plugin: one listener, one command, a handful of config-driven
 * abilities. Weapon identity lives in each item's persistent data container, so
 * renaming an item or enchanting it never breaks ability detection.
 */
public final class CustomWeapons extends JavaPlugin {

    private WeaponItems items;

    @Override
    public void onEnable() {

        saveDefaultConfig();

        items = new WeaponItems(this);

        Cooldowns cooldowns = new Cooldowns();
        getServer().getPluginManager().registerEvents(
                new WeaponListener(this, items, cooldowns),
                this
        );

        WeaponCommand command = new WeaponCommand(this, items);
        var weapon = getCommand("weapon");

        if (weapon == null) {
            getLogger().severe("Command 'weapon' is missing from plugin.yml; the plugin will not work.");
            return;
        }

        weapon.setExecutor(command);
        weapon.setTabCompleter(command);

        getLogger().info("CustomWeapons enabled with " + WeaponType.values().length + " weapons.");
    }

    public WeaponItems items() {
        return items;
    }
}
