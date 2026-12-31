package me.kteq.hiddenarmor.command;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.PermissionUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class HiddenArmorTabCompleter implements TabCompleter, ConfigHolder {
    private static final List<String> ACTIONS = Arrays.asList("toggle", "hide", "show");
    private final ArmorActions actions;

    public HiddenArmorTabCompleter(HiddenArmor plugin) {
        actions = new ArmorActions(plugin);
        plugin.addConfigHolder(this);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean shortcut = command.getName().equalsIgnoreCase("togglearmor");
        if (args.length == 0) return options;
        if (!shortcut && args.length == 1) {
            if (actions.canToggle(sender)) options.addAll(ACTIONS);
            if (PermissionUtil.canUse(sender, "hiddenarmor.reload")) options.add("reload");
            options.add("help");
        } else if (actions.canTarget(sender) && (shortcut ? args.length == 1
                : args.length == 2 && ACTIONS.contains(args[0].toLowerCase(Locale.ROOT)))) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (!(sender instanceof Player) || ((Player) sender).canSee(target)) options.add(target.getName());
            }
            options.sort(String.CASE_INSENSITIVE_ORDER);
        }
        return StringUtil.copyPartialMatches(args[args.length - 1], options, new ArrayList<>());
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        actions.loadConfig(config);
    }
}
