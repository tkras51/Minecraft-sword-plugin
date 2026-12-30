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
