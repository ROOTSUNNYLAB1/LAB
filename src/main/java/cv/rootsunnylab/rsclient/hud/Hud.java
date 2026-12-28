package cv.rootsunnylab.rsclient.hud;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.ItemStack;

public final class Hud {
    private Hud() {}

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        Config c = RSClient.config;
        int y = 6;
        if (c.fpsHud) y = chip(ctx, mc, mc.getCurrentFps() + " FPS", y);
        if (c.coordsHud) {
            y = chip(ctx, mc, String.format("XYZ %d %d %d  %s", mc.player.getBlockX(), mc.player.getBlockY(),
                    mc.player.getBlockZ(), mc.player.getHorizontalFacing().asString().toUpperCase()), y);
        }
        if (c.pingHud && mc.getNetworkHandler() != null) {
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) y = chip(ctx, mc, entry.getLatency() + " ms", y);
        }
        if (c.keystrokes) keys(ctx, mc, y + 4);
        if (c.armorHud) armor(ctx, mc);
    }

    private static int chip(DrawContext ctx, MinecraftClient mc, String text, int y) {
        Theme.rounded(ctx, 6, y, mc.textRenderer.getWidth(text) + 12, 15, 4, Theme.PANEL);
        ctx.drawTextWithShadow(mc.textRenderer, text, 12, y + 4, Theme.TEXT);
        return y + 18;
    }

    private static void keys(DrawContext ctx, MinecraftClient mc, int y) {
        key(ctx, mc, mc.options.forwardKey, "W", 26, y, 18);
        key(ctx, mc, mc.options.leftKey, "A", 6, y + 20, 18);
        key(ctx, mc, mc.options.backKey, "S", 26, y + 20, 18);
        key(ctx, mc, mc.options.rightKey, "D", 46, y + 20, 18);
        key(ctx, mc, mc.options.attackKey, "LMB", 6, y + 40, 28);
        key(ctx, mc, mc.options.useKey, "RMB", 36, y + 40, 28);
    }

    private static void key(DrawContext ctx, MinecraftClient mc, KeyBinding bind, String label,
                            int x, int y, int w) {
        boolean down = bind.isPressed();
        Theme.rounded(ctx, x, y, w, 18, 4, down ? Theme.ACCENT : Theme.PANEL);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, label, x + w / 2, y + 5, down ? 0xFF000000 : Theme.TEXT);
    }

    private static void armor(DrawContext ctx, MinecraftClient mc) {
        int x = ctx.getScaledWindowWidth() - 24;
        int y = ctx.getScaledWindowHeight() / 2 - 36;
        for (int slot = 3; slot >= 0; slot--) {
            ItemStack stack = mc.player.getInventory().armor.get(slot);
            if (stack.isEmpty()) continue;
            ctx.drawItem(stack, x, y);
            ctx.drawItemInSlot(mc.textRenderer, stack, x, y);
            y += 18;
        }
    }
}
