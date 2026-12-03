package ma.motioncoach.ai.ui.session

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.PoseIndex
import ma.motioncoach.ai.biomechanics.SideJoints
import ma.motioncoach.ai.ui.theme.Coral
import ma.motioncoach.ai.ui.theme.Mint

/** Joints whose segments are highlighted when a fault is active. */
private fun highlighted(faults: Set<Fault>, side: SideJoints?): Set<Int> {
    if (side == null) return emptySet()
    return faults.flatMap { f ->
        when (f) {
            Fault.SQUAT_DEPTH, Fault.LUNGE_DEPTH -> listOf(side.hip, side.knee, side.ankle)
            Fault.SQUAT_TRUNK_LEAN, Fault.LUNGE_TRUNK_LEAN, Fault.LUNGE_TRUNK_UNSTABLE -> listOf(side.shoulder, side.hip)
            Fault.PUSHUP_DEPTH -> listOf(side.shoulder, side.elbow, side.wrist)
            Fault.PUSHUP_HIPS_SAG, Fault.PUSHUP_HIPS_HIGH -> listOf(side.shoulder, side.hip, side.knee, side.ankle)
            Fault.FAST_DESCENT -> emptyList()
        }
    }.toSet()
}

/**
 * Draws the detected skeleton over the camera preview. Coordinates are mapped with the same
 * FILL_CENTER transform as the PreviewView (scale to cover, then center-crop).
 */
@Composable
fun SkeletonOverlay(
    frame: PoseFrame?,
    faults: Set<Fault>,
    side: SideJoints?,
    minVisibility: Float = 0.5f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val f = frame ?: return@Canvas
        val iw = f.imageWidth.toFloat()
        val ih = f.imageHeight.toFloat()
        val scale = maxOf(size.width / iw, size.height / ih)
        val dx = (size.width - iw * scale) / 2f
        val dy = (size.height - ih * scale) / 2f
        fun p(i: Int) = Offset(f[i].x * iw * scale + dx, f[i].y * ih * scale + dy)
        val hot = highlighted(faults, side)
        PoseIndex.CONNECTIONS.forEach { (a, b) ->
            if (f[a].visibility < minVisibility || f[b].visibility < minVisibility) return@forEach
            val color = if (a in hot && b in hot) Coral else Mint
            drawLine(color, p(a), p(b), strokeWidth = 8f, cap = StrokeCap.Round)
        }
        (11 until PoseIndex.COUNT).forEach { i ->
            if (f[i].visibility < minVisibility) return@forEach
            drawCircle(Color.White, 9f, p(i))
            drawCircle(if (i in hot) Coral else Mint, 6f, p(i))
        }
    }
}
