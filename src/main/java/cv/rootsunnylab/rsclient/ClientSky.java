package cv.rootsunnylab.rsclient;

/** Time and weather as you want to see them. The world and the server are not changed. */
public final class ClientSky {
    public static final String[] TIMES = {"Server", "Morning", "Noon", "Sunset", "Night", "Midnight"};
    public static final long[] TICKS = {0, 1000, 6000, 12500, 14000, 18000};
    public static final String[] WEATHER = {"Server", "Clear", "Rain", "Thunder"};

    private ClientSky() {}

    public static int time() {
        return RSClient.config == null ? 0 : Math.floorMod(RSClient.config.timeMode, TIMES.length);
    }

    public static int weather() {
        return RSClient.config == null ? 0 : Math.floorMod(RSClient.config.weatherMode, WEATHER.length);
    }
}
