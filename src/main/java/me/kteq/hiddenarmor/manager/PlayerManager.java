package me.kteq.hiddenarmor.manager;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.handler.ArmorUpdateHandler;
import me.kteq.hiddenarmor.handler.EquipmentRules;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.EventUtil;
import net.md_5.bungee.api.ChatMessageType;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public class PlayerManager implements ConfigHolder, AutoCloseable {
    private final HiddenArmor plugin;
    private final ArmorUpdateHandler armorUpdater;
    private final MessageHandler messageHandler;
    private final VisibilityPreferences preferences;
    private final Map<Player, Boolean> displayed = Collections.synchronizedMap(new IdentityHashMap<>());
    private volatile EquipmentRules equipmentRules;
    private volatile boolean invisibleAlwaysHideGear;
    private volatile Set<String> ignoredWorlds = Collections.emptySet();

    public PlayerManager(HiddenArmor plugin) {
        this.plugin = plugin;
        armorUpdater = plugin.getArmorUpdater();
        messageHandler = plugin.getMessageHandler();
        File file = new File(plugin.getDataFolder(), "enabled-players.yml");
        if (!file.exists()) plugin.saveResource(file.getName(), false);
        preferences = new VisibilityPreferences(file.toPath(), plugin.getLogger());
        plugin.addConfigHolder(this);
    }

    public void togglePlayer(Player player, boolean inform) {
        changed(player, inform, preferences.toggle(player.getUniqueId()));
    }

    public void enablePlayer(Player player, boolean inform) {
        if (preferences.setHidden(player.getUniqueId(), true)) changed(player, inform, true);
    }

    public void disablePlayer(Player player, boolean inform) {
        if (preferences.setHidden(player.getUniqueId(), false)) changed(player, inform, false);
    }

    private void changed(Player player, boolean inform, boolean hidden) {
        remember(player);
        armorUpdater.updatePlayer(player);
        if (inform) {
            messageHandler.message(ChatMessageType.ACTION_BAR, player, "%armor-visibility%", false,
                    Collections.singletonMap("visibility", hidden ? "%visibility-hidden%" : "%visibility-shown%"));
        }
    }

    public boolean isEnabled(Player player) {
        try {
            return player != null && preferences.isHidden(player.getUniqueId());
        } catch (UnsupportedOperationException ignored) {
            // ProtocolLib may supply a temporary player during connection.
            return false;
        }
    }

    public boolean isArmorVisible(Player player) {
        return isArmorVisible(player, ignoredWorlds, invisibleAlwaysHideGear);
    }

    public void remember(Player player) {
        displayed.put(player, isArmorVisible(player));
    }

    public void forget(Player player) {
        displayed.remove(player);
    }

    public boolean needsWorldRefresh(Player player, String previousWorld) {
        Set<String> ignored = ignoredWorlds;
        return !ignored.isEmpty()
                && ignored.contains(previousWorld) != ignored.contains(player.getWorld().getName())
                && !isArmorVisible(player, Collections.emptySet(), invisibleAlwaysHideGear);
    }

    private boolean isArmorVisible(Player player, Set<String> worlds, boolean hideInvisible) {
        if (player == null) return true;
        try {
            if (!worlds.isEmpty() && worlds.contains(player.getWorld().getName())) return true;
            if (player.isInvisible()) return !hideInvisible;
            return player.getGameMode() == GameMode.CREATIVE || !isEnabled(player);
        } catch (UnsupportedOperationException ignored) {
            return true;
        }
    }

    public void saveCurrentEnabledPlayers() {
        preferences.flush();
    }

    @Override
    public void close() {
        displayed.clear();
        preferences.close();
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        boolean wasHidingInvisible = invisibleAlwaysHideGear;
        Set<String> previousWorlds = ignoredWorlds;
        EquipmentRules previousEquipment = equipmentRules;
        invisibleAlwaysHideGear = config.getBoolean("invisibility-potion.always-hide-gear");
        ignoredWorlds = new HashSet<>(config.getStringList("ignore.worlds"));
        equipmentRules = new EquipmentRules(config);
        if (previousEquipment == null) return; // Initial load precedes packet listener registration.

        boolean equipmentChanged = !equipmentRules.hasSameExceptions(previousEquipment);
        boolean worldsChanged = !previousWorlds.equals(ignoredWorlds);
        if (!equipmentChanged && wasHidingInvisible == invisibleAlwaysHideGear && !worldsChanged) {
            return;
        }

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!wasHidingInvisible && !invisibleAlwaysHideGear && !isEnabled(player)) continue;
            // Evaluate live state on the player's scheduler, after the packet rules have reloaded.
            EventUtil.runLater(plugin, player, 1L, () -> {
                boolean now = isArmorVisible(player);
                Boolean previous = displayed.put(player, now);
                // The player may have left the originally ignored world while this was queued.
                boolean before = worldsChanged && previous != null ? previous
                        : isArmorVisible(player, previousWorlds, wasHidingInvisible);
                if (before != now || (!now && equipmentChanged
                        && equipmentRules.changesWornEquipment(previousEquipment, player))) {
                    armorUpdater.updatePlayer(player);
                }
            });
        }
    }
}
