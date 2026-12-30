package me.thomas.customweapons;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class MasteryRulesTest {
    @Test void pairIsIndependentOfWeaponAndDirectional(){
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        assertEquals(MasteryRules.pair(a,b),MasteryRules.pair(a,b));
        assertNotEquals(MasteryRules.pair(a,b),MasteryRules.pair(c,b));
        assertNotEquals(MasteryRules.pair(a,b),MasteryRules.pair(b,a));
    }
    @Test void rewardIntervalDoesNotSlideAndRejectsClockRollback(){
        assertTrue(MasteryRules.eligible(null,1000,180));
        assertFalse(MasteryRules.eligible(1000L,1179,180));
        assertTrue(MasteryRules.eligible(1000L,1180,180));
        assertFalse(MasteryRules.eligible(1000L,999,180));
    }
    @Test void masteryThresholdAndSaturation(){
        assertEquals(1,MasteryRules.level(99,List.of(0,100,250)));
        assertEquals(2,MasteryRules.level(100,List.of(0,100,250)));
        assertEquals(3,MasteryRules.level(250,List.of(0,100,250)));
        assertEquals(Long.MAX_VALUE,MasteryRules.addXp(Long.MAX_VALUE-3,50));
    }
}
