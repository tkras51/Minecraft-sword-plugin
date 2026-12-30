# SkiesWeapons API (development)

Register a Bukkit ServicesManager consumer of `me.thomas.customweapons.SkiesWeaponsApi`.

```java
var registration = Bukkit.getServicesManager().getRegistration(SkiesWeaponsApi.class);
if (registration != null) {
    var api = registration.getProvider();
    api.grant(player, "dash");
    long remainingMs = api.remaining(player.getUniqueId(), "dash");
    int level = api.mastery(player.getUniqueId(), "dash");
    api.awardXp(player.getUniqueId(), "dash", 20);
    api.hudEnabled(player, true);
}
```
Public getters: weapons, identify, create, grant, remaining, reset, stats, mastery, awardXp, ownsCosmetic, applyCosmetic, removeCosmetic, hudEnabled.
Call item inspection/creation and cosmetic apply/remove on the owning entity thread. Grant and HUD methods schedule appropriately. Cached UUID queries do not issue SQL.
Custom events, external region service, purchase overrides and PlaceholderAPI remain outstanding.
