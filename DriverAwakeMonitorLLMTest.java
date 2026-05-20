package DriverMonitor;

import org.junit.Before;
import org.junit.Test;

import java.time.Instant;

import static org.junit.Assert.*;

public class DriverAwakeMonitorLLMTest {

    // A fixed "now" anchor so every test is fully deterministic
    private static final Instant T0 = Instant.parse("2024-01-01T00:00:00Z");

    private DriverAwakeMonitor monitor;

    @Before
    public void setUp() {
        // Start each test with steering touched at T0, eyes open, no ack
        monitor = new DriverAwakeMonitor(T0, 0.0, false);
    }

    // =========================================================================
    // AWAKE – happy-path / baseline
    // =========================================================================

    @Test
    public void awake_whenEyesOpenAndSteeringRecent() {
        Instant now = T0.plusSeconds(1);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, monitor.evaluate(now));
    }

    @Test
    public void awake_exactlyAtEyesClosedThreshold_isNotYetWarning() {
        monitor.setEyeClosedSeconds(2.0); // BASE threshold, speed = 0
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, monitor.evaluate(T0.plusSeconds(1)));
    }

    @Test
    public void awake_exactlyAtSteeringThreshold_isNotYetWarning() {
        // Steering touched at T0; evaluate exactly 10 s later (not > 10)
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, monitor.evaluate(T0.plusSeconds(10)));
    }

    // =========================================================================
    // WARNING – individual triggers
    // =========================================================================

    @Test
    public void warning_whenEyesClosedBeyondThreshold() {
        monitor.setEyeClosedSeconds(2.1);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.evaluate(T0.plusSeconds(1)));
    }

    @Test
    public void warning_whenSteeringInactiveBeyondThreshold() {
        // No steering update; evaluate 11 s after the T0 touch
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.evaluate(T0.plusSeconds(11)));
    }

    @Test
    public void warning_whenNullSteeringTime_isImmediateWarning() {
        monitor = new DriverAwakeMonitor(null, 0.0, false);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.evaluate(T0));
    }

    @Test
    public void warning_incrementsWarningCount() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));
        assertEquals(1, monitor.getWarningCount());
    }

    @Test
    public void warning_doesNotDoubleCountOnSubsequentEvaluations() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warn = T0.plusSeconds(1);
        monitor.evaluate(warn);
        monitor.evaluate(warn.plusSeconds(1)); // still in WARNING window
        assertEquals(1, monitor.getWarningCount());
    }

    // =========================================================================
    // DANGER – timeout escalation
    // =========================================================================

    @Test
    public void danger_whenWarningNotAcknowledgedWithinTimeout() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);                          // → WARNING
        monitor.evaluate(warnTime.plusSeconds(6));           // > 5 s timeout → DANGER
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER, monitor.getCurrentStatus());
    }

    @Test
    public void danger_incrementsDangerCount() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        monitor.evaluate(warnTime.plusSeconds(6));
        assertEquals(1, monitor.getDangerCount());
    }

    @Test
    public void danger_doesNotDoubleCountDangerOnSubsequentEvaluations() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        monitor.evaluate(warnTime.plusSeconds(6));
        monitor.evaluate(warnTime.plusSeconds(7));
        assertEquals(1, monitor.getDangerCount());
    }

    @Test
    public void danger_exactlyAtButtonTimeout_isStillWarning() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        // Exactly at 5 s is not > 5 s, so still WARNING
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING,
                monitor.evaluate(warnTime.plusSeconds(5)));
    }

    // =========================================================================
    // ACKNOWLEDGEMENT – resets flow
    // =========================================================================

    @Test
    public void awake_afterAcknowledgementFromWarning() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));        // → WARNING
        monitor.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                monitor.evaluate(T0.plusSeconds(2)));
    }

    @Test
    public void awake_afterAcknowledgementFromDanger() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        monitor.evaluate(warnTime.plusSeconds(6));  // → DANGER
        monitor.acknowledgeWarning();
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                monitor.evaluate(warnTime.plusSeconds(7)));
    }

    @Test
    public void acknowledgement_isConsumedAfterOneEvaluation() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));        // → WARNING
        monitor.acknowledgeWarning();
        monitor.evaluate(T0.plusSeconds(2));        // consumes ack → AWAKE

        // Eyes still closed; next eval should re-enter WARNING
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING,
                monitor.evaluate(T0.plusSeconds(3)));
    }

    // =========================================================================
    // HIGH-SPEED threshold tightening
    // =========================================================================

    @Test
    public void highSpeed_tightensEyesClosedThreshold() {
        monitor.setSpeedKmh(120.0); // triggers 0.75× multiplier
        // Threshold becomes 2.0 × 0.75 = 1.5 s
        monitor.setEyeClosedSeconds(1.6);
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.evaluate(T0.plusSeconds(1)));
    }

    @Test
    public void highSpeed_tightensSteeringThreshold() {
        monitor.setSpeedKmh(120.0); // steering threshold → 10 × 0.75 = 7.5 s
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.evaluate(T0.plusSeconds(8)));
    }

    @Test
    public void highSpeed_tightensButtonTimeout() {
        monitor.setSpeedKmh(120.0); // button timeout → 5 × 0.75 = 3.75 s
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        // 4 s > 3.75 s → DANGER at high speed
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER,
                monitor.evaluate(warnTime.plusSeconds(4)));
    }

    @Test
    public void belowHighSpeedThreshold_usesBaseThresholds() {
        monitor.setSpeedKmh(100.0); // exactly at limit, not above
        monitor.setEyeClosedSeconds(1.6); // > 1.5 but ≤ 2.0 base threshold
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, monitor.evaluate(T0.plusSeconds(1)));
    }

    // =========================================================================
    // Threshold accessor sanity checks
    // =========================================================================

    @Test
    public void thresholds_baseValuesAtLowSpeed() {
        assertEquals(2.0,  monitor.eyesClosedThreshold(),   0.001);
        assertEquals(10.0, monitor.steeringThreshold(),     0.001);
        assertEquals(5.0,  monitor.buttonTimeoutThreshold(), 0.001);
    }

    @Test
    public void thresholds_reducedAtHighSpeed() {
        monitor.setSpeedKmh(120.0);
        assertEquals(1.5,   monitor.eyesClosedThreshold(),   0.001);
        assertEquals(7.5,   monitor.steeringThreshold(),     0.001);
        assertEquals(3.75,  monitor.buttonTimeoutThreshold(), 0.001);
    }

    // =========================================================================
    // Event log
    // =========================================================================

    @Test
    public void eventLog_recordsTransitionToWarning() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));
        assertEquals(1, monitor.getEventLog().size());
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING,
                monitor.getEventLog().get(0).status());
    }

    @Test
    public void eventLog_recordsTransitionToDanger() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        monitor.evaluate(warnTime.plusSeconds(6));
        assertEquals(2, monitor.getEventLog().size());
        assertEquals(DriverAwakeMonitor.DriverStatus.DANGER,
                monitor.getEventLog().get(1).status());
    }

    @Test
    public void eventLog_recordsTransitionBackToAwake() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));
        monitor.acknowledgeWarning();
        monitor.evaluate(T0.plusSeconds(2));
        assertEquals(2, monitor.getEventLog().size());
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                monitor.getEventLog().get(1).status());
    }

    @Test(expected = UnsupportedOperationException.class)
    public void eventLog_isUnmodifiable() {
        monitor.getEventLog().clear();
    }

    @Test
    public void eventLog_noEntryOnRepeatSameStatus() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));
        monitor.evaluate(T0.plusSeconds(2));
        assertEquals(1, monitor.getEventLog().size());
    }

    // =========================================================================
    // resetSession
    // =========================================================================

    @Test
    public void resetSession_clearsAllState() {
        monitor.setEyeClosedSeconds(3.0);
        Instant warnTime = T0.plusSeconds(1);
        monitor.evaluate(warnTime);
        monitor.evaluate(warnTime.plusSeconds(6));

        monitor.resetSession();

        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE, monitor.getCurrentStatus());
        assertEquals(0, monitor.getWarningCount());
        assertEquals(0, monitor.getDangerCount());
        assertTrue(monitor.getEventLog().isEmpty());
    }

    @Test
    public void resetSession_allowsFreshWarningCycle() {
        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(1));
        monitor.resetSession();

        monitor.setEyeClosedSeconds(3.0);
        monitor.evaluate(T0.plusSeconds(2));

        assertEquals(1, monitor.getWarningCount());
    }

    // =========================================================================
    // recordSteeringTouch
    // =========================================================================

    @Test
    public void recordSteeringTouch_resetsInactivityClock() {
        // Evaluate 11 s in → WARNING
        monitor.evaluate(T0.plusSeconds(11));
        assertEquals(DriverAwakeMonitor.DriverStatus.WARNING, monitor.getCurrentStatus());

        // Acknowledge, touch steering, reset eye value, verify AWAKE is reachable
        monitor.acknowledgeWarning();
        Instant touch = T0.plusSeconds(12);
        monitor.recordSteeringTouch(touch);
        monitor.setEyeClosedSeconds(0.0);
        assertEquals(DriverAwakeMonitor.DriverStatus.AWAKE,
                monitor.evaluate(touch.plusSeconds(1)));
    }

    // =========================================================================
    // setSpeedKmh – clamping
    // =========================================================================

    @Test
    public void setSpeedKmh_clampsNegativeToZero() {
        monitor.setSpeedKmh(-50.0);
        assertEquals(0.0, monitor.getSpeedKmh(), 0.001);
    }

    // =========================================================================
    // setEyeClosedSeconds – clamping
    // =========================================================================

    @Test
    public void setEyeClosedSeconds_clampsNegativeToZero() {
        monitor.setEyeClosedSeconds(-1.0);
        assertFalse(monitor.isEyesClosedWarning());
    }
}