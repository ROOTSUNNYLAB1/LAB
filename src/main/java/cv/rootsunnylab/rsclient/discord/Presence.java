package cv.rootsunnylab.rsclient.discord;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.music.MusicEngine;
import cv.rootsunnylab.rsclient.gui.CrosshairScreen;
import cv.rootsunnylab.rsclient.gui.DiscordScreen;
import cv.rootsunnylab.rsclient.gui.HudEditorScreen;
import cv.rootsunnylab.rsclient.gui.ModMenuScreen;
import cv.rootsunnylab.rsclient.gui.RSPauseScreen;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;

import java.util.ArrayList;
import java.util.List;

/** Shows what you are doing on your Discord profile. All pipe work runs off the game thread. */
public final class Presence {
    private static final String APPLICATION_ID = "1587495963881242736";
    private static final long UPDATE_MS = 5000;

    private static volatile String applicationId = "";
    private static volatile String activity; // JSON, null = show nothing
    private static volatile String status = "Off";
    private static final long AFK_MS = 5 * 60_000;
    private static final long SESSION_START = System.currentTimeMillis() / 1000;

    private static boolean started;
    private static double lastX, lastY, lastZ;
    private static float lastYaw, lastPitch;
    private static long lastMoved = System.currentTimeMillis();
    private static String previewDetails = "";
    private static String previewState = "";

    private Presence() {}

    public static String status() {
        return status;
    }

    public static String previewDetails() {
        return previewDetails;
    }

    public static String previewState() {
        return previewState;
    }

    /** Called every client tick: only reads game state, never touches the pipe. */
    public static void tick(MinecraftClient mc) {
        Config c = RSClient.config;
        String version = SharedConstants.getGameVersion().getName();
        String details = "Playing Minecraft " + version;
        String state = state(mc, c);
        MusicEngine music = MusicEngine.peek();
        if (c.discordSong && MusicEngine.isPlaying() && music.current() != null) {
            details = "Listening to " + music.current().title;
        }
        previewDetails = details;
        previewState = state;

        applicationId = c.discordRpc ? APPLICATION_ID : "";
        if (!c.discordRpc) {
            activity = null;
            status = "Off";
            return;
        }
        StringBuilder json = new StringBuilder("{\"details\":").append(DiscordIpc.quote(limit(details)));
        if (state.length() >= 2) json.append(",\"state\":").append(DiscordIpc.quote(limit(state)));
        if (c.discordTimer) json.append(",\"timestamps\":{\"start\":").append(SESSION_START).append('}');
        json.append(",\"assets\":{\"large_image\":\"logo\",\"large_text\":")
                .append(DiscordIpc.quote("RS Client | Minecraft " + version)).append("}}");
        activity = json.toString();
        start();
    }

    private static String limit(String text) {
        return text.length() > 128 ? text.substring(0, 128) : text;
    }

    /** Where you are. The server address is never included. */
    private static String details(MinecraftClient mc) {
        if (mc.world == null) {
            Screen screen = mc.currentScreen;
            if (screen instanceof SelectWorldScreen) return "Choosing a world";
            if (screen instanceof CreateWorldScreen) return "Creating a world";
            if (screen instanceof MultiplayerScreen) return "Browsing servers";
            if (screen instanceof ConnectScreen) return "Joining a server";
            if (screen instanceof LevelLoadingScreen) return "Loading a world";
            if (screen instanceof OptionsScreen || screen instanceof GameOptionsScreen) return "In settings";
            if (screen instanceof ModMenuScreen || screen instanceof HudEditorScreen
                    || screen instanceof CrosshairScreen || screen instanceof DiscordScreen) {
                return "Customising RS Client";
            }
            return "In the main menu";
        }
        if (mc.getServer() != null) return mc.getServer().isRemote() ? "Hosting a LAN world" : "Singleplayer";
        ServerInfo server = mc.getCurrentServerEntry();
        if (server != null && server.isRealm()) return "On Realms";
        if (server != null && server.isLocal()) return "On LAN";
        return "Multiplayer";
    }

    /** Second line: where you are, then what you are doing. */
    private static String state(MinecraftClient mc, Config c) {
        if (mc.world == null || mc.player == null) return details(mc);
        List<String> parts = new ArrayList<>();
        parts.add(details(mc));
        if (c.discordActivity) parts.add(doing(mc));
        if (c.discordDimension) {
            String dimension = mc.world.getRegistryKey().getValue().getPath();
            parts.add(switch (dimension) {
                case "overworld" -> "Overworld";
                case "the_nether" -> "Nether";
                case "the_end" -> "The End";
                default -> "Custom dimension";
            });
        }
        if (c.discordPlayers && mc.getNetworkHandler() != null
                && (mc.getServer() == null || mc.getServer().isRemote())) {
            parts.add(mc.getNetworkHandler().getPlayerList().size() + " online");
        }
        return String.join(" | ", parts);
    }

    private static String doing(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        long now = System.currentTimeMillis();
        if (player.getX() != lastX || player.getY() != lastY || player.getZ() != lastZ
                || player.getYaw() != lastYaw || player.getPitch() != lastPitch) {
            lastX = player.getX();
            lastY = player.getY();
            lastZ = player.getZ();
            lastYaw = player.getYaw();
            lastPitch = player.getPitch();
            lastMoved = now;
        }
        if (player.isDead()) return "Respawning";
        if (mc.currentScreen instanceof RSPauseScreen) return "Paused";
        if (player.isSleeping()) return "Sleeping";
        if (now - lastMoved > AFK_MS) return "AFK";
        if (player.isFallFlying()) return "Flying with elytra";
        if (player.fishHook != null) return "Fishing";
        if (player.hasVehicle()) return "Riding";
        if (player.isSubmergedInWater()) return "Underwater";
        if (player.getAbilities().flying) return "Flying";
        if (mc.interactionManager == null) return "Exploring";
        return switch (mc.interactionManager.getCurrentGameMode()) {
            case CREATIVE -> "Building in Creative";
            case SPECTATOR -> "Spectating";
            case ADVENTURE -> "On an adventure";
            default -> "Surviving";
        };
    }

    private static void start() {
        if (started) return;
        started = true;
        Thread thread = new Thread(Presence::run, "RS Client Discord");
        thread.setDaemon(true); // Discord clears the status when the game closes the pipe
        thread.start();
    }

    private static void run() {
        DiscordIpc ipc = null;
        String connectedId = "";
        String sent = null;
        while (true) {
            try {
                String id = applicationId;
                if (ipc != null && !id.equals(connectedId)) { // turned off or ID changed
                    ipc.close();
                    ipc = null;
                }
                if (!id.isEmpty()) {
                    if (ipc == null) {
                        ipc = DiscordIpc.connect(id);
                        connectedId = id;
                        sent = null;
                    }
                    String next = activity;
                    if (next != null && !next.equals(sent)) {
                        ipc.setActivity(next);
                        sent = next;
                    }
                    status = "Connected";
                }
            } catch (Exception e) {
                if (ipc != null) ipc.close();
                ipc = null;
                status = "Discord not found";
                RSClient.LOG.debug("Discord presence", e);
            }
            try {
                Thread.sleep(UPDATE_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }
}
