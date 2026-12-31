package me.kteq.hiddenarmor.handler;

import me.kteq.hiddenarmor.util.ItemUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/** One immutable set of equipment exceptions for both packet backends. */
public final class EquipmentRules {
    private final boolean ignoreLeather;
    private final boolean ignoreTurtle;
    private final boolean ignoreElytra;

    public EquipmentRules(FileConfiguration config) {
        ignoreLeather = config.getBoolean("ignore.leather-armor");
        ignoreTurtle = config.getBoolean("ignore.turtle-helmet");
        ignoreElytra = config.getBoolean("ignore.elytra");
    }

    public boolean hasSameExceptions(EquipmentRules other) {
        return ignoreLeather == other.ignoreLeather && ignoreTurtle == other.ignoreTurtle
                && ignoreElytra == other.ignoreElytra;
    }

    public boolean changesWornEquipment(EquipmentRules previous, Player wearer) {
        for (ItemStack item : wearer.getInventory().getArmorContents()) {
            if (ItemUtil.isEmpty(item)) continue;
            String material = item.getType().name();
            if (shouldHide(material, wearer) != previous.shouldHide(material, wearer)) return true;
        }
        return false;
    }

    public boolean shouldHide(String material, Player wearer) {
        return shouldHide(material, !wearer.isGliding() || wearer.isInvisible());
    }

    public boolean shouldHide(String material, boolean hideElytra) {
        String type = material.toUpperCase(Locale.ROOT);
        if (type.equals("ELYTRA")) return !ignoreElytra && hideElytra;
        if (ignoreTurtle && type.equals("TURTLE_HELMET")) return false;
        if (ignoreLeather && type.startsWith("LEATHER_")) return false;
        return ItemUtil.isArmorType(type);
    }
}
