package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Anim;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public abstract class PressableWidgetMixin extends ClickableWidget {
    @Unique private final Anim.Smooth rsclient$hover = new Anim.Smooth();

    private PressableWidgetMixin(int x, int y, int w, int h, Text message) {
        super(x, y, w, h, message);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void rsclient$style(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!RSClient.config.customMenus) return;
        var font = MinecraftClient.getInstance().textRenderer;
        float hover = rsclient$hover.to(active && isSelected() ? 1f : 0f);
        Theme.button(ctx, getX(), getY(), getWidth(), getHeight(), active, hover);
        ctx.enableScissor(getX() + 2, getY(), getX() + getWidth() - 2, getY() + getHeight());
        ctx.drawCenteredTextWithShadow(font, getMessage(), getX() + getWidth() / 2,
                getY() + (getHeight() - 8) / 2, active ? Theme.TEXT : Theme.MUTED);
        ctx.disableScissor();
        ci.cancel();
    }
}
