package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * Thin wrappers around Folia's region and entity schedulers.
 *
 * <p>Folia replaces the single main thread with per-region threads: touching an entity or
 * block is only legal on the thread that owns it. Each helper here runs the work
 * immediately when the caller already owns the target, and hops to the right thread when
 * it does not, which is also what keeps the plugin working on regular Paper.</p>
 */
final class Threads {

    private Threads() {
    }

    static boolean owned(Entity entity) {
        return Bukkit.isOwnedByCurrentRegion(entity);
    }

    static boolean owned(Location location) {
        return Bukkit.isOwnedByCurrentRegion(location);
    }

    /** Runs {@code action} on the thread that owns {@code entity}. */
    static void runOn(CustomWeapons plugin, Entity entity, Runnable action) {

        if (owned(entity)) {
            action.run();
            return;
        }

        entity.getScheduler().run(plugin, task -> action.run(), null);
    }

    /** Runs {@code action} on the thread that owns {@code location}. */
    static void runAt(CustomWeapons plugin, Location location, Runnable action) {

        if (owned(location)) {
            action.run();
            return;
        }

        Bukkit.getRegionScheduler().execute(plugin, location, action);
    }
}
