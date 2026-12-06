package gitepildev.uk.epildevconnect.transferscreen.common;

import java.util.UUID;

// Accept one arrival per backend session.
public final class ArrivalGate {
    private final UUID session = UUID.randomUUID();
    private boolean delivered;
    public UUID session() { return session; }
    public synchronized boolean accept(Bridge.Arrival arrival) {
        if (delivered || !session.equals(arrival.session())) return false;
        delivered = true;
        return true;
    }
}
