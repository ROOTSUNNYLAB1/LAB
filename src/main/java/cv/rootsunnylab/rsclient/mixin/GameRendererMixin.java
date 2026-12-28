package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Anim;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique private final Anim.Smooth rsclient$zoomLevel = new Anim.Smooth(1f);

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void rsclient$zoom(Camera camera, float tickDelta, boolean changingFov,
                               CallbackInfoReturnable<Double> cir) {
        if (!changingFov || RSClient.zoomKey == null) return;
        float zoom = rsclient$zoomLevel.to(RSClient.zoomKey.isPressed() ? 4f : 1f);
        if (zoom > 1.001f) cir.setReturnValue(cir.getReturnValue() / zoom);
    }
}
