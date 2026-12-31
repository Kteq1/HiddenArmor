package me.kteq.hiddenarmor.manager;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.handler.ArmorUpdateHandler;
import me.kteq.hiddenarmor.listener.WorldChangeListener;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VisibilityRefreshTest {
    @TempDir Path folder;
    final HiddenArmor plugin = mock(HiddenArmor.class);
    final ArmorUpdateHandler updater = mock(ArmorUpdateHandler.class);
    final Player player = mock(Player.class);
    final World world = mock(World.class);
    final YamlConfiguration config = new YamlConfiguration();
    final List<Consumer<ScheduledTask>> pending = new ArrayList<>();
    PlayerManager manager;

    @BeforeEach void setup() throws Exception {
        var server = mock(Server.class);
        var scheduler = mock(EntityScheduler.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
        when(plugin.getDataFolder()).thenReturn(folder.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(plugin.getArmorUpdater()).thenReturn(updater);
        when(plugin.isEnabled()).thenReturn(true);
        doReturn(List.of(player)).when(server).getOnlinePlayers();
        when(player.getScheduler()).thenReturn(scheduler);
        when(player.isOnline()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(server.getPlayer(any(UUID.class))).thenReturn(player);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getWorld()).thenReturn(world);
        when(world.getName()).thenReturn("Arena");
        when(scheduler.runDelayed(eq(plugin), any(), isNull(), eq(1L))).thenAnswer(call -> {
            pending.add(call.getArgument(1));
            return null;
        });
        Files.writeString(folder.resolve("enabled-players.yml"), "enabled-players: [" + player.getUniqueId() + "]\n");
        manager = new PlayerManager(plugin);
        when(plugin.getPlayerManager()).thenReturn(manager);
        manager.loadConfig(config);
        assertTrue(pending.isEmpty(), "startup must not dispatch before the packet listeners register");
    }

    @AfterEach void close() {
        if (manager != null) manager.close();
    }

    private void tick() {
        pending.forEach(task -> task.accept(null));
        pending.clear();
    }

    @Test void reloadRefreshesOnlyPlayersWhoseWorldOverrideChanges() {
        config.set("ignore.worlds", List.of("Lobby"));
        manager.loadConfig(config);
        tick();
        verifyNoInteractions(updater);

        config.set("ignore.worlds", List.of("Arena"));
        manager.loadConfig(config);
        assertTrue(manager.isArmorVisible(player));
        verifyNoInteractions(updater);
        tick();
        verify(updater).updatePlayer(player);

        config.set("ignore.worlds", List.of());
        manager.loadConfig(config);
        tick();
        verify(updater, times(2)).updatePlayer(player);
        assertFalse(manager.isArmorVisible(player));
        assertTrue(manager.isEnabled(player));
    }

    @Test void leavingAnIgnoredWorldDuringReloadUsesTheLastDisplayedState() {
        config.set("ignore.worlds", List.of("Arena"));
        manager.loadConfig(config);
        tick();
        assertTrue(manager.isArmorVisible(player));
        clearInvocations(updater);

        config.set("ignore.worlds", List.of());
        manager.loadConfig(config);
        var source = mock(World.class);
        when(source.getName()).thenReturn("Arena");
        when(world.getName()).thenReturn("Lobby");
        new WorldChangeListener(plugin).onWorldChange(new PlayerChangedWorldEvent(player, source));
        tick();

        assertFalse(manager.isArmorVisible(player));
        verify(updater).updatePlayer(player);
    }

    @Test void joinAndSameWorldRespawnRefreshAfterInventoryAndPotionStateSettle() {
        var listener = new me.kteq.hiddenarmor.listener.PlayerSessionListener(plugin);
        var join = mock(org.bukkit.event.player.PlayerJoinEvent.class);
        var respawn = mock(org.bukkit.event.player.PlayerRespawnEvent.class);
        when(join.getPlayer()).thenReturn(player);
        when(respawn.getPlayer()).thenReturn(player);
        when(player.isInvisible()).thenReturn(true);
        listener.onJoin(join);
        verifyNoInteractions(updater);
        tick();
        verify(updater).updatePlayer(player);
        listener.onRespawn(respawn);
        when(player.isInvisible()).thenReturn(false);
        tick();
        verify(updater, times(2)).updatePlayer(player);
        assertFalse(manager.isArmorVisible(player));
        assertTrue(manager.isEnabled(player));
    }

    private void wear(Material... materials) {
        var inventory = mock(PlayerInventory.class);
        var worn = new ItemStack[4];
        for (int i = 0; i < materials.length; i++) {
            worn[i] = mock(ItemStack.class);
            when(worn[i].getType()).thenReturn(materials[i]);
        }
        when(inventory.getArmorContents()).thenReturn(worn);
        when(player.getInventory()).thenReturn(inventory);
    }

    @Test void unaffectedEquipmentDoesNotTriggerABroadcast() {
        wear(Material.DIAMOND_BOOTS);
        config.set("ignore.leather-armor", true);
        manager.loadConfig(config);
        tick();
        verifyNoInteractions(updater);
    }

    @Test void everyEquipmentExceptionAppliesWithoutReequipping() {
        wear(Material.LEATHER_BOOTS, Material.ELYTRA, Material.TURTLE_HELMET);
        int changes = 0;
        for (String setting : List.of("ignore.leather-armor", "ignore.turtle-helmet", "ignore.elytra")) {
            config.set(setting, true);
            manager.loadConfig(config);
            tick();
            verify(updater, times(++changes)).updatePlayer(player);
        }
        config.set("default-permissions.toggle", true);
        config.set("locale.default-locale", "pt-br");
        manager.loadConfig(config);
        assertTrue(pending.isEmpty());
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        config.set("ignore.elytra", false);
        manager.loadConfig(config);
        tick();
        verify(updater, times(changes)).updatePlayer(player);
    }

    @Test void worldChangesRespectCreativePotionAndPreferenceOverrides() {
        var listener = new WorldChangeListener(plugin);
        var source = mock(World.class);
        when(source.getName()).thenReturn("Lobby");
        var event = new PlayerChangedWorldEvent(player, source);
        var hidden = player.getUniqueId();
        var shown = UUID.randomUUID();
        for (int mask = 0; mask < 64; mask++) {
            boolean fromIgnored = (mask & 1) != 0;
            boolean toIgnored = (mask & 2) != 0;
            boolean enabled = (mask & 4) != 0;
            boolean creative = (mask & 8) != 0;
            boolean invisible = (mask & 16) != 0;
            boolean alwaysHide = (mask & 32) != 0;
            when(player.getUniqueId()).thenReturn(enabled ? hidden : shown);
            when(player.getGameMode()).thenReturn(creative ? GameMode.CREATIVE : GameMode.SURVIVAL);
            when(player.isInvisible()).thenReturn(invisible);
            var worlds = new ArrayList<String>();
            if (fromIgnored) worlds.add("Lobby");
            if (toIgnored) worlds.add("Arena");
            config.set("ignore.worlds", worlds);
            config.set("invisibility-potion.always-hide-gear", alwaysHide);
            manager.loadConfig(config);
            tick();
            clearInvocations(updater);

            listener.onWorldChange(event);
            boolean wouldHide = invisible ? alwaysHide : enabled && !creative;
            int expected = fromIgnored != toIgnored && wouldHide ? 1 : 0;
            assertEquals(expected, pending.size(), "world transition " + mask);
            verifyNoInteractions(updater);
            tick();
            verify(updater, times(expected)).updatePlayer(player);
            assertEquals(enabled, manager.isEnabled(player));
        }
    }

    @Test void potionRuleRefreshesInvisiblePlayersWithoutSavedPreferences() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isInvisible()).thenReturn(true);
        for (boolean hide : List.of(true, false)) {
            config.set("invisibility-potion.always-hide-gear", hide);
            manager.loadConfig(config);
            tick();
            assertEquals(!hide, manager.isArmorVisible(player));
            assertFalse(manager.isEnabled(player));
        }
        verify(updater, times(2)).updatePlayer(player);
    }

    @Test void disconnectOrPluginShutdownCancelsQueuedRefreshes() {
        config.set("ignore.worlds", List.of("Arena"));
        manager.loadConfig(config);
        assertEquals(1, pending.size());
        when(player.isOnline()).thenReturn(false);
        tick();
        when(player.isOnline()).thenReturn(true);
        config.set("ignore.worlds", List.of());
        manager.loadConfig(config);
        assertEquals(1, pending.size());
        when(plugin.isEnabled()).thenReturn(false);
        tick();
        verifyNoInteractions(updater);
    }
}
