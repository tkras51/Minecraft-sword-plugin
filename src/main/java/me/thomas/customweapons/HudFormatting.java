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
    static String join(List<String> entries,String separator,String compactSeparator){
        return String.join(entries.size()>8?compactSeparator:separator,entries);
    }
}
