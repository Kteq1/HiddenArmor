package me.kteq.hiddenarmor.listener;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.handler.ArmorUpdateHandler;
import me.kteq.hiddenarmor.manager.PlayerManager;
import org.bukkit.GameMode;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefreshTest {
    final HiddenArmor plugin = mock(HiddenArmor.class);
    final PlayerManager players = mock(PlayerManager.class);
    final ArmorUpdateHandler updates = mock(ArmorUpdateHandler.class);
    final Player player = mock(Player.class);
    final EntityScheduler scheduler = mock(EntityScheduler.class);
    final List<Consumer<ScheduledTask>> nextTick = new ArrayList<>();
    final PlayerGameModeChangeEvent event = mock(PlayerGameModeChangeEvent.class);

    org.mockito.MockedStatic<org.bukkit.Bukkit> bukkit;
    @AfterEach void reset() { bukkit.close(); }

    @BeforeEach void setup() {
        bukkit = mockStatic(org.bukkit.Bukkit.class);
        var global = mock(org.bukkit.scheduler.BukkitScheduler.class);
        var task = mock(org.bukkit.scheduler.BukkitTask.class);
        bukkit.when(org.bukkit.Bukkit::getScheduler).thenReturn(global);
        when(global.runTaskLater(eq(plugin), any(Runnable.class), anyLong())).thenReturn(task);
        var server = mock(Server.class);
        var plugins = mock(PluginManager.class);
        when(server.getPluginManager()).thenReturn(plugins);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getPlayerManager()).thenReturn(players);
        when(plugin.getArmorUpdater()).thenReturn(updates);
        when(players.isEnabled(player)).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
        when(server.getPlayer(player.getUniqueId())).thenReturn(player);
        when(player.getScheduler()).thenReturn(scheduler);
        when(scheduler.runDelayed(eq(plugin), any(), isNull(), eq(1L))).thenAnswer(call -> {
            nextTick.add(call.getArgument(1));
            return null;
        });
        when(event.getPlayer()).thenReturn(player);
        when(event.getNewGameMode()).thenReturn(GameMode.CREATIVE);
    }

    @Test void creativeIsOnlyAVisualOverrideEvenIfThePluginStopsBeforeTheNextTick() {
        var listener = new GameModeListener(plugin);
        listener.onGameModeChange(event);
        verify(players, never()).disablePlayer(any(), anyBoolean());
        assertEquals(1, nextTick.size());
        verifyNoInteractions(updates);
        when(plugin.isEnabled()).thenReturn(false);
        nextTick.getFirst().accept(null);
        verifyNoInteractions(updates);
        verify(players, never()).disablePlayer(any(), anyBoolean());
        verify(players, never()).enablePlayer(any(), anyBoolean());
    }

    @Test void nextTickRefreshUsesCurrentStateAndSkipsDisconnectedSessions() {
        var listener = new GameModeListener(plugin);
        listener.onGameModeChange(event);
        nextTick.getFirst().accept(null);
        when(event.getNewGameMode()).thenReturn(GameMode.SURVIVAL);
        listener.onGameModeChange(event);
        when(player.isOnline()).thenReturn(false);
        nextTick.getLast().accept(null);
        verify(updates).updatePlayer(player);
        verify(players, never()).enablePlayer(any(), anyBoolean());
        verify(players, never()).disablePlayer(any(), anyBoolean());
    }

    @Test void oldPlayerAndPluginSessionsCannotRefreshTheirReplacements() {
        var listener = new GameModeListener(plugin);
        listener.onGameModeChange(event);
        var replacement = mock(Player.class);
        var uuid = player.getUniqueId();
        when(replacement.getUniqueId()).thenReturn(uuid);
        when(plugin.getServer().getPlayer(player.getUniqueId())).thenReturn(replacement);
        nextTick.getFirst().accept(null);
        verifyNoInteractions(updates);
        when(plugin.getServer().getPlayer(player.getUniqueId())).thenReturn(player);
        listener.onGameModeChange(event);
        when(plugin.getPlayerManager()).thenReturn(mock(PlayerManager.class));
        nextTick.getLast().accept(null);
        verifyNoInteractions(updates);
    }
}
