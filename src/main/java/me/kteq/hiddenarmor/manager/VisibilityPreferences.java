package me.kteq.hiddenarmor.manager;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Packet threads read live preferences. Only the writer touches the loaded YAML. */
final class VisibilityPreferences implements AutoCloseable {
    private static final String KEY = "enabled-players";
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();
    private final List<Object> unrecognized = new ArrayList<>();
    private final Path path;
    private final Logger logger;
    private final YamlConfiguration data = new YamlConfiguration();
    private final Object writeLock = new Object();
    private final ScheduledThreadPoolExecutor writer;
    private boolean scheduled;
    private boolean dirty;
    private boolean closed;

    VisibilityPreferences(Path path, Logger logger) {
        this.path = path.toAbsolutePath();
        this.logger = logger;
        read();
        writer = new ScheduledThreadPoolExecutor(1, task -> {
            Thread thread = new Thread(task, "HiddenArmor preferences");
            thread.setDaemon(true);
            return thread;
        });
        writer.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
    }

    private void read() {
        try {
            data.load(path.toFile());
        } catch (IOException | InvalidConfigurationException error) {
            throw new IllegalStateException("Could not read " + path + ". The file has not been changed.", error);
        }
        if (data.contains(KEY) && !data.isList(KEY)) {
            throw new IllegalStateException("Expected a list of player IDs in " + path);
        }
        for (Object value : data.getList(KEY, Collections.emptyList())) {
            if (value instanceof String) {
                String text = ((String) value).trim();
                try {
                    UUID uuid = UUID.fromString(text);
                    if (uuid.toString().equalsIgnoreCase(text)) {
                        hidden.add(uuid);
                        continue;
                    }
                } catch (IllegalArgumentException ignored) {
                    // Preserve malformed entries so an administrator can repair them.
                }
            }
            unrecognized.add(value);
        }
        if (!unrecognized.isEmpty()) logger.warning("Ignored and preserved " + unrecognized.size()
                + " invalid player IDs in " + path);
    }

    boolean isHidden(UUID uuid) {
        return uuid != null && hidden.contains(uuid);
    }

    synchronized boolean setHidden(UUID uuid, boolean hide) {
        if (closed || !(hide ? hidden.add(uuid) : hidden.remove(uuid))) return false;
        dirty = true;
        if (!scheduled) schedule(250);
        return true;
    }

    synchronized boolean toggle(UUID uuid) {
        boolean hide = !isHidden(uuid);
        setHidden(uuid, hide);
        return hide;
    }

    private void schedule(long delayMillis) {
        scheduled = true;
        writer.schedule(() -> {
            boolean success = flush();
            synchronized (this) {
                scheduled = false;
                if (dirty && !closed) schedule(success ? 250 : 10000);
            }
        }, delayMillis, TimeUnit.MILLISECONDS);
    }

    /** Serialize snapshots and disk writes, including the final shutdown flush.
     * Changes during a write mark the next snapshot dirty without waiting for I/O. */
    boolean flush() {
        synchronized (writeLock) {
            List<UUID> snapshot;
            synchronized (this) {
                if (!dirty) return true;
                snapshot = new ArrayList<>(hidden);
                dirty = false;
            }
            try {
                Collections.sort(snapshot);
                List<Object> entries = new ArrayList<>();
                for (UUID uuid : snapshot) entries.add(uuid.toString());
                entries.addAll(unrecognized);
                data.set(KEY, entries);
                replaceFile();
                return true;
            } catch (IOException | RuntimeException error) {
                synchronized (this) { dirty = true; }
                logger.log(Level.WARNING, "Could not save armor visibility to " + path, error);
                return false;
            }
        }
    }

    private void replaceFile() throws IOException {
        Path temp = Files.createTempFile(path.getParent(), "enabled-players-", ".tmp");
        try {
            data.save(temp.toFile());
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            closed = true;
            writer.shutdown();
        }
        flush();
    }
}
