package me.thomas.customweapons;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Random;

/**
 * Runs every weapon ability and hands the visual work to {@link Animations}.
 *
 * <p>Folia-safe: anything that touches another entity or edits blocks is routed through
 * {@link Threads}, so it lands on the thread that owns that entity or region instead of
 * the caster's thread.</p>
 */
public final class WeaponListener implements Listener {

    private final CustomWeapons plugin;
    private final WeaponItems items;
    private final Animations animations;
    private final Cooldowns cooldowns;
    private final NamespacedKey noBlockDamageKey;
    private final NamespacedKey arrowKey;
    private final NamespacedKey resolvedKey;
    private record Shield(long end, double remaining) {}
    private final Map<UUID, Shield> shields = new ConcurrentHashMap<>();
    private final Map<UUID, Long> dashing=new ConcurrentHashMap<>();
    private final Map<UUID, Long> poison = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private final Map<UUID,Long> feedbackAt=new ConcurrentHashMap<>();
    private final Map<UUID,Integer> wardenShotTick=new ConcurrentHashMap<>();
    private final Map<EntityDamageByEntityEvent,UUID> zeusReservations=Collections.synchronizedMap(new WeakHashMap<>());

    WeaponListener(CustomWeapons plugin, WeaponItems items, Animations animations, Cooldowns cooldowns) {
        this.plugin = plugin;
        this.items = items;
        this.animations = animations;
        this.cooldowns = cooldowns;
        this.noBlockDamageKey = new NamespacedKey(plugin, "no_block_damage");
        this.arrowKey = new NamespacedKey(plugin, "ability_arrow");
        this.resolvedKey=new NamespacedKey(plugin,"ability_resolved");
    }

    // ---------------------------------------------------------------- abilities

    /** Flame Sword: launches a fireball that hurts entities but never breaks blocks. */
    private void flame(Player player) {

        if (cooldowns.blocked(player, WeaponType.FLAME, items.cooldown(WeaponType.FLAME))) return;

        animations.flameCast(player);

        Fireball fireball = player.launchProjectile(Fireball.class);
        fireball.setIsIncendiary(false);
        fireball.setYield((float) config("flame.explosion-power", 2.0));
        fireball.getPersistentDataContainer().set(noBlockDamageKey, PersistentDataType.BYTE, (byte) 1);
        fireball.getPersistentDataContainer().set(new NamespacedKey(plugin,"fired_weapon"),PersistentDataType.STRING,"flame");

        animations.flameTrail(fireball);
    }

    /** Chain Sword: pulls the nearest player in range to just in front of the caster. */
    private void chain(Player player) {

        Player target = nearestOtherPlayer(player, config("chain.radius", 10.0));

        if (target == null) {
            feedback(player,"no-chain-target","No visible player in range.");
            return;
        }

        Vector facing = Directions.horizontal(player.getLocation().getYaw());

        Location destination = player.getLocation().add(facing.multiply(config("chain.pull-distance", 2.0)));

        // Never teleport someone into a wall either.
        if (!isSafeStand(destination)) {feedback(player,"no-safe-path","No clear path for this ability.");return;}
        if (!abilityAllowed(player,destination,WeaponType.CHAIN) || !allowed(target.getLocation()) || !safePath(target.getLocation(),destination,false)) return;
        if (cooldowns.blocked(player, WeaponType.CHAIN, items.cooldown(WeaponType.CHAIN))) return;

        Location hand = player.getEyeLocation().clone();
        Location landing = destination.clone();
        int slowness = (int) config("chain.slowness-ticks", 60.0);
        double damage = config("chain.damage", 2.0);

        // The target may live in another region, so its location is only read on its own thread.
        Threads.runOn(plugin, target, () -> {

            animations.chainPull(hand, target.getLocation());

            if (!damageAllowed(target, player, damage, WeaponType.CHAIN)) return;
            target.teleportAsync(landing).thenAccept(success -> { if (!success) return;
                    target.getScheduler().run(plugin, task -> {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowness, 1));

                    }, null); });
        });
    }

    /** Life Stealer: regeneration plus an instant heal. */
    private void lifesteal(Player player) {

        if (cooldowns.blocked(player, WeaponType.LIFESTEAL, items.cooldown(WeaponType.LIFESTEAL))) return;

        animations.lifestealDrain(player);

        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,
                (int) config("lifesteal.regeneration-ticks", 400.0),
                (int) config("lifesteal.regeneration-amplifier", 1.0)));

        player.heal(config("lifesteal.heal", 4.0));
    }

    /** Shockwave Axe: knocks back and damages everything nearby. */
    private void shockwave(Player player) {

        if (cooldowns.blocked(player, WeaponType.AXE, items.cooldown(WeaponType.AXE))) return;

        double radius = config("axe.radius", 7.0);
        double knockback = config("axe.knockback", 1.5);
        double damage = config("axe.damage", 4.0);

        animations.shockwave(player, radius);

        Location origin = player.getLocation().clone();

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || !eligible(player,target,radius,WeaponType.AXE)) continue;

            Threads.runOn(plugin, target, () -> {

                if (!damageAllowed(target, player, damage, WeaponType.AXE)) return;
                Vector push = target.getLocation().toVector().subtract(origin.toVector());

                // normalize() on a zero-length vector produces NaN, which setVelocity rejects.
                if (push.lengthSquared() > 0.01) {
                    target.setVelocity(push.normalize().multiply(knockback).setY(0.4));
                }

            });
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {

        if (secondary.get()!=null) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!player.hasPermission("customweapons.use")) return;
        WeaponType type=activeWeapon(player);
        if(type!=WeaponType.ZEUS || !(event.getEntity() instanceof LivingEntity victim) || !eligible(player,victim,10,type))return;
        if (event.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK || event.getFinalDamage()<=0) return;
        if(type==WeaponType.ZEUS && plugin.getConfig().getBoolean("weapons.zeus.enabled",true) && random.nextInt(100)<plugin.getConfig().getInt("zeus.lightning-chance-percent",20)
                && (player.hasPermission("skiesweapons.cooldown.bypass")||cooldowns.reserve(player.getUniqueId(),type.id()))) {
            zeusReservations.put(event,player.getUniqueId());
            event.setDamage(event.getDamage()+config("zeus.bonus-damage",6));
            CombatContext.mark(event, new CombatContext.Source(player.getUniqueId(), type));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void finishZeus(EntityDamageByEntityEvent event){
        UUID id=zeusReservations.remove(event);
        if(id==null)return;
        boolean success=!event.isCancelled()&&event.getFinalDamage()>0;
        if(event.getDamager() instanceof Player player && player.hasPermission("skiesweapons.cooldown.bypass")){if(success)plugin.progression().activation(id,WeaponType.ZEUS.id());}
        else cooldowns.finish(id,WeaponType.ZEUS.id(),items.cooldown(WeaponType.ZEUS),success);
        if(success)animations.zeusStrike(event.getEntity().getLocation());
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void poisonHit(EntityDamageByEntityEvent event) {
        if (secondary.get()!=null || !(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity target)
            || event.getFinalDamage()<=0 || event.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK
            ||!player.hasPermission("customweapons.use")||activeWeapon(player)!=WeaponType.POISON || !plugin.getConfig().getBoolean("weapons.poison.enabled",true) || !eligible(player,target,10,WeaponType.POISON))return;
        Long expiry=poison.remove(player.getUniqueId());
        if(expiry!=null&&expiry>System.currentTimeMillis()){
            target.addPotionEffect(new PotionEffect(PotionEffectType.POISON,(int)config("poison.duration-ticks",100),(int)config("poison.amplifier",0)));
            target.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,target.getLocation().add(0,1,0),12,.4,.5,.4,0);
        }
    }

    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void shieldDamage(EntityDamageEvent event) {
        if(!(event.getEntity() instanceof Player player))return;
        UUID id=player.getUniqueId();
        shields.computeIfPresent(id,(k,v)->{
            if(v.end<System.currentTimeMillis()||v.remaining<=0)return null;
            double absorb=Math.min(v.remaining,event.getDamage()*Math.max(0,Math.min(1,config("shield.reduction",.35))));
            event.setDamage(Math.max(0,event.getDamage()-absorb));
            return new Shield(v.end,v.remaining-absorb);
        });
    }
    @EventHandler public void cleanup(PlayerQuitEvent e){wardenShotTick.remove(e.getPlayer().getUniqueId());shields.remove(e.getPlayer().getUniqueId());poison.remove(e.getPlayer().getUniqueId());dashing.remove(e.getPlayer().getUniqueId());feedbackAt.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){shields.remove(e.getEntity().getUniqueId());poison.remove(e.getEntity().getUniqueId());dashing.remove(e.getEntity().getUniqueId()); if(plugin.getConfig().getBoolean("cooldown-reset-on-death",false))cooldowns.reset(e.getEntity().getUniqueId(),null);}

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        // PlayerInteractEvent fires once per hand and on left clicks too; without these
        // guards every ability ran twice and also triggered while mining.
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();

        if (plugin.getConfig().getBoolean("debug.interactions", false))
            plugin.getLogger().info("Interaction " + player.getName() + " " + action + " sneaking=" + player.isSneaking()
                    + " weapon=" + items.typeOf(event.getItem()) + " permitted=" + player.hasPermission("customweapons.use")
                    + " bypass=" + player.hasPermission("skiesweapons.cooldown.bypass"));
        if (!player.isSneaking() && !player.getCurrentInput().isSneak()) return;
        WeaponType weapon = items.typeOf(event.getItem()).orElse(null);
        if(weapon==null)return;
        if(weapon==WeaponType.ZEUS||weapon==WeaponType.WARDEN||weapon==WeaponType.ICEBOW||weapon==WeaponType.EXPLOSIVEBOW)return;
        if(!player.hasPermission("customweapons.use")) {feedback(player,"no-permission","You do not have permission to use this weapon.");return;}
        // Right-click-air is pre-cancelled by vanilla for swords; deliberately do not require !isCancelled.
        // A double DENY on a block may be an explicit region/plugin veto and must remain respected.
        if(action==Action.RIGHT_CLICK_BLOCK && event.useItemInHand()==org.bukkit.event.Event.Result.DENY
                && event.useInteractedBlock()==org.bukkit.event.Event.Result.DENY){feedback(player,"ability-blocked","This ability is blocked here. Try right-clicking air outside protected regions.");return;}
        if (!abilityAllowed(player,player.getLocation(),weapon)) {feedback(player,"ability-blocked","This ability is disabled or blocked in this area.");return;}

        switch (weapon) {
            case FLAME -> flame(player);
            case CHAIN -> chain(player);
            case LIFESTEAL -> lifesteal(player);
            case AXE -> shockwave(player);
            case DASH, TELEPORT -> move(player,weapon);
            case SPEED -> {
                if (cooldowns.blocked(player, weapon, items.cooldown(weapon))) return;
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,(int)config("speed.duration-ticks",120),(int)config("speed.amplifier",1)));
                cue(player,Particle.CLOUD,Sound.ENTITY_BREEZE_WIND_BURST);
            }
            case SHIELD -> {
                if(shields.getOrDefault(player.getUniqueId(),new Shield(0,0)).end>System.currentTimeMillis()) return;
                if (cooldowns.blocked(player, weapon, items.cooldown(weapon))) return;
                shields.put(player.getUniqueId(),new Shield(System.currentTimeMillis()+(long)config("shield.duration-ticks",100)*50,(double)config("shield.max-absorbed",12)));
                cue(player,Particle.ENCHANT,Sound.ITEM_SHIELD_BLOCK);
            }
            case POISON -> {
                if(poison.getOrDefault(player.getUniqueId(),0L)>System.currentTimeMillis())return;
                if (cooldowns.blocked(player, weapon, items.cooldown(weapon))) return;
                poison.put(player.getUniqueId(),System.currentTimeMillis()+(long)config("poison.prepare-ticks",100)*50);
                cue(player,Particle.HAPPY_VILLAGER,Sound.ENTITY_WITCH_DRINK);
            }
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
        WeaponType type=items.typeOf(event.getBow()).orElse(null);
        if(type!=null)event.getProjectile().getPersistentDataContainer().set(new NamespacedKey(plugin,"fired_weapon"),PersistentDataType.STRING,type.id());
        if(type==null || !abilityAllowed(player,player.getLocation(),type)) return;
        if(type==WeaponType.ICEBOW || type==WeaponType.EXPLOSIVEBOW){
            if(!cooldowns.blocked(player,type,items.cooldown(type))) event.getProjectile().getPersistentDataContainer().set(arrowKey,PersistentDataType.STRING,type.id());
            return;
        }
        if(type!=WeaponType.WARDEN)return;
        UUID shooter=player.getUniqueId();
        int tick=player.getTicksLived();Integer previous=wardenShotTick.put(shooter,tick);
        if(previous!=null&&previous==tick)return;

        if (!player.hasPermission("skiesweapons.cooldown.bypass")&&!cooldowns.start(shooter,WeaponType.WARDEN.id(),items.cooldown(WeaponType.WARDEN))) {
            return;
        }

        double radius = config("warden.radius", 15.0);
        int duration = (int) config("warden.effect-ticks", 100.0);
        double damage = config("warden.damage", 8.0);

        animations.wardenBlast(player);
        Location eye=player.getEyeLocation(); Vector forward=eye.getDirection().normalize();

        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || !eligible(player,target,radius,WeaponType.WARDEN)) continue;

            Vector delta=target.getEyeLocation().toVector().subtract(eye.toVector());
            double along=delta.dot(forward);
            if(along<0||along>radius||delta.clone().subtract(forward.clone().multiply(along)).lengthSquared()>Math.pow(config("warden.beam-width",1.5),2))continue;
            Threads.runOn(plugin, target, () -> {
                if (!damageAllowed(target,player,damage, WeaponType.WARDEN)) return;
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, duration, 1));
                target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, duration, 1));
            });
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onArrowHit(ProjectileHitEvent event) {

        // Only arrows: holding an Ice Bow while throwing a snowball used to spawn ice too.
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!Threads.owned(player) || !player.hasPermission("customweapons.use") || !allowed(player.getLocation())) return;
        String tag=arrow.getPersistentDataContainer().get(arrowKey,PersistentDataType.STRING);
        if(tag==null)return;
        if(arrow.getPersistentDataContainer().has(resolvedKey,PersistentDataType.BYTE))return;
        arrow.getPersistentDataContainer().set(resolvedKey,PersistentDataType.BYTE,(byte)1);
        if(!allowed(arrow.getLocation()))return;
        boolean explosive=tag.equals("explosivebow");
        if(!explosive&&!tag.equals("icebow")) return;

        Location impact = arrow.getLocation().clone();
        World world = impact.getWorld();
        double radius = explosive?config("explosivebow.radius",3):config("icebow.radius", 2.0);
        double damage = explosive?config("explosivebow.damage",6):config("icebow.damage", 6.0);
        int freeze = (int) config("icebow.freeze-ticks", 200.0);
        WeaponType fired=explosive?WeaponType.EXPLOSIVEBOW:WeaponType.ICEBOW;
        if(!abilityAllowed(player,impact,fired))return;

        if(explosive) {
            world.spawnParticle(Particle.EXPLOSION,impact,8,.7,.7,.7,0);
            world.playSound(impact,Sound.ENTITY_GENERIC_EXPLODE,1,1);
        } else animations.frostBurst(impact, radius);

        // Block edits belong to the impact's region, not necessarily the arrow's thread.
        if(!explosive)plugin.temporaryIce().freeze(player,impact);

        for (Entity entity : world.getNearbyEntities(impact, radius, radius, radius)) {

            if (!(entity instanceof LivingEntity target) || !eligible(player,target,128,fired) || target.getLocation().distanceSquared(impact)>radius*radius) continue;

            Threads.runOn(plugin, target, () -> {
                if (!damageAllowed(target,player,damage, explosive ? WeaponType.EXPLOSIVEBOW : WeaponType.ICEBOW)) return;
                if(!explosive) target.setFreezeTicks(freeze);
                else { Vector push=target.getLocation().toVector().subtract(impact.toVector()); if(push.lengthSquared()>.01) target.setVelocity(push.normalize().multiply(config("explosivebow.knockback",1)).setY(.35)); }
            });
        }
    }

    /** Strips the block list from our own fireballs so the ability cannot destroy builds. */
    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {

        if (event.getEntity().getPersistentDataContainer()
                .has(noBlockDamageKey, PersistentDataType.BYTE)) {
            event.blockList().clear();
        }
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
            if (!Threads.owned(other)) continue;

            if (!eligible(player,other,radius,WeaponType.CHAIN)) continue;

            double distance = other.getLocation().distanceSquared(player.getLocation());
            if (distance < best) {
                best = distance;
                nearest = other;
            }
        }

        return nearest;
    }

    private boolean isSafeStand(Location location) {
        if(!Threads.owned(location) || !allowed(location))return false;
        Block feet=location.getBlock(), head=feet.getRelative(BlockFace.UP), floor=feet.getRelative(BlockFace.DOWN);
        return feet.isPassable() && head.isPassable() && !feet.isLiquid() && !head.isLiquid()
            && floor.getType().isSolid() && !hazard(floor.getType()) && !hazard(feet.getType()) && !hazard(head.getType());
    }

    private boolean hazard(Material material){return switch(material){
        case LAVA,FIRE,SOUL_FIRE,MAGMA_BLOCK,CAMPFIRE,SOUL_CAMPFIRE,CACTUS,POWDER_SNOW,SWEET_BERRY_BUSH,WITHER_ROSE -> true;
        default -> false;
    };}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void dashPath(PlayerMoveEvent event){
        Player player=event.getPlayer();UUID id=player.getUniqueId();
        Long until=dashing.get(id);
        if(until==null)return;
        if(until<System.currentTimeMillis()){dashing.remove(id,until);return;}
        if(!event.hasChangedPosition())return;
        if(!safePath(event.getFrom(),event.getTo(),false)){
            event.setCancelled(true);player.setVelocity(new Vector());dashing.remove(id,until);
        }
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void dashFall(EntityDamageEvent event){
        if(event.getCause()==EntityDamageEvent.DamageCause.FALL&&event.getEntity() instanceof Player player&&plugin.getConfig().getBoolean("dash.prevent-fall-damage",true)
            &&dashing.getOrDefault(player.getUniqueId(),0L)>System.currentTimeMillis())event.setCancelled(true);
    }
    private boolean safePath(Location from,Location to,boolean stand) {
        if(to==null||!Objects.equals(from.getWorld(),to.getWorld())||!Threads.owned(from)||!Threads.owned(to))return false;
        double length=from.distance(to);if(length>32)return false;
        int steps=Math.max(1,(int)Math.ceil(length/.2));
        Vector delta=to.toVector().subtract(from.toVector());
        for(int i=0;i<=steps;i++){
            Location pos=from.clone().add(delta.clone().multiply((double)i/steps));
            if(!Threads.owned(pos)||!allowed(pos))return false;
            Block feet=pos.getBlock(),head=feet.getRelative(BlockFace.UP);
            if(!feet.isPassable()||!head.isPassable()||feet.isLiquid()||head.isLiquid()||hazard(feet.getType())||hazard(head.getType()))return false;
            if(stand&&!isSafeStand(pos))return false;
        }
        return true;
    }
    private boolean allowed(Location at){return plugin.protection().allowed(at);}
    private boolean abilityAllowed(Player actor,Location at,WeaponType weapon){
        if(!Threads.owned(actor)||!Threads.owned(at)||!allowed(at))return false;
        String path="weapons."+weapon.id()+".";
        if(!plugin.getConfig().getBoolean(path+"enabled",true))return false;
        String world=at.getWorld().getName();
        List<String> allow=plugin.getConfig().getStringList(path+"worlds.allow");
        List<String> deny=plugin.getConfig().getStringList(path+"worlds.deny");
        if(!allow.isEmpty()&&!allow.contains(world)||deny.contains(world))return false;
        return !plugin.getConfig().getBoolean("protection.worldguard-safe-zones",true)||plugin.protection().worldGuard(actor,at,"PVP");
    }
    private boolean filter(WeaponType weapon,String key,boolean fallback){
        return plugin.getConfig().getBoolean("weapons."+weapon.id()+".targets."+key,plugin.getConfig().getBoolean("targets."+key,fallback));
    }
    private boolean eligible(Player actor,LivingEntity target,double radius,WeaponType weapon){
        if(target.equals(actor)||!Threads.owned(target)||!Threads.owned(actor)||!actor.getWorld().equals(target.getWorld())
                ||!abilityAllowed(actor,actor.getLocation(),weapon)||!abilityAllowed(actor,target.getLocation(),weapon))return false;
        if(target instanceof Player other){
            if(!filter(weapon,"players",true)||!actor.canSee(other))return false;
            if(other.getGameMode()==GameMode.CREATIVE&&!filter(weapon,"creative",false)||other.getGameMode()==GameMode.SPECTATOR&&!filter(weapon,"spectator",false))return false;
        }else if(!filter(weapon,"mobs",true))return false;
        if(target instanceof ArmorStand&&!filter(weapon,"armor-stands",false)
                || target instanceof Villager&&!filter(weapon,"villagers",false)
                || target instanceof Tameable pet&&pet.isTamed()&&!filter(weapon,"tamed-pets",false))return false;
        return actor.getLocation().distanceSquared(target.getLocation())<=radius*radius
                &&(!filter(weapon,"line-of-sight",true)||actor.hasLineOfSight(target));
    }
    private final ThreadLocal<DamageAttempt> secondary=new ThreadLocal<>();
    private static final class DamageAttempt { final LivingEntity target; EntityDamageByEntityEvent event; DamageAttempt(LivingEntity target){this.target=target;} }
    @EventHandler(priority=EventPriority.MONITOR)
    public void captureDamage(EntityDamageByEntityEvent event){
        DamageAttempt attempt=secondary.get(); if(attempt!=null && event.getEntity().equals(attempt.target))attempt.event=event;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void protectedDamage(EntityDamageByEntityEvent event){
        if(event.getDamager() instanceof Projectile projectile &&
            (projectile.getPersistentDataContainer().has(noBlockDamageKey,PersistentDataType.BYTE)
                || projectile.getPersistentDataContainer().has(arrowKey,PersistentDataType.STRING))){
            WeaponType type=WeaponType.byId(projectile.getPersistentDataContainer().get(new NamespacedKey(plugin,"fired_weapon"),PersistentDataType.STRING));
            if(type==null||!(projectile.getShooter() instanceof Player actor)||!(event.getEntity() instanceof LivingEntity target)
                ||!eligible(actor,target,128,type))event.setCancelled(true);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void noFlameIgnition(EntityCombustByEntityEvent event) {
        if(event.getCombuster().getPersistentDataContainer().has(noBlockDamageKey,PersistentDataType.BYTE))event.setCancelled(true);
    }
    private boolean damageAllowed(LivingEntity target,Player actor,double amount, WeaponType weapon){
        if(amount<=0||!eligible(actor,target,128,weapon))return false;
        if(secondary.get()!=null)return false;
        DamageAttempt attempt=new DamageAttempt(target);
        secondary.set(attempt);
        try{CombatContext.run(new CombatContext.Source(actor.getUniqueId(), weapon), () -> target.damage(amount,actor));}finally{secondary.remove();}
        return attempt.event!=null&&!attempt.event.isCancelled()&&attempt.event.getFinalDamage()>0;
    }
    private void cue(Player player,Particle particle,Sound sound){
        if(plugin.getConfig().getBoolean("sounds.enabled",true))player.playSound(player.getLocation(),sound,1,1);
        if(plugin.getConfig().getBoolean("animations.enabled",true))player.getWorld().spawnParticle(particle,player.getLocation().add(0,1,0),14,.4,.4,.4,0);
    }
    private void feedback(Player player,String key,String fallback){
        long now=System.currentTimeMillis();
        Long previous=feedbackAt.get(player.getUniqueId());
        if(previous!=null&&now-previous<1500)return;
        feedbackAt.put(player.getUniqueId(),now);
        player.sendMessage(Text.message(plugin,"messages."+key,"%prefix%<red>"+fallback));
    }
    private void move(Player player,WeaponType type){
        Location start=player.getLocation(); Vector direction=Directions.horizontal(start.getYaw());
        double range=Math.max(0,Math.min(16,config(type.id()+".distance",type==WeaponType.DASH?5:6)));
        Location last=null;
        for(double d=.25;d<=range;d+=.25){
            Location next=start.clone().add(direction.clone().multiply(d));
            if(!abilityAllowed(player,next,type)|| (type==WeaponType.DASH ? !safePath(start,next,false) : !isSafeStand(next)||!safePath(start,next,false)))break;
            last=next;
        }
        if(last==null||last.distanceSquared(start)<1){feedback(player,"no-safe-path","No clear path for this ability.");return;}
        UUID id=player.getUniqueId();
        boolean bypass=player.hasPermission("skiesweapons.cooldown.bypass");
        if(!bypass&&!cooldowns.reserve(id,type.id()))return;
        if(type==WeaponType.DASH){
            dashing.put(id,System.currentTimeMillis()+1500);
            player.setVelocity(direction.multiply(Math.min(last.distance(start)/3,config("dash.strength",1.4))).setY(.1));
            if(bypass)plugin.progression().activation(id,type.id());else cooldowns.finish(id,type.id(),items.cooldown(type),true);
            cue(player,Particle.CLOUD,Sound.ENTITY_BREEZE_WIND_BURST);
        }else{
            cue(player,Particle.PORTAL,Sound.ENTITY_ENDERMAN_TELEPORT);
            player.teleportAsync(last).whenComplete((ok,error)->{
                if(bypass){if(error==null&&Boolean.TRUE.equals(ok))plugin.progression().activation(id,type.id());}else cooldowns.finish(id,type.id(),items.cooldown(type),error==null&&Boolean.TRUE.equals(ok));
                if(Boolean.TRUE.equals(ok)) Threads.runOn(plugin,player,()->cue(player,Particle.PORTAL,Sound.ENTITY_ENDERMAN_TELEPORT));
            });
        }
    }
    private double config(String path, double fallback) {
        double value=plugin.getConfig().getDouble(path,fallback);
        if(!Double.isFinite(value)||value<0)return fallback;
        if(path.endsWith("radius")||path.endsWith("distance"))return Math.min(value,32);
        return Math.min(value,100000);
    }
}
