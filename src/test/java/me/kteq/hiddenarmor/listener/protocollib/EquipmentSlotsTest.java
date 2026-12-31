package me.kteq.hiddenarmor.listener.protocollib;

import com.comphenix.protocol.wrappers.EnumWrappers.ItemSlot;
import me.kteq.hiddenarmor.util.protocol.ProtocolLibUtil;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class EquipmentSlotsTest {
    @Test void onlyTheFourWornSlotsCanBeHidden() {
        var expected = EnumSet.of(ItemSlot.HEAD, ItemSlot.CHEST, ItemSlot.LEGS, ItemSlot.FEET);
        for (var slot : ItemSlot.values()) {
            assertEquals(expected.contains(slot), ProtocolLibUtil.isWornSlot(slot), slot.name());
        }
        assertFalse(ProtocolLibUtil.isWornSlot(null));
    }
}
