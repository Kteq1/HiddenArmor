package me.kteq.hiddenarmor.listener.protocollib;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.protocol.PacketFields;
import me.kteq.hiddenarmor.util.protocol.PacketIndexMapper;
import me.kteq.hiddenarmor.util.protocol.ProtocolLibUtil;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.manager.ArmorView;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class EntityEquipmentPacketListener extends PacketAdapter {

    private final PlayerManager playerManager;

    private final int ENTITY_ID_INDEX;
    private final int SLOT_ITEM_PAIR_LIST_INDEX;

    public EntityEquipmentPacketListener(HiddenArmor plugin, PacketIndexMapper indexMapper) {
        super(plugin, PacketType.Play.Server.ENTITY_EQUIPMENT);

        this.playerManager = plugin.getPlayerManager();

        this.ENTITY_ID_INDEX = indexMapper.get(PacketFields.ENTITY_EQUIPMENT_$ENTITY_ID);
        this.SLOT_ITEM_PAIR_LIST_INDEX = indexMapper.get(PacketFields.ENTITY_EQUIPMENT_$SLOT_ITEM_PAIR_LIST);
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        PacketContainer packet = event.getPacket();
        ArmorView view = playerManager.hiddenView(packet.getIntegers().read(ENTITY_ID_INDEX));
        if (view == null) return;

        List<Pair<EnumWrappers.ItemSlot, ItemStack>> pairList = packet.getSlotStackPairLists().read(SLOT_ITEM_PAIR_LIST_INDEX);

        List<Pair<EnumWrappers.ItemSlot, ItemStack>> changed = null;
        for (int i = 0; i < pairList.size(); i++) {
            Pair<EnumWrappers.ItemSlot, ItemStack> pair = pairList.get(i);
            if (!ProtocolLibUtil.isArmorSlot(pair)) continue;
            ItemStack item = pair.getSecond();
            if (item == null || !view.shouldHide(item.getType().name())) continue;
            if (changed == null) changed = new ArrayList<>(pairList);
            changed.set(i, new Pair<>(pair.getFirst(), new ItemStack(Material.AIR)));
        }
        if (changed != null) packet.getSlotStackPairLists().write(SLOT_ITEM_PAIR_LIST_INDEX, changed);
    }
}
