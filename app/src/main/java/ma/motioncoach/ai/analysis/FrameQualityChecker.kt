package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.PoseFrame

data class QualityConfig(
    /** Per-landmark visibility below which a joint is considered hidden. */
    val minVisibility: Float = 0.5f,
    /** Mean visibility of required joints below which detection is considered unreliable. */
    val minMeanVisibility: Float = 0.65f,
    /** Required joints must lie inside the image with this normalized margin. */
    val edgeMargin: Float = 0.01f,
    /** Minimum normalized extent (max of width/height span) of the required joints. */
    val minBodyExtent: Float = 0.3f,
)

data class QualityResult(val issue: QualityIssue?, val confidence: Float)

/** Checks framing and detection confidence before any biomechanical rule is applied. */
class FrameQualityChecker(private val config: QualityConfig = QualityConfig()) {

    fun check(frame: PoseFrame?, required: List<Int>): QualityResult {
        if (frame == null || frame.landmarks.isEmpty()) return QualityResult(QualityIssue.NO_PERSON, 0f)
        val points = required.map { frame[it] }
        val confidence = points.map { it.visibility }.average().toFloat()
        val lo = config.edgeMargin
        val hi = 1f - config.edgeMargin
        val outside = points.any { it.x < lo || it.x > hi || it.y < lo || it.y > hi }
        if (outside) return QualityResult(QualityIssue.OUT_OF_FRAME, confidence)
        if (points.any { it.visibility < config.minVisibility }) {
            return QualityResult(QualityIssue.JOINTS_HIDDEN, confidence)
        }
        val spanX = points.maxOf { it.x } - points.minOf { it.x }
        val spanY = points.maxOf { it.y } - points.minOf { it.y }
        if (maxOf(spanX, spanY) < config.minBodyExtent) return QualityResult(QualityIssue.TOO_FAR, confidence)
        if (confidence < config.minMeanVisibility) return QualityResult(QualityIssue.LOW_CONFIDENCE, confidence)
        return QualityResult(null, confidence)
    }
}
