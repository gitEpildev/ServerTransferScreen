package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import java.io.*;
import java.util.UUID;

// Versioned display data only.
public final class Bridge {
    public static final String CHANNEL = "transferscreen:display";
    public static final int MAX_BYTES = 30000;
    private static final int VERSION = 1;
    private static final GsonComponentSerializer JSON = GsonComponentSerializer.gson();
    private Bridge() {}

    public sealed interface Packet permits Hello, Arrival {}
    public record Hello(UUID session) implements Packet {}
    public record Arrival(UUID session, UUID operation, Display display) implements Packet {}

    public static byte[] encode(Packet packet) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeByte(VERSION);
            if (packet instanceof Hello hello) {
                out.writeByte(0);
                uuid(out, hello.session());
            } else if (packet instanceof Arrival arrival) {
                out.writeByte(1);
                uuid(out, arrival.session());
                uuid(out, arrival.operation());
                Display display = arrival.display();
                out.writeUTF(JSON.serialize(display.title()));
                out.writeUTF(JSON.serialize(display.subtitle()));
                out.writeUTF(JSON.serialize(display.actionBar()));
                out.writeUTF(JSON.serialize(display.chat()));
                out.writeInt(display.fadeInMs());
                out.writeInt(display.stayMs());
                out.writeInt(display.fadeOutMs());
            }
        }
        byte[] bytes = buffer.toByteArray();
        if (bytes.length > MAX_BYTES) throw new IOException("Presentation exceeds bridge packet limit");
        return bytes;
    }

    public static Packet decode(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) throw new IOException("Bridge packet too large");
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readUnsignedByte() != VERSION) throw new IOException("Unsupported bridge version");
            int type = in.readUnsignedByte();
            Packet result = switch (type) {
                case 0 -> new Hello(uuid(in));
                case 1 -> new Arrival(uuid(in), uuid(in), new Display(component(in), component(in),
                        component(in), component(in), timing(in), timing(in), timing(in)));
                default -> throw new IOException("Unknown bridge packet type");
            };
            if (in.available() != 0) throw new IOException("Trailing bridge data");
            return result;
        } catch (RuntimeException ex) {
            throw new IOException("Invalid bridge data", ex);
        }
    }
    private static Component component(DataInputStream in) throws IOException { return JSON.deserialize(in.readUTF()); }
    private static int timing(DataInputStream in) throws IOException {
        int value = in.readInt();
        if (value < 0 || value > 60000) throw new IOException("Invalid display timing");
        return value;
    }
    private static void uuid(DataOutputStream out, UUID uuid) throws IOException {
        out.writeLong(uuid.getMostSignificantBits()); out.writeLong(uuid.getLeastSignificantBits());
    }
    private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(), in.readLong()); }
}
