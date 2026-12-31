package cv.rootsunnylab.rsclient.music;

import cv.rootsunnylab.rsclient.RSClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Gets a song's audio onto this PC with yt-dlp (and Deno, which yt-dlp needs for YouTube).
 * Both are fetched from their official GitHub releases, only when you press Setup.
 */
public final class YtDlp {
    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().startsWith("windows");
    private static final Path HOME = FabricLoader.getInstance().getGameDir().resolve("rsclient-music");
    private static final Path CACHE = HOME.resolve("cache");
    private static final Path YTDLP = HOME.resolve(WINDOWS ? "yt-dlp.exe" : "yt-dlp");
    private static final Path DENO = HOME.resolve(WINDOWS ? "deno.exe" : "deno");
    private static final long CACHE_LIMIT = 300L * 1024 * 1024;
    private static final Pattern PERCENT = Pattern.compile("\\[download\\]\\s+(\\d+)(\\.\\d+)?%");
    private static final Pattern HASH = Pattern.compile("(?i)\\b[0-9a-f]{64}\\b");

    private static volatile boolean installing;
    private static volatile String progress = "";
    private static Process running;

    private YtDlp() {}

    public static boolean ready() {
        return !installing && Files.isRegularFile(YTDLP) && Files.isRegularFile(DENO);
    }

    public static boolean installing() {
        return installing;
    }

    /** What setup or update is doing, or why it failed. */
    public static String progress() {
        return progress;
    }

    // ---- setup ----

    public static void install() {
        if (installing) return;
        installing = true;
        progress = "Starting...";
        background("RS Client Music Setup", () -> {
            try {
                Files.createDirectories(HOME);
                HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(20)).build();
                String base = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/";
                String asset = WINDOWS ? "yt-dlp.exe" : "yt-dlp_linux";
                progress = "Downloading yt-dlp...";
                Path part = download(http, base + asset, HOME.resolve("yt-dlp.part"));
                verify(part, hashFor(text(http, base + "SHA2-256SUMS"), asset));
                Files.move(part, YTDLP, StandardCopyOption.REPLACE_EXISTING);
                YTDLP.toFile().setExecutable(true);

                String deno = "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-"
                        + (WINDOWS ? "pc-windows-msvc.zip" : "unknown-linux-gnu.zip");
                progress = "Downloading Deno...";
                Path zip = download(http, deno, HOME.resolve("deno.zip"));
                verify(zip, hashFor(text(http, deno + ".sha256sum"), null));
                unzip(zip, DENO.getFileName().toString(), DENO);
                Files.delete(zip);
                DENO.toFile().setExecutable(true);
                progress = "";
            } catch (Exception e) {
                RSClient.LOG.warn("Music setup failed", e);
                progress = "Setup failed. Check the internet and try again";
            } finally {
                installing = false;
            }
        });
    }

    /** YouTube changes often; a newer yt-dlp usually fixes playback. */
    public static void update() {
        if (!ready()) return;
        installing = true;
        progress = "Updating yt-dlp...";
        background("RS Client Music Update", () -> {
            try {
                Process p = new ProcessBuilder(YTDLP.toString(), "-U").redirectErrorStream(true).start();
                p.getInputStream().readAllBytes();
                p.waitFor(120, TimeUnit.SECONDS);
                progress = "";
            } catch (Exception e) {
                RSClient.LOG.warn("yt-dlp update failed", e);
                progress = "Update failed";
            } finally {
                installing = false;
            }
        });
    }

    /**
     * Windows' own curl goes first: on some connections Java times out reaching GitHub while curl gets through,
     * because curl tries every address the name has and follows the system's certificate store.
     */
    private static Path download(HttpClient http, String url, Path to) throws Exception {
        if (curl("-o", to.toString(), url) != null) return to;
        HttpResponse<Path> response = http.send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofFile(to));
        if (response.statusCode() != 200) throw new IOException("Download answered " + response.statusCode());
        return to;
    }

    private static String text(HttpClient http, String url) throws Exception {
        String body = curl(url);
        if (body != null) return body;
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Checksum answered " + response.statusCode());
        return response.body();
    }

    /** What curl printed, or null if it is missing or failed. */
    private static String curl(String... args) throws InterruptedException {
        String system = System.getenv("SystemRoot");
        String exe = WINDOWS && system != null ? system + "\\System32\\curl.exe" : "curl";
        List<String> command = new ArrayList<>(List.of(exe, "-fsSL", "--connect-timeout", "20",
                "--retry", "2", "--max-time", "900"));
        command.addAll(List.of(args));
        try {
            Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int code = p.waitFor();
            if (code == 0) return out;
            RSClient.LOG.warn("curl failed with code {}", code);
        } catch (IOException e) {
            RSClient.LOG.warn("curl is not available: {}", e.getMessage());
        }
        return null;
    }

    private static String hashFor(String sums, String asset) throws IOException {
        for (String line : sums.split("\n")) {
            if (asset != null && !line.trim().endsWith(" " + asset)) continue;
            Matcher m = HASH.matcher(line);
            if (m.find()) return m.group();
        }
        throw new IOException("No checksum found");
    }

    private static void verify(Path file, String expected) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest)) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
        }
        if (!HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(expected)) {
            Files.delete(file);
            throw new IOException("Checksum mismatch for " + file.getFileName());
        }
    }

    private static void unzip(Path zip, String name, Path to) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                if (entry.getName().equals(name)) {
                    Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
            }
        }
        throw new IOException(name + " is not in the download");
    }

    // ---- songs ----

    /** Stops a download that is no longer wanted. */
    public static synchronized void cancel() {
        if (running == null) return;
        running.descendants().forEach(ProcessHandle::destroyForcibly);
        running.destroyForcibly();
        running = null;
    }

    /** Calls back from its own thread with the audio file, or with a reason. */
    static void fetch(String id, IntConsumer percent, Consumer<Path> done, Consumer<String> failed) {
        cancel();
        if (!id.matches("[A-Za-z0-9_-]{11}")) {
            failed.accept("This song could not be played");
            return;
        }
        Path cached = find(id);
        if (cached != null) {
            touch(cached);
            done.accept(cached);
            return;
        }
        List<String> command = List.of(YTDLP.toString(), "--ignore-config", "--no-playlist", "--newline",
                "--no-mtime", "--fixup", "never", "--max-filesize", "400M",
                "--js-runtimes", "deno:" + DENO, "--cache-dir", HOME.resolve("yt-cache").toString(),
                "-f", "bestaudio[ext=m4a]/bestaudio[acodec=opus]",
                "-o", CACHE.resolve("%(id)s.%(ext)s").toString(),
                "https://www.youtube.com/watch?v=" + id);
        Process process;
        try {
            Files.createDirectories(CACHE);
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException e) {
            RSClient.LOG.warn("yt-dlp did not start", e);
            failed.accept("yt-dlp did not start. Press Update or delete rsclient-music");
            return;
        }
        synchronized (YtDlp.class) {
            running = process;
        }
        background("RS Client Music Download", () -> {
            String error = "";
            try (BufferedReader out = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line = out.readLine(); line != null; line = out.readLine()) {
                    Matcher m = PERCENT.matcher(line);
                    if (m.find()) percent.accept(Integer.parseInt(m.group(1)));
                    if (line.startsWith("ERROR")) error = line;
                }
                int code = process.waitFor();
                synchronized (YtDlp.class) {
                    if (running != process) return; // cancelled
                    running = null;
                }
                Path file = find(id);
                if (code == 0 && file != null) {
                    trim(file);
                    done.accept(file);
                } else {
                    RSClient.LOG.warn("yt-dlp failed ({}): {}", code, error);
                    failed.accept(error.contains("not a bot") ? "YouTube is asking for a login right now"
                            : "This song could not be played. Try Update");
                }
            } catch (Exception e) {
                RSClient.LOG.warn("Music download", e);
                failed.accept("This song could not be played");
            }
        });
    }

    private static Path find(String id) {
        for (String ext : new String[]{".m4a", ".webm", ".opus"}) {
            Path file = CACHE.resolve(id + ext);
            if (Files.isRegularFile(file)) return file;
        }
        return null;
    }

    private static void touch(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException ignored) {
            // only affects which file is dropped first
        }
    }

    /** Drops the least recently played songs once the cache is over its limit. */
    private static void trim(Path keep) {
        try (Stream<Path> files = Files.list(CACHE)) {
            List<Path> oldest = new ArrayList<>(files.filter(Files::isRegularFile).toList());
            oldest.sort(Comparator.comparingLong(p -> p.toFile().lastModified()));
            long total = oldest.stream().mapToLong(p -> p.toFile().length()).sum();
            for (Path file : oldest) {
                if (total <= CACHE_LIMIT) break;
                if (file.equals(keep)) continue;
                long size = file.toFile().length();
                if (file.toFile().delete()) total -= size;
            }
        } catch (IOException e) {
            RSClient.LOG.warn("Could not tidy the music cache", e);
        }
    }

    private static void background(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }
}
