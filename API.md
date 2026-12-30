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

## 5.0 event
MasteryLevelUpEvent (me.thomas.customweapons.event) is dispatched on the global scheduler with player UUID, canonical weapon ID, previous and new level. A level jump emits one event encompassing the jump; rewards for intermediate configured levels are granted before it. Consumers must schedule any entity access on that entity's scheduler on Folia.

SkiesCore can obtain the existing SkiesWeaponsApi Bukkit service. No SkiesCore source repository was found under the linked owner's account, so the actual consumer integration is UNVERIFIED.
