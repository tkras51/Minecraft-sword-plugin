package me.thomas.customweapons.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import java.util.UUID;

/** Fired on the global scheduler after the cached mastery level increases. */
public final class MasteryLevelUpEvent extends Event {
    private static final HandlerList HANDLERS=new HandlerList();
    private final UUID player;
    private final String weapon;
    private final int oldLevel,newLevel;
    public MasteryLevelUpEvent(UUID player,String weapon,int oldLevel,int newLevel){
        this.player=player;this.weapon=weapon;this.oldLevel=oldLevel;this.newLevel=newLevel;
    }
    public UUID getPlayerId(){return player;}
    public String getWeaponId(){return weapon;}
    public int getOldLevel(){return oldLevel;}
    public int getNewLevel(){return newLevel;}
    @Override public HandlerList getHandlers(){return HANDLERS;}
    public static HandlerList getHandlerList(){return HANDLERS;}
}
