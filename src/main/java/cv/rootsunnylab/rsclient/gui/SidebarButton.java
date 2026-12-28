package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;

import java.util.function.LongSupplier;

/** Sidebar entry: slides in on open, sweeps an accent fill on hover. */
public class SidebarButton extends PressableWidget {
    private final Runnable action;
    private final LongSupplier openedAt;
    private final int delay;
    private final int baseX;
    private final Anim.Smooth hover = new Anim.Smooth();

    public SidebarButton(int x, int y, int w, int h, String label, int delay,
                         LongSupplier openedAt, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.baseX = x;
        this.delay = delay;
        this.openedAt = openedAt;
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float in = Anim.intro(openedAt.getAsLong(), delay, 350);
        float h = hover.to(isSelected() ? 1f : 0f);
        setX(baseX - Math.round((1f - in) * 40));

        int x = getX();
        int y = getY();
        ctx.fill(x, y, x + getWidth(), y + getHeight(), Anim.fade(0x18FFFFFF, in));
        ctx.fill(x, y, x + Math.round(getWidth() * h), y + getHeight(), Anim.fade(0x30D9A679, in));
        ctx.fill(x, y, x + 2, y + getHeight(), Anim.fade(Theme.ACCENT, h));

        if (in > 0.05f) {
            ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
                    x + 10 + Math.round(h * 5), y + (getHeight() - 8) / 2,
                    Anim.fade(h > 0.5f ? Theme.ACCENT : Theme.TEXT, in));
        }
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }
}
