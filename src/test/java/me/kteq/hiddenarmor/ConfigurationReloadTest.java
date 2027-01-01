package me.kteq.hiddenarmor;

import me.kteq.hiddenarmor.command.HiddenArmorCommand;
import me.kteq.hiddenarmor.handler.MessageHandler;
import me.kteq.hiddenarmor.util.ConfigHolder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConfigurationReloadTest {
    @TempDir Path folder;
    final HiddenArmor plugin = mock(HiddenArmor.class, CALLS_REAL_METHODS);
    final Logger logger = mock(Logger.class);
    final MessageHandler messages = mock(MessageHandler.class);
    final PluginCommand command = mock(PluginCommand.class);
    final CommandSender admin = mock(CommandSender.class);
    Path file;

    @BeforeEach void setup() throws Exception {
        file = folder.resolve("config.yml");
        doReturn(folder.toFile()).when(plugin).getDataFolder();
        doReturn(logger).when(plugin).getLogger();
        doReturn(messages).when(plugin).getMessageHandler();
        doReturn(command).when(plugin).getCommand("hiddenarmor");
        doAnswer(call -> getClass().getResourceAsStream("/config.yml")).when(plugin).getResource("config.yml");
        doNothing().when(plugin).saveDefaultConfig();
        when(admin.hasPermission("hiddenarmor.reload")).thenReturn(true);
        Files.writeString(file, "default-permissions:\n  toggle: false\nignore:\n  worlds: [Lobby]\n");
        plugin.reloadConfig();
    }

    @Test void badStartupFileIsRejectedWithoutOverwritingIt() throws Exception {
        plugin.onDisable();
        String invalid = "default-permissions: {toggle: disabled}\n";
        Files.writeString(file, invalid);
        assertThrows(IllegalStateException.class, plugin::reloadConfig);
        assertEquals(invalid, Files.readString(file));
    }

    @Test void failedReloadKeepsPermissionsAndVisibilityUntilTheFileIsRepaired() throws Exception {
        var executor = new HiddenArmorCommand(plugin, "hiddenarmor");
        executor.setPermission("hiddenarmor");
        var original = plugin.getConfig();
        var listener = mock(ConfigHolder.class);
        plugin.addConfigHolder(listener);
        clearInvocations(listener);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getLogger).thenReturn(logger);
            for (String invalid : List.of("ignore: [", "ignore: {worlds: Lobby}", "ignore: {worlds: [42]}",
                    "default-permissions: {toggle: typo}", "invisibility-potion: true",
                    "ignore: {elytra: [false]}", "locale: {default-locale: 3}")) {
                Files.writeString(file, invalid);
                executor.execute(admin, command, new String[]{"reload"});
                assertFalse(plugin.getConfig().getBoolean("default-permissions.toggle"), invalid);
                assertEquals(List.of("Lobby"), plugin.getConfig().getStringList("ignore.worlds"));
                assertSame(original, plugin.getConfig(), invalid);
                assertEquals(invalid, Files.readString(file));
                verifyNoInteractions(listener);
                verify(messages).message(admin, "%reload-failed%", true);
                verify(messages, never()).reloadLocales();
                clearInvocations(messages);
            }
        }
        Files.writeString(file, "ignore:\n  worlds: [Arena]\n");
        executor.execute(admin, command, new String[]{"reload"});
        assertEquals(List.of("Arena"), plugin.getConfig().getStringList("ignore.worlds"));
        assertTrue(plugin.getConfig().getBoolean("default-permissions.toggle"));
        verify(listener).loadConfig(plugin.getConfig());
        verify(messages).reloadLocales();
        verify(messages).message(admin, "%reload-success%", true);
    }
}
