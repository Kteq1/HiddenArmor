package me.kteq.hiddenarmor.command;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.command.util.CommandStatus;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.manager.PlayerManager;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ArmorCommandTest {
    final HiddenArmor plugin = mock(HiddenArmor.class);
    final PlayerManager manager = mock(PlayerManager.class);
    final MessageHandler messages = mock(MessageHandler.class);
    final Player sender = mock(Player.class);
    final PluginCommand command = mock(PluginCommand.class);
    final YamlConfiguration config = new YamlConfiguration();
    HiddenArmorCommand main;
    ToggleArmorCommand shortcut;
    HiddenArmorTabCompleter completions;

    @BeforeEach void setup() {
        when(plugin.getPlayerManager()).thenReturn(manager);
        when(plugin.getMessageHandler()).thenReturn(messages);
        when(plugin.getCommand(anyString())).thenReturn(command);
        when(command.getName()).thenReturn("hiddenarmor");
        main = new HiddenArmorCommand(plugin, "hiddenarmor");
        shortcut = new ToggleArmorCommand(plugin, "togglearmor");
        completions = new HiddenArmorTabCompleter(plugin);
        main.setPermission("hiddenarmor");
        shortcut.setPermission("hiddenarmor");
        config.set("default-permissions.toggle", true);
        reload();
    }

    void reload() {
        main.loadConfig(config);
        shortcut.loadConfig(config);
        completions.loadConfig(config);
    }

    @Test void deniedTargetsNeverFallBackToSelf() throws Exception {
        for (String action : List.of("hide", "show", "toggle")) {
            assertEquals(CommandStatus.NO_PERMISSION, main.execute(sender, command, new String[]{action, "Sam"}));
        }
        assertEquals(CommandStatus.NO_PERMISSION, shortcut.execute(sender, command, new String[]{"Sam"}));
        verifyNoInteractions(manager);
    }

    @Test void extraWordsCannotSilentlyToggleTheSender() throws Exception {
        assertEquals(CommandStatus.INVALID_USAGE, main.execute(sender, command, new String[]{"toggle", "Sam", "Alex"}));
        assertEquals(CommandStatus.INVALID_USAGE, shortcut.execute(sender, command, new String[]{"Sam", "Alex"}));
        verifyNoInteractions(manager);
    }

    @Test void nonPlayerCommandSendersDoNotCastToPlayer() throws Exception {
        var block = mock(CommandSender.class);
        main.execute(block, command, new String[]{"hide"});
        shortcut.execute(block, command, new String[0]);
        verifyNoInteractions(manager);
    }

    @Test void partialNamesDoNotChangeTheClosestPlayer() throws Exception {
        var alex = mock(Player.class);
        when(sender.hasPermission("hiddenarmor.toggle.other")).thenReturn(true);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer("Al")).thenReturn(alex);
            main.execute(sender, command, new String[]{"hide", "Al"});
            shortcut.execute(sender, command, new String[]{"Al"});
            verifyNoInteractions(manager);
            verify(messages, times(2)).message(sender, "%player-not-found%");
        }
    }

    @Test void completionsFilterPrefixesAndSuppressUnpermittedNames() {
        assertEquals(List.of("hide", "help"), completions.onTabComplete(sender, command, "ha", new String[]{"h"}));
        assertEquals(List.of(), completions.onTabComplete(sender, command, "ha", new String[]{"hide", ""}));
        assertEquals(List.of(), completions.onTabComplete(sender, command, "ha", new String[]{"help", ""}));
    }

    @Test void reloadNeedsItsOwnPermission() throws Exception {
        assertEquals(CommandStatus.NO_PERMISSION, main.execute(sender, command, new String[]{"reload"}));
        verify(plugin, never()).reloadConfig();
        verify(plugin, never()).reloadSettings();
    }

    @Test void togglesByNameRequireBothPermissionsAndUseTheExactTarget() throws Exception {
        var sam = mock(Player.class);
        when(sam.getName()).thenReturn("Sam");
        config.set("default-permissions.toggle", false);
        config.set("default-permissions.toggle-other", true);
        reload();
        assertEquals(CommandStatus.NO_PERMISSION, main.execute(sender, command, new String[]{"show", "Sam"}));
        when(sender.hasPermission("hiddenarmor.toggle")).thenReturn(true);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayerExact("Sam")).thenReturn(sam);
            assertEquals(CommandStatus.SUCCESS, main.execute(sender, command, new String[]{"HIDE", "Sam"}));
            assertEquals(CommandStatus.SUCCESS, main.execute(sender, command, new String[]{"SHOW", "Sam"}));
            assertEquals(CommandStatus.SUCCESS, shortcut.execute(sender, command, new String[]{"Sam"}));
            verify(manager).enablePlayer(sam, true);
            verify(manager).disablePlayer(sam, true);
            verify(manager).togglePlayer(sam, true);
            verify(manager, never()).togglePlayer(sender, true);
        }
    }

    @Test void visiblePlayerCompletionWorksForBothAliases() {
        Player sam = mock(Player.class);
        Player hidden = mock(Player.class);
        when(sam.getName()).thenReturn("Sam");
        when(hidden.getName()).thenReturn("Secret");
        when(sender.canSee(sam)).thenReturn(true);
        when(sender.hasPermission("hiddenarmor.toggle.other")).thenReturn(true);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(sam, hidden));
            assertEquals(List.of("Sam"), completions.onTabComplete(sender, command, "armor", new String[]{"SHOW", "s"}));
            when(command.getName()).thenReturn("togglearmor");
            assertEquals(List.of("Sam"), completions.onTabComplete(sender, command, "togglearmor", new String[]{""}));
            assertTrue(completions.onTabComplete(sender, command, "togglearmor", new String[]{"other", ""}).isEmpty());
        }
    }
}
