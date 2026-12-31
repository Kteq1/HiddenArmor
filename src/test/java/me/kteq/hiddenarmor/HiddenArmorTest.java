package me.kteq.hiddenarmor;

import me.kteq.hiddenarmor.handler.*;
import me.kteq.hiddenarmor.manager.PlayerManager;
import me.kteq.hiddenarmor.util.Metrics;
import org.bukkit.Server;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HiddenArmorTest {
    @Test void allDependenciesExistWhenEachBackendStarts() {
        testStartup(ProtocolLibHandler.class, "ProtocolLib");
        testStartup(PacketEventsHandler.class, "packetevents");
    }

    private <T extends PacketHandler> void testStartup(Class<T> handlerType, String name) {
        var plugin = mock(HiddenArmor.class, CALLS_REAL_METHODS);
        var server = mock(Server.class);
        var plugins = mock(PluginManager.class);
        var config = new YamlConfiguration();
        config.setDefaults(new YamlConfiguration());
        doReturn(server).when(plugin).getServer();
        doReturn(mock(PluginCommand.class)).when(plugin).getCommand(anyString());
        doReturn(config).when(plugin).getConfig();
        doNothing().when(plugin).saveDefaultConfig();
        doNothing().when(plugin).reloadConfig();
        doAnswer(call -> {
            call.<me.kteq.hiddenarmor.util.ConfigHolder>getArgument(0).loadConfig(config);
            return null;
        }).when(plugin).addConfigHolder(any());
        when(server.getPluginManager()).thenReturn(plugins);
        when(plugins.isPluginEnabled(name)).thenReturn(true);
        var online = mock(org.bukkit.entity.Player.class);
        var scheduler = mock(io.papermc.paper.threadedregions.scheduler.EntityScheduler.class);
        when(online.getScheduler()).thenReturn(scheduler);
        doReturn(java.util.List.of(online)).when(server).getOnlinePlayers();

        var updater = mock(ArmorUpdateHandler.class);
        try (var metrics = mockConstruction(Metrics.class);
             var messages = mockConstruction(MessageHandler.class);
             var players = mockConstruction(PlayerManager.class, (manager, context) -> {
                 assertSame(updater, plugin.getArmorUpdater());
                 assertNotNull(plugin.getMessageHandler());
             });
             var placeholders = mockConstruction(ArmorPlaceholderHandler.class);
             var handlers = mockConstruction(handlerType, (handler, context) -> {
                 when(handler.getArmorUpdater()).thenReturn(updater);
                 doAnswer(call -> {
                     assertSame(players.constructed().getFirst(), plugin.getPlayerManager());
                     assertSame(placeholders.constructed().getFirst(), plugin.getArmorPlaceholderHandler());
                     return null;
                 }).when(handler).init();
             })) {
            plugin.onEnable();
            var handler = handlers.constructed().getFirst();
            var manager = players.constructed().getFirst();
            var startup = inOrder(handler, scheduler);
            startup.verify(handler).init();
            startup.verify(scheduler).runDelayed(eq(plugin), any(), isNull(), eq(1L));
            plugin.onDisable();
            var order = inOrder(handler, manager);
            order.verify(handler).close();
            order.verify(manager).close();
            assertNull(plugin.getPlayerManager());
        }
    }
}
