# SkiesWeapons 5.0.1 development

Standalone ability weapons plugin for SkiesMC, upgraded from CustomWeapons 3.0. Phase 21 specifies independent cooldowns and persistent inventory-wide status.

**Development checkpoint. Not ready for production.** See [PROGRESS.md](PROGRESS.md) and [TESTING.md](TESTING.md).

## Weapons
| ID | Ability | Default cooldown |
|---|---|---:|
| flame | Fireball | 60s |
| zeus | Lightning melee proc | 0s |
| chain | Pull | 20s |
| lifesteal | Heal and regeneration | 60s |
| axe | Shockwave | 30s |
| warden | Sonic beam | 60s |
| icebow | Frost arrow | 60s |
| dash | Forward dash | 15s |
| poison | Prepare melee poison | 25s |
| teleport | Blink | 30s |
| shield | Temporary reduction | 45s |
| speed | Speed II | 30s |
| explosivebow | Blast arrow | 45s |

## Commands
`/skiesweapons` with aliases `/sw`, `/weapon`, `/weapons`, `/cw`.
Current forms: list, shop, reload, setprice, stats, mastery, collection, leaderboard, give, cooldown check/reset, cosmetic grant/revoke/apply/remove, cosmetics and legacy weapon ID grants. The legacy permissions remain in plugin.yml. Collection, mastery, stats, leaderboard and cosmetics now open inventories. Administrative XP is /sw xp <player> <weapon> <amount>. Granular permissions remain incomplete.

## Build and compatibility
Java 21, Maven, Paper API 1.21.4. Java 25 required for newer 26.x servers. Paper and Folia 26.3 are current stable targets, not verified runtime compatibility. `mvn clean package` produces target/SkiesWeapons-5.0.1.jar.

- [Configuration](CONFIGURATION.md)
- [Migration](MIGRATION.md)
- [Java API](API.md)
- [Testing](TESTING.md)
- [Changelog](CHANGELOG.md)

## 5.0 integrations
- Optional PlaceholderAPI 2.11.6 expansion: %skiesweapons_level_speed%, %skiesweapons_xp_speed%, %skiesweapons_cooldown_speed%, %skiesweapons_ready_speed%, and per-weapon kills, assists, deaths, activations, abilitykills and damage.
- WorldGuard 7 bridge is optional and denies guarded actions when its query fails. Installed-protection compatibility still requires runtime verification.
- Experimental Ice Bow source-water frost: explicitly enable icebow.temporary-ice.enabled after testing. It never replaces solid build blocks. A SQLite write-ahead journal restores tracked frosted ice; hard-crash testing remains outstanding.
- Shop supports paginated layouts and shop.items.<id>.required-mastery-level (default 1).
- Any matching resource pack must supply the Frostbound model IDs; the supplied cosmetic definitions are disabled by default.

## Cooldown HUD
- /cw hud auto: action bar for up to four weapons; multiple purple boss bars for larger inventories.
- /cw hud actionbar or /cw hud bossbar: force a display type. Use bossbar if another plugin overwrites the action bar.
- /cw hud off, /cw hud default, /cw hud status: disable, reset preference or view your mode.
- hud.yml controls labels, individual READY gradients, cadence and display settings. menus.yml controls the purple GUI frame and navigation; existing weapon gradients remain separate.
- Dash follows horizontal facing (yaw), including when looking straight up or down, provided the route is safe.
