package me.kteq.hiddenarmor.handler;

import com.comphenix.protocol.ProtocolManager;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.kteq.hiddenarmor.util.protocol.ProtocolLibUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EquipmentDeliveryTest {
    final Player owner = mock(Player.class);
    final Player first = mock(Player.class);
    final Player second = mock(Player.class);
    final Player unrelated = mock(Player.class);
    final List<Player> online = List.of(first, second, unrelated, owner);

    @BeforeEach void setup() {
        when(owner.getTrackedBy()).thenReturn(Set.of(first, second));
        var world = mock(World.class);
        when(owner.getWorld()).thenReturn(world);
        when(world.getPlayers()).thenReturn(online);
        when(first.getWorld()).thenThrow(new AssertionError("Cross-region world lookup"));
    }

    @Test void protocolLibUsesActualTrackingWithoutInspectingDistantPlayers() {
        var manager = mock(ProtocolManager.class);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(online);
            ProtocolLibUtil.broadcastPlayerPacket(manager, null, owner);
            verify(manager).sendServerPacket(first, null);
            verify(manager).sendServerPacket(second, null);
            verifyNoMoreInteractions(manager);
            verifyNoInteractions(unrelated, first, second);
        }
    }

    @Test void packetEventsRefreshSendsOnlyWornSlotsToEachTracker() {
        var api = mock(PacketEventsAPI.class);
        var players = mock(PlayerManager.class);
        when(api.getPlayerManager()).thenReturn(players);
        var inventory = mock(PlayerInventory.class);
        var item = mock(ItemStack.class);
        when(inventory.getHelmet()).thenReturn(item);
        when(inventory.getChestplate()).thenReturn(item);
        when(inventory.getLeggings()).thenReturn(item);
        when(inventory.getBoots()).thenReturn(item);
        when(owner.getInventory()).thenReturn(inventory);
        var packets = new ArrayList<List<EquipmentSlot>>();
        try (var events = mockStatic(PacketEvents.class);
             var conversion = mockStatic(SpigotConversionUtil.class);
             var self = mockConstruction(WrapperPlayServerSetSlot.class);
             var others = mockConstruction(WrapperPlayServerEntityEquipment.class, (packet, args) -> {
                 var equipment = (List<Equipment>) args.arguments().get(1);
                 packets.add(equipment.stream().map(Equipment::getSlot).toList());
             })) {
            events.when(PacketEvents::getAPI).thenReturn(api);
            new PacketEventsArmorUpdateHandler().updatePlayer(owner);
            verify(players, never()).sendPacket(eq(unrelated), any(WrapperPlayServerEntityEquipment.class));
            verify(players).sendPacket(eq(first), any(WrapperPlayServerEntityEquipment.class));
            verify(players).sendPacket(eq(second), any(WrapperPlayServerEntityEquipment.class));
            verify(players, times(4)).sendPacket(eq(owner), any(WrapperPlayServerSetSlot.class));
            verify(inventory, never()).getItemInMainHand();
            verify(inventory, never()).getItemInOffHand();
            var worn = List.of(EquipmentSlot.HELMET, EquipmentSlot.CHEST_PLATE,
                    EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS);
            assertEquals(List.of(worn, worn), packets);
        }
    }
}
