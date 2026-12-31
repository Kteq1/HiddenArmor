package me.kteq.hiddenarmor.manager;

import me.kteq.hiddenarmor.handler.EquipmentRules;
import org.bukkit.entity.Player;

/** Immutable packet decisions captured on the wearer's region. */
public final class ArmorView {
    final int entityId;
    final boolean visible;
    private final boolean hideElytra;
    private final EquipmentRules rules;

    ArmorView(Player player, boolean visible, EquipmentRules rules) {
        this.entityId = player.getEntityId();
        this.visible = visible;
        this.hideElytra = !player.isGliding() || player.isInvisible();
        this.rules = rules;
    }

    public boolean shouldHide(String material) {
        return !visible && rules.shouldHide(material, hideElytra);
    }

    boolean matches(Player player, boolean nowVisible) {
        return visible == nowVisible && entityId == player.getEntityId()
                && (visible || hideElytra == (!player.isGliding() || player.isInvisible()));
    }
}
