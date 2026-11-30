package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Custom weapons plugin: one listener, one command, a shop GUI and a handful of
 * config-driven abilities. Weapon identity lives in each item's persistent data
 * container, so renaming an item or enchanting it never breaks ability detection.
 */
public final class CustomWeapons extends JavaPlugin {

    private WeaponItems items;
    private Animations animations;
    private Economy economy;
    private ShopGui shop;

    @Override
    public void onEnable() {

        saveDefaultConfig();

        items = new WeaponItems(this);
        animations = new Animations(this);
        economy = Economy.hook(this);
        shop = new ShopGui(this, items, economy);

        Cooldowns cooldowns = new Cooldowns();

        getServer().getPluginManager().registerEvents(
                new WeaponListener(this, items, animations, cooldowns),
                this
        );
        getServer().getPluginManager().registerEvents(shop, this);

        WeaponCommand command = new WeaponCommand(this, items, shop);
        var weapon = getCommand("weapon");

        if (weapon == null) {
            getLogger().severe("Command 'weapon' is missing from plugin.yml; the plugin will not work.");
            return;
        }

        weapon.setExecutor(command);
        weapon.setTabCompleter(command);

        // Proves the region/entity scheduler API is usable on this platform: Folia runs it
        // on the global region thread, Paper runs it on the main thread.
        Bukkit.getGlobalRegionScheduler().run(this, task ->
                getLogger().info("Region scheduler ready."));

        getLogger().info("CustomWeapons enabled with " + WeaponType.values().length
                + " weapons, shop currency mode '" + getConfig().getString("shop.currency.mode", "item") + "'"
                + (economy != null && economy.available() ? " (Vault linked)" : "")
                + ".");
    }

    /** Re-reads config.yml and rebuilds anything that is pre-computed from it. */
    public void reload() {
        reloadConfig();
        economy = Economy.hook(this);
        shop.rebuild();
    }

    public WeaponItems items() {
        return items;
    }

    public Animations animations() {
        return animations;
    }
}
