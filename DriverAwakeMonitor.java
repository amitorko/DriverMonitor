package DriverMonitor;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Monitors driver alertness in real time by tracking eye-closure duration,
 * steering inactivity, and acknowledgement responses.
 *
 * <p>The monitor moves through three states:
 * <ul>
 *   <li>{@link DriverStatus#AWAKE}   – no triggers detected</li>
 *   <li>{@link DriverStatus#WARNING} – a trigger was detected; awaiting acknowledgement</li>
 *   <li>{@link DriverStatus#DANGER}  – warning was not acknowledged within the timeout</li>
 * </ul>
 *
 * <p>All time thresholds tighten automatically when speed exceeds
 * {@value #HIGH_SPEED_THRESHOLD_KMH} km/h.
 */
public class DriverAwakeMonitor {

    // -------------------------------------------------------------------------
    // Types
    // -------------------------------------------------------------------------

    public enum DriverStatus { AWAKE, WARNING, DANGER }

    /**
     * Immutable snapshot of a status-change event.
     *
     * @param time   when the transition occurred
     * @param status the new status
     * @param reason human-readable explanation
     */
    public record AlertEvent(Instant time, DriverStatus status, String reason) {

        @Override
        public String toString() {
            return "[" + time + "] " + status + " – " + reason;
        }
    }

    // -------------------------------------------------------------------------
    // Thresholds (base values; may be reduced at high speed)
    // -------------------------------------------------------------------------

    private static final double BASE_EYES_CLOSED_WARNING_SEC = 2.0;
    private static final double BASE_NO_STEERING_WARNING_SEC = 10.0;
    private static final double BASE_BUTTON_TIMEOUT_SEC      = 5.0;

    private static final double HIGH_SPEED_THRESHOLD_KMH = 100.0;
    private static final double HIGH_SPEED_MULTIPLIER    = 0.75;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    private Instant lastSteeringTouchTime;
    private double  eyeClosedSeconds;
    private boolean buttonAcknowledged;

    private Instant      warningIssuedAt;
    private DriverStatus currentStatus;

    private double speedKmh;
    private int    warningCount;
    private int    dangerCount;

    private final List<AlertEvent> eventLog = new ArrayList<>();

    // -------------------------------------------------------------------------
    // Construction
    // -------------------------------------------------------------------------

    /**
     * Creates a monitor with an explicit initial state.
     *
     * @param lastSteeringTouchTime last recorded steering input ({@code null} triggers an immediate warning)
     * @param eyeClosedSeconds      how long the driver's eyes have been closed so far (clamped to ≥ 0)
     * @param buttonAcknowledged    whether the acknowledgement button is pre-pressed
     */
    public DriverAwakeMonitor(
            Instant lastSteeringTouchTime,
            double eyeClosedSeconds,
            boolean buttonAcknowledged) {

        this.lastSteeringTouchTime = lastSteeringTouchTime;
        this.eyeClosedSeconds      = Math.max(0.0, eyeClosedSeconds);
        this.buttonAcknowledged    = buttonAcknowledged;
        this.currentStatus         = DriverStatus.AWAKE;
    }

    // -------------------------------------------------------------------------
    // Core evaluation
    // -------------------------------------------------------------------------

    /** Evaluates the driver's current status against the current wall-clock time. */
    public DriverStatus evaluate() {
        return evaluate(Instant.now());
    }

    /**
     * Evaluates the driver's current status against the supplied {@code now}.
     *
     * <p>Accepting an explicit instant makes deterministic unit-testing
     * straightforward without mocking system time.
     *
     * @param now the reference point in time for this evaluation
     * @return the resulting {@link DriverStatus}
     */
    public DriverStatus evaluate(Instant now) {
        DriverStatus previous = currentStatus;

        boolean eyesWarning    = isEyesClosedWarning();
        boolean steeringWarning = isSteeringWarning(now);

        currentStatus = resolveStatus(now, eyesWarning || steeringWarning);

        if (currentStatus != previous) {
            if (currentStatus == DriverStatus.DANGER) dangerCount++;
            eventLog.add(new AlertEvent(
                    now,
                    currentStatus,
                    buildReason(eyesWarning, steeringWarning, currentStatus)));
        }

        return currentStatus;
    }

    /** Determines the next status based on current inputs. */
    private DriverStatus resolveStatus(Instant now, boolean triggerActive) {

        // Acknowledgement always resets the warning flow
        if (buttonAcknowledged) {
            warningIssuedAt    = null;
            buttonAcknowledged = false;
            return DriverStatus.AWAKE;
        }

        // Already in a warning flow — check for timeout escalation
        if (warningIssuedAt != null) {
            double elapsed = secondsBetween(warningIssuedAt, now);
            return elapsed > buttonTimeoutThreshold()
                    ? DriverStatus.DANGER
                    : DriverStatus.WARNING;
        }

        // New warning condition detected
        if (triggerActive) {
            warningIssuedAt = now;
            warningCount++;
            return DriverStatus.WARNING;
        }

        return DriverStatus.AWAKE;
    }

    // -------------------------------------------------------------------------
    // Threshold accessors
    // -------------------------------------------------------------------------

    /** Eye-closure threshold in seconds, adjusted for current speed. */
    public double eyesClosedThreshold()  { return BASE_EYES_CLOSED_WARNING_SEC * speedMultiplier(); }

    /** Steering-inactivity threshold in seconds, adjusted for current speed. */
    public double steeringThreshold()    { return BASE_NO_STEERING_WARNING_SEC * speedMultiplier(); }

    /** Warning-acknowledgement timeout in seconds, adjusted for current speed. */
    public double buttonTimeoutThreshold() { return BASE_BUTTON_TIMEOUT_SEC * speedMultiplier(); }

    // -------------------------------------------------------------------------
    // Condition checks
    // -------------------------------------------------------------------------

    /** Returns {@code true} if the driver's eyes have been closed beyond the threshold. */
    public boolean isEyesClosedWarning() {
        return eyeClosedSeconds > eyesClosedThreshold();
    }

    /**
     * Returns {@code true} if the steering wheel has been untouched beyond the threshold.
     *
     * @param now the reference point in time
     */
    public boolean isSteeringWarning(Instant now) {
        return lastSteeringTouchTime == null
                || secondsBetween(lastSteeringTouchTime, now) > steeringThreshold();
    }

    // -------------------------------------------------------------------------
    // Live-update setters
    // -------------------------------------------------------------------------

    /** Records a steering touch at the current wall-clock time. */
    public void recordSteeringTouch()             { lastSteeringTouchTime = Instant.now(); }

    /** Records a steering touch at an explicit instant (useful in tests). */
    public void recordSteeringTouch(Instant time) { lastSteeringTouchTime = time; }

    /** Updates eye-closure duration (clamped to ≥ 0). */
    public void setEyeClosedSeconds(double seconds) {
        eyeClosedSeconds = Math.max(0.0, seconds);
    }

    /** Marks the acknowledgement button as pressed. */
    public void acknowledgeWarning() { buttonAcknowledged = true; }

    /** Updates current vehicle speed (clamped to ≥ 0). */
    public void setSpeedKmh(double kmh) { speedKmh = Math.max(0.0, kmh); }

    /** Clears all session state and counters. */
    public void resetSession() {
        warningIssuedAt    = null;
        buttonAcknowledged = false;
        currentStatus      = DriverStatus.AWAKE;
        warningCount       = 0;
        dangerCount        = 0;
        eventLog.clear();
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

    public DriverStatus      getCurrentStatus() { return currentStatus; }
    public int               getWarningCount()  { return warningCount; }
    public int               getDangerCount()   { return dangerCount; }
    public double            getSpeedKmh()      { return speedKmh; }
    public List<AlertEvent>  getEventLog()      { return Collections.unmodifiableList(eventLog); }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private double speedMultiplier() {
        return speedKmh > HIGH_SPEED_THRESHOLD_KMH ? HIGH_SPEED_MULTIPLIER : 1.0;
    }

    private static double secondsBetween(Instant from, Instant to) {
        return Duration.between(from, to).toNanos() / 1_000_000_000.0;
    }

    private static String buildReason(boolean eyesWarning, boolean steeringWarning, DriverStatus status) {
        return switch (status) {
            case WARNING -> switch (Boolean.toString(eyesWarning) + Boolean.toString(steeringWarning)) {
                case "truetrue"  -> "Eyes closed and steering inactive";
                case "truefalse" -> "Eyes closed longer than threshold";
                default          -> "No steering touch longer than threshold";
            };
            case DANGER -> "Warning timeout expired without acknowledgement";
            case AWAKE  -> "Alert acknowledged or safe driving resumed";
        };
    }
}