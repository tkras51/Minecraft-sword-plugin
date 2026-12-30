# SkiesWeapons 4.0 decisions

- Source baseline: 95292c8 (all 17 tracked files inspected; source tree matches GitHub).
- Keep package and canonical legacy weapon tag customweapons:weapon. Read the new namespace as a fallback.
- Migrate data by copying the old folder only when the new folder does not exist. Keep the original as a backup.
- Phase 21 supersedes shared cooldowns and held-only HUD. Key by UUID and canonical weapon ID. No mandatory shared cooldown.
- Compile against Paper 1.21.4 with Java 21. Latest stable downloads checked 2026-12-30: Paper 26.3 build 278, Folia 26.3 build 31; 26.4.1 Paper experimental. Java 25 for 26.x. Target verification on 1.21.4 and 26.3, also Folia 26.1.2. No new runtime compatibility claim before testing.
- Work on an isolated development branch; no public release.
- Frost is visual-only until protected temporary block restoration is complete. Avoid creating permanent ice in a protected arena.
- Initial combat effects only run with both entities owned by the current region; cross-region operation needs dedicated runtime verification.
- Cooldown snapshots use atomic replacement as an intermediate persistence implementation. Until migration to SQLite, shutdown flush is tested but abrupt process failure can lose the most recent snapshot.
- Cosmetic examples are disabled until models are supplied by the server resource pack.
- Cooldowns now use a dedicated SQLite database with asynchronous transactional snapshots and migration of intermediate properties data. Abrupt process failure may still lose the unsaved interval.

## 5.0 development
- Continue on a dedicated branch from the 4.0 checkpoint; keep the SkiesWeapons plugin identity, canonical IDs, and database schemas backward compatible.
- Diagnose real right-click activation before making claims about live ability combinations.
