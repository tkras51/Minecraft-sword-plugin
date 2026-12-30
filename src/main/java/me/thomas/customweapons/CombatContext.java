package me.thomas.customweapons;

import org.bukkit.event.entity.EntityDamageByEntityEvent;
import java.util.*;

/** Scoped attribution for synchronous Bukkit damage events, independent of held item. */
final class CombatContext {
    record Source(UUID player, WeaponType weapon) {}
    private static final ThreadLocal<Source> active = new ThreadLocal<>();
    private static final Map<EntityDamageByEntityEvent, Source> enhanced = Collections.synchronizedMap(new WeakHashMap<>());
    private CombatContext() {}
    static void mark(EntityDamageByEntityEvent event, Source source) { enhanced.put(event, source); }
    static Source source(EntityDamageByEntityEvent event) {
        Source explicit = active.get();
        return explicit != null ? explicit : enhanced.remove(event);
    }
    static void run(Source source, Runnable damage) {
        Source previous = active.get();
        active.set(source);
        try { damage.run(); }
        finally { if (previous == null) active.remove(); else active.set(previous); }
    }
}
