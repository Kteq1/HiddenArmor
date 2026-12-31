package me.kteq.hiddenarmor;

import me.kteq.hiddenarmor.command.HiddenArmorTabCompleter;
import me.kteq.hiddenarmor.command.HiddenArmorCommand;
import me.kteq.hiddenarmor.command.ToggleArmorCommand;
import me.kteq.hiddenarmor.handler.ArmorPlaceholderHandler;
import me.kteq.hiddenarmor.handler.ArmorUpdateHandler;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.handler.PacketEventsHandler;
import me.kteq.hiddenarmor.handler.PacketHandler;
import me.kteq.hiddenarmor.handler.ProtocolLibHandler;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.ConfigUtil;
import me.kteq.hiddenarmor.util.Metrics;
import me.kteq.hiddenarmor.listener.EntityToggleGlideListener;
import me.kteq.hiddenarmor.listener.GameModeListener;
import me.kteq.hiddenarmor.listener.PotionEffectListener;
import me.kteq.hiddenarmor.listener.PlayerSessionListener;
import me.kteq.hiddenarmor.listener.InventoryShiftClickListener;
import me.kteq.hiddenarmor.listener.WorldChangeListener;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.util.EventUtil;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public final class HiddenArmor extends JavaPlugin {
    private volatile PlayerManager playerManager;
    private ArmorUpdateHandler armorUpdater;
    private volatile ArmorPlaceholderHandler armorPlaceholderHandler;
    private MessageHandler messageHandler;

    private List<ConfigHolder> configHolders;
    private FileConfiguration settings;

    private PacketHandler packetHandler;

    @Override
    public void onEnable() {
        // Default config file
        this.saveDefaultConfig();
        checkConfig();

        // Load ProtocolLib or PacketEvents
        if (isPluginEnabled("packetevents")) {
            this.packetHandler = new PacketEventsHandler(this);
        } else if (isPluginEnabled("ProtocolLib")) {
            this.packetHandler = new ProtocolLibHandler(this);
        } else {
            getLogger().warning("No packet library found! Please install either packetevents or ProtocolLib");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Build the updater first. ProtocolLib listeners capture both managers at registration.
        this.armorUpdater = this.packetHandler.getArmorUpdater();

        // Instantiate members
        this.messageHandler = new MessageHandler(this, "&c[&fHiddenArmor&c] &f");
        this.playerManager = new PlayerManager(this);
        this.armorPlaceholderHandler = new ArmorPlaceholderHandler(this);

        // Enable commands
        HiddenArmorTabCompleter completions = new HiddenArmorTabCompleter(this);
        new ToggleArmorCommand(this, "togglearmor")
                .setPermission("hiddenarmor")
                .setPermissionRequired(false)
                .setTabCompleter(completions);
        new HiddenArmorCommand(this, "hiddenarmor")
                .setPermission("hiddenarmor")
                .setPermissionRequired(false)
                .setTabCompleter(completions);

        // Register event listeners
        new InventoryShiftClickListener(this);
        new GameModeListener(this);
        new WorldChangeListener(this);
        new PotionEffectListener(this);
        new EntityToggleGlideListener(this);
        new PlayerSessionListener(this);

        packetHandler.init();
        // A plugin reload does not fire join events for players already online.
        for (Player player : getServer().getOnlinePlayers()) {
            EventUtil.refreshLater(this, player, 1L, false);
        }

        // The bundled bStats client submits through BukkitScheduler, unavailable on Folia.
        if (!isRegionized()) new Metrics(this, 14419);
    }

    boolean isRegionized() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer", false, getClass().getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    @Override
    public synchronized void onDisable() {
        try {
            if (packetHandler != null) packetHandler.close();
        } finally {
            if (playerManager != null) playerManager.close();
            if (configHolders != null) configHolders.clear();
            packetHandler = null;
            playerManager = null;
            armorPlaceholderHandler = null;
            armorUpdater = null;
            messageHandler = null;
            settings = null;
        }
    }

    private void checkConfig() {
        reloadConfig();
        if(getConfig().getInt("config-version") >= getConfig().getDefaults().getInt("config-version"))
            return;
        getLogger().log(Level.WARNING, "Your HiddenArmor configuration file is outdated!");
        getLogger().log(Level.WARNING, "Please regenerate the 'config.yml' file when possible.");
    }

    private boolean isPluginEnabled(String name) {
        return getServer().getPluginManager().isPluginEnabled(name);
    }

    @Override
    public void reloadConfig() {
        if (!reloadSettings()) throw new IllegalStateException("Could not load HiddenArmor config.yml");
    }

    @Override
    public synchronized FileConfiguration getConfig() {
        if (settings == null) reloadConfig();
        return settings;
    }

    public synchronized boolean reloadSettings() {
        FileConfiguration next;
        try {
            next = ConfigUtil.readSettings(this);
        } catch (IOException | InvalidConfigurationException error) {
            getLogger().log(Level.SEVERE, "Cannot apply HiddenArmor config.yml", error);
            return false;
        }
        settings = next;
        if (configHolders == null)
            configHolders = new ArrayList<>();
        configHolders.forEach(c -> c.loadConfig(next));
        return true;
    }

    public synchronized void addConfigHolder(ConfigHolder configHolder) {
        configHolder.loadConfig(getConfig());
        configHolders.add(configHolder);
    }


    public PlayerManager getPlayerManager() {
        return playerManager;
    }

    public ArmorUpdateHandler getArmorUpdater() {
        return armorUpdater;
    }

    public ArmorPlaceholderHandler getArmorPlaceholderHandler() {
        return armorPlaceholderHandler;
    }

    public MessageHandler getMessageHandler() {
        return messageHandler;
    }

    public PacketHandler getPacketHandler() {
        return packetHandler;
    }
}
