package cv.rootsunnylab.rsclient.discord;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.MinecraftClient;

/** Shows what you are doing on your Discord profile. All pipe work runs off the game thread. */
public final class Presence {
    private static final long UPDATE_MS = 5000;

    private static volatile String applicationId = "";
    private static volatile String activity; // JSON, null = show nothing
    private static volatile String status = "Off";
    private static boolean started;
    private static String place = "";
    private static long placeSince;

    private Presence() {}

    public static String status() {
        return status;
    }

    public static boolean validId(String id) {
        return id != null && id.matches("\\d{17,20}");
    }

    /** Called every client tick: only reads game state, never touches the pipe. */
    public static void tick(MinecraftClient mc) {
        Config c = RSClient.config;
        boolean on = c.discordRpc && validId(c.discordAppId);
        applicationId = on ? c.discordAppId : "";
        if (!on) {
            activity = null;
            status = c.discordRpc ? "Add your Application ID" : "Off";
            return;
        }
        String details = "In the menu";
        String state = "";
        if (mc.world != null) {
            if (mc.getServer() != null) {
                details = "Playing Singleplayer";
            } else {
                details = "Playing Multiplayer";
                if (c.discordShowServer && mc.getCurrentServerEntry() != null) {
                    state = mc.getCurrentServerEntry().address;
                }
            }
        }
        if (!(details + state).equals(place)) {
            place = details + state;
            placeSince = System.currentTimeMillis() / 1000;
        }
        activity = "{\"details\":" + DiscordIpc.quote(details)
                + (state.length() < 2 ? "" : ",\"state\":" + DiscordIpc.quote(state))
                + ",\"timestamps\":{\"start\":" + placeSince + "}"
                + ",\"assets\":{\"large_image\":\"logo\",\"large_text\":\"RS Client | Minecraft 1.21.1\"}}";
        start();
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
                status = "Not connected (is Discord open?)";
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
