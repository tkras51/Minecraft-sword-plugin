package me.thomas.customweapons;

import java.util.*;
import java.util.function.Function;

/** Pure HUD helpers shared by tests and the player scheduler. */
final class HudFormatting {
    private HudFormatting(){}
    static <T> List<T> inventoryOrder(Iterable<T> slots,boolean fixed,Comparator<T> comparator){
        LinkedHashSet<T> unique=new LinkedHashSet<>();
        for(T slot:slots)if(slot!=null)unique.add(slot);
        return fixed?unique.stream().sorted(comparator).toList():List.copyOf(unique);
    }
    static String seconds(long milliseconds,int decimals){
        int precision=Math.max(0,Math.min(2,decimals));
        double factor=Math.pow(10,precision);
        return String.format(Locale.ROOT,"%."+precision+"f",Math.ceil(Math.max(0,milliseconds)*factor/1000)/factor);
    }
    static String label(WeaponType type){return switch(type){
        case FLAME->"Flame";case ZEUS->"Zeus";case CHAIN->"Chain";case LIFESTEAL->"Life";case AXE->"Axe";
        case WARDEN->"Warden";case ICEBOW->"Ice";case DASH->"Dash";case POISON->"Poison";case TELEPORT->"Blink";
        case SHIELD->"Shield";case SPEED->"Speed";case EXPLOSIVEBOW->"Blast";
    };}
    static <T> List<List<T>> groups(List<T> entries,int maximum){
        int size=Math.max(1,maximum);List<List<T>> groups=new ArrayList<>();
        for(int i=0;i<entries.size();i+=size)groups.add(List.copyOf(entries.subList(i,Math.min(i+size,entries.size()))));
        return List.copyOf(groups);
    }
    static boolean usesBossBar(String mode){return "bossbar".equalsIgnoreCase(mode);}
    static String join(List<String> entries,String separator,String compactSeparator){
        return String.join(entries.size()>4?compactSeparator:separator,entries);
    }
}
