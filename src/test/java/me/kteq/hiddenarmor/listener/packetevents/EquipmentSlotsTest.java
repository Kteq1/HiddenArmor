package me.kteq.hiddenarmor.listener.packetevents;

import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class EquipmentSlotsTest {
    @Test void onlyTheFourWornSlotsCanBeHidden() {
        var expected = EnumSet.of(EquipmentSlot.HELMET, EquipmentSlot.CHEST_PLATE, EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS);
        for (var slot : EquipmentSlot.values()) {
            assertEquals(expected.contains(slot), EntityEquipmentPacketListener.armorSlot(slot), slot.name());
        }
        assertFalse(EntityEquipmentPacketListener.armorSlot(null));
    }
}
