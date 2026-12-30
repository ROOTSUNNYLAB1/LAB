package cv.rootsunnylab.rsclient;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Keeps the last few game log lines for the loading screen. */
public final class LogTail {
    private static final int KEEP = 12;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();

    private LogTail() {}

    public static void install() {
        try {
            AbstractAppender appender = new AbstractAppender("RSClientTail", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    add(event.getMessage().getFormattedMessage());
                }
            };
            appender.start();
            ((Logger) LogManager.getRootLogger()).addAppender(appender);
        } catch (Exception | LinkageError e) {
            RSClient.LOG.warn("Loading screen cannot show logs", e);
        }
    }

    private static void add(String message) {
        if (message == null || message.isBlank()) return;
        // a server address must never end up on a stream
        if (message.startsWith("Connecting to") || message.startsWith("Setting user")) return;
        String line = message.lines().findFirst().orElse("").trim();
        if (line.length() > 110) line = line.substring(0, 110);
        synchronized (LINES) {
            LINES.addLast(line);
            while (LINES.size() > KEEP) LINES.removeFirst();
        }
    }

    public static List<String> last(int count) {
        synchronized (LINES) {
            List<String> all = new ArrayList<>(LINES);
            return all.subList(Math.max(0, all.size() - count), all.size());
        }
    }
}
