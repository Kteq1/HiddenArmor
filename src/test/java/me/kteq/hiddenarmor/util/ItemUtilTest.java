package me.kteq.hiddenarmor.util;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ItemUtilTest {
    @Test void onlyFourSlotsChangeAndOriginalRemainsIntact() {
        List<Integer> incoming = IntStream.range(0, 46).boxed().toList();
        var result = ItemUtil.replaceArmor(incoming, i -> -i);
        for (int i = 0; i < incoming.size(); i++) {
            assertEquals(i, incoming.get(i));
            assertEquals(i >= 5 && i <= 8 ? -i : i, result.get(i));
        }
    }

    @Test void shortNullAndUnchangedListsAreSafeAndRequireNoCopy() {
        for (int length = 0; length < 9; length++) {
            List<Integer> incoming = IntStream.range(0, length).boxed().toList();
            assertSame(incoming, ItemUtil.replaceArmor(incoming, i -> fail()));
        }
        assertNull(ItemUtil.replaceArmor(null, i -> fail()));
        var empty = Arrays.asList(new Object[46]);
        assertSame(empty, ItemUtil.replaceArmor(empty, i -> fail()));
        List<Integer> unchanged = IntStream.range(0, 46).boxed().toList();
        assertSame(unchanged, ItemUtil.replaceArmor(unchanged, i -> i));
    }
}
