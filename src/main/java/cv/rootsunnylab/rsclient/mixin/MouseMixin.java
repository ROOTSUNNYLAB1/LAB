package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.hud.Cps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts in-game clicks for the CPS display. Never creates or changes input. */
@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void rsclient$count(long window, int button, int action, int mods, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (action != GLFW.GLFW_PRESS || mc.currentScreen != null
                || window != mc.getWindow().getHandle()) return;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) Cps.LEFT.click();
        else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) Cps.RIGHT.click();
    }
}
