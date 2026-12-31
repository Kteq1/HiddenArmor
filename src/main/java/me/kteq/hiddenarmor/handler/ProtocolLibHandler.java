package me.kteq.hiddenarmor.handler;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.listener.protocollib.EntityEquipmentPacketListener;
import me.kteq.hiddenarmor.listener.protocollib.SetSlotPacketListener;
import me.kteq.hiddenarmor.listener.protocollib.WindowItemsPacketListener;
import me.kteq.hiddenarmor.util.protocol.PacketIndexMapper;

public class ProtocolLibHandler implements PacketHandler {
    private final HiddenArmor plugin;
    private final ProtocolManager manager;
    private final PacketIndexMapper packetIndexMapper;
    private final ProtocolLibArmorUpdateHandler armorUpdateHandler;
    private boolean registered;

    public ProtocolLibHandler(HiddenArmor plugin) {
        this.packetIndexMapper = new PacketIndexMapper(
            plugin.getServer().getBukkitVersion().split("-")[0]
        );
        this.plugin = plugin;
        this.manager = ProtocolLibrary.getProtocolManager();
        armorUpdateHandler = new ProtocolLibArmorUpdateHandler(manager, packetIndexMapper);
    }

    @Override
    public void init() {
        if (registered) return;
        registered = true;

        manager.addPacketListener(
            new SetSlotPacketListener(plugin, packetIndexMapper)
        );
        manager.addPacketListener(
            new WindowItemsPacketListener(plugin, packetIndexMapper)
        );
        manager.addPacketListener(
            new EntityEquipmentPacketListener(plugin, packetIndexMapper, manager)
        );
    }

    @Override
    public void close() {
        if (!registered) return;
        manager.removePacketListeners(plugin);
        registered = false;
    }

    @Override
    public ArmorUpdateHandler getArmorUpdater() {
        return armorUpdateHandler;
    }
}