# SkiesWeapons 4.0 decisions

- Source baseline: 95292c8 (all 17 tracked files inspected; source tree matches GitHub).
- Keep package and canonical legacy weapon tag customweapons:weapon. Read the new namespace as a fallback.
- Migrate data by copying the old folder only when the new folder does not exist. Keep the original as a backup.
- Phase 21 supersedes shared cooldowns and held-only HUD. Key by UUID and canonical weapon ID. No mandatory shared cooldown.
- Compile against Paper 1.21.4 with Java 21. Latest stable downloads checked 2026-12-30: Paper 26.3 build 278, Folia 26.3 build 31; 26.4.1 Paper experimental. Java 25 for 26.x. Target verification on 1.21.4 and 26.3, also Folia 26.1.2. No new runtime compatibility claim before testing.
- Work on an isolated development branch; no public release.
