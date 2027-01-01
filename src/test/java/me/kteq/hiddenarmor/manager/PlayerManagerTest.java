package me.kteq.hiddenarmor.manager;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.handler.ArmorUpdateHandler;
import me.kteq.hiddenarmor.handler.MessageHandler;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlayerManagerTest {
    @TempDir Path directory;
    final UUID id = UUID.randomUUID();
    final HiddenArmor plugin = mock(HiddenArmor.class);
    final ArmorUpdateHandler updates = mock(ArmorUpdateHandler.class);
    final Player player = mock(Player.class);
    Path file;
    PlayerManager manager;

    @AfterEach void shutdown() {
        if (manager != null) manager.close();
    }

    @BeforeEach void setup() throws Exception {
        file = directory.resolve("enabled-players.yml");
        Files.writeString(file, "enabled-players:\n");
        when(plugin.getDataFolder()).thenReturn(directory.toFile());
        when(plugin.getArmorUpdater()).thenReturn(updates);
        var server = mock(org.bukkit.Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.isOwnedByCurrentRegion(any(Player.class))).thenReturn(true);
        MessageHandler messages = mock(MessageHandler.class);
        when(plugin.getMessageHandler()).thenReturn(messages);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(player.getUniqueId()).thenReturn(id);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
    }

    @Test void oneDamagedEntryCannotDisableAllOtherPlayers() throws Exception {
        Files.writeString(file, "enabled-players:\n- broken\n- " + id + "\nforeign-key: keep\n");
        manager = new PlayerManager(plugin);
        assertTrue(manager.isEnabled(player));
        manager.disablePlayer(player, false);
        manager.saveCurrentEnabledPlayers();
        var persisted = YamlConfiguration.loadConfiguration(file.toFile());
        assertEquals(List.of("broken"), persisted.getStringList("enabled-players"));
        assertEquals("keep", persisted.getString("foreign-key"));
    }

    @Test void invalidYamlCannotBeSilentlyReplacedWithAnEmptyProfile() throws Exception {
        String malformed = "enabled-players: [\n";
        Files.writeString(file, malformed);
        try (var bukkit = mockStatic(org.bukkit.Bukkit.class)) {
            bukkit.when(org.bukkit.Bukkit::getLogger).thenReturn(Logger.getAnonymousLogger());
            assertThrows(IllegalStateException.class, () -> new PlayerManager(plugin));
        }
        assertEquals(malformed, Files.readString(file));
    }

    @Test void untouchedFilesAreNotOverwrittenAtShutdown() throws Exception {
        String initial = "# do not rewrite\nenabled-players: [" + id + "]\n";
        Files.writeString(file, initial);
        manager = new PlayerManager(plugin);
        manager.enablePlayer(player, true);
        manager.saveCurrentEnabledPlayers();
        assertEquals(initial, Files.readString(file));
        verifyNoInteractions(updates);
    }

    @Test void togglesSurviveImmediateShutdownAndReconnectByUuid() {
        manager = new PlayerManager(plugin);
        manager.togglePlayer(player, false);
        manager.close();
        manager = new PlayerManager(plugin);
        var reconnected = mock(Player.class);
        when(reconnected.getUniqueId()).thenReturn(id);
        assertTrue(manager.isEnabled(reconnected));
        manager.togglePlayer(reconnected, false);
        manager.close();
        manager = new PlayerManager(plugin);
        assertFalse(manager.isEnabled(player));
    }

    @Test void temporaryOverridesNeverMutateTheStoredChoice() {
        manager = new PlayerManager(plugin);
        manager.enablePlayer(player, false);
        assertFalse(manager.isArmorVisible(player));
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        assertTrue(manager.isArmorVisible(player));
        when(player.isInvisible()).thenReturn(true);
        assertTrue(manager.isArmorVisible(player));
        var config = new YamlConfiguration();
        config.set("invisibility-potion.always-hide-gear", true);
        manager.loadConfig(config);
        assertFalse(manager.isArmorVisible(player));
        assertTrue(manager.isEnabled(player));
        when(player.getUniqueId()).thenThrow(new UnsupportedOperationException("temporary player"));
        when(player.isInvisible()).thenThrow(new UnsupportedOperationException("temporary player"));
        assertTrue(manager.isArmorVisible(player));
        assertFalse(manager.isEnabled(player));
        assertTrue(manager.isArmorVisible(null));
        verify(updates).updatePlayer(player);
    }

    @Test void dirtyChoicesReachDiskWhilePlayersAreStillOnline() throws Exception {
        manager = new PlayerManager(plugin);
        try (var watch = directory.getFileSystem().newWatchService()) {
            directory.register(watch, java.nio.file.StandardWatchEventKinds.ENTRY_CREATE,
                    java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY);
            manager.enablePlayer(player, false);
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
            while (System.nanoTime() < deadline) {
                var key = watch.poll(1, java.util.concurrent.TimeUnit.SECONDS);
                if (key != null) {
                    key.pollEvents();
                    key.reset();
                }
                if (Files.readString(file).contains(id.toString())) break;
            }
            assertTrue(Files.readString(file).contains(id.toString()));
        }
    }

    @Test void closedManagerIgnoresAnAlreadyDispatchedToggle() {
        manager = new PlayerManager(plugin);
        manager.close();
        manager.togglePlayer(player, true);
        verifyNoInteractions(updates, plugin.getMessageHandler());
        assertFalse(manager.isEnabled(player));
    }

    @Test void rejectedWriteCanRetryWithoutLosingTheSelectionOrLeavingTemporaryFiles() throws Exception {
        try (var store = new VisibilityPreferences(file, plugin.getLogger())) {
            store.setHidden(id, true);
            var backup = Files.move(file, directory.resolve("before.yml"));
            Files.createDirectory(file);
            assertFalse(store.flush());
            assertTrue(store.isHidden(id));
            Files.delete(file);
            Files.move(backup, file);
            assertTrue(store.flush());
        }
        try (var paths = Files.list(directory)) {
            assertEquals(List.of(file), paths.toList());
        }
        assertEquals(List.of(id.toString()), YamlConfiguration.loadConfiguration(file.toFile())
                .getStringList("enabled-players"));
    }

    @Test void concurrentChangesAndSnapshotsResolveToTheLastCompleteSet() throws Exception {
        var ids = java.util.stream.IntStream.range(0, 8).mapToObj(i -> UUID.randomUUID()).toList();
        var store = new VisibilityPreferences(file, plugin.getLogger());
        try (store; var executor = java.util.concurrent.Executors.newFixedThreadPool(ids.size())) {
            var start = new java.util.concurrent.CountDownLatch(1);
            var tasks = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (UUID uuid : ids) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < 501; i++) {
                        store.toggle(uuid);
                        store.toggle(id);
                        if (i % 160 == 0) assertTrue(store.flush());
                        store.isHidden(id);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (var task : tasks) task.get(10, java.util.concurrent.TimeUnit.SECONDS);
        }
        try (var reopened = new VisibilityPreferences(file, plugin.getLogger())) {
            assertFalse(reopened.isHidden(id));
            for (UUID uuid : ids) assertTrue(reopened.isHidden(uuid));
        }
        var expected = ids.stream().sorted().map(UUID::toString).toList();
        assertEquals(expected, YamlConfiguration.loadConfiguration(file.toFile()).getStringList("enabled-players"));
    }
}
