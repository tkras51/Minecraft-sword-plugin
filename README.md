# CustomWeapons

Seven custom weapons, each with its own animated ability, sound design, cooldown and
configurable tuning. Names and lore use MiniMessage, and every weapon can be bought from an
in-game shop that is laid out and priced entirely in `config.yml`.

Built for **Folia 1.21.4 → 26.2** and **Paper 1.21.4+**, on Java 21+ (Java 25 on the 26.x line).

## Compatibility

| Platform | Version | Status |
|---|---|---|
| Folia | 1.21.4 | **Tested** — loads, enables, commands run, scheduler probe passes |
| Folia | 1.21.5, 1.21.6, 1.21.8 | Supported (same API level) |
| Folia | 1.21.11, 26.1.2 | Supported (same API level) |
| Folia | 26.2 | **Tested** — loads, enables, commands run, scheduler probe passes |
| Paper | 1.21.4 – 1.21.11 | Supported; tested on 1.21.11 (region scheduler API is Paper-compatible) |

One jar covers the whole range: it is compiled against the 1.21.4 API so every method it
calls exists on newer servers, and it is verified booting on the oldest and newest Folia
builds this plugin targets.

Folia never published 1.21.9 or 1.21.10, so those are absent from the table. Folia **26.3**
is published upstream but is newer than this release's 26.2 target.

## Folia threading

Every scheduler call goes through Folia's region and entity schedulers, never the Bukkit
scheduler, and `plugin.yml` declares `folia-supported: true` so Folia will load it:

| Work | Thread |
|---|---|
| Player-centred animations | That player's entity scheduler |
| Effect that happens at a spot (bolt, frost burst, chain) | The region owning that location |
| Fireball trail | The fireball's entity scheduler |
| Knockback, sonic boom, frost damage, chain effects | The target entity's scheduler |
| Ice-bow block edits | The impact region's scheduler |
| Items given to another player | That player's entity scheduler |

Cross-region reads are avoided: another player's location is only read on its own thread,
teleports use `teleportAsync`, and particle spawns are skipped when the current thread does
not own that spot. The same code runs on Paper, where those schedulers execute on the main
thread.

> Note: this plugin targets **Paper**, not Folia — it uses the standard Bukkit scheduler for
> its animations.

## Install

1. Drop `CustomWeapons-3.0.jar` into `plugins/` on Folia or Paper.
2. Start the server. `config.yml` is written on first run.
3. `/weapon shop` to browse, or `/weapon flame` to hand yourself a weapon.

Vault is optional — only needed if you set the shop currency to `vault`.

## Weapons

| Weapon | Base item | Trigger | Ability | Animation & sound |
|---|---|---|---|---|
| Flame Sword | Netherite sword | Sneak + right-click | Lights a fireball that damages entities and never breaks blocks | Sweeping arc of flame/embers, then a fireball with a burning trail — ghast scream, fire-charge crackle, blaze shoot |
| Zeus Sword | Netherite sword | Hit an enemy (20% chance) | Calls lightning for bonus damage (effect-only, no fire) | Crooked bolt of electric sparks down from the sky — thunder roll and lightning impact |
| Chain Sword | Netherite sword | Sneak + right-click | Pulls the nearest player to you, with slowness and damage | Growing chain of sparks from your hand to the target, burst on impact — chain place/break, enderman teleport |
| Life Stealer | Netherite sword | Sneak + right-click | Instant heal plus Regeneration II | Blood-red spiral shrinking into your chest with floating hearts — witch drink, brewing stand, orb pickup |
| Shockwave Axe | Netherite axe | Sneak + right-click | Knocks back and damages everything within 7 blocks | Dust ring racing along the ground, sweep arcs at the centre — anvil slam, explosion |
| Warden Crossbow | Crossbow | Shoot | Blinds and weakens everything within 15 blocks | Sonic-boom beam that stops at the first wall — sonic charge, sonic boom, sculk shrieker |
| Ice Bow | Bow | On arrow hit | Freezes nearby surfaces and damages/freezes nearby entities | Expanding shell of snowflakes and frost — glass break, powder-snow break, freeze hurt |

Weapons are marked with a persistent data tag, not by their display name — renaming
one with an anvil does not disable its ability, and an unrelated item with a custom
name can no longer trigger anything.

## Names, lore and fonts

Weapon names and lore are MiniMessage templates in `config.yml`, so every server can give a
weapon its own colours, gradient, bold/italic styling and font without a code change:

```yaml
weapons:
  flame:
    display-name: "<gradient:#ff3d00:#ffab00><bold>Flame Sword</bold></gradient>"
    lore:
      - "<gray><italic>%description%"
      - ""
      - "<dark_gray>┃ <gray>Ability: <white>%ability%"
      - "<dark_gray>┃ <gray>Trigger: <font:minecraft:uniform><aqua>%keybind%</aqua></font>"
      - "<dark_gray>┃ <gray>Cooldown: <red>%cooldown%s"
```

Placeholders: `%description%`, `%ability%`, `%keybind%`, `%cooldown%`, `%id%`.

Fonts: vanilla ships `minecraft:default`, `minecraft:uniform` and `minecraft:alt`, all usable
as `<font:minecraft:uniform>` with no resource pack. If your server runs a resource pack, any
font it defines works too — `<font:yourpack:title>`.

Each weapon also supports `material` (base item), `glint` (enchant shimmer) and
`custom-model-data` for resource-pack models.

## Shop GUI

`/weapon shop` opens a menu listing every weapon; clicking buys it. Layout, prices, currency,
filler panes and all text are config-driven:

```yaml
shop:
  enabled: true
  require-permission: false
  title: "<gradient:#6a11cb:#2575fc><bold>Weapon Shop</bold></gradient>"
  rows: 6
  currency:
    mode: item          # item | vault | free
    item: DIAMOND
  filler:
    material: BLACK_STAINED_GLASS_PANE
    name: " "
  items:
    flame:
      slot: 10
      price: 64
      enabled: true
      permission: ""    # extra permission required to buy, blank = none
      display-name: ""  # blank = the weapon's own name
      lore: []          # extra lines for this shop entry
```

- **`item` currency** (default) charges the configured material — works with no economy plugin.
- **`vault` currency** charges through any Vault-compatible economy.
- **`free`** hands weapons out for nothing.

Prices can also be changed live with `/weapon setprice flame 128`, which writes `config.yml`
and refreshes the menu immediately. Set `slot: -1` on an entry to let it auto-flow onto the
second row instead.

## Commands

```
/weapon                      list every weapon, its trigger and cooldown
/weapon shop                 open the weapon shop
/weapon <id>                 give yourself a weapon
/weapon <id> <player>        give a weapon to someone else (console must use this form)
/weapon setprice <id> <n>    re-price a shop entry and save config.yml
/weapon reload               reload config.yml and rebuild the shop
/cw, /weapons ...            aliases for /weapon
```

## Permissions

| Permission | Default | Purpose |
|---|---|---|
| `customweapons.command` | true | Use `/weapon list` and `/weapon shop` |
| `customweapons.use` | true | Activate weapon abilities |
| `customweapons.shop` | true | Open the shop when `shop.require-permission` is on |
| `customweapons.give` | op | Hand out weapons with `/weapon <id>` |
| `customweapons.reload` | op | `/weapon reload` |
| `customweapons.admin` | op | `/weapon setprice` |

## Configuration

`config.yml` is generated on first run and has four sections:

- **`animations` / `sounds`** — master switches plus a per-weapon animation toggle.
- **`weapons`** — per-weapon material, glint, custom model data, name and lore.
- **Ability tuning** — cooldowns, radii, damage, effect durations, Zeus lightning chance.
- **`shop`** — menu layout, currency, prices, filler and messages.

Run `/weapon reload` after editing; no restart needed.

## Building

```bash
mvn package
```

The jar lands in `target/CustomWeapons-3.0.jar`. Requires JDK 21+ and Maven. The Paper API is
`provided` scope, so it is not bundled; the jar only contains the plugin classes, `plugin.yml`
and `config.yml`.

## Project layout

```
src/main/java/me/thomas/customweapons/
  CustomWeapons.java   plugin entry point; wires everything up
  WeaponType.java      weapon metadata: id, item, ability, keybind, default name/lore
  WeaponItems.java     creates weapons from MiniMessage templates, reads their tag back
  WeaponListener.java  every ability and its event guards
  Animations.java      particle animations and sound design for each weapon
  ShopGui.java         config-driven shop inventory, purchases and currency
  Economy.java         optional Vault hook (reflective, no hard dependency)
  Text.java            MiniMessage parsing, placeholders and config messages
  Threads.java         Folia region/entity scheduler helpers (run work on the owning thread)
  WeaponCommand.java   /weapon command, shop, setprice, tab completion
  Cooldowns.java       per-player, per-weapon cooldowns
```
