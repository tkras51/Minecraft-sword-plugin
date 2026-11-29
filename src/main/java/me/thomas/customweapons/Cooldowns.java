package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player, per-weapon ability cooldowns. */
public final class Cooldowns {

    private final Map<UUID, Map<WeaponType, Long>> readyAt = new HashMap<>();

    /**
     * Checks whether an ability may fire, and starts its cooldown when it may.
     *
     * @return {@code true} when the ability is still cooling down (and the player was told)
     */
    public boolean blocked(Player player, WeaponType type, int seconds) {

        if (seconds <= 0) return false;

        long now = System.currentTimeMillis();
        Map<WeaponType, Long> timers = readyAt.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>());

        long ready = timers.getOrDefault(type, 0L);

        if (ready > now) {
            long remaining = (ready - now + 999) / 1000;
            player.sendActionBar(Component.text("Ability on cooldown: " + remaining + "s", NamedTextColor.RED));
            return true;
        }

        timers.put(type, now + seconds * 1000L);
        return false;
    }

    public void forget(Player player) {
        readyAt.remove(player.getUniqueId());
    }
}
