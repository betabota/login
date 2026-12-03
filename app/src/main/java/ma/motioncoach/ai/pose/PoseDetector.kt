package ma.motioncoach.ai.pose

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import ma.motioncoach.ai.biomechanics.Landmark
import ma.motioncoach.ai.biomechanics.PoseFrame

enum class PoseModel(val assetName: String) {
    LITE("pose_landmarker_lite.task"),
    FULL("pose_landmarker_full.task"),
}

/** Result of one inference, with timings used for latency measurement. */
data class PoseDetection(
    /** Null when no person is detected. */
    val frame: PoseFrame?,
    val frameTimestampMs: Long,
    /** Elapsed realtime when the frame entered the pipeline. */
    val captureRealtimeMs: Long,
    val inferenceMs: Long,
)

/**
 * Wraps MediaPipe Pose Landmarker in LIVE_STREAM mode. Inference runs on MediaPipe's own thread
 * and results are delivered asynchronously, so the UI thread is never blocked.
 * Only one frame is in flight at a time: frames arriving while the detector is busy are dropped,
 * so latency never accumulates on slow devices.
 */
class PoseDetector(
    private val context: Context,
    private val model: PoseModel = PoseModel.LITE,
    private val useGpu: Boolean = true,
    private val onResult: (PoseDetection) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var landmarker: PoseLandmarker? = null
    private val pending = java.util.concurrent.ConcurrentHashMap<Long, Pair<Long, Long>>()
    private var lastTimestamp = -1L
    private val inFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    /** True while a frame is being processed; callers can skip preparing new frames. */
    val isBusy: Boolean get() = inFlight.get()
    var activeDelegate: Delegate = Delegate.CPU
        private set

    fun setup() {
        landmarker = try {
            create(if (useGpu) Delegate.GPU else Delegate.CPU)
        } catch (e: Throwable) {
            Log.w(TAG, "GPU delegate unavailable, falling back to CPU", e)
            try {
                create(Delegate.CPU)
            } catch (e2: Throwable) {
                Log.e(TAG, "PoseLandmarker init failed", e2)
                onError("${e2::class.java.simpleName}: ${e2.message}")
                null
            }
        }
    }

    private fun create(delegate: Delegate): PoseLandmarker {
        val base = BaseOptions.builder()
            .setModelAssetPath(model.assetName)
            .setDelegate(delegate)
            .build()
        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumPoses(1)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinPosePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setResultListener(::handleResult)
            .setErrorListener { e ->
                inFlight.set(false)
                onError(e.message ?: "MediaPipe error")
            }
            .build()
        return PoseLandmarker.createFromOptions(context, options).also { activeDelegate = delegate }
    }

    /** [bitmap] must already be upright (rotated) and mirrored if it comes from the front camera. */
    fun detectAsync(bitmap: Bitmap, frameTimestampMs: Long, captureRealtimeMs: Long) {
        val lm = landmarker ?: return
        if (frameTimestampMs <= lastTimestamp) return // MediaPipe requires increasing timestamps
        if (!inFlight.compareAndSet(false, true)) return
        lastTimestamp = frameTimestampMs
        pending[frameTimestampMs] = captureRealtimeMs to SystemClock.elapsedRealtime()
        try {
            lm.detectAsync(BitmapImageBuilder(bitmap).build(), frameTimestampMs)
        } catch (e: Throwable) {
            inFlight.set(false)
            pending.remove(frameTimestampMs)
            onError("${e::class.java.simpleName}: ${e.message}")
        }
    }

    private fun handleResult(result: PoseLandmarkerResult, input: com.google.mediapipe.framework.image.MPImage) {
        val ts = result.timestampMs()
        val (capture, submitted) = pending.remove(ts) ?: (SystemClock.elapsedRealtime() to SystemClock.elapsedRealtime())
        if (pending.size > 32) pending.keys.filter { it < ts }.forEach { pending.remove(it) }
        val pose = result.landmarks().firstOrNull()
        val frame = pose?.let { lms ->
            PoseFrame(
                landmarks = lms.map { Landmark(it.x(), it.y(), it.z(), it.visibility().orElse(0f)) },
                timestampMs = ts,
                imageWidth = input.width,
                imageHeight = input.height,
            )
        }
        inFlight.set(false)
        onResult(PoseDetection(frame, ts, capture, SystemClock.elapsedRealtime() - submitted))
    }

    fun close() {
        landmarker?.close()
        landmarker = null
        pending.clear()
    }

    companion object {
        private const val TAG = "PoseDetector"
    }
}
