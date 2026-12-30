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
