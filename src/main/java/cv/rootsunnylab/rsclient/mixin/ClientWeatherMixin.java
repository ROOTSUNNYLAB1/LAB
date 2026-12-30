package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.ClientSky;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class ClientWeatherMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void rsclient$rain(float delta, CallbackInfoReturnable<Float> cir) {
        int mode = ClientSky.weather();
        if (mode != 0 && (Object) this instanceof ClientWorld) cir.setReturnValue(mode == 1 ? 0f : 1f);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void rsclient$thunder(float delta, CallbackInfoReturnable<Float> cir) {
        int mode = ClientSky.weather();
        if (mode != 0 && (Object) this instanceof ClientWorld) cir.setReturnValue(mode == 3 ? 1f : 0f);
    }
}
