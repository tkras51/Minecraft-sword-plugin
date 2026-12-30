package me.thomas.customweapons;

import java.util.List;
import java.util.UUID;

final class MasteryRules {
    private MasteryRules(){}
    static String pair(UUID attacker,UUID victim){return attacker+"/"+victim;}
    static boolean eligible(Long last,long now,long interval){return last==null||now>=last&&now-last>=Math.max(0,interval);}
    static long addXp(long xp,long amount){return Math.min(Long.MAX_VALUE-amount,xp)+amount;}
    static int level(long xp,List<Integer> levels){
        if(levels.isEmpty())levels=List.of(0,100,250,500,1000,1750,2750,4000,6000,10000);
        int level=1;
        for(int i=1;i<levels.size();i++){if(xp>=levels.get(i))level=i+1;else break;}
        return level;
    }
}
