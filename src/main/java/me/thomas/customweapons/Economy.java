package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

/**
 * Optional Vault economy hook.
 *
 * <p>Vault is reached reflectively so the plugin still builds and loads with no Vault
 * jar present; when {@code shop.currency.mode} is {@code vault} and no provider is
 * found, the shop explains that instead of failing.</p>
 */
public final class Economy {

    private final Object provider;
    private final Method has;
    private final Method withdraw;

    private Economy(Object provider, Method has, Method withdraw) {
        this.provider = provider;
        this.has = has;
        this.withdraw = withdraw;
    }

    /** @return a working hook, or {@code null} when Vault or its economy provider is absent. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Economy hook(CustomWeapons plugin) {

        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) return null;

        try {
            Class<?> api = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider<?> registration = Bukkit.getServicesManager().getRegistration((Class) api);
            if (registration == null || registration.getProvider() == null) return null;

            return new Economy(
                    registration.getProvider(),
                    api.getMethod("has", OfflinePlayer.class, double.class),
                    api.getMethod("withdrawPlayer", OfflinePlayer.class, double.class));
        } catch (ReflectiveOperationException | LinkageError ex) {
            plugin.getLogger().warning("Vault is installed but its economy API could not be used: " + ex);
            return null;
        }
    }

    public boolean available() {
        return provider != null;
    }

    public boolean has(Player player, double amount) {
        try {
            return Boolean.TRUE.equals(has.invoke(provider, player, amount));
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    public boolean withdraw(Player player, double amount) {
        try {
            Object response = withdraw.invoke(provider, player, amount);
            if (response == null) return false;
            return Boolean.TRUE.equals(response.getClass().getMethod("transactionSuccess").invoke(response));
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }
}
