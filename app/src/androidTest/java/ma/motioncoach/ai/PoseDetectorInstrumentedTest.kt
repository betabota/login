package ma.motioncoach.ai

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ma.motioncoach.ai.analysis.LungeAnalyzer
import ma.motioncoach.ai.analysis.Metric
import ma.motioncoach.ai.biomechanics.Geometry
import ma.motioncoach.ai.biomechanics.PoseIndex
import ma.motioncoach.ai.pose.PoseDetection
import ma.motioncoach.ai.pose.PoseDetector
import ma.motioncoach.ai.pose.PoseModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs the real MediaPipe pipeline (bundled model, CPU delegate) on a still image of a person in a
 * lunge-like stance (warrior pose, side view), then feeds the landmarks to the lunge analyzer.
 */
@RunWith(AndroidJUnit4::class)
class PoseDetectorInstrumentedTest {
    private val testContext = InstrumentationRegistry.getInstrumentation().context
    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext

    private fun detect(model: PoseModel, frames: Int = 5): List<PoseDetection> {
        val bitmap = testContext.assets.open("pose.jpg").use { BitmapFactory.decodeStream(it) }
        val results = mutableListOf<PoseDetection>()
        val initError = AtomicReference<String?>(null)
        val detector = PoseDetector(appContext, model, useGpu = false,
            onResult = { synchronized(results) { results += it } }, onError = { msg -> initError.set(msg) })
        detector.setup()
        assertNull("PoseDetector error: ${initError.get()}", initError.get())
        repeat(frames) { i ->
            val latch = CountDownLatch(1)
            val before = synchronized(results) { results.size }
            detector.detectAsync(bitmap, (i + 1) * 100L, SystemClock.elapsedRealtime())
            val deadline = SystemClock.elapsedRealtime() + 10_000
            while (synchronized(results) { results.size } == before && SystemClock.elapsedRealtime() < deadline) latch.await(20, TimeUnit.MILLISECONDS)
        }
        detector.close()
        return results
    }

    @Test fun detectsPersonAndComputesPlausibleAngles() {
        val results = detect(PoseModel.LITE)
        assertTrue("no result delivered", results.isNotEmpty())
        val frame = results.last().frame
        assertNotNull("no person detected", frame)
        frame!!
        assertEquals(PoseIndex.COUNT, frame.landmarks.size)
        assertEquals(1000, frame.imageWidth)

        val l = frame.landmarks
        val leftKnee = Geometry.jointAngle(l[PoseIndex.LEFT_HIP], l[PoseIndex.LEFT_KNEE], l[PoseIndex.LEFT_ANKLE], frame.imageWidth, frame.imageHeight)
        val rightKnee = Geometry.jointAngle(l[PoseIndex.RIGHT_HIP], l[PoseIndex.RIGHT_KNEE], l[PoseIndex.RIGHT_ANKLE], frame.imageWidth, frame.imageHeight)
        val front = minOf(leftKnee, rightKnee)
        val back = maxOf(leftKnee, rightKnee)
        Log.i(TAG, "knees: left=$leftKnee right=$rightKnee inference=${results.map { it.inferenceMs }}")
        // Visual inspection of the image: one knee clearly flexed (~90-130°), the other almost straight.
        assertTrue("front knee $front", front in 70f..140f)
        assertTrue("back knee $back", back > 150f)

        val state = LungeAnalyzer().process(frame, 0)
        assertNotNull(state.metrics[Metric.FRONT_KNEE_ANGLE])
        assertEquals(front, state.metrics[Metric.FRONT_KNEE_ANGLE]!!, 1f)
    }

    @Test fun fullModelAlsoDetects() {
        val results = detect(PoseModel.FULL, frames = 3)
        assertNotNull(results.lastOrNull()?.frame)
        Log.i(TAG, "full model inference=${results.map { it.inferenceMs }}")
    }

    @Test fun noPersonDeliversEmptyResultPromptly() {
        val bitmap = android.graphics.Bitmap.createBitmap(480, 640, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.rgb(120, 160, 90)) }
        val times = mutableListOf<Long>()
        val results = mutableListOf<PoseDetection>()
        val detector = PoseDetector(appContext, PoseModel.LITE, useGpu = false,
            onResult = { synchronized(results) { results += it } }, onError = {})
        detector.setup()
        repeat(5) { i ->
            val start = SystemClock.elapsedRealtime()
            val before = synchronized(results) { results.size }
            detector.detectAsync(bitmap, (i + 1) * 100L, start)
            while (synchronized(results) { results.size } == before && SystemClock.elapsedRealtime() - start < 15_000) SystemClock.sleep(10)
            times += SystemClock.elapsedRealtime() - start
        }
        detector.close()
        Log.i(TAG, "no-person result times=$times delivered=${results.size}")
        assertEquals(5, results.size)
        assertTrue(results.all { it.frame == null })
    }

    companion object { private const val TAG = "PoseDetectorTest" }
}
