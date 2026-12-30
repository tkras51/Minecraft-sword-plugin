# 5.0.1 development
- Fixed vertical-pitch Dash and Chain direction.
- Named cooldown segments, persisted display mode, automatic multi-bossbar overflow and safer session tracking.
- Shared configurable purple menu palette, mastery progress, persistent weapon discovery and cached leaderboard names.
- Per-weapon target/world filters, Warden same-tick shot deduplication, Zeus cooldown finalization, streak/assist improvements.
- Removed server-specific soft dependency; preserved all canonical weapon IDs and gradients.
- 13 unit tests passing; see TESTING.md for live outcomes.

# 5.0.0 development
- Corrected diagnostic client's crouch protocol; first Paper live Speed + Shield cooldown combination passed.
- Explicit source context for secondary damage and Zeus bonus; independent per-attacker repeat-victim XP windows persisted in SQLite.
- Mastery level-up event, configurable cosmetic rewards and administrative XP grant.
- Collection, mastery, statistics, leaderboards and cosmetic preview/apply/remove inventories.
- Paginated shop with affordability and mastery gating; optional PlaceholderAPI expansion.
- Experimental source-water-only temporary ice journal, optional WorldGuard flag queries and protection event checks.
- Twelve JUnit tests pass. This is a development checkpoint, not a finished production release.

# 4.0.0 development
- SkiesWeapons rebrand with legacy command and item identity.
- Independent cooldown persistence and inventory-wide gradient HUD.
- Registry and initial implementation for Dash, Poison, Teleport, Shield, Speed, Explosive Bow.
- Per-viewer shop confirmation, finite prices, plain currency, runtime Vault lookup.
- Initial combat safety checks and visual-only frost.
- Cached SQLite progression and cosmetic ownership, preliminary Java service API.
- Four automated cooldown regression tests.
- Not a finished release; see PROGRESS.md and TESTING.md.

## 5.0.2
- Keep cooldown HUD above hotbar in actionbar/legacy auto mode at every inventory size; boss bars opt-in.
- Accept current sneak input when activating custom weapons; provide throttled explanations for protection, permission and obstructed movement.
- Dash can travel through clear air; teleport keeps safe-landing and clear-path checks.
- Fix Zeus bypass activation accounting and poison permission recheck.
