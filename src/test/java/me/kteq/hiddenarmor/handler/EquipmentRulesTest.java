package me.kteq.hiddenarmor.handler;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EquipmentRulesTest {
    final Player player = mock(Player.class);

    @Test void bothAdaptersApplyTheSameMaterialRulesAcrossConfigCombinations() {
        var config = new YamlConfiguration();
        for (int mask = 0; mask < 32; mask++) {
            boolean leather = (mask & 1) != 0;
            boolean turtle = (mask & 2) != 0;
            boolean elytra = (mask & 4) != 0;
            boolean gliding = (mask & 8) != 0;
            boolean invisible = (mask & 16) != 0;
            config.set("ignore.leather-armor", leather);
            config.set("ignore.turtle-helmet", turtle);
            config.set("ignore.elytra", elytra);
            when(player.isGliding()).thenReturn(gliding);
            when(player.isInvisible()).thenReturn(invisible);
            var rules = new EquipmentRules(config);
            for (String piece : List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")) {
                assertTrue(rules.shouldHide("DIAMOND_" + piece, player));
                assertEquals(!leather, rules.shouldHide("LEATHER_" + piece, player));
                assertEquals(!leather, rules.shouldHide("leather_" + piece.toLowerCase(Locale.ROOT), player));
            }
            assertEquals(!turtle, rules.shouldHide("turtle_helmet", player));
            assertEquals(!turtle, rules.shouldHide("TURTLE_HELMET", player));
            assertEquals(!elytra && (!gliding || invisible), rules.shouldHide("elytra", player));
            assertEquals(!elytra && (!gliding || invisible), rules.shouldHide("ELYTRA", player));
            assertFalse(rules.shouldHide("diamond_sword", player));
            assertFalse(rules.shouldHide("air", player));
        }
    }
}
