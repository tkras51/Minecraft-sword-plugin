package me.thomas.customweapons;

import org.bukkit.util.Vector;

/** Minecraft yaw, independent of pitch, for horizontal mobility abilities. */
final class Directions {
    private Directions(){}
    static Vector horizontal(float yaw){
        double radians=Math.toRadians(yaw);
        return new Vector(-Math.sin(radians),0,Math.cos(radians));
    }
}
