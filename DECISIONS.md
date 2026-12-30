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
- Progression rewards use an independent attacker/victim pair across all weapon IDs and persist the last awarded timestamp. Statistics still count repeat kills; only XP is suppressed. Periodic writes can lose a short window during hard crashes.
- GUI layouts use server-side inventories; cosmetic preview items have weapon identity removed. Collection currently shows shop purchase history, not a complete ownership ledger.
- Keep temporary ice opt-in and source-water-only until hard crash and protection integration tests pass. Journal writes are synchronous and limited to nine candidate blocks per shot; this is a conservative experimental implementation, not yet a performance-tested production solution.
- Use official WorldGuard region query shape and optional PlaceholderAPI expansion. Do not introduce blanket anti-cheat bypasses. Cross-region combat remains fail-closed until a safe and tested handoff is implemented.
- Frostbound model IDs remain disabled without a matching pack; no visual quality claims without user screenshots.

## 5.0.1 reliability and interface patch
- Dash and Chain derive horizontal motion from yaw regardless of pitch. Dash still requires a safe path; it cannot be used to phase through terrain.
- Default cooldown HUD mode is auto: compact named action-bar segments for four or fewer weapons, stacked purple boss bars for larger inventories. Users can persist a preferred mode via /cw hud; separate mode avoids other plugins' action-bar conflicts. Existing ready gradients and item gradients remain intact.
- Shared menus.yml purple palette applies to all inventories; explicit non-default shop filler/title overrides are preserved. Shop price, currency, IDs and progression data are not reset. GUI layouts use vanilla materials only.
- No SkiesCore soft dependency: integration remains through the public API. Configurable target and world filters default to existing safe behaviour; distinct Folia regions still fail closed.
- Discovery is recorded as observed inventory possession, purchases or activations; it is not an ownership entitlement. Cosmetic selection is stored on the item itself.

## 5.0.2 — HUD and activation
- The vanilla action bar is the above-hotbar display; legacy auto never switches to boss bars, regardless of inventory count. Explicit bossbar preference remains supported. Vanilla clients have one action-bar line, so narrow displays can clip long configurations. Do not claim screenshot aesthetics or compatibility with plugins continuously writing competing action bars.
- Accept current crouch input as well as the Bukkit sneaking state; continue respecting explicit double-DENY block interactions and protection checks. Denials are throttled in chat rather than overwriting the cooldown HUD.
- Dash validates clear travel rather than requiring solid ground at each sample; teleport still requires a safe landing and clear path. Do not weaken protection to make abilities activate.
