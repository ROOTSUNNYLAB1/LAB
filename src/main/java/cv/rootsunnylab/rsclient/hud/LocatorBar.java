package cv.rootsunnylab.rsclient.hud;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.Waypoints;
import net.minecraft.block.AbstractSkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Like the locator bar of newer versions: heads of other players on the XP bar, in their
 * direction. It only knows players the server already sends to this client.
 */
public final class LocatorBar {
    private static final int BAR = 182;
    /** Degrees to each side of where you look that fit on the bar. */
    private static final float RANGE = 60f;

    private LocatorBar() {}

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!RSClient.config.locatorBar || mc.player == null || mc.world == null || mc.options.hudHidden
                || mc.player.isSpectator() || mc.getDebugHud().shouldShowDebugHud()
                || mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen)) return;

        // vanilla draws each HUD layer further forward, so step in front of the XP bar
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0f, 0f, 900f);
        draw(ctx, mc, tickDelta);
        ctx.getMatrices().pop();
    }

    private static void draw(DrawContext ctx, MinecraftClient mc, float tickDelta) {

        int left = ctx.getScaledWindowWidth() / 2 - BAR / 2;
        int mid = ctx.getScaledWindowHeight() - 27; // middle of the XP bar
        float yaw = mc.gameRenderer.getCamera().getYaw();
        Vec3d me = mc.player.getLerpedPos(tickDelta);

        if (RSClient.config.waypoints) {
            String dimension = Waypoints.dimension(mc);
            for (Waypoints.Point point : Waypoints.current(mc)) {
                if (!point.visible || !dimension.equals(point.dimension)) continue;
                float angle = angle(me, point.x, point.z, yaw);
                if (Math.abs(angle) > RANGE) continue;
                int x = left + position(angle);
                ctx.fill(x - 3, mid - 3, x + 3, mid + 3, 0xFF000000);
                ctx.fill(x - 2, mid - 2, x + 2, mid + 2, 0xFF000000 | point.color);
            }
        }

        List<AbstractClientPlayerEntity> players = new ArrayList<>(mc.world.getPlayers());
        players.removeIf(p -> p == mc.player || hidden(p));
        // nearest is drawn last, so it stays on top
        players.sort(Comparator.comparingDouble((AbstractClientPlayerEntity p) -> p.squaredDistanceTo(me)).reversed());
        for (AbstractClientPlayerEntity player : players) {
            Vec3d at = player.getLerpedPos(tickDelta);
            float angle = angle(me, at.x, at.z, yaw);
            boolean outside = Math.abs(angle) > RANGE;
            int size = at.distanceTo(me) < 32 ? 8 : 6;
            int x = left + position(angle) - size / 2;
            int y = mid - size / 2;
            ctx.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
            PlayerSkinDrawer.draw(ctx, player.getSkinTextures(), x, y, size);
            // behind you: waits dimmed at the end of the bar
            if (outside) ctx.fill(x, y, x + size, y + size, 0x90000000);

            double height = at.y - me.y;
            if (height > 6) arrow(ctx, x + size / 2, y - 5, true);
            else if (height < -6) arrow(ctx, x + size / 2, y + size + 2, false);
        }
    }

    /** Same cases in which newer versions keep a player off the bar. */
    private static boolean hidden(AbstractClientPlayerEntity player) {
        if (!player.isAlive() || player.isSpectator() || player.isInvisible() || player.isSneaking()) return true;
        ItemStack head = player.getEquippedStack(EquipmentSlot.HEAD);
        return head.isOf(Items.CARVED_PUMPKIN)
                || head.getItem() instanceof BlockItem block && block.getBlock() instanceof AbstractSkullBlock;
    }

    /** 0 is straight ahead, positive is to the right. */
    private static float angle(Vec3d me, double x, double z, float yaw) {
        float towards = (float) Math.toDegrees(Math.atan2(z - me.z, x - me.x)) - 90f;
        return MathHelper.wrapDegrees(towards - yaw);
    }

    private static int position(float angle) {
        return Math.round((MathHelper.clamp(angle / RANGE, -1f, 1f) + 1f) / 2f * BAR);
    }

    private static void arrow(DrawContext ctx, int x, int y, boolean up) {
        for (int row = 0; row < 3; row++) {
            int half = up ? row : 2 - row;
            ctx.fill(x - half, y + row, x + half + 1, y + row + 1, 0xFFFFFFFF);
        }
    }
}
