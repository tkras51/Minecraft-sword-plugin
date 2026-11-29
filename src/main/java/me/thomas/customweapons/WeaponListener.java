package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Random;

/** Runs every weapon ability. */
public final class WeaponListener implements Listener {

    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final Cooldowns cooldowns;
    private final NamespacedKey noBlockDamageKey;
    private final Random random = new Random();

    WeaponListener(CustomWeapons plugin, WeaponItems items, Cooldowns cooldowns) {
        this.plugin = plugin;
        this.items = items;
        this.cooldowns = cooldowns;
        this.noBlockDamageKey = new NamespacedKey(plugin, "no_block_damage");
    }

    // ---------------------------------------------------------------- abilities

    /** Flame Sword: launches a fireball that hurts entities but never breaks blocks. */
    private void flame(Player player) {

        if (cooldowns.blocked(player, WeaponType.FLAME, cooldown(WeaponType.FLAME))) return;

        Fireball fireball = player.launchProjectile(Fireball.class);
        fireball.setIsIncendiary(false);
        fireball.setYield((float) config("flame.explosion-power", 2.0));
        fireball.getPersistentDataContainer().set(noBlockDamageKey, PersistentDataType.BYTE, (byte) 1);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
    }

    /** Chain Sword: pulls the nearest player in range to just in front of the caster. */
    private void chain(Player player) {

        if (cooldowns.blocked(player, WeaponType.CHAIN, cooldown(WeaponType.CHAIN))) return;

        Player target = nearestOtherPlayer(player, config("chain.radius", 10.0));

        if (target == null) {
            player.sendActionBar(Component.text("No target in range", NamedTextColor.GRAY));
            return;
        }

        Vector facing = player.getEyeLocation().getDirection().setY(0);

        // Looking straight up or down leaves a zero-length vector, and normalize() on
        // that yields NaN coordinates. Fall back to the caster's own spot instead.
        Location destination = facing.lengthSquared() < 0.01
                ? player.getLocation()
                : player.getLocation().add(facing.normalize().multiply(config("chain.pull-distance", 2.0)));

        // Never teleport someone into a wall either.
        if (!isSafeStand(destination)) destination = player.getLocation();

        target.teleport(destination);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                (int) config("chain.slowness-ticks", 60.0), 1));
        target.damage(config("chain.damage", 2.0));

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        player.getWorld().playSound(target.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1f, 1f);
    }

    /** Life Stealer: regeneration plus an instant heal. */
    private void lifesteal(Player player) {

        if (cooldowns.blocked(player, WeaponType.LIFESTEAL, cooldown(WeaponType.LIFESTEAL))) return;

        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,
                (int) config("lifesteal.regeneration-ticks", 400.0),
                (int) config("lifesteal.regeneration-amplifier", 1.0)));

        player.heal(config("lifesteal.heal", 4.0));

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 1f);
    }

    /** Shockwave Axe: knocks back and damages everything nearby. */
    private void shockwave(Player player) {

        if (cooldowns.blocked(player, WeaponType.AXE, cooldown(WeaponType.AXE))) return;

        double radius = config("axe.radius", 7.0);
        double knockback = config("axe.knockback", 1.5);

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || target.equals(player)) continue;

            Vector push = target.getLocation().toVector().subtract(player.getLocation().toVector());

            // normalize() on a zero-length vector produces NaN, which setVelocity rejects.
            if (push.lengthSquared() > 0.01) {
                target.setVelocity(push.normalize().multiply(knockback).setY(0.4));
            }

            target.damage(config("axe.damage", 4.0));
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);
    }

    // ------------------------------------------------------------------ events

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {

        if (!(event.getDamager() instanceof Player player)) return;
        if (!player.hasPermission("customweapons.use")) return;
        if (activeWeapon(player) != WeaponType.ZEUS) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;

        int chance = plugin.getConfig().getInt("zeus.lightning-chance-percent", 20);
        if (random.nextInt(100) >= chance) return;

        // Effect-only lightning: same look and sound, but no fire and no terrain damage.
        victim.getWorld().strikeLightningEffect(victim.getLocation());
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1f);
        victim.damage(config("zeus.bonus-damage", 6.0));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        // PlayerInteractEvent fires once per hand and on left clicks too; without these
        // guards every ability ran twice and also triggered while mining.
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();

        if (!player.isSneaking() || !player.hasPermission("customweapons.use")) return;

        WeaponType weapon = activeWeapon(player);
        if (weapon == null) return;

        switch (weapon) {
            case FLAME -> flame(player);
            case CHAIN -> chain(player);
            case LIFESTEAL -> lifesteal(player);
            case AXE -> shockwave(player);
            default -> {
                // ZEUS, WARDEN and ICEBOW are triggered by other events.
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {

        if (!(event.getEntity() instanceof Player player)) return;
        if (!player.hasPermission("customweapons.use")) return;

        // getBow() is nullable, so it is passed straight to the tag lookup.
        if (items.typeOf(event.getBow()).orElse(null) != WeaponType.WARDEN) return;

        if (cooldowns.blocked(player, WeaponType.WARDEN, cooldown(WeaponType.WARDEN))) {
            event.setCancelled(true);
            return;
        }

        double radius = config("warden.radius", 15.0);
        int duration = (int) config("warden.effect-ticks", 100.0);

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || target.equals(player)) continue;

            target.damage(config("warden.damage", 8.0));
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, duration, 1));
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, duration, 1));
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 1f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArrowHit(ProjectileHitEvent event) {

        // Only arrows: holding an Ice Bow while throwing a snowball used to spawn ice too.
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!player.hasPermission("customweapons.use")) return;
        if (!holdsIceBow(player)) return;

        if (cooldowns.blocked(player, WeaponType.ICEBOW, cooldown(WeaponType.ICEBOW))) return;

        Location impact = arrow.getLocation();
        World world = impact.getWorld();
        double radius = config("icebow.radius", 2.0);

        int r = (int) Math.ceil(radius);
        int ix = impact.getBlockX();
        int iy = impact.getBlockY();
        int iz = impact.getBlockZ();

        for (int x = ix - r; x <= ix + r; x++) {
            for (int y = iy - r; y <= iy + r; y++) {
                for (int z = iz - r; z <= iz + r; z++) {
                    Block block = world.getBlockAt(x, y, z);
                    // Only frost surfaces, so no floating ice in mid-air.
                    if (block.getType() == Material.AIR
                            && block.getRelative(BlockFace.DOWN).getType().isSolid()) {
                        block.setType(Material.ICE);
                    }
                }
            }
        }

        for (Entity entity : world.getNearbyEntities(impact, radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || target.equals(player)) continue;

            target.damage(config("icebow.damage", 6.0));
            target.setFreezeTicks((int) config("icebow.freeze-ticks", 200.0));
        }

        world.playSound(impact, Sound.BLOCK_GLASS_BREAK, 1f, 1f);
    }

    /** Strips the block list from our own fireballs so the ability cannot destroy builds. */
    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {

        if (event.getEntity().getPersistentDataContainer()
                .has(noBlockDamageKey, PersistentDataType.BYTE)) {
            event.blockList().clear();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cooldowns.forget(event.getPlayer());
    }

    // ----------------------------------------------------------------- helpers

    private WeaponType activeWeapon(Player player) {
        return items.typeOf(player.getInventory().getItemInMainHand()).orElse(null);
    }

    private boolean holdsIceBow(Player player) {
        // The bow may be drawn from the off hand, so both hands are checked.
        return items.typeOf(player.getInventory().getItemInMainHand()).orElse(null) == WeaponType.ICEBOW
                || items.typeOf(player.getInventory().getItemInOffHand()).orElse(null) == WeaponType.ICEBOW;
    }

    private Player nearestOtherPlayer(Player player, double radius) {

        Player nearest = null;
        double best = Double.MAX_VALUE;

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {

            if (!(entity instanceof Player other) || other.equals(player)) continue;
            if (other.getGameMode() == GameMode.CREATIVE || other.getGameMode() == GameMode.SPECTATOR) continue;

            double distance = other.getLocation().distanceSquared(player.getLocation());
            if (distance < best) {
                best = distance;
                nearest = other;
            }
        }

        return nearest;
    }

    private boolean isSafeStand(Location location) {
        return location.getBlock().isPassable()
                && location.getBlock().getRelative(BlockFace.UP).isPassable();
    }

    private int cooldown(WeaponType type) {
        return plugin.getConfig().getInt("cooldowns." + type.id(), type.defaultCooldown());
    }

    private double config(String path, double fallback) {
        return plugin.getConfig().getDouble(path, fallback);
    }
}
