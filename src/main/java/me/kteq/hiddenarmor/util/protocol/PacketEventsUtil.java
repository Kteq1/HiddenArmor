package me.kteq.hiddenarmor.util.protocol;

import org.bukkit.Material;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.kteq.hiddenarmor.handler.ArmorPlaceholderHandler;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class PacketEventsUtil {
    public static com.github.retrooper.packetevents.protocol.item.ItemStack placeholder(
            com.github.retrooper.packetevents.protocol.item.ItemStack item, ArmorPlaceholderHandler handler) {
        if (item == null || item.isEmpty()) return item;
        ItemStack bukkit = SpigotConversionUtil.toBukkitItemStack(item);
        ItemStack replacement = handler.buildItemPlaceholder(bukkit);
        return replacement == bukkit ? item : SpigotConversionUtil.fromBukkitItemStack(replacement);
    }

    public enum ArmorType {
        HELMET(5), CHEST(6), LEGGS(7), BOOTS(8);

        private final int value;

        public static ArmorType getType(int value){
            for (ArmorType type : values()) {
                if (type.value == value) return type;
            }
            return null;
        }

        public int getValue(){
            return value;
        }

        ArmorType(int i){
            this.value = i;
        }
    }

    public static ItemStack getArmor(ArmorType type, PlayerInventory inv) {
        switch (type) {
            case HELMET: if(inv.getHelmet()!=null) return inv.getHelmet().clone();
                break;
            case CHEST: if(inv.getChestplate()!=null) return inv.getChestplate().clone();
                break;
            case LEGGS: if(inv.getLeggings()!=null) return inv.getLeggings().clone();
                break;
            case BOOTS: if(inv.getBoots()!=null) return inv.getBoots().clone();
                break;
        }
        return new ItemStack(Material.AIR);
    }
}