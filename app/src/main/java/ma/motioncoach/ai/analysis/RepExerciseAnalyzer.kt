package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.EmaFilter
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.SideJoints
import ma.motioncoach.ai.biomechanics.SideSelector
import ma.motioncoach.ai.feedback.FeedbackEngine

/** Extremes of every metric observed during the current repetition. */
class RepAccumulator {
    val min = mutableMapOf<Metric, Float>()
    val max = mutableMapOf<Metric, Float>()

    fun add(metrics: Map<Metric, Float>) {
        metrics.forEach { (k, v) ->
            if (v.isNaN()) return@forEach
            min[k] = minOf(min[k] ?: v, v)
            max[k] = maxOf(max[k] ?: v, v)
        }
    }

    fun range(metric: Metric): Float {
        val lo = min[metric] ?: return 0f
        val hi = max[metric] ?: return 0f
        return hi - lo
    }

    fun clear() { min.clear(); max.clear() }
}

/**
 * Shared pipeline for repetition-based exercises:
 * framing/confidence check -> side selection -> metric computation + smoothing ->
 * repetition state machine -> exercise-specific rules -> throttled feedback.
 */
abstract class RepExerciseAnalyzer(
    final override val type: ExerciseType,
    repConfig: RepCounterConfig,
    qualityConfig: QualityConfig = QualityConfig(),
    private val faultPersistenceFrames: Int = 3,
    private val smoothingAlpha: Float = 0.5f,
    private val trackingLossResetMs: Long = 2_000,
) : ExerciseAnalyzer {

    protected abstract val primaryMetric: Metric

    /** Landmarks that must be visible for the analysis to run, for the selected side. */
    protected abstract fun requiredLandmarks(side: SideJoints): List<Int>

    protected abstract fun computeMetrics(frame: PoseFrame, side: SideJoints): Map<Metric, Float>

    /** Gate preventing reps from being counted outside the exercise posture. */
    protected open fun isInStartPosition(metrics: Map<Metric, Float>): Boolean = true

    /** Faults evaluated on every frame of a repetition (must persist [faultPersistenceFrames]). */
    protected open fun frameFaults(metrics: Map<Metric, Float>): Set<Fault> = emptySet()

    /** Faults evaluated when the bottom of the movement is detected. */
    protected open fun bottomFaults(minPrimary: Float, descentMs: Long): Set<Fault> = emptySet()

    /** Faults evaluated on the completed repetition. */
    protected open fun repFaults(acc: RepAccumulator): Set<Fault> = emptySet()

    /** Fault reported when a movement does not reach the counting threshold. */
    protected open val partialRepFault: Fault? = null

    private val counter = RepCounter(repConfig)
    private val sideSelector = SideSelector()
    private val quality = FrameQualityChecker(qualityConfig)
    private val feedback = FeedbackEngine()
    private val filters = mutableMapOf<Metric, EmaFilter>()
    private val reps = mutableListOf<RepRecord>()
    private val faultCounts = mutableMapOf<Fault, Int>()
    private val accumulator = RepAccumulator()
    private val currentFaults = mutableSetOf<Fault>()
    private val faultStreak = mutableMapOf<Fault, Int>()
    private var lastValidMs: Long? = null
    private var state = AnalysisState(type)

    override fun process(frame: PoseFrame?, timestampMs: Long): AnalysisState {
        val side = frame?.let { f -> sideSelector.select(f) { requiredLandmarks(it) } }
        val joints = side?.let { SideJoints.of(it) }
        val q = quality.check(frame, joints?.let { requiredLandmarks(it) } ?: emptyList())
        feedback.onQuality(q.issue, timestampMs, q.confidence)

        if (q.issue != null || frame == null || joints == null) {
            val lastValid = lastValidMs
            if (lastValid != null && timestampMs - lastValid > trackingLossResetMs) {
                counter.abort()
                filters.values.forEach { it.reset() }
                accumulator.clear()
                currentFaults.clear()
            }
            state = state.copy(
                phase = counter.phase,
                side = side,
                metrics = emptyMap(),
                quality = q.issue,
                confidence = q.confidence,
                activeFaults = emptySet(),
                feedback = feedback.current,
                correctionsCount = feedback.correctionsCount,
            )
            return state
        }
        lastValidMs = timestampMs

        val metrics = computeMetrics(frame, joints).mapValues { (k, v) ->
            filters.getOrPut(k) { EmaFilter(smoothingAlpha) }.update(v)
        }
        val primary = metrics[primaryMetric] ?: Float.NaN
        val canCount = counter.phase == Phase.DESCENT || counter.phase == Phase.ASCENT || isInStartPosition(metrics)
        val event = if (canCount) counter.update(primary, timestampMs) else null
        var lastRep = state.lastRep

        when (event) {
            is RepEvent.Started -> {
                accumulator.clear()
                currentFaults.clear()
                faultStreak.clear()
            }
            is RepEvent.BottomReached -> bottomFaults(event.minAngle, event.descentMs).forEach {
                raise(it, timestampMs, q.confidence)
            }
            is RepEvent.Completed -> {
                accumulator.add(metrics)
                repFaults(accumulator).forEach { raise(it, timestampMs, q.confidence) }
                val record = RepRecord(
                    index = reps.size + 1,
                    startMs = event.startMs,
                    minPrimaryAngle = event.minAngle,
                    descentMs = event.descentMs,
                    ascentMs = event.ascentMs,
                    metricMin = accumulator.min.toMap(),
                    metricMax = accumulator.max.toMap(),
                    faults = currentFaults.toSet(),
                )
                reps += record
                record.faults.forEach { faultCounts[it] = (faultCounts[it] ?: 0) + 1 }
                if (record.faults.isEmpty()) feedback.onGoodRep(timestampMs, q.confidence)
                lastRep = record
            }
            is RepEvent.Partial -> partialRepFault?.let { feedback.onFault(it, timestampMs, q.confidence) }
            null -> Unit
        }

        if (counter.phase == Phase.DESCENT || counter.phase == Phase.ASCENT) {
            accumulator.add(metrics)
            val detected = frameFaults(metrics)
            Fault.entries.forEach { f ->
                faultStreak[f] = if (f in detected) (faultStreak[f] ?: 0) + 1 else 0
                if ((faultStreak[f] ?: 0) >= faultPersistenceFrames) raise(f, timestampMs, q.confidence)
            }
        }

        state = AnalysisState(
            exercise = type,
            repCount = counter.count,
            partialReps = counter.partials,
            phase = counter.phase,
            side = side,
            metrics = metrics,
            quality = null,
            confidence = q.confidence,
            activeFaults = if (counter.phase == Phase.TOP) emptySet() else currentFaults.toSet(),
            feedback = feedback.current,
            correctionsCount = feedback.correctionsCount,
            lastRep = lastRep,
        )
        return state
    }

    private fun raise(fault: Fault, timestampMs: Long, confidence: Float) {
        currentFaults += fault
        feedback.onFault(fault, timestampMs, confidence)
    }

    override fun reps(): List<RepRecord> = reps.toList()

    override fun faultCounts(): Map<Fault, Int> = faultCounts.toMap()

    override fun reset() {
        counter.reset()
        sideSelector.reset()
        feedback.reset()
        filters.clear()
        reps.clear()
        faultCounts.clear()
        accumulator.clear()
        currentFaults.clear()
        faultStreak.clear()
        lastValidMs = null
        state = AnalysisState(type)
    }
}
