package me.kteq.hiddenarmor.listener;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.EventUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;

public class GameModeListener implements Listener {
    private final HiddenArmor plugin;

    public GameModeListener(HiddenArmor plugin) {
        this.plugin = plugin;
        EventUtil.register(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        // Creative mode changes the effective display only. Never toggle the saved preference.
        if (plugin.getPlayerManager().isEnabled(event.getPlayer())) {
            EventUtil.refreshLater(plugin, event.getPlayer(), 1L, false);
        }
    }
}
