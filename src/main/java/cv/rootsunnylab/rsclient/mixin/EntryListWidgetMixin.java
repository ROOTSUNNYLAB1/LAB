package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntryListWidget.class)
public abstract class EntryListWidgetMixin extends ClickableWidget {
    private EntryListWidgetMixin(int x, int y, int w, int h, Text message) {
        super(x, y, w, h, message);
    }

    @Inject(method = "drawMenuListBackground", at = @At("HEAD"), cancellable = true)
    private void rsclient$panel(DrawContext ctx, CallbackInfo ci) {
        if (RSClient.config.customMenus && MinecraftClient.getInstance().world == null) {
            Theme.rounded(ctx, getX() + 4, getY(), getWidth() - 8, getHeight(), 8, Theme.PANEL);
            ci.cancel();
        }
    }

    @Inject(method = "drawHeaderAndFooterSeparators", at = @At("HEAD"), cancellable = true)
    private void rsclient$noSeparators(DrawContext ctx, CallbackInfo ci) {
        if (RSClient.config.customMenus && MinecraftClient.getInstance().world == null) ci.cancel();
    }
}
