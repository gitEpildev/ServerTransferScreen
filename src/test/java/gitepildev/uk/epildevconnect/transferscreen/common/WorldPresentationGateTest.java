package gitepildev.uk.epildevconnect.transferscreen.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldPresentationGateTest {
    @Test void suppressesJoinPlacementThenAllowsLocalWorldTravel() {
        var gate = new WorldPresentationGate(0, 1500);
        assertFalse(gate.ready(1_499_000_000L));
        assertTrue(gate.ready(1_500_000_000L));
    }
    @Test void confirmedNetworkArrivalExtendsQuietPeriod() {
        var gate = new WorldPresentationGate(0, 1500);
        gate.suppress(2_000_000_000L, 1500);
        assertFalse(gate.ready(3_000_000_000L));
        assertTrue(gate.ready(3_500_000_000L));
    }
    @Test void zeroGraceAllowsImmediateWorldTravel() {
        assertTrue(new WorldPresentationGate(20, 0).ready(20));
    }
}
