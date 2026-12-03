package ma.motioncoach.ai.feedback

import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.analysis.QualityIssue

enum class FeedbackKind { QUALITY, CORRECTION, POSITIVE }

/**
 * Language-independent feedback identifiers. The UI layer maps each code to a
 * localized "problem" and "instruction" string (French first, Arabic-ready).
 */
enum class FeedbackCode(val kind: FeedbackKind) {
    NO_PERSON(FeedbackKind.QUALITY),
    STEP_BACK(FeedbackKind.QUALITY),
    COME_CLOSER(FeedbackKind.QUALITY),
    SHOW_JOINTS(FeedbackKind.QUALITY),
    LOW_CONFIDENCE(FeedbackKind.QUALITY),
    SQUAT_DEPTH(FeedbackKind.CORRECTION),
    SQUAT_TRUNK_LEAN(FeedbackKind.CORRECTION),
    FAST_DESCENT(FeedbackKind.CORRECTION),
    PUSHUP_DEPTH(FeedbackKind.CORRECTION),
    PUSHUP_HIPS_SAG(FeedbackKind.CORRECTION),
    PUSHUP_HIPS_HIGH(FeedbackKind.CORRECTION),
    LUNGE_DEPTH(FeedbackKind.CORRECTION),
    LUNGE_TRUNK_LEAN(FeedbackKind.CORRECTION),
    LUNGE_TRUNK_UNSTABLE(FeedbackKind.CORRECTION),
    GOOD_REP(FeedbackKind.POSITIVE);

    companion object {
        fun of(issue: QualityIssue): FeedbackCode = when (issue) {
            QualityIssue.NO_PERSON -> NO_PERSON
            QualityIssue.OUT_OF_FRAME -> STEP_BACK
            QualityIssue.TOO_FAR -> COME_CLOSER
            QualityIssue.JOINTS_HIDDEN -> SHOW_JOINTS
            QualityIssue.LOW_CONFIDENCE -> LOW_CONFIDENCE
        }

        fun of(fault: Fault): FeedbackCode = valueOf(fault.name)
    }
}

data class FeedbackEvent(
    val id: Long,
    val code: FeedbackCode,
    /** Detection confidence (mean landmark visibility) at the time the message was emitted. */
    val confidence: Float,
    val timestampMs: Long,
)

data class FeedbackConfig(
    /** The same message is not repeated within this delay. */
    val sameCodeCooldownMs: Long = 3_000,
    /** Minimum delay between two different technique messages. */
    val minGapMs: Long = 1_200,
    /** A framing problem must persist this long before being reported (avoids flicker). */
    val qualityPersistMs: Long = 600,
)

/** Throttles and prioritises messages so that the athlete is never flooded with instructions. */
class FeedbackEngine(private val config: FeedbackConfig = FeedbackConfig()) {
    var current: FeedbackEvent? = null
        private set
    var correctionsCount = 0
        private set

    private var nextId = 1L
    private val lastByCode = mutableMapOf<FeedbackCode, Long>()
    private var lastAnyMs = Long.MIN_VALUE / 2
    private var pendingIssue: QualityIssue? = null
    private var pendingSinceMs = 0L

    fun onQuality(issue: QualityIssue?, timestampMs: Long, confidence: Float) {
        if (issue == null) {
            pendingIssue = null
            return
        }
        if (issue != pendingIssue) {
            pendingIssue = issue
            pendingSinceMs = timestampMs
        }
        if (timestampMs - pendingSinceMs >= config.qualityPersistMs) {
            emit(FeedbackCode.of(issue), timestampMs, confidence, ignoreGap = true)
        }
    }

    fun onFault(fault: Fault, timestampMs: Long, confidence: Float) =
        emit(FeedbackCode.of(fault), timestampMs, confidence, ignoreGap = false)

    fun onGoodRep(timestampMs: Long, confidence: Float) =
        emit(FeedbackCode.GOOD_REP, timestampMs, confidence, ignoreGap = false)

    fun reset() {
        current = null
        correctionsCount = 0
        lastByCode.clear()
        lastAnyMs = Long.MIN_VALUE / 2
        pendingIssue = null
    }

    private fun emit(code: FeedbackCode, t: Long, confidence: Float, ignoreGap: Boolean): Boolean {
        val last = lastByCode[code]
        if (last != null && t - last < config.sameCodeCooldownMs) return false
        if (!ignoreGap && t - lastAnyMs < config.minGapMs) return false
        lastByCode[code] = t
        lastAnyMs = t
        current = FeedbackEvent(nextId++, code, confidence, t)
        if (code.kind == FeedbackKind.CORRECTION) correctionsCount++
        return true
    }
}
