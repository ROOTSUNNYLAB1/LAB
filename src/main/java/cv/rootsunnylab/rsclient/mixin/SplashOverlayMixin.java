package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Anim;
import cv.rootsunnylab.rsclient.gui.BlockLogo;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Paints over the red loading screen. Vanilla still runs the loading itself. */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    @Inject(method = "render", at = @At("TAIL"))
    private void rsclient$cover(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (RSClient.config == null || !RSClient.config.customMenus) return;
        long now = Util.getMeasuringTimeMs();
        float done = reloadCompleteTime > -1 ? (now - reloadCompleteTime) / 1000f : -1f;
        float alpha = 1f;
        if (done >= 1f) alpha = 1f - Math.min(1f, done - 1f);
        else if (reloading && done < 0f) alpha = Math.max(0.15f, Math.min(1f, (now - reloadStartTime) / 500f));
        if (alpha <= 0.01f) return;

        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        int pixel = Math.max(2, Math.min(width / 90, height / 45));
        int w = BlockLogo.width(pixel);
        int x = (width - w) / 2;
        int y = height / 2 - pixel * 7;

        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 10);
        ctx.fill(0, 0, width, height, Anim.fade(0xFF000000, alpha));
        BlockLogo.draw(ctx, x, y, pixel, Anim.fade(0xFFF2F2F2, alpha));
        int barY = y + pixel * 10;
        ctx.fill(x, barY, x + w, barY + 3, Anim.fade(0xFF242424, alpha));
        int filled = Math.round(w * Math.max(0f, Math.min(1f, progress)));
        ctx.fill(x, barY, x + filled, barY + 3, Anim.fade(0xFFFFFFFF, alpha));
        ctx.getMatrices().pop();
    }
}
