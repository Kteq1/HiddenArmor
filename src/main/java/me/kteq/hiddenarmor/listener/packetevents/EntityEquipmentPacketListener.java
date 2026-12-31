package me.kteq.hiddenarmor.listener.packetevents;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.handler.EquipmentRules;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import me.kteq.hiddenarmor.util.ConfigHolder;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class EntityEquipmentPacketListener implements PacketListener, ConfigHolder {

    private final HiddenArmor plugin;

    private volatile EquipmentRules rules;

    public EntityEquipmentPacketListener(HiddenArmor plugin) {
        this.plugin = plugin;
        plugin.addConfigHolder(this);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_EQUIPMENT) return;

        PlayerManager playerManager = plugin.getPlayerManager();
        if (playerManager == null) return;

        WrapperPlayServerEntityEquipment packet = new WrapperPlayServerEntityEquipment(event);

        Player packetPlayer = getPlayerByEntityId(packet.getEntityId());
        if (packetPlayer == null) return;
        if (playerManager.isArmorVisible(packetPlayer)) return;

        List<Equipment> equipment = packet.getEquipment();
        List<Equipment> changed = null;
        EquipmentRules current = rules;
        for (int i = 0; i < equipment.size(); i++) {
            Equipment pair = equipment.get(i);
            if (pair == null || !armorSlot(pair.getSlot())) continue;
            ItemStack item = pair.getItem();
            if (item == null || !current.shouldHide(item.getType().getName().getKey(), packetPlayer)) continue;
            if (changed == null) changed = new ArrayList<>(equipment);
            changed.set(i, new Equipment(pair.getSlot(), ItemStack.builder().type(ItemTypes.AIR).build()));
        }
        if (changed != null) packet.setEquipment(changed);
    }

    static boolean armorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HELMET || slot == EquipmentSlot.CHEST_PLATE
                || slot == EquipmentSlot.LEGGINGS || slot == EquipmentSlot.BOOTS;
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        rules = new EquipmentRules(config);
    }

    private Player getPlayerByEntityId(int entityId) {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.getEntityId() == entityId) return p;
        }
        return null;
    }
}