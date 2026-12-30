# Migration

1. Back up plugins/CustomWeapons and your worlds.
2. Stop the server. Keep a copy of the old JAR outside plugins.
3. Replace the old JAR with SkiesWeapons-4.0.0.jar in a disposable staging server first.
4. When plugins/SkiesWeapons does not exist, the plugin copies the old data directory at load time. Keep the old directory as a backup.
5. Existing customweapons:weapon tags and command aliases are recognised. Existing configs are loaded with bundled defaults.
6. Inspect config.yml and the new hud.yml/cosmetics.yml. No external resource pack is included.
7. Do not deploy to production until TESTING.md runtime checks are complete.
