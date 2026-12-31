package me.kteq.hiddenarmor.handler;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.listener.packetevents.EntityEquipmentPacketListener;
import me.kteq.hiddenarmor.listener.packetevents.SetSlotPacketListener;
import me.kteq.hiddenarmor.listener.packetevents.WindowItemsPacketListener;

import java.util.ArrayList;
import java.util.List;

public class PacketEventsHandler implements PacketHandler {
    private final HiddenArmor plugin;

    private final List<PacketListenerCommon> listeners = new ArrayList<>();
    private final ArmorUpdateHandler armorUpdateHandler = new PacketEventsArmorUpdateHandler();
    private EventManager events;

    public PacketEventsHandler(HiddenArmor plugin) {
        this.plugin = plugin;
    }

    @Override
    public void init() {
        if (events != null) return;
        events = PacketEvents.getAPI().getEventManager();
        listeners.add(events.registerListener(new SetSlotPacketListener(plugin), PacketListenerPriority.NORMAL));
        listeners.add(events.registerListener(new WindowItemsPacketListener(plugin), PacketListenerPriority.NORMAL));
        listeners.add(events.registerListener(new EntityEquipmentPacketListener(plugin), PacketListenerPriority.NORMAL));
    }

    @Override
    public void close() {
        if (events == null) return;
        events.unregisterListeners(listeners.toArray(new PacketListenerCommon[0]));
        listeners.clear();
        events = null;
    }

    @Override
    public ArmorUpdateHandler getArmorUpdater() {
        return armorUpdateHandler;
    }
}