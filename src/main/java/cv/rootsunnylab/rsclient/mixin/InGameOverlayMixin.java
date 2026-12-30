package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private static void rsclient$lowerFire(MinecraftClient client, MatrixStack matrices, CallbackInfo ci) {
        matrices.push();
        if (RSClient.config != null && RSClient.config.lowFire) matrices.translate(0f, -0.3f, 0f);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"))
    private static void rsclient$restore(MinecraftClient client, MatrixStack matrices, CallbackInfo ci) {
        matrices.pop();
    }
}
