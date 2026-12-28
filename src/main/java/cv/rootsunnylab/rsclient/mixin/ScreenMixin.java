package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void rsclient$background(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (RSClient.config.customMenus && MinecraftClient.getInstance().world == null) {
            Theme.background(ctx, width, height);
            ci.cancel();
        }
    }

    /** "Loading terrain" draws the panorama even though a world already exists. */
    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void rsclient$panorama(DrawContext ctx, float delta, CallbackInfo ci) {
        if (RSClient.config.customMenus) {
            Theme.background(ctx, width, height);
            ci.cancel();
        }
    }

    @Inject(method = "applyBlur", at = @At("HEAD"), cancellable = true)
    private void rsclient$noBlur(float delta, CallbackInfo ci) {
        if (rsclient$loadingTerrain()) ci.cancel();
    }

    @Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true)
    private void rsclient$noDarkening(DrawContext ctx, CallbackInfo ci) {
        if (rsclient$loadingTerrain()) ci.cancel();
    }

    @Unique
    private boolean rsclient$loadingTerrain() {
        return RSClient.config.customMenus && (Object) this instanceof DownloadingTerrainScreen;
    }
}
