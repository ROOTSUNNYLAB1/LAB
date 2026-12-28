package cv.rootsunnylab.rsclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;

/** Hold the key to orbit the camera without turning the player. */
public final class Freelook {
    private static boolean active;
    private static Perspective previous;
    public static float yaw;
    public static float pitch;

    private Freelook() {}

    public static boolean active() {
        return active;
    }

    public static void tick(MinecraftClient mc) {
        boolean want = RSClient.config.freelook && mc.player != null && mc.currentScreen == null
                && RSClient.freelookKey.isPressed();
        if (want == active) return;
        if (want) {
            previous = mc.options.getPerspective();
            yaw = mc.player.getYaw();
            pitch = mc.player.getPitch();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else {
            mc.options.setPerspective(previous);
        }
        active = want;
    }

    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }
}
