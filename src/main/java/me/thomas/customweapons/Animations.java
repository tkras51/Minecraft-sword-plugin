package me.thomas.customweapons;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Random;
import java.util.function.IntConsumer;

/**
 * Particle "animations" and sound design for every weapon.
 *
 * <p>Each animation is a handful of frames drawn in the world. None of them touch blocks
 * or entities, so they are purely cosmetic and can never grief a build. Frames are driven
 * by the scheduler of the entity or region the effect belongs to, which is what makes them
 * safe on Folia: player-centred effects follow the player's own thread and location-based
 * effects run on the region that owns that spot. {@code animations.enabled} and
 * {@code sounds.enabled} in config.yml switch them off per weapon or globally.</p>
 */
public final class Animations {

    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(0xFF6D00), 1.0f);
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0xB71C1C), 0.9f);
    private static final Particle.DustOptions FROST = new Particle.DustOptions(Color.fromRGB(0xBFE9FF), 1.1f);
    private static final Particle.DustOptions SHOCK = new Particle.DustOptions(Color.fromRGB(0xFFF3B0), 1.4f);

    private final CustomWeapons plugin;
    private final Random random = new Random();

    Animations(CustomWeapons plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- toggles

    private boolean sounds() {
        return plugin.getConfig().getBoolean("sounds.enabled", true);
    }

    private boolean animated(WeaponType type) {
        return plugin.getConfig().getBoolean("animations.enabled", true)
                && plugin.getConfig().getBoolean("animations." + type.id(), true);
    }

    /** Plays a sound at a location, hopping to that region's thread when needed. */
    private void sound(Location at, Sound sound, float volume, float pitch) {

        if (!sounds() || at == null || at.getWorld() == null) return;

        World world = at.getWorld();

        Threads.runAt(plugin, at, () ->
                world.playSound(at, sound, SoundCategory.PLAYERS, volume, pitch));
    }

    private void particle(World world, Particle particle, Location at, int count,
                          double spreadX, double spreadY, double spreadZ, double extra) {
        world.spawnParticle(particle, at, count, spreadX, spreadY, spreadZ, extra);
    }

    /** Spawns particles only when the calling thread owns that spot. */
    private void at(World world, Particle particle, Location point, int count, double spread) {
        if (!Threads.owned(point)) return;
        world.spawnParticle(particle, point, count, spread, spread, spread, 0);
    }

    /** Runs {@code frame} once per tick for {@code ticks} ticks on a player's own thread. */
    private void frames(Player player, int ticks, IntConsumer frame) {

        int[] tick = {0};

        player.getScheduler().runAtFixedRate(plugin, task -> {
            if (tick[0] >= ticks || !plugin.isEnabled()) {
                task.cancel();
                return;
            }
            frame.accept(tick[0]++);
        }, () -> {
        }, 1L, 1L);
    }

    /** Runs {@code frame} once per tick for {@code ticks} ticks on the region owning {@code anchor}. */
    private void framesAt(Location anchor, int ticks, IntConsumer frame) {

        int[] tick = {0};

        Bukkit.getRegionScheduler().runAtFixedRate(plugin, anchor, task -> {
            if (tick[0] >= ticks || !plugin.isEnabled()) {
                task.cancel();
                return;
            }
            frame.accept(tick[0]++);
        }, 1L, 1L);
    }

    // ------------------------------------------------------------- Flame Sword

    /** A sweeping arc of fire in front of the caster, plus the ghast's scream. */
    public void flameCast(Player player) {

        Location origin = player.getLocation();

        sound(origin, Sound.ENTITY_GHAST_SHOOT, 1.0f, 0.85f);
        sound(origin, Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.15f);

        if (!animated(WeaponType.FLAME)) return;

        World world = player.getWorld();

        frames(player, 12, frame -> {
            Vector forward = flatDirection(player);
            if (forward == null) return;

            Location eye = player.getEyeLocation();
            double progress = frame / 11.0;
            double angle = Math.toRadians(-60 + 120 * progress);
            Vector arc = rotateY(forward.clone(), angle).multiply(1.2 + progress * 1.6);

            Location point = new Location(world,
                    eye.getX() + arc.getX(),
                    eye.getY() - 0.25 + Math.sin(progress * Math.PI) * 0.6,
                    eye.getZ() + arc.getZ());

            particle(world, Particle.FLAME, point, 3, 0.06, 0.06, 0.06, 0.01);
            world.spawnParticle(Particle.DUST, point, 2, 0.08, 0.08, 0.08, 0, EMBER);
            if (frame % 4 == 0) particle(world, Particle.LAVA, point, 1, 0, 0, 0, 0);
        });
    }

    /** Trailing embers behind the fireball itself. */
    public void flameTrail(Fireball fireball) {

        if (!animated(WeaponType.FLAME)) return;

        World world = fireball.getWorld();
        int[] tick = {0};

        fireball.getScheduler().runAtFixedRate(plugin, task -> {

            if (tick[0]++ > 80 || !fireball.isValid() || !plugin.isEnabled()) {
                task.cancel();
                return;
            }

            Location at = fireball.getLocation();
            particle(world, Particle.FLAME, at, 4, 0.12, 0.12, 0.12, 0.02);
            world.spawnParticle(Particle.DUST, at, 3, 0.15, 0.15, 0.15, 0, EMBER);

        }, () -> {
        }, 1L, 1L);
    }

    // -------------------------------------------------------------- Zeus Sword

    /** A crooked bolt drawn downwards from the sky onto the victim. */
    public void zeusStrike(Location impact) {

        sound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.35f);
        sound(impact, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.0f, 1.2f);

        if (!animated(WeaponType.ZEUS)) return;

        World world = impact.getWorld();
        double topY = impact.getY() + 6;

        framesAt(impact, 16, frame -> {
            double y = topY - frame * 0.4;
            if (y < impact.getY()) return;

            Location point = new Location(world,
                    impact.getX() + (random.nextDouble() - 0.5) * 0.5,
                    y,
                    impact.getZ() + (random.nextDouble() - 0.5) * 0.5);

            particle(world, Particle.ELECTRIC_SPARK, point, 6, 0.12, 0.12, 0.12, 0.05);
            particle(world, Particle.END_ROD, point, 2, 0.05, 0.05, 0.05, 0.01);

            if (frame == 15) particle(world, Particle.EXPLOSION, impact, 1, 0, 0, 0, 0);
        });
    }

    // ------------------------------------------------------------- Chain Sword

    /** A growing chain of sparks from the caster's hand to the hooked player. */
    public void chainPull(Location from, Location target) {

        sound(from, Sound.BLOCK_CHAIN_PLACE, 1.0f, 0.7f);
        sound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.6f);
        sound(target, Sound.BLOCK_CHAIN_BREAK, 1.0f, 0.9f);

        if (!animated(WeaponType.CHAIN)) return;
        if (target.getWorld() == null || target.getWorld() != from.getWorld()) return;

        World world = from.getWorld();
        Location to = target.clone().add(0, 0.9, 0);
        Vector span = to.toVector().subtract(from.toVector());

        framesAt(target, 10, frame -> {
            double progress = (frame + 1) / 10.0;

            for (double along = Math.max(0, progress - 0.3); along <= progress; along += 0.05) {
                Location point = from.clone().add(span.clone().multiply(along));
                if (!Threads.owned(point)) continue;
                particle(world, Particle.CRIT, point, 2, 0.04, 0.04, 0.04, 0);
                particle(world, Particle.ENCHANTED_HIT, point, 1, 0.02, 0.02, 0.02, 0);
            }

            if (frame == 9) {
                particle(world, Particle.SWEEP_ATTACK, to, 2, 0.4, 0.4, 0.4, 0);
                world.spawnParticle(Particle.DUST, to, 8, 0.5, 0.5, 0.5, 0, SHOCK);
            }
        });
    }

    // --------------------------------------------------- Life Stealer Sword

    /** A shrinking spiral of blood and hearts pulled into the caster's chest. */
    public void lifestealDrain(Player player) {

        Location origin = player.getLocation();

        sound(origin, Sound.ENTITY_WITCH_DRINK, 0.9f, 1.1f);
        sound(origin, Sound.BLOCK_BREWING_STAND_BREW, 0.8f, 1.4f);
        sound(origin, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.8f);

        if (!animated(WeaponType.LIFESTEAL)) return;

        World world = player.getWorld();

        frames(player, 24, frame -> {
            Location center = player.getLocation().add(0, 1.0, 0);
            double progress = frame / 23.0;
            double radius = 1.3 - progress * 1.1;
            double base = progress * Math.PI * 3;
            double y = progress * 1.4;

            for (int strand = 0; strand < 3; strand++) {
                double angle = base + strand * (Math.PI * 2 / 3);
                Location point = center.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
                if (!Threads.owned(point)) continue;
                world.spawnParticle(Particle.DUST, point, 2, 0.03, 0.03, 0.03, 0, BLOOD);
                if (frame % 6 == 0) particle(world, Particle.HEART, point, 1, 0.02, 0.02, 0.02, 0);
            }
        });
    }

    // ---------------------------------------------------------- Shockwave Axe

    /** A dust ring racing outwards along the ground from the slam. */
    public void shockwave(Player player, double radius) {

        Location origin = player.getLocation();

        sound(origin, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.6f);
        sound(origin, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.3f);

        if (!animated(WeaponType.AXE)) return;

        World world = player.getWorld();

        frames(player, 16, frame -> {
            Location center = player.getLocation();
            double progress = frame / 15.0;
            double ringRadius = radius * progress;

            particle(world, Particle.SWEEP_ATTACK, center.clone().add(0, 0.8, 0), 2, 0.2, 0.1, 0.2, 0);
            if (frame % 2 != 0) return;

            int points = Math.min(36, Math.max(12, (int) (ringRadius * 6)));
            for (int i = 0; i < points; i++) {
                double angle = (Math.PI * 2 / points) * i;
                Location point = center.clone().add(
                        Math.cos(angle) * ringRadius, 0.15, Math.sin(angle) * ringRadius);
                if (!Threads.owned(point)) continue;
                world.spawnParticle(Particle.DUST, point, 1, 0.05, 0.05, 0.05, 0, SHOCK);
                particle(world, Particle.CLOUD, point, 1, 0.1, 0.05, 0.1, 0.01);
            }
        });
    }

    // ------------------------------------------------------- Warden Crossbow

    /** The sonic boom: a beam of sculk and rings that stops at the first wall. */
    public void wardenBlast(Player player) {

        Location origin = player.getLocation();

        sound(origin, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.0f, 1.0f);
        sound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 1.0f);
        sound(origin, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.7f, 0.8f);

        if (!animated(WeaponType.WARDEN)) return;

        World world = player.getWorld();

        frames(player, 14, frame -> {
            Location eye = player.getEyeLocation();
            Vector direction = eye.getDirection().clone().normalize();

            Location point = eye.clone().add(direction.clone().multiply(1.2 + frame * 1.1));
            if (!Threads.owned(point)) return;
            if (!point.getBlock().isPassable()) return;

            particle(world, Particle.SONIC_BOOM, point, 1, 0, 0, 0, 0);
            particle(world, Particle.SCULK_SOUL, point, 2, 0.2, 0.2, 0.2, 0.02);
        });
    }

    // ---------------------------------------------------------------- Ice Bow

    /** An expanding shell of snowflakes and frost shards at the impact point. */
    public void frostBurst(Location impact, double radius) {

        sound(impact, Sound.BLOCK_GLASS_BREAK, 1.0f, 1.4f);
        sound(impact, Sound.BLOCK_POWDER_SNOW_BREAK, 1.0f, 0.9f);
        sound(impact, Sound.ENTITY_PLAYER_HURT_FREEZE, 0.8f, 1.2f);

        if (!animated(WeaponType.ICEBOW)) return;

        World world = impact.getWorld();

        framesAt(impact, 14, frame -> {
            double progress = frame / 13.0;
            double shell = 0.4 + radius * progress * 1.4;
            int points = 24;

            for (int i = 0; i < points; i++) {
                double theta = Math.acos(1 - 2 * ((i + 0.5) / points));
                double phi = Math.PI * (1 + Math.sqrt(5)) * i;

                Location point = impact.clone().add(
                        Math.sin(theta) * Math.cos(phi) * shell,
                        Math.cos(theta) * shell * 0.7,
                        Math.sin(theta) * Math.sin(phi) * shell);

                particle(world, Particle.SNOWFLAKE, point, 1, 0, 0, 0, 0);
                if (i % 6 == 0) world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, FROST);
            }
        });
    }

    // ---------------------------------------------------------------- helpers

    /** Horizontal facing vector, or {@code null} when the player looks straight up/down. */
    private Vector flatDirection(Player player) {
        Vector direction = player.getEyeLocation().getDirection().setY(0);
        if (direction.lengthSquared() < 1e-4) return null;
        return direction.normalize();
    }

    private Vector rotateY(Vector vector, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double x = vector.getX() * cos - vector.getZ() * sin;
        double z = vector.getX() * sin + vector.getZ() * cos;
        return new Vector(x, vector.getY(), z);
    }
}
