package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void rsclient$lowerShield(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                      float swing, ItemStack item, float equip, MatrixStack matrices,
                                      VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        matrices.push();
        if (RSClient.config != null && RSClient.config.lowShield && item.getItem() instanceof ShieldItem) {
            matrices.translate(0f, -0.25f, 0f);
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void rsclient$restore(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                  float swing, ItemStack item, float equip, MatrixStack matrices,
                                  VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
