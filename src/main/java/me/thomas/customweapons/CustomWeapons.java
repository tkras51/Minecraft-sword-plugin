package me.thomas.customweapons;

import org.bukkit.Bukkit;
import java.nio.file.*;
import java.io.IOException;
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
    private Cooldowns cooldowns;
    private WeaponHud hud;
    private Progression progression;
    private Cosmetics cosmetics;
    private ProgressionGui progressionGui;
    private Protection protection;
    private TemporaryIce temporaryIce;
    private MenuTheme theme;
    private Runnable unregisterPlaceholders=()->{};

    @Override
    public void onLoad() {
        Path destination = getDataFolder().toPath();
        Path legacy = destination.resolveSibling("CustomWeapons");
        if (Files.exists(destination) || !Files.isDirectory(legacy)) return;
        try (var walk = Files.walk(legacy)) {
            for (Path source : walk.toList()) {
                Path target = destination.resolve(legacy.relativize(source));
                if (Files.isDirectory(source)) Files.createDirectories(target);
                else Files.copy(source, target);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("CustomWeapons migration failed; check both data folders", ex);
        }
    }

    @Override
    public void onEnable() {

        saveDefaultConfig();

        theme = new MenuTheme(this);
        items = new WeaponItems(this);
        animations = new Animations(this);
        economy = Economy.hook(this);
        shop = new ShopGui(this, items, economy);

        try { cooldowns = new Cooldowns(getDataFolder().toPath().resolve("cooldowns.db"), System::currentTimeMillis, getLogger()); }
        catch (IOException ex) { throw new IllegalStateException("Cannot load cooldowns", ex); }
        try { progression = new Progression(this); } catch (Exception ex) { throw new IllegalStateException("Cannot open progression database",ex); }
        cooldowns.activationObserver(progression::activation);
        getServer().getPluginManager().registerEvents(progression,this);
        cosmetics=new Cosmetics(this);
        protection=new Protection(this);
        try {temporaryIce=new TemporaryIce(this);}catch(java.sql.SQLException ex){throw new IllegalStateException("Cannot load temporary ice journal",ex);}
        getServer().getPluginManager().registerEvents(temporaryIce,this);
        progressionGui=new ProgressionGui(this);
        getServer().getPluginManager().registerEvents(progressionGui,this);
        Bukkit.getServicesManager().register(SkiesWeaponsApi.class,new SkiesWeaponsApi(this),this,org.bukkit.plugin.ServicePriority.Normal);
        if(Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")){
            try{unregisterPlaceholders=WeaponPlaceholders.install(this);}
            catch(LinkageError|RuntimeException ex){getLogger().warning("PlaceholderAPI registration failed: "+ex);}
        }
        hud = new WeaponHud(this, items, cooldowns);
        getServer().getPluginManager().registerEvents(hud, this);
        Bukkit.getGlobalRegionScheduler().run(this, task -> Bukkit.getOnlinePlayers().forEach(hud::track));

        getServer().getPluginManager().registerEvents(
                new WeaponListener(this, items, animations, cooldowns),
                this
        );
        getServer().getPluginManager().registerEvents(shop, this);

        WeaponCommand command = new WeaponCommand(this, items, shop);
        var weapon = getCommand("skiesweapons");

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

        getLogger().info("SkiesWeapons enabled with " + WeaponType.values().length
                + " weapons, shop currency mode '" + getConfig().getString("shop.currency.mode", "item") + "'"
                + (economy != null && economy.available() ? " (Vault linked)" : "")
                + ".");
    }

    /** Re-reads config.yml and rebuilds anything that is pre-computed from it. */
    public void reload() {
        reloadConfig();
        economy = Economy.hook(this);
        shop.rebuild();
        hud.reload();
        cosmetics.reload();
        theme.reload();
    }

    @Override public void onDisable() { unregisterPlaceholders.run(); if (cooldowns != null) cooldowns.close(); if(progression!=null)progression.close(); }
    public Cooldowns cooldowns() { return cooldowns; }
    MenuTheme theme(){return theme;}
    ShopGui shop(){return shop;}
    Protection protection(){return protection;}
    TemporaryIce temporaryIce(){return temporaryIce;}
    ProgressionGui progressionGui(){return progressionGui;}
    public Cosmetics cosmetics(){return cosmetics;}
    public Progression progression(){return progression;}
    public WeaponHud hud() { return hud; }
    public WeaponItems items() {
        return items;
    }

    public Animations animations() {
        return animations;
    }
}
