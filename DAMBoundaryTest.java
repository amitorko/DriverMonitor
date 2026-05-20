package DriverMonitor;
import static org.junit.Assert.assertEquals;
import java.time.Instant;
import org.junit.Test;
public class DAMBoundaryTest {
    private final Instant t0 = Instant.parse("2026-04-20T10:00:00Z");

    @Test
    public void testEyesClosedBelowBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.9, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testEyesClosedAtBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testEyesClosedAboveBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.1, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testSteeringBelowBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(9)));
    }
    @Test
    public void testSteeringAtBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(10)));
    }
    @Test
    public void testSteeringAboveBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(11)));
    }
    @Test
    public void testTimeoutBelowBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(4)));
    }

    @Test
    public void testTimeoutAtBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(5)));
    }

    @Test
    public void testTimeoutAboveBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));
    }

    @Test
    public void testSpeedAtBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.6, false);
        m.setSpeedKmh(100.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }

    @Test
    public void testSpeedAboveBoundary() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.6, false);
        m.setSpeedKmh(100.1);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }
}