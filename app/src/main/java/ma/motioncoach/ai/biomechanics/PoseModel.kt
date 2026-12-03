package ma.motioncoach.ai.biomechanics

/**
 * A single body landmark in normalized image coordinates (0..1), as produced by
 * MediaPipe Pose Landmarker. [visibility] is the model's likelihood that the point is visible.
 */
data class Landmark(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f,
)

/**
 * One analysed camera frame. [imageWidth]/[imageHeight] are needed to compute angles in
 * pixel space (normalized coordinates are anisotropic when the image is not square).
 */
data class PoseFrame(
    val landmarks: List<Landmark>,
    val timestampMs: Long,
    val imageWidth: Int,
    val imageHeight: Int,
) {
    operator fun get(index: Int): Landmark = landmarks[index]
}

/** MediaPipe BlazePose 33-landmark topology indices. */
object PoseIndex {
    const val NOSE = 0
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val LEFT_HEEL = 29
    const val RIGHT_HEEL = 30
    const val LEFT_FOOT_INDEX = 31
    const val RIGHT_FOOT_INDEX = 32
    const val COUNT = 33

    /** Skeleton segments drawn on the overlay. */
    val CONNECTIONS: List<Pair<Int, Int>> = listOf(
        LEFT_SHOULDER to RIGHT_SHOULDER,
        LEFT_SHOULDER to LEFT_ELBOW, LEFT_ELBOW to LEFT_WRIST,
        RIGHT_SHOULDER to RIGHT_ELBOW, RIGHT_ELBOW to RIGHT_WRIST,
        LEFT_SHOULDER to LEFT_HIP, RIGHT_SHOULDER to RIGHT_HIP,
        LEFT_HIP to RIGHT_HIP,
        LEFT_HIP to LEFT_KNEE, LEFT_KNEE to LEFT_ANKLE,
        RIGHT_HIP to RIGHT_KNEE, RIGHT_KNEE to RIGHT_ANKLE,
        LEFT_ANKLE to LEFT_HEEL, LEFT_HEEL to LEFT_FOOT_INDEX, LEFT_ANKLE to LEFT_FOOT_INDEX,
        RIGHT_ANKLE to RIGHT_HEEL, RIGHT_HEEL to RIGHT_FOOT_INDEX, RIGHT_ANKLE to RIGHT_FOOT_INDEX,
    )
}

enum class BodySide { LEFT, RIGHT }

/** Landmark indices of one body side, used for side-view exercises. */
data class SideJoints(
    val shoulder: Int,
    val elbow: Int,
    val wrist: Int,
    val hip: Int,
    val knee: Int,
    val ankle: Int,
) {
    companion object {
        val LEFT = SideJoints(
            PoseIndex.LEFT_SHOULDER, PoseIndex.LEFT_ELBOW, PoseIndex.LEFT_WRIST,
            PoseIndex.LEFT_HIP, PoseIndex.LEFT_KNEE, PoseIndex.LEFT_ANKLE,
        )
        val RIGHT = SideJoints(
            PoseIndex.RIGHT_SHOULDER, PoseIndex.RIGHT_ELBOW, PoseIndex.RIGHT_WRIST,
            PoseIndex.RIGHT_HIP, PoseIndex.RIGHT_KNEE, PoseIndex.RIGHT_ANKLE,
        )

        fun of(side: BodySide) = if (side == BodySide.LEFT) LEFT else RIGHT
    }
}
