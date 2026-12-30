package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.music.MusicEngine;
import net.minecraft.client.sound.MusicTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft's own music stays quiet while yours is playing. */
@Mixin(MusicTracker.class)
public abstract class MusicTrackerMixin {
    @Shadow public abstract void stop();

    @Unique private boolean rsclient$muted;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void rsclient$quiet(CallbackInfo ci) {
        if (!MusicEngine.isPlaying()) {
            rsclient$muted = false;
            return;
        }
        if (!rsclient$muted) {
            stop();
            rsclient$muted = true;
        }
        ci.cancel();
    }
}
