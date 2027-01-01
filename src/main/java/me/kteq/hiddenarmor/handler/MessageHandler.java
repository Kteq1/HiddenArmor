package me.kteq.hiddenarmor.handler;

import me.kteq.hiddenarmor.HiddenArmor;
import me.kteq.hiddenarmor.util.ConfigHolder;
import me.kteq.hiddenarmor.util.StrUtil;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MessageHandler implements ConfigHolder {
    private static final Pattern TOKEN = Pattern.compile("%([a-zA-Z0-9_-]+)%");
    private final Plugin plugin;
    private final Map<String, String> bundled;
    private volatile Map<String, Map<String, String>> locales = Collections.emptyMap();
    private volatile String defaultLocale = "en_us";
    private String prefix;

    public MessageHandler(HiddenArmor plugin, String prefix) {
        this.plugin = plugin;
        setPrefix(prefix);
        bundled = loadBundled();
        plugin.addConfigHolder(this);
        reloadLocales();
    }

    private Map<String, String> loadBundled() {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream stream = plugin.getResource("locale/en_us.yml")) {
            if (stream == null) throw new IllegalStateException("Missing bundled English messages");
            yaml.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException error) {
            throw new IllegalStateException("Could not read bundled English messages", error);
        }
        return messages(yaml);
    }

    private static Map<String, String> messages(FileConfiguration yaml) {
        Map<String, String> strings = new HashMap<>();
        for (String key : yaml.getKeys(false)) {
            if (yaml.isString(key)) strings.put(key, yaml.getString(key));
        }
        return Collections.unmodifiableMap(strings);
    }

    public void reloadLocales() {
        File folder = new File(plugin.getDataFolder(), "locale");
        for (String name : Arrays.asList("en_us.yml", "pt_br.yml")) {
            if (!new File(folder, name).exists()) plugin.saveResource("locale/" + name, false);
        }

        File[] files = folder.listFiles(file -> file.isFile() && file.getName().endsWith(".yml"));
        if (files == null) {
            plugin.getLogger().warning("Could not read " + folder + ". Keeping existing messages.");
            return;
        }
        Arrays.sort(files);
        Map<String, Map<String, String>> next = new HashMap<>();
        for (File file : files) {
            String name = file.getName();
            String locale = normalize(name.substring(0, name.length() - 4));
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.load(file);
                next.put(locale, messages(yaml));
            } catch (IOException | InvalidConfigurationException error) {
                plugin.getLogger().log(Level.WARNING, "Could not load language file " + file, error);
                if (locales.containsKey(locale)) next.put(locale, locales.get(locale));
            }
        }
        locales = Collections.unmodifiableMap(next);
    }

    private static String normalize(String locale) {
        return locale == null ? "" : locale.toLowerCase(Locale.ROOT).replace('-', '_');
    }

    public void setDefaultLocale(String defaultLocale) {
        this.defaultLocale = normalize(defaultLocale);
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public void message(CommandSender sender, String message) {
        message(ChatMessageType.CHAT, sender, message, false);
    }

    public void message(CommandSender sender, String message, boolean prefix) {
        message(ChatMessageType.CHAT, sender, message, prefix);
    }

    public void message(CommandSender sender, String message, boolean prefix, Map<String, String> values) {
        message(ChatMessageType.CHAT, sender, message, prefix, values);
    }

    public void message(ChatMessageType type, CommandSender sender, String message, boolean prefix) {
        message(type, sender, message, prefix, Collections.emptyMap());
    }

    public void message(ChatMessageType type, CommandSender sender, String message, boolean prefix, Map<String, String> values) {
        Map<String, Map<String, String>> current = locales;
        String fallback = defaultLocale;
        String locale = sender instanceof Player ? normalize(((Player) sender).getLocale()) : fallback;
        Function<String, String> translation = key -> {
            String value = current.getOrDefault(locale, Collections.emptyMap()).get(key);
            if (value == null) value = current.getOrDefault(fallback, Collections.emptyMap()).get(key);
            if (value == null) value = current.getOrDefault("en_us", Collections.emptyMap()).get(key);
            return value != null ? value : bundled.get(key);
        };

        String text = replace(message, key -> values.containsKey(key) ? null : translation.apply(key));
        if (!values.isEmpty()) {
            text = replace(text, key -> values.containsKey(key) ? replace(values.get(key), translation) : null);
        }
        text = StrUtil.color(prefix ? this.prefix + text : text);
        if (sender instanceof Player) {
            ((Player) sender).spigot().sendMessage(type, new TextComponent(text));
        } else if (type == ChatMessageType.CHAT) {
            sender.sendMessage(text);
        }
    }

    private static String replace(String message, Function<String, String> lookup) {
        Matcher matcher = TOKEN.matcher(message);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String value = lookup.apply(matcher.group(1));
            if (value != null) matcher.appendReplacement(output, Matcher.quoteReplacement(value));
        }
        return matcher.appendTail(output).toString();
    }

    @Override
    public void loadConfig(FileConfiguration config) {
        setDefaultLocale(config.getString("locale.default-locale", "en_us"));
    }
}
