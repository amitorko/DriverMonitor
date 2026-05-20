package DriverMonitor;

import static org.junit.Assert.assertEquals;
import java.time.Instant;
import org.junit.Test;

public class DAMEquivalenceClassTest {

    private final Instant t0 = Instant.parse("2026-04-20T10:00:00Z");

    @Test
    public void testSafeEyeClosureClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }

    @Test
    public void testEyeClosureWarningClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 3.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testNullSteeringClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(null, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }
    @Test
    public void testSafeSteeringClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(5)));
    }
    @Test
    public void testSteeringWarningClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(12)));
    }
    @Test
    public void testNormalSpeedClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.6, false);
        m.setSpeedKmh(80.0);

        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(1)));
    }

    @Test
    public void testHighSpeedClass() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 1.6, false);
        m.setSpeedKmh(120.0);

        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0.plusSeconds(1)));
    }

}