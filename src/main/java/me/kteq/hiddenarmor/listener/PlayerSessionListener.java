package me.kteq.hiddenarmor.listener;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.EventUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class PlayerSessionListener implements Listener {
    private final HiddenArmor plugin;

    public PlayerSessionListener(HiddenArmor plugin) {
        this.plugin = plugin;
        EventUtil.register(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getPlayerManager().remember(event.getPlayer());
        EventUtil.refreshLater(plugin, event.getPlayer(), 1L, false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        // Equipment, potion effects and the player entity may all change after this event,
        // including on a respawn into the same world.
        EventUtil.refreshLater(plugin, event.getPlayer(), 1L, false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.getPlayerManager().forget(event.getPlayer());
    }
}
