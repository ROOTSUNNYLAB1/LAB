package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.LoadingScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the look of the red loading screen. Vanilla still runs the loading itself,
 * but none of its red background, logo or bar is drawn, so it cannot flash through.
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;
    @Unique private long rsclient$openedAt;

    @Unique
    private static boolean rsclient$enabled() {
        return RSClient.config != null && RSClient.config.customMenus;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(Lnet/minecraft/client/render/RenderLayer;IIIII)V"))
    private void rsclient$noRed(DrawContext ctx, RenderLayer layer, int x1, int y1, int x2, int y2, int color) {
        if (!rsclient$enabled()) ctx.fill(layer, x1, y1, x2, y2, color);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lnet/minecraft/util/Identifier;IIIIFFIIII)V"))
    private void rsclient$noLogo(DrawContext ctx, Identifier texture, int x, int y, int width, int height,
                                 float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        if (!rsclient$enabled()) {
            ctx.drawTexture(texture, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight);
        }
    }

    @Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
    private void rsclient$noBar(DrawContext ctx, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo ci) {
        if (rsclient$enabled()) ci.cancel();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void rsclient$draw(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!rsclient$enabled()) return;
        long now = Util.getMeasuringTimeMs();
        if (rsclient$openedAt == 0) rsclient$openedAt = now;
        float done = reloadCompleteTime > -1 ? (now - reloadCompleteTime) / 1000f : -1f;
        float alpha = 1f;
        if (done >= 1f) alpha = 1f - Math.min(1f, done - 1f);
        else if (reloading && done < 0f) alpha = Math.max(0f, Math.min(1f, (now - reloadStartTime) / 400f));
        if (alpha <= 0.02f) return;
        LoadingScreen.draw(ctx, alpha, done >= 0f ? 1f : progress, rsclient$openedAt);
    }
}
