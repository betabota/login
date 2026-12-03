package ma.motioncoach.ai.biomechanics

/**
 * Picks the body side facing the camera (highest landmark visibility) for side-view analysis.
 * A hysteresis margin prevents flickering between sides when visibilities are similar.
 */
class SideSelector(private val switchMargin: Float = 0.15f) {
    var current: BodySide = BodySide.LEFT
        private set
    private var initialized = false

    fun select(frame: PoseFrame, joints: (SideJoints) -> List<Int>): BodySide {
        val left = meanVisibility(frame, joints(SideJoints.LEFT))
        val right = meanVisibility(frame, joints(SideJoints.RIGHT))
        if (!initialized) {
            current = if (right > left) BodySide.RIGHT else BodySide.LEFT
            initialized = true
        } else if (current == BodySide.LEFT && right > left + switchMargin) {
            current = BodySide.RIGHT
        } else if (current == BodySide.RIGHT && left > right + switchMargin) {
            current = BodySide.LEFT
        }
        return current
    }

    fun reset() { initialized = false; current = BodySide.LEFT }

    companion object {
        fun meanVisibility(frame: PoseFrame, indices: List<Int>): Float =
            if (indices.isEmpty()) 0f else indices.map { frame[it].visibility }.average().toFloat()
    }
}
