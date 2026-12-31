package me.kteq.hiddenarmor.util.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PacketIndexMapperTest {
    @Test void setSlotUsesTheTwoIntegerLayoutThrough1170() {
        for (String version : List.of("1.16", "1.16.4", "1.16.5", "1.17", "1.17.0")) {
            checkSlot(version, new int[]{0, 7});
        }
    }

    @Test void newerSetSlotPacketsKeepTheInventoryStateId() {
        for (String version : List.of("1.17.1", "1.18", "1.21.11", "26.1")) {
            checkSlot(version, new int[]{0, 1234, 7});
        }
    }

    private static void checkSlot(String version, int[] fields) {
        var mapper = new PacketIndexMapper(version);
        assertEquals(0, fields[mapper.get(PacketFields.SET_SLOT_$WINDOW_ID)], version);
        int slot = mapper.get(PacketFields.SET_SLOT_$SLOT_NUMBER);
        assertEquals(fields.length - 1, slot, version);
        assertEquals(7, fields[slot], version);
        fields[slot] = 5;
        if (fields.length == 3) assertEquals(1234, fields[1], version);
    }
}
