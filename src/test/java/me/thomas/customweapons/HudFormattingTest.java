package me.thomas.customweapons;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class HudFormattingTest {
    @Test void allInventorySlotsPreserveFirstAppearanceAndDeduplicate(){
        List<String> slots=new ArrayList<>(Collections.nCopies(37,null));
        slots.set(1,"dash");slots.set(4,"dash");slots.set(10,"chain");slots.set(30,"flame");slots.set(36,"shield");
        assertEquals(List.of("dash","chain","flame","shield"),HudFormatting.inventoryOrder(slots,false,Comparator.naturalOrder()));
        assertEquals(List.of("chain","dash","flame","shield"),HudFormatting.inventoryOrder(slots,true,Comparator.naturalOrder()));
        slots.set(1,null);slots.set(4,null);
        assertEquals(List.of("chain","flame","shield"),HudFormatting.inventoryOrder(slots,false,Comparator.naturalOrder()));
    }
    @Test void noPrematureZeroAndPrecision(){
        assertEquals("1",HudFormatting.seconds(1,0));assertEquals("0",HudFormatting.seconds(0,0));assertEquals("8.4",HudFormatting.seconds(8310,1));assertEquals("12",HudFormatting.seconds(11001,0));
    }
    @Test void overflowGroupingNeverDiscardsAnyWeapon(){
        List<WeaponType> weapons=List.of(WeaponType.values());
        var groups=HudFormatting.groups(weapons,4);
        assertEquals(List.of(4,4,4,1),groups.stream().map(List::size).toList());
        assertEquals(weapons,groups.stream().flatMap(Collection::stream).toList());
        assertEquals(13,new HashSet<>(weapons.stream().map(HudFormatting::label).toList()).size());
    }
    @Test void autoNeverMovesHudToBossBar(){
        assertFalse(HudFormatting.usesBossBar("auto"));
        assertFalse(HudFormatting.usesBossBar("actionbar"));
        assertTrue(HudFormatting.usesBossBar("bossbar"));
    }
    @Test void compactModeRetainsAllThirteenSegments(){
        List<String> states=Collections.nCopies(13,"READY");
        assertEquals(13,HudFormatting.join(states," | ","|").split("\\|").length);
    }
}
