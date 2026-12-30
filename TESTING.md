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
