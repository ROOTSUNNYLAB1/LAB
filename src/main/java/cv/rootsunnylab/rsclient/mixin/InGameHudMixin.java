package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.Crosshair;
import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void rsclient$crosshair(DrawContext ctx, RenderTickCounter counter, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (RSClient.config.crosshairStyle == 0 || mc.player == null || mc.player.isSpectator()
                || !mc.options.getPerspective().isFirstPerson()
                || mc.getDebugHud().shouldShowDebugHud()) return;
        int cx = ctx.getScaledWindowWidth() / 2;
        int cy = ctx.getScaledWindowHeight() / 2;
        Crosshair.draw(ctx, cx, cy);
        float cooldown = mc.player.getAttackCooldownProgress(0f);
        if (cooldown < 1f) {
            ctx.fill(cx - 8, cy + 16, cx + 8, cy + 18, 0x80000000);
            ctx.fill(cx - 8, cy + 16, cx - 8 + Math.round(16 * cooldown), cy + 18, 0xFFFFFFFF);
        }
        ci.cancel();
    }
}
