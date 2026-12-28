package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Anim;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetMixin extends ClickableWidget {
    @Shadow protected double value;

    @Unique private final Anim.Smooth rsclient$hover = new Anim.Smooth();

    private SliderWidgetMixin(int x, int y, int w, int h, Text message) {
        super(x, y, w, h, message);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void rsclient$style(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!RSClient.config.customMenus) return;
        var font = MinecraftClient.getInstance().textRenderer;
        Theme.button(ctx, getX(), getY(), getWidth(), getHeight(), active, rsclient$hover.to(isSelected() ? 1f : 0f));
        int knob = getX() + 2 + (int) (value * (getWidth() - 8));
        Theme.rounded(ctx, knob, getY() + 2, 4, getHeight() - 4, 2, Theme.ACCENT);
        ctx.drawCenteredTextWithShadow(font, getMessage(), getX() + getWidth() / 2,
                getY() + (getHeight() - 8) / 2, Theme.TEXT);
        ci.cancel();
    }
}
