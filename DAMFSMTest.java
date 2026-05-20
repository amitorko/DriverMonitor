package DriverMonitor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.time.Instant;
import org.junit.Test;

public class DAMFSMTest {
    private final Instant t0 = Instant.parse("2026-04-20T10:00:00Z");//reference time
    @Test
    public void testAwakeToAwake() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.5, false);
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(1));
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, status);
    }

    @Test
    public void testAwakeToWarningByEyes() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(1));
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, status);
    }

    @Test
    public void testAwakeToWarningBySteering() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(11));
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, status);
    }

    @Test
    public void testWarningToWarning() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        //enter warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        //warning still active, timeout not expired yet
        m.setEyeClosedSeconds(0.0);
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(3));
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, status);
    }

    @Test
    public void testWarningToAwakeOnAck() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        //enter warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        //acknowledge before timeout
        m.acknowledgeWarning();
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(2));
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, status);
    }

    @Test
    public void testWarningToDanger() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        // enter warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // no acknowledgement, timeout expires
        m.setEyeClosedSeconds(0.0);
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(6));
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, status);
    }

    @Test
    public void testDangerToDanger() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        // enter warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        // move to danger
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));
        // still no acknowledgement, remain in DANGER
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(7));

        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, status);
    }

    @Test
    public void testDangerToAwakeOnAck() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        //enter warning
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        //move to danger
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));
        //acknowledge and recover
        m.acknowledgeWarning();
        DriverAwakeMonitor.DriverStatus status = m.evaluate(t0.plusSeconds(7));
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, status);
    }

    @Test
    public void testFullFsmSequenceAwakeWarningDangerAwake() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.0, false);

        //AWAKE to WARNING
        m.setEyeClosedSeconds(2.5);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));

        //WARNING to DANGER
        m.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));

        //DANGER to AWAKE
        m.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(7)));
    }

    @Test
    public void testEventLogRecordsStateChanges() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 2.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, m.evaluate(t0));
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, m.evaluate(t0.plusSeconds(6)));
        m.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.evaluate(t0.plusSeconds(7)));
        assertEquals(3, m.getEventLog().size());
        assertTrue(m.getWarningCount() >= 1);
        assertTrue(m.getDangerCount() >= 1);
    }
    @Test
    public void testCurrentStatus() {
        DriverAwakeMonitor m = new DriverAwakeMonitor(t0, 0.5, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, m.getCurrentStatus());
    }

}