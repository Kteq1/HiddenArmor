package me.kteq.hiddenarmor.command;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.command.util.CommandStatus;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.util.PermissionUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/** Shared target selection for /hiddenarmor and /togglearmor. */
final class ArmorActions {
    private final HiddenArmor plugin;
    private volatile Defaults defaults = new Defaults(false, false);

    private static final class Defaults {
        final boolean toggle;
        final boolean other;

        Defaults(boolean toggle, boolean other) {
            this.toggle = toggle;
            this.other = other;
        }
    }

    ArmorActions(HiddenArmor plugin) {
        this.plugin = plugin;
    }

    void loadConfig(FileConfiguration config) {
        defaults = new Defaults(config.getBoolean("default-permissions.toggle"),
                config.getBoolean("default-permissions.toggle-other"));
    }

    boolean canToggle(CommandSender sender) {
        return defaults.toggle || PermissionUtil.canUse(sender, "hiddenarmor.toggle");
    }

    boolean canTarget(CommandSender sender) {
        Defaults current = defaults;
        return (current.toggle || PermissionUtil.canUse(sender, "hiddenarmor.toggle"))
                && (current.other || PermissionUtil.canUse(sender, "hiddenarmor.toggle.other"));
    }

    CommandStatus apply(CommandSender sender, String action, String name) {
        if (!canToggle(sender)) return CommandStatus.NO_PERMISSION;
        MessageHandler messages = plugin.getMessageHandler();
        Player target;
        if (name != null) {
            if (!canTarget(sender)) return CommandStatus.NO_PERMISSION;
            target = Bukkit.getPlayerExact(name);
            if (target == null) {
                messages.message(sender, "%player-not-found%");
                return CommandStatus.SUCCESS;
            }
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            messages.message(sender, "%console-togglearmor-warning%");
            return CommandStatus.SUCCESS;
        }

        PlayerManager players = plugin.getPlayerManager();
        switch (action) {
            case "hide": players.enablePlayer(target, true); break;
            case "show": players.disablePlayer(target, true); break;
            case "toggle": players.togglePlayer(target, true); break;
            default: return CommandStatus.INVALID_USAGE;
        }

        if (!target.equals(sender)) {
            Map<String, String> values = new HashMap<>();
            values.put("visibility", players.isEnabled(target) ? "%visibility-hidden%" : "%visibility-shown%");
            values.put("player", target.getName());
            messages.message(sender, "%armor-visibility-other%", false, values);
        }
        return CommandStatus.SUCCESS;
    }
}
