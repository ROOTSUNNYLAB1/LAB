package cv.rootsunnylab.rsclient.music;

import com.sedmelluq.discord.lavaplayer.format.StandardAudioDataFormats;
import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayer;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.DefaultAudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason;
import com.sedmelluq.discord.lavaplayer.track.playback.AudioFrame;
import cv.rootsunnylab.rsclient.RSClient;
import com.sedmelluq.discord.lavaplayer.source.local.LocalAudioSourceManager;
import dev.lavalink.youtube.YoutubeAudioSourceManager;
import dev.lavalink.youtube.clients.AndroidVr;
import dev.lavalink.youtube.clients.MWeb;
import dev.lavalink.youtube.clients.Music;
import dev.lavalink.youtube.clients.TvHtml5Simply;
import dev.lavalink.youtube.clients.Web;
import dev.lavalink.youtube.clients.WebEmbedded;
import net.minecraft.client.MinecraftClient;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Search and playback. Nothing is created until music is first used, so an unused player costs nothing.
 * Public methods are called on the game thread; audio is written by its own thread.
 */
public final class MusicEngine {
    public enum Repeat { OFF, ALL, ONE }

    public static final int[] SLEEP_MINUTES = {0, 15, 30, 60};

    private static MusicEngine instance;

    private final AudioPlayerManager manager = new DefaultAudioPlayerManager();
    private final AudioPlayer player;
    private final List<Song> queue = new ArrayList<>();
    private final ArrayDeque<Song> history = new ArrayDeque<>();
    private final Set<String> heard = new HashSet<>();
    private final Random random = new Random();

    private volatile Song current;
    private volatile AudioTrack track;
    private volatile boolean paused;
    private volatile boolean flush;
    private volatile float level;
    private volatile String status = "";
    private boolean loading;
    private boolean shuffle;
    private Repeat repeat = Repeat.OFF;
    private int sleep;
    private long sleepAt;
    private int failures;
    private int request;
    private volatile int downloaded;

    public static MusicEngine get() {
        if (instance == null) instance = new MusicEngine();
        return instance;
    }

    /** Null until music has been used once. */
    public static MusicEngine peek() {
        return instance;
    }

    public static boolean isPlaying() {
        return instance != null && instance.current != null && !instance.paused;
    }

    private MusicEngine() {
        manager.getConfiguration().setOutputFormat(StandardAudioDataFormats.COMMON_PCM_S16_LE);
        // YouTube refuses some of these now and then, so several are tried in turn
        manager.registerSourceManager(new LocalAudioSourceManager());
        // youtube-source is only used to search; the audio itself comes through yt-dlp
        manager.registerSourceManager(new YoutubeAudioSourceManager(new Music(), new AndroidVr(), new Web(),
                new WebEmbedded(), new MWeb(), new TvHtml5Simply()));
        player = manager.createPlayer();
        player.setVolume(RSClient.config.musicVolume);
        player.addListener(new AudioEventAdapter() {
            @Override
            public void onTrackEnd(AudioPlayer p, AudioTrack ended, AudioTrackEndReason reason) {
                RSClient.LOG.info("Music track ended: {} at {} ms", reason, ended.getPosition());
                // a stream that "finishes" within its first second never really played
                boolean failed = reason == AudioTrackEndReason.LOAD_FAILED
                        || ended.getPosition() < 1000 && ended.getDuration() > 5000;
                if (reason.mayStartNext) onGameThread(() -> finished(ended, failed));
            }

            @Override
            public void onTrackException(AudioPlayer p, AudioTrack failed, FriendlyException e) {
                RSClient.LOG.warn("Music track failed: {}", e.getMessage(), e);
                status = "This song could not be played";
            }

            @Override
            public void onTrackStuck(AudioPlayer p, AudioTrack stuck, long thresholdMs) {
                onGameThread(() -> finished(stuck, true));
            }
        });
        Thread thread = new Thread(this::output, "RS Client Music");
        thread.setDaemon(true);
        thread.start();
    }

    private static void onGameThread(Runnable task) {
        MinecraftClient.getInstance().execute(task);
    }

    // ---- search ----

    public void search(String text, Consumer<List<Song>> done) {
        String query = text.startsWith("http") ? text : "ytsearch:" + text;
        status = "";
        load(query, done);
    }

    private void load(String query, Consumer<List<Song>> done) {
        manager.loadItem(query, new AudioLoadResultHandler() {
            @Override
            public void trackLoaded(AudioTrack loaded) {
                onGameThread(() -> done.accept(List.of(Song.of(loaded))));
            }

            @Override
            public void playlistLoaded(AudioPlaylist playlist) {
                List<Song> songs = playlist.getTracks().stream().map(Song::of).toList();
                onGameThread(() -> done.accept(songs));
            }

            @Override
            public void noMatches() {
                onGameThread(() -> done.accept(List.of()));
            }

            @Override
            public void loadFailed(FriendlyException e) {
                RSClient.LOG.warn("Music load failed: {}", e.getMessage());
                onGameThread(() -> {
                    status = "YouTube did not answer. Try again";
                    done.accept(List.of());
                });
            }
        });
    }

    // ---- playback ----

    public void play(Song song) {
        if (current != null && current != song) {
            history.push(current);
            while (history.size() > 50) history.removeLast();
        }
        start(song);
    }

    private void start(Song song) {
        current = song;
        heard.add(song.id);
        paused = false;
        player.setPaused(false);
        flush = true;
        loading = true;
        status = "";
        player.stopTrack();
        track = null;
        int mine = ++request;
        if (song.length == 0) {
            fail(mine, "Live streams are not supported");
            return;
        }
        if (!YtDlp.ready()) {
            fail(mine, "Press Setup first");
            return;
        }
        downloaded = 0;
        RSClient.LOG.info("Music fetching: {}", song.id);
        YtDlp.fetch(song.id, percent -> {
            if (mine == request) downloaded = percent;
        }, file -> onGameThread(() -> {
            if (mine != request) return;
            load(file.toString(), found -> {
                if (mine != request) return;
                if (found.isEmpty() || found.get(0).track == null) {
                    fail(mine, "This song could not be played");
                    return;
                }
                begin(found.get(0).track);
            });
        }), reason -> onGameThread(() -> {
            fail(mine, reason);
        }));
    }

    private void fail(int mine, String reason) {
        if (mine != request) return;
        loading = false;
        status = reason;
    }

    private void begin(AudioTrack next) {
        loading = false;
        track = next;
        RSClient.LOG.info("Music playing: {}", current == null ? "" : current.id);
        player.playTrack(next);
    }

    private void finished(AudioTrack ended, boolean failed) {
        if (ended != track) return; // an older track
        failures = failed ? failures + 1 : 0;
        if (failures >= 3) { // do not run through the whole queue while YouTube is refusing
            stop();
            status = "YouTube is refusing playback right now";
            return;
        }
        if (!failed && repeat == Repeat.ONE && current != null) {
            start(current);
            return;
        }
        if (failed && queue.isEmpty()) { // nothing else chosen: say so instead of guessing another song
            stop();
            status = "This song could not be played";
            return;
        }
        next();
    }

    public void next() {
        if (current != null) {
            history.push(current);
            if (repeat == Repeat.ALL) queue.add(current);
        }
        if (!queue.isEmpty()) {
            start(queue.remove(shuffle ? random.nextInt(queue.size()) : 0));
        } else if (RSClient.config.musicAutoplay && current != null) {
            similar(current);
        } else {
            stop();
        }
    }

    /** Autoplay: take the first unheard song of YouTube's mix for the last one. */
    private void similar(Song seed) {
        int mine = ++request;
        loading = true;
        load("https://www.youtube.com/watch?v=" + seed.id + "&list=RD" + seed.id, found -> {
            if (mine != request) return;
            for (Song song : found) {
                if (heard.contains(song.id)) continue;
                start(song);
                return;
            }
            stop();
        });
    }

    public void previous() {
        if (current != null && position() > 4000) {
            seek(0);
            return;
        }
        Song last = history.poll();
        if (last == null) return;
        if (current != null) queue.add(0, current);
        start(last);
    }

    public void toggle() {
        if (current == null) return;
        if (track == null && !loading) {
            start(current);
            return;
        }
        paused = !paused;
        player.setPaused(paused);
    }

    public void stop() {
        request++;
        YtDlp.cancel();
        loading = false;
        flush = true;
        player.stopTrack();
        track = null;
        current = null;
    }

    public void shutdown() {
        stop();
        manager.shutdown();
    }

    public void enqueue(Song song) {
        if (current == null) {
            play(song);
        } else {
            queue.add(song);
        }
    }

    public void removeQueued(int index) {
        if (index >= 0 && index < queue.size()) queue.remove(index);
    }

    public void seek(long millis) {
        AudioTrack now = track;
        if (now == null || !now.isSeekable()) return;
        now.setPosition(Math.max(0, Math.min(now.getDuration() - 1000, millis)));
        flush = true;
    }

    public void setVolume(int volume) {
        RSClient.config.musicVolume = Math.max(0, Math.min(100, volume));
        player.setVolume(RSClient.config.musicVolume);
    }

    public void cycleRepeat() {
        repeat = Repeat.values()[(repeat.ordinal() + 1) % Repeat.values().length];
    }

    public void toggleShuffle() {
        shuffle = !shuffle;
    }

    public void cycleSleep() {
        sleep = (sleep + 1) % SLEEP_MINUTES.length;
        sleepAt = System.currentTimeMillis() + SLEEP_MINUTES[sleep] * 60_000L;
    }

    /** Called every client tick. */
    public void tick() {
        if (sleep != 0 && System.currentTimeMillis() >= sleepAt) {
            sleep = 0;
            if (current != null && !paused) toggle();
        }
    }

    public Song current() { return current; }
    public List<Song> queue() { return queue; }
    public boolean paused() { return paused; }
    public boolean loading() { return loading; }
    public int downloaded() { return downloaded; }
    public boolean shuffle() { return shuffle; }
    public Repeat repeat() { return repeat; }
    public int sleepMinutes() { return SLEEP_MINUTES[sleep]; }
    public String status() { return status; }
    /** Loudness of the sound right now, 0..1, for the equalizer bars. */
    public float level() { return paused || track == null ? 0f : level; }

    public long position() {
        AudioTrack now = track;
        return now == null ? 0 : now.getPosition();
    }

    public long duration() {
        Song song = current;
        return song == null ? 0 : song.length;
    }

    // ---- audio thread ----

    private void output() {
        AudioFormat format = new AudioFormat(48000f, 16, 2, true, false);
        SourceDataLine line = null;
        boolean noDevice = false;
        while (true) {
            try {
                if (track == null || paused) {
                    if (line != null) {
                        if (flush) line.flush();
                        line.stop();
                    }
                    flush = false;
                    Thread.sleep(50);
                    continue;
                }
                if (flush) noDevice = false;
                if (line == null && !noDevice) {
                    line = open(format);
                    noDevice = line == null;
                }
                if (flush && line != null) line.flush();
                flush = false;
                AudioFrame frame = player.provide(20, TimeUnit.MILLISECONDS);
                if (frame == null) {
                    Thread.sleep(5);
                    continue;
                }
                byte[] data = frame.getData();
                measure(data);
                if (line == null) {
                    Thread.sleep(20); // no sound device: keep time anyway
                    continue;
                }
                if (!line.isRunning()) line.start();
                line.write(data, 0, data.length);
            } catch (InterruptedException e) {
                return;
            } catch (java.util.concurrent.TimeoutException e) {
                // still buffering
            } catch (Exception e) {
                RSClient.LOG.warn("Music output", e);
                if (line != null) line.close();
                line = null;
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException stopped) {
                    return;
                }
            }
        }
    }

    private SourceDataLine open(AudioFormat format) {
        try {
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            line.open(format, 48000 * 4 / 5); // about 200 ms
            line.start();
            return line;
        } catch (Exception | LinkageError e) {
            status = "No audio device found";
            RSClient.LOG.warn("No audio output for music", e);
            return null;
        }
    }

    private void measure(byte[] data) {
        long sum = 0;
        int count = 0;
        for (int i = 0; i + 1 < data.length; i += 32) {
            sum += Math.abs((short) ((data[i] & 0xFF) | (data[i + 1] << 8)));
            count++;
        }
        level = count == 0 ? 0f : Math.min(1f, sum / (float) count / 7000f);
    }
}
