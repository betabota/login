package ma.motioncoach.ai.analysis

/**
 * Thresholds of the repetition state machine, expressed on a "primary" joint angle that is
 * large in the extended (top) position and decreases during the eccentric phase.
 */
data class RepCounterConfig(
    /** Angle above which the athlete is considered in the top / extended position. */
    val extendedAngle: Float,
    /** Angle below which a descent is considered started (hysteresis with [extendedAngle]). */
    val startDescentAngle: Float,
    /** The rep must go below this angle to be counted; otherwise it is a partial movement. */
    val minRepAngle: Float,
    /** Rise above the running minimum needed to detect the bottom / start of the ascent. */
    val bottomHysteresis: Float = 8f,
    val minRepDurationMs: Long = 400,
    val maxRepDurationMs: Long = 15_000,
)

sealed interface RepEvent {
    data class Started(val timestampMs: Long) : RepEvent
    data class BottomReached(val minAngle: Float, val descentMs: Long) : RepEvent
    data class Completed(val minAngle: Float, val startMs: Long, val descentMs: Long, val ascentMs: Long) : RepEvent
    data class Partial(val minAngle: Float) : RepEvent
}

/**
 * Hysteresis-based finite state machine:
 * IDLE -(angle >= extended)-> TOP -(angle < startDescent)-> DESCENT -(angle >= min + hysteresis)-> ASCENT
 * -(angle >= extended)-> TOP (+1 rep if min <= minRepAngle and the duration is plausible).
 * A rep can only be counted once per TOP -> TOP cycle, which prevents double counting from jitter.
 */
class RepCounter(private val config: RepCounterConfig) {
    var phase: Phase = Phase.IDLE
        private set
    var count: Int = 0
        private set
    var partials: Int = 0
        private set

    private var startMs = 0L
    private var minAngle = Float.MAX_VALUE
    private var minMs = 0L
    private var bottomReported = false

    fun update(angle: Float, timestampMs: Long): RepEvent? {
        if (angle.isNaN()) return null
        when (phase) {
            Phase.IDLE -> if (angle >= config.extendedAngle) phase = Phase.TOP
            Phase.TOP -> if (angle < config.startDescentAngle) {
                phase = Phase.DESCENT
                startMs = timestampMs
                minAngle = angle
                minMs = timestampMs
                bottomReported = false
                return RepEvent.Started(timestampMs)
            }
            Phase.DESCENT -> {
                if (angle < minAngle) {
                    minAngle = angle
                    minMs = timestampMs
                }
                if (angle >= config.extendedAngle) return finish(timestampMs)
                if (angle >= minAngle + config.bottomHysteresis) {
                    phase = Phase.ASCENT
                    if (!bottomReported) {
                        bottomReported = true
                        return RepEvent.BottomReached(minAngle, minMs - startMs)
                    }
                }
            }
            Phase.ASCENT -> {
                if (angle < minAngle) {
                    minAngle = angle
                    minMs = timestampMs
                    phase = Phase.DESCENT
                } else if (angle >= config.extendedAngle) {
                    return finish(timestampMs)
                }
            }
        }
        return null
    }

    /** Called when tracking is lost for too long: the current movement is discarded. */
    fun abort() {
        phase = Phase.IDLE
        minAngle = Float.MAX_VALUE
    }

    fun reset() {
        abort()
        count = 0
        partials = 0
    }

    private fun finish(timestampMs: Long): RepEvent {
        phase = Phase.TOP
        val duration = timestampMs - startMs
        val valid = minAngle <= config.minRepAngle &&
            duration in config.minRepDurationMs..config.maxRepDurationMs
        return if (valid) {
            count++
            RepEvent.Completed(minAngle, startMs, minMs - startMs, timestampMs - minMs)
        } else {
            partials++
            RepEvent.Partial(minAngle)
        }
    }
}
