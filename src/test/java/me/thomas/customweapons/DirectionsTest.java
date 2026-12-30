package me.thomas.customweapons;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DirectionsTest {
    @Test void cardinalDirectionsAreUnitHorizontalEvenAtVerticalPitch(){
        for(float yaw:new float[]{0,90,180,270,359,-90}){
            var v=Directions.horizontal(yaw);
            assertEquals(1,v.length(),1e-10);
            assertEquals(0,v.getY(),0);
        }
        assertEquals(1,Directions.horizontal(0).getZ(),1e-10);
        assertEquals(-1,Directions.horizontal(90).getX(),1e-10);
    }
}
