package me.kteq.hiddenarmor.util.protocol;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class EquipmentViewersTest {
    @Test void legacyBukkitSkipsTheWearerAndPlayersWhoCannotSeeThem() {
        var owner = mock(Player.class);
        var viewer = mock(Player.class);
        var unrelated = mock(Player.class);
        var world = mock(World.class);
        when(owner.getWorld()).thenReturn(world);
        when(world.getPlayers()).thenReturn(List.of(owner, viewer, unrelated));
        when(viewer.canSee(owner)).thenReturn(true);
        var sent = new ArrayList<Player>();
        EquipmentViewers.legacy(owner, sent::add);
        assertEquals(List.of(viewer), sent);
    }
}
