package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.LocalSkin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shows the local skin on your own player (only you can see it). */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerSkinMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void rsclient$localSkin(CallbackInfoReturnable<SkinTextures> cir) {
        if ((Object) this != MinecraftClient.getInstance().player) return;
        SkinTextures local = LocalSkin.textures();
        if (local == null) return;
        SkinTextures original = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(local.texture(), null, original.capeTexture(),
                original.elytraTexture(), local.model(), false));
    }
}
