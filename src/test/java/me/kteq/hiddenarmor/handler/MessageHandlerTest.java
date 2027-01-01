package me.kteq.hiddenarmor.handler;

import me.kteq.hiddenarmor.HiddenArmor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MessageHandlerTest {
    @TempDir Path root;
    final HiddenArmor plugin = mock(HiddenArmor.class);
    final ConsoleCommandSender console = mock(ConsoleCommandSender.class);
    MessageHandler messages;

    @BeforeEach void setup() throws Exception {
        when(plugin.getDataFolder()).thenReturn(root.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(plugin.getResource("locale/en_us.yml")).thenAnswer(call -> new ByteArrayInputStream(
                "fallback: Bundled\nhello: Hello\n".getBytes(StandardCharsets.UTF_8)));
        Path dir = Files.createDirectories(root.resolve("locale"));
        Files.writeString(dir.resolve("en_us.yml"),
                "hello: Hello\namount: 'Cost $5 at C:\\Items'\nstate: '%player% is %visibility%'\nshown: Shown\n");
        Files.writeString(dir.resolve("pt_br.yml"), "hello: Olá\n");
        messages = new MessageHandler(plugin, "Prefix ");
        messages.setDefaultLocale("en_us");
    }

    @Test void literalDollarSignsBackslashesAndUserValuesAreSafe() {
        messages.message(console, "%amount%");
        verify(console).sendMessage("Cost $5 at C:\\Items");
        messages.message(console, "%state%", true, Map.of("player", "$1\\Alex", "visibility", "%shown%"));
        verify(console).sendMessage("Prefix $1\\Alex is Shown");
    }

    @Test void resourceIsLoadedOnceForAllMessagesIncludingMissingKeys() {
        for (int n = 0; n < 10; n++) messages.message(console, "%hello% %fallback% %unknown%");
        verify(console, times(10)).sendMessage("Hello Bundled %unknown%");
        verify(plugin).getResource("locale/en_us.yml");
    }

    @Test void clientLocaleNormalizesCaseAndSeparatorsAndFallsBackPerKey() {
        Player player = mock(Player.class);
        Player.Spigot output = mock(Player.Spigot.class);
        when(player.spigot()).thenReturn(output);
        when(player.getLocale()).thenReturn("PT-br");
        messages.message(player, "%hello% %shown% %fallback%");
        var text = ArgumentCaptor.forClass(BaseComponent.class);
        verify(output).sendMessage(eq(ChatMessageType.CHAT), text.capture());
        assertEquals("Olá Shown Bundled", text.getValue().toPlainText());
    }

    @Test void feedbackReachesOtherCommandSendersToo() {
        var sender = mock(CommandSender.class);
        messages.message(sender, "%hello%");
        verify(sender).sendMessage("Hello");
    }

    @Test void badTranslationReloadKeepsTheLastGoodLocaleAndRecoversOnRepair() throws Exception {
        Path file = root.resolve("locale/pt_br.yml");
        messages.setDefaultLocale("pt-BR");
        Files.writeString(file, "hello: [\n");
        messages.reloadLocales();
        messages.message(console, "%hello% %shown%");
        verify(console).sendMessage("Olá Shown");
        Files.writeString(file, "hello: Oi\n");
        Files.writeString(root.resolve("locale/readme.txt"), "hello: Ignore me\n");
        Files.createDirectory(root.resolve("locale/other.yml"));
        messages.reloadLocales();
        messages.message(console, "%hello% %fallback%");
        verify(console).sendMessage("Oi Bundled");
        verify(plugin).getResource("locale/en_us.yml");
    }
}
