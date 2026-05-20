package DriverMonitor;

import static org.junit.Assert.assertEquals;
import java.time.Instant;
import org.junit.Test;

public class DAMIntegrationTest {
    private final Instant t0 = Instant.parse("2026-04-20T10:00:00Z");

    @Test
    public void testSpeedUpdate() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.6, false);
        m.setSpeedKmh(100.1);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING,
                m.evaluate(t0.plusSeconds(1)));
    }

    @Test
    public void testWarningThenAcknowledge() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // acknowledgement 
        m.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                m.evaluate(t0.plusSeconds(2)));
    }

    @Test
    public void testWarningDangerResetSafe() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER,
                m.evaluate(t0.plusSeconds(6)));
        m.resetSession();
        m.setEyeClosedSeconds(0.5);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                m.evaluate(t0.plusSeconds(7)));
    }
    @Test
    public void testRecordSteeringTouch() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(null, 0.0, false);

        m.recordSteeringTouch(t0);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(5)));
    }
}