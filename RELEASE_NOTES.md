# SkiesWeapons 5.0.2

The cooldown HUD uses Minecraft's vanilla above-hotbar action bar in default and legacy auto modes, with no automatic bossbar overflow. Explicit bossbar or off preferences remain supported: use `/cw hud actionbar` to force the above-hotbar HUD.

Sneak-right-click accepts current input as well as the Bukkit sneaking state. Dash validates travel through clear air, teleport must land safely, and common blocked activations explain why in chat without replacing the HUD. Region and permission restrictions remain in force.

See TESTING.md for executed results and outstanding checks. Test with your actual server's protections and other HUD plugins before deploying widely. Back up plugin data, remove the previous JAR, install the new one and restart.
