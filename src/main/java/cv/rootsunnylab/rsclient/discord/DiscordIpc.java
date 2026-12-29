package cv.rootsunnylab.rsclient.discord;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Minimal client for Discord's local IPC pipe. Plain Java, no libraries.
 * Frame: int32 opcode, int32 length (little endian), then UTF-8 JSON.
 */
final class DiscordIpc implements Closeable {
    private static final int HANDSHAKE = 0;
    private static final int FRAME = 1;
    private static final int CLOSE = 2;

    private RandomAccessFile pipe; // Windows
    private SocketChannel socket;  // Linux and macOS

    static DiscordIpc connect(String applicationId) throws IOException {
        DiscordIpc ipc = new DiscordIpc();
        try {
            ipc.open();
            String reply = ipc.exchange(HANDSHAKE, "{\"v\":1,\"client_id\":" + quote(applicationId) + "}");
            if (!reply.contains("\"READY\"")) throw new IOException("Discord refused: " + reply);
            return ipc;
        } catch (IOException e) {
            ipc.close();
            throw e;
        }
    }

    private void open() throws IOException {
        boolean windows = System.getProperty("os.name").toLowerCase().startsWith("windows");
        for (int i = 0; i < 10; i++) {
            if (windows) {
                try {
                    pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                    return;
                } catch (IOException ignored) {
                    // try the next number
                }
                continue;
            }
            for (String dir : unixDirs()) {
                Path path = Path.of(dir, "discord-ipc-" + i);
                if (!Files.exists(path)) continue;
                try {
                    socket = SocketChannel.open(StandardProtocolFamily.UNIX);
                    socket.connect(UnixDomainSocketAddress.of(path));
                    return;
                } catch (IOException e) {
                    socket.close();
                    socket = null;
                }
            }
        }
        throw new IOException("Discord is not running");
    }

    private static String[] unixDirs() {
        String base = System.getenv("XDG_RUNTIME_DIR");
        if (base == null) base = System.getenv("TMPDIR");
        if (base == null) base = "/tmp";
        String sep = File.separator;
        return new String[]{base, base + sep + "app" + sep + "com.discordapp.Discord",
                base + sep + "snap.discord", "/tmp"};
    }

    /** Pass null to clear the activity. */
    void setActivity(String activityJson) throws IOException {
        String reply = exchange(FRAME, "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":"
                + ProcessHandle.current().pid() + ",\"activity\":"
                + (activityJson == null ? "null" : activityJson)
                + "},\"nonce\":\"" + UUID.randomUUID() + "\"}");
        if (reply.contains("\"evt\":\"ERROR\"")) throw new IOException("Discord error: " + reply);
    }

    private String exchange(int opcode, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer out = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(opcode).putInt(body.length).put(body).flip();
        if (pipe != null) {
            pipe.write(out.array());
        } else {
            while (out.hasRemaining()) socket.write(out);
        }

        ByteBuffer header = ByteBuffer.wrap(read(8)).order(ByteOrder.LITTLE_ENDIAN);
        int code = header.getInt();
        int length = header.getInt();
        if (length < 0 || length > 1 << 20) throw new IOException("Bad reply from Discord");
        String reply = new String(read(length), StandardCharsets.UTF_8);
        if (code == CLOSE) throw new IOException("Discord closed the pipe: " + reply);
        return reply;
    }

    private byte[] read(int length) throws IOException {
        byte[] data = new byte[length];
        if (pipe != null) {
            pipe.readFully(data);
        } else {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.hasRemaining()) {
                if (socket.read(buffer) < 0) throw new IOException("Discord closed the pipe");
            }
        }
        return data;
    }

    static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    @Override
    public void close() {
        try {
            if (pipe != null) pipe.close();
            if (socket != null) socket.close();
        } catch (IOException ignored) {
            // already gone
        }
    }
}
