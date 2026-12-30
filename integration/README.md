# Phase 21 bot smoke

Use an **isolated loopback-only staging server** with SkiesWeapons loaded. The script expects an offline-mode test profile named SkiesTester, operator access via the test server console, and a flat world. Never enable offline mode on your public server.

Install the dependencies in this directory with npm install. Run:

```bash
node phase21-smoke.js 25576
```

The script grants four distinct weapons, checks inventory and action-bar packets, then attempts Speed and Shield activation and checks for independent countdowns. It reads the 1.21.4 action_bar NBT packet directly because the Mineflayer high-level chat API does not expose it consistently.
