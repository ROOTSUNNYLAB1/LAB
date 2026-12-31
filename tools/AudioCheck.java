import com.sedmelluq.discord.lavaplayer.format.StandardAudioDataFormats;
import com.sedmelluq.discord.lavaplayer.player.*;
import com.sedmelluq.discord.lavaplayer.source.local.LocalAudioSourceManager;
import com.sedmelluq.discord.lavaplayer.source.http.HttpAudioSourceManager;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.*;
import com.sedmelluq.discord.lavaplayer.track.playback.AudioFrame;
import dev.lavalink.youtube.YoutubeAudioSourceManager;
import dev.lavalink.youtube.clients.*;

import javax.sound.sampled.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Plays through the same libraries, YouTube clients and Java Sound setup as the mod. */
public class AudioCheck {
    static final DefaultAudioPlayerManager MANAGER = new DefaultAudioPlayerManager();

    static List<AudioTrack> load(String query) throws Exception {
        List<AudioTrack> out = new ArrayList<>();
        MANAGER.loadItem(query, new AudioLoadResultHandler() {
            public void trackLoaded(AudioTrack t) { out.add(t); }
            public void playlistLoaded(AudioPlaylist l) { out.addAll(l.getTracks()); }
            public void noMatches() {}
            public void loadFailed(FriendlyException e) { System.out.println("LOAD FAILED " + e.getMessage()); }
        }).get();
        return out;
    }

    /** Plays about six seconds to the sound card; returns the number of 20 ms frames written. */
    static int play(AudioTrack track) throws Exception {
        AudioFormat format = new AudioFormat(48000f, 16, 2, true, false);
        SourceDataLine line = AudioSystem.getSourceDataLine(format);
        line.open(format, 48000 * 4 / 5);
        line.start();
        AudioPlayer player = MANAGER.createPlayer();
        player.playTrack(track);
        int frames = 0;
        long until = System.currentTimeMillis() + 25000;
        while (frames < 300 && System.currentTimeMillis() < until && player.getPlayingTrack() != null) {
            try {
                AudioFrame frame = player.provide(1, TimeUnit.SECONDS);
                if (frame == null) { Thread.sleep(10); continue; }
                line.write(frame.getData(), 0, frame.getDataLength());
                frames++;
            } catch (java.util.concurrent.TimeoutException e) {
                // buffering
            }
        }
        line.drain();
        line.close();
        player.destroy();
        return frames;
    }

    public static void main(String[] args) throws Exception {
        MANAGER.getConfiguration().setOutputFormat(StandardAudioDataFormats.COMMON_PCM_S16_LE);
        MANAGER.registerSourceManager(new YoutubeAudioSourceManager(new Music(), new AndroidVr(), new Web(),
                new WebEmbedded(), new MWeb(), new TvHtml5Simply()));
        MANAGER.registerSourceManager(new LocalAudioSourceManager());
        MANAGER.registerSourceManager(new HttpAudioSourceManager());
        if (args[0].equals("local")) {
            System.out.println("LOCAL frames=" + play(load(args[1]).get(0)));
        } else {
            int tried = 0;
            for (String query : new String[]{"ytsearch:lofi hip hop", "ytsearch:ncs music", "ytsearch:kesariya"}) {
                List<AudioTrack> found = load(query);
                System.out.println("SEARCH " + query + " results=" + found.size());
                for (AudioTrack track : found.subList(0, Math.min(2, found.size()))) {
                    tried++;
                    Process p = new ProcessBuilder("yt-dlp", "--no-playlist", "--no-warnings", "-f",
                            "bestaudio[ext=m4a]/bestaudio", "-g",
                            "https://www.youtube.com/watch?v=" + track.getIdentifier()).redirectErrorStream(true).start();
                    String out = new String(p.getInputStream().readAllBytes()).trim();
                    p.waitFor();
                    if (p.exitValue() != 0) {
                        System.out.println("YOUTUBE yt-dlp refused " + out.lines().reduce((x, y) -> y).orElse(""));
                        continue;
                    }
                    List<AudioTrack> stream = load(out.lines().filter(l -> l.startsWith("http")).findFirst().orElse(""));
                    int frames = stream.isEmpty() ? 0 : play(stream.get(0));
                    System.out.println("YOUTUBE " + track.getIdentifier() + " streamed frames=" + frames);
                    if (frames >= 300) {
                        System.out.println("RESULT PLAYED after " + tried + " tries");
                        System.exit(0);
                    }
                }
            }
            System.out.println("RESULT NONE of " + tried + " played");
        }
        System.exit(0);
    }
}
