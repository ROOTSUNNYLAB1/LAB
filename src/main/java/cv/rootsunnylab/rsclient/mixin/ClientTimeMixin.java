package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.ClientSky;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.Properties.class)
public abstract class ClientTimeMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void rsclient$time(CallbackInfoReturnable<Long> cir) {
        int mode = ClientSky.time();
        if (mode != 0) cir.setReturnValue(ClientSky.TICKS[mode]);
    }
}
