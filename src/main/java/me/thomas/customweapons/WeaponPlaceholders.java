package me.thomas.customweapons;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import java.util.Locale;

/** Reads cached UUID values only; does not access inventories or load offline player data. */
final class WeaponPlaceholders extends PlaceholderExpansion {
    private final CustomWeapons plugin;
    private WeaponPlaceholders(CustomWeapons plugin){this.plugin=plugin;}
    static Runnable install(CustomWeapons plugin){
        var expansion=new WeaponPlaceholders(plugin);
        if(!expansion.register()){plugin.getLogger().warning("PlaceholderAPI rejected skiesweapons expansion");return ()->{};}
        return expansion::unregister;
    }
    @Override public String getIdentifier(){return "skiesweapons";}
    @Override public String getAuthor(){return "Thomas";}
    @Override public String getVersion(){return plugin.getPluginMeta().getVersion();}
    @Override public boolean persist(){return true;}
    @Override public String onRequest(OfflinePlayer player,String input){
        if(player==null)return null;
        String[] parts=input.toLowerCase(Locale.ROOT).split("_",2);
        if(parts.length!=2)return null;
        WeaponType type=WeaponType.byId(parts[1]);if(type==null)return null;
        var id=player.getUniqueId();var stats=plugin.progression().stats(id,type.id());
        return switch(parts[0]){
            case "kills" -> Long.toString(stats.kills());
            case "assists" -> Long.toString(stats.assists());
            case "deaths" -> Long.toString(stats.deaths());
            case "xp" -> Long.toString(stats.xp());
            case "level" -> Integer.toString(plugin.progression().level(id,type.id()));
            case "activations" -> Long.toString(stats.activations());
            case "abilitykills" -> Long.toString(stats.abilityKills());
            case "damage" -> String.format(Locale.ROOT,"%.1f",stats.damage());
            case "cooldown" -> Long.toString((plugin.cooldowns().remaining(id,type.id())+999)/1000);
            case "ready" -> plugin.cooldowns().remaining(id,type.id())==0?"READY":"COOLDOWN";
            default -> null;
        };
    }
}
