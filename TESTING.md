# Test status

Build baseline 95292c8: Java 21, Maven clean package succeeded. No original tests.
Four JUnit tests passed on the intermediate build: independent canonical timers across restart, failed reservations, concurrent requests, player/weapon scoped reset.

## Required runtime matrix (UNVERIFIED)
- Paper 1.21.4 and 26.3 (#278).
- Folia 1.21.4, 26.1.2 and 26.3 (#31).
- Java 21 for 1.21.4; Java 25 for 26.x.

## Manual checklist
- Put two copies of Dash, Chain and Flame in storage, hotbar and offhand; verify unique gradient READY segments, then cast all three independently.
- Move, remove and reacquire a weapon before its timer ends; relog and restart.
- Exercise each ability with a valid and blocked target, including creative/spectator, vanished player, wall, ledge, lava, overlapping regions and cancellation.
- Run Warden multishot with an empty inventory and cooldown, and swap held item before an Ice/Explosive arrow lands.
- Test simultaneous purchases by two players; inventory drag, shift, number keys, double clicks, renamed currency and NaN prices. Test Vault registration/reload.
- Confirm kill, assist, cosmetic ownership, mastery persistence across shutdown. Compare melee and projectile damage against server events.
- Request screenshots for GUI/HUD/particles before evaluating appearance.

## Executed results (development checkpoint)
- Java 21 / Maven: clean package successful; 7 tests passed, zero failures/errors/skips (4 cooldown tests using actual SQLite and 3 pure HUD formatting tests).
- Paper 1.21.4-232 and Folia 1.21.4-6: final development JAR loaded, enabled, and reported 13 weapons; global scheduler probe executed. SQLite initialization succeeded on both.
- Bot clients on both platforms: four weapon grants succeeded; raw action-bar packets showed four READY segments. The first automation incorrectly depended on Mineflayer's high-level action bar event, so the harness was corrected to read the modern action_bar packet directly.
- Both platform smoke tests FAILED the two-cooldown assertion after synthetic sneak/use input. This is not yet verified as a client or plugin issue. No claim that live weapon combinations pass.
- Paper/Folia 26.3 and Folia 26.1.2: UNVERIFIED. Folia 26.1.2 build 8 downloaded and checksum checked but not booted. Protection plugins and Vault were not installed in runtime tests.
- Final JAR SHA-256: 07d094893a1ecaf2d499ade697bbd9551c1705a6b1de19597a2fa2b3958fce.
- Paper follow-up: direct player-input packet, equipped-slot logging and floor interaction still produced four READY segments but no countdowns. The two-cooldown assertion remains FAILED. In-game manual and event-level diagnosis required before release.

## 5.0.0 executed results (2026-12-30)
- Java 21 / Maven clean package succeeded. 12 tests, 0 failures, 0 errors, 0 skipped. New tests cover nested/thread-isolated ability source context, cleanup after exceptions, mastery threshold, XP saturation and reward window boundaries.
- Paper 1.21.4 build 232: final 5.0.0 JAR booted with PlaceholderAPI 2.11.6 installed. Smoke PASS (exit 0): four unique READY segments, Speed and Shield both activated and counted down concurrently, six menus opened (collection, mastery, stats, leaderboard, cosmetics, shop), and admin awarded 100 Speed XP. PlaceholderAPI registered skiesweapons and returned 100 for the Speed XP placeholder.
- Folia 1.21.4 build 6: final JAR booted without optional integrations. Same smoke PASS (exit 0), including two countdowns, all six menus and XP grant. This is a single-player, single-region smoke, NOT a cross-region combat test.
- Shutdown SQLite check: Paper speed activations 2 / XP 100, shield activations 2; Folia speed activations 1 / XP 100, shield activations 1. Counts reflect prior Paper diagnostic run. This proves persistence to disk after graceful shutdown, not crash durability or complete kill/assist accounting.
- Test servers ran isolated offline loopback. External Mojang and PlaceholderAPI cloud requests failed DNS; the local plugin and expansion continued. No protection plugin or Vault economy provider was installed.
- 5.0 JAR SHA-256: 1be67ad83d62e815ae52089fac0a6cf2fa43e033ec323a21278afd58bb3ced1d.
- UNVERIFIED: actual WorldGuard/anti-cheat integration, complete cross-region combat, frost restoration during abrupt process death, kill/assist attribution, reward events, cosmetic selection, shop purchase transaction/pagination clicks, resource pack visuals, Folia 26.x and Paper 26.x.
- Manual: verify every combat ability against hostile and protected targets, kill/assist stats with weapon swaps, repeat-victim XP across restart, mastery rewards/events, shop navigation/confirmation and denied purchases, ice journal after crash, Frostbound model preview/application/removal. Send screenshots of the six inventories and action bar before approving visuals.

## 5.0.1 executed results
- Java 21 Maven clean package succeeded; subsequently all 14 unit tests passed (0 failures/errors/skips). Added horizontal direction and all-13 HUD overflow tests.
- Paper and Folia 1.21.4: observed three concurrent independent cooldowns and vertical-look Dash moving horizontally in early smoke runs. The earlier Paper Dash assertion expected literal whitespace omitted by the bot text decoder; raw labelled countdown and displacement were present.
- Final 5.0.1 Folia JAR: observed Speed/Shield/Dash cooldowns, Dash at exact vertical pitch, automatic two-bossbar overflow with five weapons, explicit actionbar/bossbar mode switches, and return to auto. Collection/mastery purple frame inventory packets were observed; stats opening was observed. Container-open and container-content packets can arrive separately, so the harness now waits for the actual purple frame item.
- The first parallel final smoke had a Paper ambient slime death and Folia startup scheduling delays; these runs did not pass all assertions. Subsequent tests isolate incoming mob damage to avoid interrupting this non-combat UI suite.
- Both databases contained persisted discovered weapon IDs and cached player name after shutdown.
- Final JAR SHA-256: 01ee131e5a05d876b4b50146b2e8bd915b3aa557a3db1190e5e2d71e7046ce67.
- Full cross-region combat, all ability combinations, real WorldGuard/anti-cheat/Vault runtime integration, crash-safe frost, complete kill/assist attribution and newer server compatibility remain UNVERIFIED. No rendered in-game screenshot review has been performed.
- Paper 1.21.4-232 final recheck (same SHA above, isolated resistance effect for non-combat UI suite): SMOKE PASS, three simultaneous cooldowns, straight-up air-right-click Dash and horizontal displacement, auto and forced HUD modes, all six purple inventories and confirmation frame, Back, actual 64-diamond Flame Sword purchase (one additional sword, exactly 64 diamonds consumed), XP grant and removal of HUD when inventory cleared.
- Folia 1.21.4-6 final recheck (same SHA, isolated resistance effect): SMOKE PASS. Three independent countdowns; exact vertical pitch (90 degrees) Dash moved 4.76 horizontal blocks; automatic and manual display modes; all six purple menu inventories and purple confirmation; Back and a real 64-diamond purchase, one weapon granted and exact debit; XP grant and HUD removal on empty inventory. Earlier failed test runs are retained as described above.

## 5.0.2 — executed results
- Java 21 Maven clean package: 15 tests passed, zero failures/errors/skips.
- Initial bot run failed because a setup assertion referred to Flame before granting it; corrected test order without removing the actual post-grant assertion.
- Final same-JAR run: Paper 1.21.4-232 and Folia 1.21.4-6 both reported SMOKE PASS. Real bot air-right-click packets activated Speed, Shield, Dash, Flame, Life Stealer, Poison, Teleport and Shockwave Axe. Activation verified via independent labelled cooldowns (not every effect or damage outcome); Dash at 90 degrees moved 4.76 horizontal blocks on each server.
- Legacy auto kept nine distinct weapons on the action-bar packets; explicit bossbar mode and switching back to actionbar passed. Clearing inventory cleared the HUD. No rendered screenshots were obtained; visual clipping and interference by other HUD plugins remain unverified.
- Both platforms opened six purple menus, checked confirmation/back, and purchased one Flame Sword for precisely 64 diamonds. No plugin event stack trace observed in these runs.
- Chain with a valid player, Zeus proc/bonus damage, poison on-hit effect, bow/crossbow impact effects, cross-region PvP, real WorldGuard/anti-cheat/Vault compatibility, crash recovery and versions beyond 1.21.4 remain UNVERIFIED for this build. The tests used isolated local offline test worlds, not production servers.
- JAR SHA-256: 2d2e9ad58f9593a94a0ab3eca8a6e71aa8ceb95756bc04b9b8abdbb4a1dc6291.
