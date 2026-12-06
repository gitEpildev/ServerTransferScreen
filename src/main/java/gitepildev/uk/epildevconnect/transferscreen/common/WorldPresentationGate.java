package gitepildev.uk.epildevconnect.transferscreen.common;

// Suppress world titles during backend arrival.
public final class WorldPresentationGate {
    private long quietUntil;

    public WorldPresentationGate(long joinedNanos, int graceMs) { suppress(joinedNanos, graceMs); }
    public void suppress(long nowNanos, int graceMs) { quietUntil = nowNanos + graceMs * 1_000_000L; }
    public boolean ready(long nowNanos) { return nowNanos - quietUntil >= 0; }
}
