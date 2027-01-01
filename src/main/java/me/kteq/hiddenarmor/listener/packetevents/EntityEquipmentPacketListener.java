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
import me.kteq.hiddenarmor.manager.ArmorView;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;

public class EntityEquipmentPacketListener implements PacketListener {

    private final HiddenArmor plugin;

    public EntityEquipmentPacketListener(HiddenArmor plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_EQUIPMENT) return;

        PlayerManager playerManager = plugin.getPlayerManager();
        if (playerManager == null) return;

        WrapperPlayServerEntityEquipment packet = new WrapperPlayServerEntityEquipment(event);

        ArmorView view = playerManager.hiddenView(packet.getEntityId());
        if (view == null) return;

        List<Equipment> equipment = packet.getEquipment();
        List<Equipment> changed = null;
        for (int i = 0; i < equipment.size(); i++) {
            Equipment pair = equipment.get(i);
            if (pair == null || !armorSlot(pair.getSlot())) continue;
            ItemStack item = pair.getItem();
            if (item == null || !view.shouldHide(item.getType().getName().getKey())) continue;
            if (changed == null) changed = new ArrayList<>(equipment);
            changed.set(i, new Equipment(pair.getSlot(), ItemStack.builder().type(ItemTypes.AIR).build()));
        }
        if (changed != null) {
            packet.setEquipment(changed);
            event.markForReEncode(true);
        }
    }

    static boolean armorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HELMET || slot == EquipmentSlot.CHEST_PLATE
                || slot == EquipmentSlot.LEGGINGS || slot == EquipmentSlot.BOOTS;
    }
}
