package ma.motioncoach.ai.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

/**
 * CameraX analyzer converting frames to upright bitmaps for the pose detector.
 * Frames are throttled to [maxFps] and skipped while the detector is busy; with
 * STRATEGY_KEEP_ONLY_LATEST stale frames are dropped by CameraX.
 */
class FrameAnalyzer(
    private val isFrontCamera: Boolean,
    private val maxFps: Int = 30,
    /** When true the frame is skipped before any conversion work (detector still busy). */
    private val isBusy: () -> Boolean = { false },
    private val onFrame: (bitmap: Bitmap, timestampMs: Long, captureRealtimeMs: Long) -> Unit,
) : ImageAnalysis.Analyzer {

    private var lastFrameMs = 0L

    override fun analyze(image: ImageProxy) {
        image.use { proxy ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameMs < 1000L / maxFps || isBusy()) return
            lastFrameMs = now
            val src = proxy.toBitmap()
            val matrix = Matrix().apply {
                postRotate(proxy.imageInfo.rotationDegrees.toFloat())
                if (isFrontCamera) postScale(-1f, 1f)
            }
            val upright = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            onFrame(upright, now, now)
        }
    }
}
