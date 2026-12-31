package me.kteq.hiddenarmor.util;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.manager.PlayerManager;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class EventUtil {
    private static final boolean ENTITY_SCHEDULER = hasEntityScheduler();

    public static void register(Listener listener, JavaPlugin plugin) {
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    public static void refreshLater(HiddenArmor plugin, Player player, long delay, boolean selfOnly) {
        runLater(plugin, player, delay, () -> {
            plugin.getPlayerManager().remember(player);
            if (selfOnly) plugin.getArmorUpdater().updateSelf(player);
            else plugin.getArmorUpdater().updatePlayer(player);
        });
    }

    public static boolean owns(HiddenArmor plugin, Player player) {
        return !ENTITY_SCHEDULER || Paper.owns(plugin, player);
    }

    public static void runLater(HiddenArmor plugin, Player player, long delay, Runnable action) {
        PlayerManager session = plugin.getPlayerManager();
        Runnable refresh = () -> {
            if (plugin.isEnabled() && plugin.getPlayerManager() == session && player.isOnline()
                    && plugin.getServer().getPlayer(player.getUniqueId()) == player) {
                action.run();
            }
        };
        if (ENTITY_SCHEDULER) Paper.schedule(plugin, player, refresh, delay);
        else plugin.getServer().getScheduler().runTaskLater(plugin, refresh, delay);
    }

    private static boolean hasEntityScheduler() {
        try {
            Player.class.getMethod("getScheduler");
            org.bukkit.Server.class.getMethod("isOwnedByCurrentRegion", org.bukkit.entity.Entity.class);
            return true;
        } catch (NoSuchMethodException ignored) {
            return false;
        }
    }

    // Keep Paper-specific types out of the legacy Bukkit path.
    private static final class Paper {
        static boolean owns(HiddenArmor plugin, Player player) {
            return plugin.getServer().isOwnedByCurrentRegion(player);
        }

        static void schedule(HiddenArmor plugin, Player player, Runnable refresh, long delay) {
            player.getScheduler().runDelayed(plugin, task -> refresh.run(), null, delay);
        }
    }
}
