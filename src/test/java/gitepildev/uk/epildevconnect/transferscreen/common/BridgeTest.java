package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BridgeTest {
    private final Display display = new Display(Component.text("Network"), Component.text("Lobby EU"), Component.empty(), Component.empty(), 0, 2500, 500);
    @Test void roundTripsNativeComponentsAndSession() throws Exception {
        var packet = new Bridge.Arrival(UUID.randomUUID(), UUID.randomUUID(), display);
        assertEquals(packet, Bridge.decode(Bridge.encode(packet)));
    }
    @Test void roundTripsHello() throws Exception {
        var packet = new Bridge.Hello(UUID.randomUUID());
        assertEquals(packet, Bridge.decode(Bridge.encode(packet)));
    }
    @Test void rejectsUnknownVersionAndType() throws Exception {
        byte[] packet = Bridge.encode(new Bridge.Hello(UUID.randomUUID()));
        packet[0] = 99;
        assertThrows(IOException.class, () -> Bridge.decode(packet));
        packet[0] = 1; packet[1] = 99;
        assertThrows(IOException.class, () -> Bridge.decode(packet));
    }
    @Test void rejectsTruncationAndTrailingData() throws Exception {
        byte[] bytes = Bridge.encode(new Bridge.Hello(UUID.randomUUID()));
        assertThrows(IOException.class, () -> Bridge.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(IOException.class, () -> Bridge.decode(Arrays.copyOf(bytes, bytes.length + 1)));
    }
    @Test void rejectsOversizedDataBeforeParsing() {
        assertThrows(IOException.class, () -> Bridge.decode(new byte[Bridge.MAX_BYTES + 1]));
    }
    @Test void rejectsInvalidTiming() throws Exception {
        var bad = new Display(Component.empty(), Component.empty(), Component.empty(), Component.empty(), -1, 10, 1);
        byte[] bytes = Bridge.encode(new Bridge.Arrival(UUID.randomUUID(), UUID.randomUUID(), bad));
        assertThrows(IOException.class, () -> Bridge.decode(bytes));
    }
    @Test void arrivalIsAcceptedOnceAndOldJoinCannotReplay() {
        var gate = new ArrivalGate();
        var old = new Bridge.Arrival(UUID.randomUUID(), UUID.randomUUID(), display);
        assertFalse(gate.accept(old));
        var valid = new Bridge.Arrival(gate.session(), UUID.randomUUID(), display);
        assertTrue(gate.accept(valid));
        assertFalse(gate.accept(valid));
        assertFalse(gate.accept(new Bridge.Arrival(gate.session(), UUID.randomUUID(), display)));
        assertFalse(new ArrivalGate().accept(valid));
    }
}
