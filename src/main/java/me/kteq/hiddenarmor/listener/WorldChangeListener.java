package me.kteq.hiddenarmor.listener;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.EventUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;

public class WorldChangeListener implements Listener {
    private final HiddenArmor plugin;

    public WorldChangeListener(HiddenArmor plugin) {
        this.plugin = plugin;
        EventUtil.register(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (plugin.getPlayerManager().needsWorldRefresh(event.getPlayer(), event.getFrom().getName())) {
            EventUtil.refreshLater(plugin, event.getPlayer(), 1L, false);
        }
    }
}
