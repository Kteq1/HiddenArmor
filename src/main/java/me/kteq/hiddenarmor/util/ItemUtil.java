package me.kteq.hiddenarmor.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public class ItemUtil {

    /** The four armor slots in a player inventory are 5 through 8. Incoming
     * packet lists may be shared or immutable. Copy only on the first edit. */
    public static <T> List<T> replaceArmor(List<T> items, UnaryOperator<T> replacement) {
        if (items == null || items.size() < 9) return items;
        List<T> changed = items;
        for (int i = 5; i <= 8; i++) {
            T item = items.get(i);
            if (item == null) continue;
            T next = replacement.apply(item);
            if (next == item) continue;
            if (changed == items) changed = new ArrayList<>(items);
            changed.set(i, next);
        }
        return changed;
    }

    /// @param itemStack The ItemStack to be checked.
    /// @return **true** if the itemStack is a player armor type item, **false** otherwise.
    public static boolean isArmor(ItemStack itemStack) {
        if (itemStack == null) return false;
        return isArmorType(itemStack.getType().name());
    }

    public static boolean isArmorType(String type) {
        return type.endsWith("_HELMET")
                || type.endsWith("_CHESTPLATE")
                || type.endsWith("_LEGGINGS")
                || type.endsWith("_BOOTS");
    }

    /// @param itemStack The ItemStack to be processed.
    /// @return The **int** percentage of the durability of the damageable item. Returns **-1** if the item is not damageable.
    public static int getDurabilityPercentage(ItemStack itemStack){
        if(itemStack.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable){
            org.bukkit.inventory.meta.Damageable meta = (org.bukkit.inventory.meta.Damageable) itemStack.getItemMeta();
            int maxDurability = itemStack.getType().getMaxDurability();
            if(maxDurability==0) return -1;
            return 100-((meta.getDamage()*100)/maxDurability);
        }
        return -1;
    }

    /// @param itemStack The ItemStack to be checked.
    /// @return **true** if the itemStack is either null or type AIR, **false** otherwise.
    public static boolean isEmpty(ItemStack itemStack){
        return itemStack == null || itemStack.getType().equals(Material.AIR);
    }

}
