package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    /** Skips small clutter farther than 48 blocks. Players and mobs are never hidden. */
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void rsclient$cull(Entity entity, Frustum frustum, double x, double y, double z,
                               CallbackInfoReturnable<Boolean> cir) {
        if (!RSClient.config.entityCulling) return;
        boolean clutter = entity instanceof ItemEntity || entity instanceof ArmorStandEntity
                || entity instanceof ItemFrameEntity;
        if (clutter && entity.squaredDistanceTo(x, y, z) > 48 * 48) cir.setReturnValue(false);
    }
}
