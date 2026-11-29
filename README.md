# CustomWeapons

A Paper plugin adding seven custom weapons, each with its own ability, cooldown and
configurable tuning. Built for **Paper 1.21.4** and **Java 21+**.

## Weapons

| Weapon | Base item | Trigger | Ability |
|---|---|---|---|
| Flame Sword | Netherite sword | Sneak + right-click | Launches a fireball. Hurts entities; never breaks blocks. |
| Zeus Sword | Netherite sword | On hit (20% chance) | Lightning strikes the target for bonus damage. Visual only — no fire, no terrain damage. |
| Chain Sword | Netherite sword | Sneak + right-click | Pulls the nearest player within 10 blocks to just in front of you, with slowness and damage. |
| Life Stealer Sword | Netherite sword | Sneak + right-click | Instant heal plus Regeneration II. |
| Shockwave Axe | Netherite axe | Sneak + right-click | Knocks back and damages every mob and player within 7 blocks. |
| Warden Crossbow | Crossbow | On shoot | Blinds and weakens everything within 15 blocks. |
| Ice Bow | Bow | On arrow hit | Freezes nearby surfaces and damages/freezes nearby entities. |

Weapons are marked with a persistent data tag, not by their display name — renaming
one with an anvil does not disable its ability, and an unrelated item with a custom
name can no longer trigger anything.

## Permissions

| Permission | Default | Purpose |
|---|---|---|
| `customweapons.give` | op | Use `/weapon` to hand out weapons |
| `customweapons.use` | true | Activate weapon abilities |
| `customweapons.reload` | op | `/weapon reload` |

Non-operators cannot give themselves weapons by default. To allow everyone, set
`customweapons.give` to `true` in your permissions plugin.

## Commands

```
/weapon                      list all weapons and cooldowns
/weapon <id>                 give yourself a weapon
/weapon <id> <player>        give a weapon to someone else (console must use this form)
/weapon reload               reload config.yml
/cw ...                      alias for /weapon
```

## Building

```bash
mvn package
```

The jar lands in `target/CustomWeapons-1.1.jar`. Drop it into a Paper server's
`plugins/` folder and restart.

Requires JDK 21+. The Paper API is `provided` scope, so it is not bundled; the jar
only contains the plugin classes, `plugin.yml` and `config.yml`.

## Configuration

`config.yml` is generated on first run. Every ability is tunable — cooldowns, radii,
damage, effect durations and the Zeus lightning chance. Run `/weapon reload` after
editing so you do not have to restart the server.

## Project layout

```
src/main/java/me/thomas/customweapons/
  CustomWeapons.java   plugin entry point; wires everything up
  WeaponType.java      weapon metadata (id, material, name colour, default cooldown)
  WeaponItems.java     creates weapons, reads their tag back
  WeaponListener.java  every ability and its event guards
  WeaponCommand.java   /weapon command, tab completion
  Cooldowns.java       per-player, per-weapon cooldowns
```
