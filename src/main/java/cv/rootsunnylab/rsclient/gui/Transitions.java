package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/** Short fade whenever a different screen opens. */
public final class Transitions {
    private static Screen current;
    private static long openedAt;

    private Transitions() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen != current) { // resizing re-inits the same screen
                current = screen;
                openedAt = Util.getMeasuringTimeMs();
            }
            ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
                if (!RSClient.config.customMenus) return;
                float left = 1f - Anim.intro(openedAt, 0, 220);
                if (left <= 0.02f) return;
                int strength = client.world == null ? 0xFF000000 : 0x60000000;
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 500); // above item icons
                ctx.fill(0, 0, s.width, s.height, Anim.fade(strength, left));
                ctx.getMatrices().pop();
            });
        });
    }
}
