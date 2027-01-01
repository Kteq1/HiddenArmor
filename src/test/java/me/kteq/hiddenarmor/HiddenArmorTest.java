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
    @Test void descriptorAllowsFoliaToLoadThePlugin() throws Exception {
        var descriptor = new YamlConfiguration();
        try (var stream = getClass().getResourceAsStream("/plugin.yml")) {
            assertNotNull(stream);
            descriptor.load(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8));
        }
        assertTrue(descriptor.getBoolean("folia-supported"));
    }

    @Test void allDependenciesExistWhenEachBackendStarts() {
        for (boolean regionized : new boolean[]{false, true}) {
            testStartup(ProtocolLibHandler.class, "ProtocolLib", regionized);
            testStartup(PacketEventsHandler.class, "packetevents", regionized);
        }
    }

    private <T extends PacketHandler> void testStartup(Class<T> handlerType, String name, boolean regionized) {
        var plugin = mock(HiddenArmor.class, CALLS_REAL_METHODS);
        var server = mock(Server.class);
        var plugins = mock(PluginManager.class);
        var config = new YamlConfiguration();
        config.setDefaults(new YamlConfiguration());
        doReturn(server).when(plugin).getServer();
        doReturn(regionized).when(plugin).isRegionized();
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
            assertEquals(regionized ? 0 : 1, metrics.constructed().size());
            var handler = handlers.constructed().getFirst();
            var manager = players.constructed().getFirst();
            var startup = inOrder(handler, scheduler);
            startup.verify(handler).init();
            startup.verify(scheduler).runDelayed(eq(plugin), any(), isNull(), eq(1L));
            startup.verify(scheduler).runAtFixedRate(eq(plugin), any(), isNull(), eq(20L), eq(20L));
            plugin.onDisable();
            var order = inOrder(handler, manager);
            order.verify(handler).close();
            order.verify(manager).close();
            assertNull(plugin.getPlayerManager());
            assertNull(plugin.getArmorUpdater());
            assertNull(plugin.getArmorPlaceholderHandler());
            assertNull(plugin.getMessageHandler());
        }
    }
}
