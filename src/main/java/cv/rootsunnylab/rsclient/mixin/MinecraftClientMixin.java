package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.RSPauseScreen;
import cv.rootsunnylab.rsclient.gui.RSTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen rsclient$replaceTitle(Screen screen) {
        MinecraftClient mc = (MinecraftClient) (Object) this;
        if (RSClient.config == null || !RSClient.config.customMenus) return screen;
        if (screen instanceof TitleScreen || (screen == null && mc.world == null)) return new RSTitleScreen();
        // F3+Esc pauses without a menu, so that one is left alone
        if (screen instanceof GameMenuScreen && ((GameMenuScreenAccessor) screen).rsclient$showMenu()) {
            return new RSPauseScreen();
        }
        return screen;
    }

    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void rsclient$idleLimit(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient mc = (MinecraftClient) (Object) this;
        if (RSClient.config != null && RSClient.config.unfocusedLimit && !mc.isWindowFocused()) {
            cir.setReturnValue(15);
        }
    }
}
