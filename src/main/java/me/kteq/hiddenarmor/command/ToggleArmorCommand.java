package me.kteq.hiddenarmor.command;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.command.util.AbstractCommand;
import me.kteq.hiddenarmor.command.util.CommandStatus;
import me.kteq.hiddenarmor.util.ConfigHolder;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

public class ToggleArmorCommand extends AbstractCommand implements ConfigHolder {
    private final ArmorActions actions;

    public ToggleArmorCommand(HiddenArmor plugin, String command) {
        super(plugin, command);
        actions = new ArmorActions(plugin);
        plugin.addConfigHolder(this);
    }

    @Override
    public CommandStatus execute(CommandSender sender, Command command, String[] arguments) {
        if (arguments.length > 1) return CommandStatus.INVALID_USAGE;
        return actions.apply(sender, "toggle", arguments.length == 1 ? arguments[0] : null);
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        actions.loadConfig(config);
    }
}
