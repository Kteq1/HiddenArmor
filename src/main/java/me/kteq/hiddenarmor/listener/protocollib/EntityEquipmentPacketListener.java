package me.kteq.hiddenarmor.listener.protocollib;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.protocol.PacketFields;
import me.kteq.hiddenarmor.util.protocol.PacketIndexMapper;
import me.kteq.hiddenarmor.util.protocol.ProtocolLibUtil;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.handler.EquipmentRules;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class EntityEquipmentPacketListener extends PacketAdapter implements ConfigHolder {

    private final PlayerManager playerManager;
    private final ProtocolManager protocolManager;

    private volatile EquipmentRules rules;

    private final int ENTITY_ID_INDEX;
    private final int SLOT_ITEM_PAIR_LIST_INDEX;

    public EntityEquipmentPacketListener(HiddenArmor plugin, PacketIndexMapper indexMapper, ProtocolManager protocolManager) {
        super(plugin, PacketType.Play.Server.ENTITY_EQUIPMENT);
        plugin.addConfigHolder(this);

        this.playerManager = plugin.getPlayerManager();
        this.protocolManager = protocolManager;

        this.ENTITY_ID_INDEX = indexMapper.get(PacketFields.ENTITY_EQUIPMENT_$ENTITY_ID);
        this.SLOT_ITEM_PAIR_LIST_INDEX = indexMapper.get(PacketFields.ENTITY_EQUIPMENT_$SLOT_ITEM_PAIR_LIST);
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        PacketContainer packet = event.getPacket();
        Player player = event.getPlayer();

        Entity entity = protocolManager.getEntityFromID(player.getWorld(), packet.getIntegers().read(ENTITY_ID_INDEX));
        if (!(entity instanceof Player)) return;
        Player packetPlayer = (Player) entity;

        if(playerManager.isArmorVisible(packetPlayer)) return;

        List<Pair<EnumWrappers.ItemSlot, ItemStack>> pairList = packet.getSlotStackPairLists().read(SLOT_ITEM_PAIR_LIST_INDEX);

        List<Pair<EnumWrappers.ItemSlot, ItemStack>> changed = null;
        EquipmentRules current = rules;
        for (int i = 0; i < pairList.size(); i++) {
            Pair<EnumWrappers.ItemSlot, ItemStack> pair = pairList.get(i);
            if (!ProtocolLibUtil.isArmorSlot(pair)) continue;
            ItemStack item = pair.getSecond();
            if (item == null || !current.shouldHide(item.getType().name(), packetPlayer)) continue;
            if (changed == null) changed = new ArrayList<>(pairList);
            changed.set(i, new Pair<>(pair.getFirst(), new ItemStack(Material.AIR)));
        }
        if (changed != null) packet.getSlotStackPairLists().write(SLOT_ITEM_PAIR_LIST_INDEX, changed);
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        rules = new EquipmentRules(config);
    }
}
