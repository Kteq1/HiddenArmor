package me.kteq.hiddenarmor.listener.packetevents;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.handler.ArmorPlaceholderHandler;
import me.kteq.hiddenarmor.manager.PlayerManager;
import org.bukkit.entity.Player;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;

import me.kteq.hiddenarmor.util.protocol.PacketEventsUtil;

import me.kteq.hiddenarmor.util.ItemUtil;
import java.util.List;

public class WindowItemsPacketListener implements PacketListener {

    private final HiddenArmor plugin;

    public WindowItemsPacketListener(HiddenArmor plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.WINDOW_ITEMS) return;

        PlayerManager playerManager = plugin.getPlayerManager();
        ArmorPlaceholderHandler placeholderHandler = plugin.getArmorPlaceholderHandler();
        if (playerManager == null || placeholderHandler == null) return;

        Player player = event.getPlayer();
        if (playerManager.isVisibleToSelf(player)) return;

        WrapperPlayServerWindowItems packet = new WrapperPlayServerWindowItems(event);

        // Only handle window id 0 (player inventory)
        if (packet.getWindowId() != 0) return;

        List<ItemStack> items = packet.getItems();
        List<ItemStack> changed = ItemUtil.replaceArmor(items, item -> PacketEventsUtil.placeholder(item, placeholderHandler));
        if (changed != items) {
            packet.setItems(changed);
            event.markForReEncode(true);
        }
    }
}
