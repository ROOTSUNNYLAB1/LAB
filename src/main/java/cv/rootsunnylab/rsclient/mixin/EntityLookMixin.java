package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityLookMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void rsclient$freelook(double dx, double dy, CallbackInfo ci) {
        if (Freelook.active() && (Object) this == MinecraftClient.getInstance().player) {
            Freelook.turn(dx, dy);
            ci.cancel();
        }
    }
}
