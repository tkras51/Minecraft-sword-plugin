# Progress (2026-12-30)

## Baseline
- [x] Inspect repository, existing configs, workflows and source. No existing test suite.
- [x] Confirm static defects: quit clears cooldown; nested HashMap; chain consumes before target and accepts unsafe ground; arrow impact checks held item; ice permanent; unattributed secondary damage; Zeus separate damage and no cooldown; Warden area effect/cancel on cooldown; shared shop, stale economy, unsafe price/config edits.
- [x] Baseline Maven clean package successful (Java 21; no tests).
- [x] Rebrand and migration (runtime validation pending)
- [ ] Independent cooldowns and persistent HUD (phase 21)
- [ ] Six new ability weapons and seven existing weapon fixes
- [ ] Central protection, integration and effects
- [ ] Shop and command/UI improvements
- [ ] SQLite persistence, stats, mastery and cosmetics
- [ ] API, PlaceholderAPI, tests, documentation and release validation

## Development checkpoint
- Rebrand and legacy tag/folder migration implemented, runtime migration unverified.
- Independent cooldowns and HUD implemented. Four cooldown tests passed. HUD rendering/inventory integration unverified, configurable formatting and reconciliation partial. Cooldowns use periodic SQLite snapshots; a hard crash can lose the last seconds of updates.
- Registry contains 13 weapons; all have initial ability paths. Combat behaviour unverified. Remaining: movement protection for Dash, cross-region effects, full configurable protection and anti-cheat, projectile lifetime, temporary ice restoration, complete damage attribution and tuning.
- Per-player shop, explicit left-click confirmation, finite price, plain currency, fresh Vault lookup and disk-loaded price edits implemented. Live runtime verification pending; pagination and progression gating outstanding.
- Initial SQLite statistics and cosmetic ownership implemented. Full progression/anti-farm/ability attribution, pending ice, equipped preferences, GUI and extensive migrations outstanding.
- Initial Java service API and cosmetic model application/removal implemented. Full events, region integration, PlaceholderAPI and command coverage outstanding.
- No runtime server tests or visual screenshots yet.

## Verified checkpoint
- [x] Clean package with Java 21, seven automated tests passing.
- [x] Final build booted and scheduler probe succeeded on Paper 1.21.4-232 and Folia 1.21.4-6.
- [x] Bot grants and multi-weapon READY segments observed on both.
- [ ] Runtime independent activation: bot smoke failed the two-countdown assertion on both, under investigation.
- [ ] Latest server runtime matrix, protection/economy integrations and complete end-to-end test coverage.
- [ ] Full release readiness. Do not merge or deploy to production until remaining requirements and smoke tests pass.

## 5.0 development checkpoint
- [x] Version bumped to 5.0.0 on dedicated branch; existing IDs and data retained.
- [x] Reproduced failed live input: event diagnostic showed correct weapons/permission but server saw sneaking=false.
- [x] Paper diagnostic rerun with legacy crouch packet: server saw sneaking=true, Speed + Shield activated and simultaneously counted down. No gameplay trigger weakened.
- [x] Added explicit secondary ability source, Zeus attribution and per-attacker repeat-victim mastery reward records.
- [x] Implemented collection/mastery/stats/leaderboard/cosmetic inventories, shop pagination and mastery requirement, PlaceholderAPI expansion, mastery level event and XP command.
- [x] Implemented experimental journaled source-water frost and WorldGuard flag bridge; disabled frost by default.
- [x] Java 21 clean package, 12 tests passed (including new attribution context and mastery rule regression tests).
- [ ] Full live kill/assist, all combinations, genuine cross-region Folia combat, crash-safe ice, protection/Vault/anti-cheat verification.
- [ ] Full ownership ledger, persistent cosmetic selection, matching Frostbound pack, full SkiesCore consumer, permission expansion, screenshot review and production release.
- [x] Final 5.0.0 JAR: Paper 1.21.4-232 and Folia 1.21.4-6 smoke both PASS (Speed + Shield concurrent cooldowns, all six inventory opens, admin XP command).
- [x] PlaceholderAPI 2.11.6 registered on Paper and returned 100 Speed XP; both databases contained XP and activation rows after shutdown.
- [ ] GUI clicks and looks, actual reward dispatch, full stats persistence, and all remaining integrations still require validation.

## 5.0.1
- [x] Fixed horizontal yaw for Dash/Chain and expanded movement hazard checks.
- [x] HUD mode command, labels, bossbar overflow fallback, persistent per-player selection, safer task registration, packaged fallback defaults and inventory scan.
- [x] Purple shared menu frame, titles, navigational controls and purchase confirmation, mastery progress bars.
- [x] Per-weapon world and target rules, Warden tick-level shot deduplication, Zeus accepted-damage cooldown, cooldown chat suppression.
- [x] Persisted discovered weapons and player names, streak reset, assist eligibility and master level-up notification.
- [x] Java 21 Maven clean package passed 13 unit tests; follow-up grouped HUD test gives 14 passing tests.
- [ ] Full combat, real cross-region combat, third-party protection, anti-cheat, Vault and hard-crash tests; screenshot review.
- [x] Paper 1.21.4 full 5.0.1 UI smoke passed, including sky-dash, three simultaneous cooldowns, display switching, all purple menus, item-currency purchase and HUD removal.
- [x] Folia 1.21.4 full 5.0.1 UI smoke passed, including vertical Dash, three timers, mode switching, all six purple menus, confirmed purchase and HUD removal. Single-player only.

## 5.0.2
- Implemented actionbar-only automatic HUD, crouch input handling, movement validation and blocked-ability feedback.
- Added regression coverage for HUD mode and expanded bot air-click ability checks. Runtime results to be recorded in TESTING.md.
- Final 5.0.2 unit tests: 15/15. Paper and Folia 1.21.4 bot smoke both passed including eight active ability triggers and nine-weapon actionbar, six menus and purchase; see TESTING.md for unverified combat and integrations.
