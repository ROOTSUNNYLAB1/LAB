package cv.rootsunnylab.rsclient.hud;

import net.minecraft.util.Util;

import java.util.ArrayDeque;

/** Clicks in the last second. */
public final class Cps {
    public static final Cps LEFT = new Cps();
    public static final Cps RIGHT = new Cps();

    private final ArrayDeque<Long> clicks = new ArrayDeque<>();

    public void click() {
        clicks.addLast(Util.getMeasuringTimeMs());
        prune();
    }

    public int get() {
        prune();
        return clicks.size();
    }

    private void prune() {
        long cutoff = Util.getMeasuringTimeMs() - 1000;
        while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) clicks.removeFirst();
    }
}
