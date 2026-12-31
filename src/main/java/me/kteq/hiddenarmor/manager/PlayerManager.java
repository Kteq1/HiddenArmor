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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class PlayerManager implements ConfigHolder, AutoCloseable {
    private final HiddenArmor plugin;
    private final ArmorUpdateHandler armorUpdater;
    private final MessageHandler messageHandler;
    private final VisibilityPreferences preferences;
    // Both indexes are guarded by displayed. Never call Bukkit while holding that lock.
    private final Map<Player, ArmorView> displayed = new IdentityHashMap<>();
    private final Map<Integer, ArmorView> byEntity = new HashMap<>();
    private volatile boolean closed;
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
        if (!closed) changed(player, inform, preferences.toggle(player.getUniqueId()));
    }

    public void enablePlayer(Player player, boolean inform) {
        if (preferences.setHidden(player.getUniqueId(), true)) changed(player, inform, true);
    }

    public void disablePlayer(Player player, boolean inform) {
        if (preferences.setHidden(player.getUniqueId(), false)) changed(player, inform, false);
    }

    private void changed(Player player, boolean inform, boolean hidden) {
        // A staff command can run on another player's region. Save the choice immediately,
        // then inspect the wearer's inventory and send feedback on their own scheduler.
        Runnable apply = () -> {
            if (closed || hidden != isEnabled(player)) return;
            remember(player);
            armorUpdater.updatePlayer(player);
            if (inform) {
                messageHandler.message(ChatMessageType.ACTION_BAR, player, "%armor-visibility%", false,
                        Collections.singletonMap("visibility", hidden ? "%visibility-hidden%" : "%visibility-shown%"));
            }
        };
        if (EventUtil.owns(plugin, player)) apply.run();
        else EventUtil.runLater(plugin, player, 1L, apply);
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
        publish(player, isArmorVisible(player));
    }

    public void refreshIfChanged(Player player) {
        ArmorView previous;
        synchronized (displayed) {
            if (closed) return;
            previous = displayed.get(player);
        }
        boolean visible = isArmorVisible(player);
        if (previous != null && previous.matches(player, visible)) return;
        publish(player, visible);
        armorUpdater.updatePlayer(player);
    }

    private ArmorView publish(Player player, boolean visible) {
        ArmorView next = new ArmorView(player, visible, equipmentRules);
        synchronized (displayed) {
            if (closed) return null;
            ArmorView previous = displayed.put(player, next);
            if (previous != null) byEntity.remove(previous.entityId, previous);
            byEntity.put(next.entityId, next);
            return previous;
        }
    }

    public void forget(Player player) {
        synchronized (displayed) {
            ArmorView old = displayed.remove(player);
            if (old != null) byEntity.remove(old.entityId, old);
        }
    }

    /** Unknown or temporary connections must keep their real inventory. */
    public boolean isVisibleToSelf(Player player) {
        synchronized (displayed) {
            ArmorView view = displayed.get(player);
            return view == null || view.visible;
        }
    }

    public ArmorView hiddenView(int entityId) {
        synchronized (displayed) {
            ArmorView view = byEntity.get(entityId);
            return view == null || view.visible ? null : view;
        }
    }

    public boolean needsWorldRefresh(Player player, String previousWorld) {
        int entityId = player.getEntityId();
        synchronized (displayed) {
            ArmorView view = displayed.get(player);
            if (view != null && view.entityId != entityId) return true;
        }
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
        ArrayList<Player> hidden = new ArrayList<>();
        synchronized (displayed) {
            closed = true;
            displayed.forEach((player, view) -> {
                if (!view.visible) hidden.add(player);
            });
            displayed.clear();
            byEntity.clear();
        }
        try {
            // Filters have been unregistered. On a live unload, replace client-side
            // placeholders with real equipment while the server still owns the player.
            // A disabled plugin cannot schedule work on another Folia region.
            for (Player player : hidden) {
                try {
                    if (EventUtil.owns(plugin, player) && player.isOnline()
                            && plugin.getServer().getPlayer(player.getUniqueId()) == player) {
                        armorUpdater.updatePlayer(player);
                    }
                } catch (RuntimeException error) {
                    plugin.getLogger().log(Level.WARNING, "Could not restore armor on shutdown", error);
                }
            }
        } finally {
            preferences.close();
        }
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
                ArmorView previous = publish(player, now);
                // The player may have left the originally ignored world while this was queued.
                boolean before = worldsChanged && previous != null ? previous.visible
                        : isArmorVisible(player, previousWorlds, wasHidingInvisible);
                if (before != now || (!now && equipmentChanged
                        && equipmentRules.changesWornEquipment(previousEquipment, player))) {
                    armorUpdater.updatePlayer(player);
                }
            });
        }
    }
}
