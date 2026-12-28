package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;

/** Left-aligned menu entry that slides gently on hover. */
public class SidebarButton extends PressableWidget {
    private final Runnable action;
    private float hover;

    public SidebarButton(int x, int y, int w, int h, String label, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        hover += ((isSelected() ? 1f : 0f) - hover) * Math.min(1f, delta * 0.6f);
        int shift = Math.round(hover * 5);
        int alpha = 0x18 + Math.round(hover * 0x30);
        Theme.rounded(ctx, getX(), getY(), getWidth(), getHeight(), 6, (alpha << 24) | 0xFFFFFF);
        if (isSelected()) Theme.rounded(ctx, getX() + 3, getY() + 4, 3, getHeight() - 8, 1, Theme.ACCENT);
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
                getX() + 12 + shift, getY() + (getHeight() - 8) / 2,
                isSelected() ? Theme.ACCENT : Theme.TEXT);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }
}
