package cv.rootsunnylab.rsclient;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

public final class ArmorCheck {
    private ArmorCheck() {}

    /** The most worn armor piece with 10% or less durability left, or null. */
    public static ItemStack lowest(PlayerEntity player) {
        ItemStack worst = null;
        float worstLeft = 0.10f;
        for (ItemStack stack : player.getInventory().armor) {
            if (stack.isEmpty() || !stack.isDamageable()) continue;
            float left = 1f - stack.getDamage() / (float) stack.getMaxDamage();
            if (left <= worstLeft) {
                worst = stack;
                worstLeft = left;
            }
        }
        return worst;
    }
}
