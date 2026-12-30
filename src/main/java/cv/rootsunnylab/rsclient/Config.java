package cv.rootsunnylab.rsclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class Config {
    public boolean customMenus = true;
    public boolean fpsHud = true;
    public boolean coordsHud = true;
    public boolean pingHud = true;
    public boolean keystrokes = true;
    public boolean armorHud = true;
    public boolean toggleSprint = false;
    public boolean fullbright = false;
    public boolean unfocusedLimit = true;
    public boolean entityCulling = true;
    public boolean fewerParticles = false;
    public boolean noWeather = false;
    public boolean cpsHud = true;
    public boolean effectsHud = true;
    public boolean clockHud = false;
    public boolean ramHud = false;
    public boolean serverHud = false;
    public boolean armorAlert = true;
    public boolean discordRpc = true;
    public boolean discordActivity = true;
    public boolean discordDimension = true;
    public boolean discordPlayers = true;
    public boolean discordTimer = true;
    public int musicVolume = 60;
    public boolean musicAutoplay = true;
    public boolean musicHud = true;
    public boolean discordSong = true;
    public boolean locatorBar = true;
    public boolean chatHeads = true;
    public boolean chatTime = true;
    public boolean chatHistory = true;
    public boolean lowFire = false;
    public boolean lowShield = false;
    /** Client-side only: 0 follows the server. */
    public int timeMode = 0;
    public int weatherMode = 0;
    public boolean waypoints = true;
    public boolean deathPoint = true;
    public boolean freelook = false;
    /** 0 = vanilla crosshair, then cross, dot, box. */
    public int crosshairStyle = 0;
    public int crosshairSize = 4;
    public int crosshairGap = 2;
    public int crosshairColor = 0;
    public Map<String, Float> hudScales = new HashMap<>();
    public int profile = 0;
    public Map<String, Layout> layouts = new HashMap<>();

    public static final String[] PROFILES = {"Survival", "PvP", "Custom"};

    /** Snapshot of the HUD for one profile. */
    public static class Layout {
        Map<String, float[]> positions = new HashMap<>();
        Map<String, Float> scales = new HashMap<>();
        boolean[] shown;
    }

    public void nextProfile() {
        Layout old = new Layout();
        old.positions.putAll(hudPositions);
        old.scales.putAll(hudScales);
        old.shown = new boolean[]{fpsHud, cpsHud, coordsHud, pingHud, keystrokes, armorHud,
                effectsHud, clockHud, ramHud, serverHud};
        layouts.put(PROFILES[profile], old);

        profile = (profile + 1) % PROFILES.length;
        Layout next = layouts.get(PROFILES[profile]);
        if (next == null) return; // a new profile starts as a copy
        hudPositions = new HashMap<>(next.positions);
        hudScales = new HashMap<>(next.scales);
        boolean[] s = next.shown;
        if (s == null || s.length != 10) return;
        fpsHud = s[0]; cpsHud = s[1]; coordsHud = s[2]; pingHud = s[3]; keystrokes = s[4];
        armorHud = s[5]; effectsHud = s[6]; clockHud = s[7]; ramHud = s[8]; serverHud = s[9];
    }
    /** HUD element id -> {x, y} as a 0..1 share of the free screen space. */
    public Map<String, float[]> hudPositions = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient.json");

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) {
                    if (c.hudPositions == null) c.hudPositions = new HashMap<>();
                    c.hudPositions.values().removeIf(p -> p == null || p.length != 2);
                    if (c.hudScales == null) c.hudScales = new HashMap<>();
                    if (c.layouts == null) c.layouts = new HashMap<>();
                    c.hudScales.values().removeIf(v -> v == null);
                    c.profile = Math.floorMod(c.profile, PROFILES.length);
                    return c;
                }
            }
        } catch (Exception e) {
            RSClient.LOG.warn("Config load failed, using defaults", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            RSClient.LOG.warn("Config save failed", e);
        }
    }
}
