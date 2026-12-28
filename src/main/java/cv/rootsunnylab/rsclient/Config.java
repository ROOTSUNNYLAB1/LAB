package cv.rootsunnylab.rsclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient.json");

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) return c;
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
