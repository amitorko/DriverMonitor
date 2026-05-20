package DriverMonitor;
import static org.junit.Assert.assertEquals;
import java.time.Instant;
import org.junit.Test;

public class DAMDecisionTableTest {
    private final Instant t0 = Instant.parse("2026-04-20T10:00:00Z");
    @Test
    public void testNoWarningAwake() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testNewWarningNoButton() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testNewWarningButButtonPressed() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, true);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testWarningTimeoutExpired() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        // create old warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // timeout expires with no button press
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));
    }
    @Test
    public void testWarningButtonPressed() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // button press clears warning
        m.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(2)));
    }
    @Test
    public void testWarningTimeoutNotExpired() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // still within timeout, no button press
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(3)));
    }
}