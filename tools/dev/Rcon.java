import java.io.DataInputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Sends console commands to the local dev server over RCON, for scripted play tests.
 * Reads the port and password from run-server/server.properties (git-ignored).
 * Usage (repo root):  java tools/dev/Rcon.java "give Dev wasteline:bandage" "list"
 */
public class Rcon {
    public static void main(String[] args) throws Exception {
        Properties props = new Properties();
        try (var in = Files.newInputStream(Path.of("run-server/server.properties"))) {
            props.load(in);
        }
        int port = Integer.parseInt(props.getProperty("rcon.port", "25575"));
        String password = props.getProperty("rcon.password", "");
        try (Socket socket = new Socket("127.0.0.1", port)) {
            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());
            send(out, 1, 3, password);
            if (read(in).id == -1) {
                throw new IllegalStateException("RCON login failed");
            }
            int id = 2;
            for (String command : args) {
                send(out, id, 2, command);
                Packet reply = read(in);
                System.out.println("> " + command);
                if (!reply.body.isBlank()) {
                    System.out.println(reply.body);
                }
                id++;
            }
        }
    }

    record Packet(int id, int type, String body) {
    }

    static void send(OutputStream out, int id, int type, String body) throws Exception {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buf = ByteBuffer.allocate(14 + b.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(10 + b.length).putInt(id).putInt(type).put(b).put((byte) 0).put((byte) 0);
        out.write(buf.array());
        out.flush();
    }

    static Packet read(DataInputStream in) throws Exception {
        byte[] lenBytes = in.readNBytes(4);
        int len = ByteBuffer.wrap(lenBytes).order(ByteOrder.LITTLE_ENDIAN).getInt();
        byte[] data = in.readNBytes(len);
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int id = buf.getInt();
        int type = buf.getInt();
        String body = new String(data, 8, Math.max(0, len - 10), StandardCharsets.UTF_8);
        return new Packet(id, type, body);
    }
}
