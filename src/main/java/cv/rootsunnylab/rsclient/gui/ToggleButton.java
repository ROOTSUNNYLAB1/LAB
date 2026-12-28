package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

/** Module row with a sliding square switch. */
public class ToggleButton extends PressableWidget {
    private final BooleanSupplier state;
    private final Runnable action;
    private final Anim.Smooth hover = new Anim.Smooth();
    private final Anim.Smooth knob;

    public ToggleButton(int x, int y, int w, int h, String label, BooleanSupplier state, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.state = state;
        this.action = action;
        this.knob = new Anim.Smooth(state.getAsBoolean() ? 1f : 0f);
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float h = hover.to(isSelected() ? 1f : 0f);
        float on = knob.to(state.getAsBoolean() ? 1f : 0f);
        int x = getX();
        int y = getY();

        ctx.fill(x, y, x + getWidth(), y + getHeight(), Theme.BUTTON);
        ctx.fill(x, y, x + getWidth(), y + getHeight(), Anim.fade(0x22FFFFFF, h));
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
                x + 8, y + (getHeight() - 8) / 2, Theme.TEXT);

        int track = x + getWidth() - 28;
        int mid = y + getHeight() / 2;
        ctx.fill(track, mid - 5, track + 20, mid + 5, 0xFF2A2A2A);
        ctx.fill(track, mid - 5, track + 20, mid + 5, Anim.fade(Theme.ACCENT, on));
        int kx = track + 1 + Math.round(on * 10);
        ctx.fill(kx, mid - 4, kx + 8, mid + 4, state.getAsBoolean() ? 0xFF000000 : 0xFF9A9A9A);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        builder.put(net.minecraft.client.gui.screen.narration.NarrationPart.TITLE,
                Text.literal(getMessage().getString() + (state.getAsBoolean() ? " on" : " off")));
    }
}
