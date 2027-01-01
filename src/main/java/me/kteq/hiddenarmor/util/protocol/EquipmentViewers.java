package me.kteq.hiddenarmor.util.protocol;

import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** Select recipients on the wearer's region without reading other entities' locations. */
public final class EquipmentViewers {
    private static final boolean TRACKING = hasTrackingApi();

    private EquipmentViewers() {}

    public static void forEach(Player wearer, Consumer<Player> send) {
        if (!TRACKING) {
            legacy(wearer, send);
            return;
        }
        for (Player viewer : wearer.getTrackedBy()) {
            if (viewer != wearer) send.accept(viewer);
        }
    }

    static void legacy(Player wearer, Consumer<Player> send) {
        for (Player viewer : wearer.getWorld().getPlayers()) {
            if (viewer != wearer && viewer.canSee(wearer)) send.accept(viewer);
        }
    }

    private static boolean hasTrackingApi() {
        try {
            Player.class.getMethod("getTrackedBy");
            return true;
        } catch (NoSuchMethodException ignored) {
            return false;
        }
    }
}
