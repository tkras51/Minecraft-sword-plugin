# SkiesWeapons 4.0 development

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
Current forms: list, shop, reload, setprice, stats, mastery, collection, leaderboard, give, cooldown check/reset, cosmetic grant/revoke/apply/remove, cosmetics and legacy weapon ID grants. The legacy permissions remain in plugin.yml. Granular new permissions and GUI coverage remain incomplete.

## Build and compatibility
Java 21, Maven, Paper API 1.21.4. Java 25 required for newer 26.x servers. Paper and Folia 26.3 are current stable targets, not verified runtime compatibility. `mvn clean package` produces target/SkiesWeapons-4.0.0.jar.

- [Configuration](CONFIGURATION.md)
- [Migration](MIGRATION.md)
- [Java API](API.md)
- [Testing](TESTING.md)
- [Changelog](CHANGELOG.md)
