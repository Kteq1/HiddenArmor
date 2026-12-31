package me.kteq.hiddenarmor.util;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.manager.PlayerManager;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.function.BooleanSupplier;

public class EventUtil {
    private static final boolean ENTITY_SCHEDULER = hasEntityScheduler();

    public static void register(Listener listener, JavaPlugin plugin) {
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    public static void startSession(HiddenArmor plugin, Player player) {
        refreshLater(plugin, player, 1L, false);
        // Plugins can set invisibility directly without producing a potion event.
        PlayerManager session = plugin.getPlayerManager();
        BooleanSupplier reconcile = () -> {
            if (!isCurrent(plugin, player, session)) return false;
            session.refreshIfChanged(player);
            return true;
        };
        if (ENTITY_SCHEDULER) {
            Paper.watch(plugin, player, reconcile);
        } else {
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!reconcile.getAsBoolean()) cancel();
                }
            }.runTaskTimer(plugin, 20L, 20L);
        }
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
            if (isCurrent(plugin, player, session)) action.run();
        };
        if (ENTITY_SCHEDULER) Paper.schedule(plugin, player, refresh, delay);
        else plugin.getServer().getScheduler().runTaskLater(plugin, refresh, delay);
    }

    private static boolean isCurrent(HiddenArmor plugin, Player player, PlayerManager session) {
        return plugin.isEnabled() && session != null && plugin.getPlayerManager() == session && player.isOnline()
                && plugin.getServer().getPlayer(player.getUniqueId()) == player;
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

        static void watch(HiddenArmor plugin, Player player, BooleanSupplier reconcile) {
            player.getScheduler().runAtFixedRate(plugin, task -> {
                if (!reconcile.getAsBoolean()) task.cancel();
            }, null, 20L, 20L);
        }
    }
}
