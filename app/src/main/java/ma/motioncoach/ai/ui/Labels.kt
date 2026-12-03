package ma.motioncoach.ai.ui

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.analysis.Metric
import ma.motioncoach.ai.analysis.Phase
import ma.motioncoach.ai.analysis.UserLevel
import ma.motioncoach.ai.feedback.FeedbackCode

/** Static content of an exercise sheet; all texts are resources so they can be translated. */
data class ExerciseInfo(
    val type: ExerciseType,
    @StringRes val name: Int,
    @StringRes val description: Int,
    @StringRes val muscles: Int,
    @StringRes val startPosition: Int,
    @ArrayRes val cues: Int,
    @ArrayRes val errors: Int,
    @StringRes val camera: Int,
    val icon: ImageVector,
)

object ExerciseCatalog {
    val all = listOf(
        ExerciseInfo(
            ExerciseType.SQUAT, R.string.ex_SQUAT, R.string.squat_desc, R.string.squat_muscles,
            R.string.squat_start, R.array.squat_cues, R.array.squat_errors, R.string.squat_camera,
            Icons.Filled.AccessibilityNew,
        ),
        ExerciseInfo(
            ExerciseType.PUSH_UP, R.string.ex_PUSH_UP, R.string.pushup_desc, R.string.pushup_muscles,
            R.string.pushup_start, R.array.pushup_cues, R.array.pushup_errors, R.string.pushup_camera,
            Icons.Filled.FitnessCenter,
        ),
        ExerciseInfo(
            ExerciseType.LUNGE, R.string.ex_LUNGE, R.string.lunge_desc, R.string.lunge_muscles,
            R.string.lunge_start, R.array.lunge_cues, R.array.lunge_errors, R.string.lunge_camera,
            Icons.Filled.DirectionsWalk,
        ),
    )

    fun of(type: ExerciseType) = all.first { it.type == type }
}

/** Resolves a string resource by name, e.g. "fb_SQUAT_DEPTH"; keeps enum -> resource mapping in one place. */
@Composable
fun stringByName(name: String): String {
    val context = LocalContext.current
    val id = context.resources.getIdentifier(name, "string", context.packageName)
    return if (id != 0) context.getString(id) else name
}

@Composable fun FeedbackCode.instruction() = stringByName("fb_$name")
@Composable fun FeedbackCode.problem() = stringByName("fb_${name}_problem")
@Composable fun Fault.problem() = FeedbackCode.of(this).problem()
@Composable fun Phase.label() = stringByName("phase_$name")
@Composable fun Metric.label() = stringByName("metric_$name")
@Composable fun UserLevel.label() = stringByName("level_$name")
@Composable fun ExerciseType.label() = stringByName("ex_$name")

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
