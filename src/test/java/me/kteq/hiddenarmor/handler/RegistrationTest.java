package me.kteq.hiddenarmor.handler;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import me.kteq.hiddenarmor.HiddenArmor;
import org.bukkit.Server;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegistrationTest {
    final HiddenArmor plugin = mock(HiddenArmor.class);

    @Test void packetEventsClosesTheExactHandlesOnlyOnce() {
        try (var packets = mockStatic(PacketEvents.class)) {
            var api = mock(PacketEventsAPI.class);
            var events = mock(EventManager.class);
            packets.when(PacketEvents::getAPI).thenReturn(api);
            when(api.getEventManager()).thenReturn(events);
            var first = mock(PacketListenerCommon.class);
            var second = mock(PacketListenerCommon.class);
            var third = mock(PacketListenerCommon.class);
            when(events.registerListener(any(PacketListener.class), eq(PacketListenerPriority.NORMAL)))
                    .thenReturn(first, second, third);
            var handler = new PacketEventsHandler(plugin);
            assertNotNull(handler.getArmorUpdater());
            handler.init();
            handler.init();
            handler.close();
            handler.close();
            verify(events, times(3)).registerListener(any(PacketListener.class), eq(PacketListenerPriority.NORMAL));
            verify(events).unregisterListeners(first, second, third);
            verify(events, never()).unregisterAllListeners();
        }
    }

    @Test void partialPacketEventsStartupStillReleasesEarlierRegistrations() {
        try (var packets = mockStatic(PacketEvents.class)) {
            var api = mock(PacketEventsAPI.class);
            var events = mock(EventManager.class);
            packets.when(PacketEvents::getAPI).thenReturn(api);
            when(api.getEventManager()).thenReturn(events);
            var first = mock(PacketListenerCommon.class);
            when(events.registerListener(any(PacketListener.class), any())).thenReturn(first)
                    .thenThrow(new IllegalStateException("registration failed"));
            var handler = new PacketEventsHandler(plugin);
            assertThrows(IllegalStateException.class, handler::init);
            handler.close();
            verify(events).unregisterListeners(first);
        }
    }

    @Test void protocolLibHasAnUpdaterBeforeRegistrationAndRemovesOnlyOurListeners() {
        try (var protocols = mockStatic(ProtocolLibrary.class);
             var slots = mockConstruction(me.kteq.hiddenarmor.listener.protocollib.SetSlotPacketListener.class);
             var windows = mockConstruction(me.kteq.hiddenarmor.listener.protocollib.WindowItemsPacketListener.class);
             var entities = mockConstruction(me.kteq.hiddenarmor.listener.protocollib.EntityEquipmentPacketListener.class)) {
            var server = mock(Server.class);
            var manager = mock(ProtocolManager.class);
            when(plugin.getServer()).thenReturn(server);
            when(server.getBukkitVersion()).thenReturn("1.21.11-R0.1-SNAPSHOT");
            protocols.when(ProtocolLibrary::getProtocolManager).thenReturn(manager);
            var handler = new ProtocolLibHandler(plugin);
            assertNotNull(handler.getArmorUpdater());
            verifyNoInteractions(manager);
            handler.init();
            handler.init();
            verify(manager).addPacketListener(slots.constructed().getFirst());
            verify(manager).addPacketListener(windows.constructed().getFirst());
            verify(manager).addPacketListener(entities.constructed().getFirst());
            handler.close();
            handler.close();
            verify(manager).removePacketListeners(plugin);
            verifyNoMoreInteractions(manager);
        }
    }
}
