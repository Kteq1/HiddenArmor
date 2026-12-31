package me.kteq.hiddenarmor.command;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.command.util.AbstractCommand;
import me.kteq.hiddenarmor.command.util.CommandStatus;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.PermissionUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;

public class HiddenArmorCommand extends AbstractCommand implements ConfigHolder {
    private final ArmorActions actions;

    public HiddenArmorCommand(HiddenArmor plugin, String command) {
        super(plugin, command);
        actions = new ArmorActions(plugin);
        plugin.addConfigHolder(this);
    }

    @Override
    public CommandStatus execute(CommandSender sender, Command command, String[] arguments) throws Exception {
        if((arguments.length < 1) || (arguments[0].equalsIgnoreCase("help"))) {
            help(sender);
            return CommandStatus.SUCCESS;
        }

        MessageHandler messageHandler = plugin.getMessageHandler();

        String subcommand = arguments[0].toLowerCase(Locale.ROOT);

        switch (subcommand) {
            case "reload":
                if (arguments.length != 1) return CommandStatus.INVALID_USAGE;
                if (!hasSubPermission(sender, "reload")) return CommandStatus.NO_PERMISSION;
                plugin.saveDefaultConfig();
                if (!plugin.reloadSettings()) {
                    messageHandler.message(sender, "%reload-failed%", true);
                    return CommandStatus.SUCCESS;
                }
                messageHandler.reloadLocales();
                messageHandler.message(sender, "%reload-success%", true);
                return CommandStatus.SUCCESS;
            case "toggle":
            case "hide":
            case "show":
                if (arguments.length > 2) return CommandStatus.INVALID_USAGE;
                return actions.apply(sender, subcommand, arguments.length == 2 ? arguments[1] : null);
            default:
                return CommandStatus.INVALID_USAGE;
        }
    }

    private void help(CommandSender sender) {
        MessageHandler messageHandler = plugin.getMessageHandler();
        messageHandler.message(sender,"&6----------[ &fHiddenArmor &6]-----------------");

        // hiddenarmor <toggle/hide/show>
        if (actions.canToggle(sender))
            messageHandler.message(sender, "&e/hiddenarmor <toggle/hide/show> &6- %help-togglearmor%");

        // hiddenarmor <toggle/hide/show> <player>
        if (actions.canTarget(sender))
            messageHandler.message(sender, "&e/hiddenarmor <toggle/hide/show> [%player%] &6- %help-togglearmor-other%");

        // hiddenarmor reload
        if(PermissionUtil.canUse(sender, "hiddenarmor.reload"))
            messageHandler.message(sender, "&e/hiddenarmor reload &6- %help-reload%");

        // help
        messageHandler.message(sender, "&e/hiddenarmor help &6- %help-help%");

        messageHandler.message(sender,"&6----------------------------------------");
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        actions.loadConfig(config);
    }
}
