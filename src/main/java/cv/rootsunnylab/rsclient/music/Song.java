package cv.rootsunnylab.rsclient.music;

import com.sedmelluq.discord.lavaplayer.track.AudioTrack;

/** One song. {@code track} is null for songs read from disk until they are played. */
public class Song {
    public String id;
    public String title;
    public String author;
    public long length;
    transient AudioTrack track;

    static Song of(AudioTrack track) {
        Song song = new Song();
        song.id = track.getInfo().identifier;
        song.title = track.getInfo().title;
        song.author = track.getInfo().author;
        song.length = track.getInfo().isStream ? 0 : track.getInfo().length;
        song.track = track;
        return song;
    }

    public static String time(long millis) {
        long s = millis / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format("%d:%02d", s / 60, s % 60);
    }
}
