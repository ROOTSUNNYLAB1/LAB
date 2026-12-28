package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true)
    private void rsclient$noWeather(LightmapTextureManager manager, float tickDelta,
                                    double x, double y, double z, CallbackInfo ci) {
        if (RSClient.config.noWeather) ci.cancel();
    }
}
