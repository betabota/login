package ma.motioncoach.ai.ui.session

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.Metric
import ma.motioncoach.ai.biomechanics.SideJoints
import ma.motioncoach.ai.camera.FrameAnalyzer
import ma.motioncoach.ai.feedback.FeedbackCode
import ma.motioncoach.ai.feedback.FeedbackKind
import ma.motioncoach.ai.feedback.FeedbackSpeaker
import ma.motioncoach.ai.pose.PoseDetector
import ma.motioncoach.ai.ui.formatDuration
import ma.motioncoach.ai.ui.instruction
import ma.motioncoach.ai.ui.label
import ma.motioncoach.ai.ui.problem
import ma.motioncoach.ai.ui.theme.Amber
import ma.motioncoach.ai.ui.theme.Coral
import ma.motioncoach.ai.ui.theme.Mint

private val Scrim = Color(0xCC0E1116)

@Composable
fun SessionScreen(vm: SessionViewModel, onFinished: (Long?) -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }
    BackHandler { vm.finish(onFinished) }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.session_permission_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.session_permission_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.session_permission_grant)) }
        }
        return
    }
    val ready by vm.ready.collectAsStateWithLifecycle()
    if (!ready) return
    LiveSession(vm, onFinished)
}

@Composable
private fun LiveSession(vm: SessionViewModel, onFinished: (Long?) -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var front by remember { mutableStateOf(true) }
    var voice by remember { mutableStateOf(profile?.voiceFeedback == true) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val detector = remember {
        PoseDetector(
            context = context,
            model = vm.model,
            useGpu = profile?.useGpu == true,
            onResult = vm::onDetection,
            onError = vm::onError,
        )
    }
    DisposableEffect(detector) {
        detector.setup()
        vm.setDelegate(detector.activeDelegate.name)
        onDispose { detector.close() }
    }
    val analyzer = remember(front) {
        FrameAnalyzer(isFrontCamera = front, isBusy = { detector.isBusy }) { bmp, ts, capture -> detector.detectAsync(bmp, ts, capture) }
    }

    val speaker = remember { FeedbackSpeaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    val a = state.analysis
    val fb = a.feedback
    var visibleFeedbackId by remember { mutableLongStateOf(-1L) }
    val fbText = fb?.code?.instruction()
    LaunchedEffect(fb?.id) {
        if (fb == null) return@LaunchedEffect
        visibleFeedbackId = fb.id
        if (voice && fbText != null && state.analyzing) speaker.speak(fbText)
        delay(2_500)
        if (visibleFeedbackId == fb.id) visibleFeedbackId = -1L
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreview(useFrontCamera = front, analyzer = analyzer, modifier = Modifier.fillMaxSize())
        SkeletonOverlay(
            frame = state.pose,
            faults = a.activeFaults,
            side = a.side?.let { SideJoints.of(it) },
            modifier = Modifier.fillMaxSize(),
        )

        // Top bar: reps, phase, timer, confidence
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)
                .background(Scrim, RoundedCornerShape(20.dp)).padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.session_reps), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(a.repCount.toString(), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Mint)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatDuration(state.elapsedMs), style = MaterialTheme.typography.titleLarge)
                    Text(a.phase.label(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (a.partialReps > 0) {
                        Text(stringResource(R.string.session_partial, a.partialReps), color = Amber,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val conf = a.confidence.coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { conf },
                    modifier = Modifier.weight(1f).height(6.dp),
                    color = if (conf >= 0.75f) Mint else if (conf >= 0.6f) Amber else Coral,
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.session_confidence, (conf * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
            }
            if (a.metrics.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    a.metrics.filterKeys { it != Metric.HIP_LINE_OFFSET && it != Metric.THIGH_FROM_HORIZONTAL }
                        .entries.take(4).forEach { (m, v) ->
                            Text("${m.label()} ${if (v.isNaN()) "—" else "%.0f°".format(v)}", style = MaterialTheme.typography.bodyMedium)
                        }
                }
            }
            Text(
                stringResource(R.string.session_perf, state.fps, state.latencyMs, state.delegate),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.error?.let { Text(stringResource(R.string.session_error, it), color = Coral) }
        }

        if (!state.analyzing) {
            Text(
                stringResource(R.string.session_get_ready, state.countdown),
                Modifier.align(Alignment.Center).background(Scrim, RoundedCornerShape(16.dp)).padding(20.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        // Bottom: feedback panel + controls
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val showFb = fb != null && (visibleFeedbackId == fb.id || (a.quality != null && fb.code.kind == FeedbackKind.QUALITY))
            AnimatedVisibility(visible = showFb, enter = fadeIn(), exit = fadeOut()) {
                if (fb != null) FeedbackPanel(fb.code, fb.confidence)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = { front = !front },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Scrim),
                    modifier = Modifier.size(54.dp),
                ) { Icon(Icons.Filled.Cameraswitch, stringResource(R.string.session_switch_camera)) }
                IconButton(
                    onClick = { voice = !voice },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Scrim),
                    modifier = Modifier.size(54.dp),
                ) { Icon(if (voice) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, stringResource(R.string.session_voice)) }
                Button(
                    onClick = { vm.finish(onFinished) },
                    enabled = !state.saving,
                    colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(54.dp),
                ) {
                    Icon(Icons.Filled.Stop, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.session_finish))
                }
            }
        }
    }
}

@Composable
private fun FeedbackPanel(code: FeedbackCode, confidence: Float) {
    val color = when (code.kind) {
        FeedbackKind.QUALITY -> Amber
        FeedbackKind.CORRECTION -> Coral
        FeedbackKind.POSITIVE -> Mint
    }
    Row(
        Modifier.fillMaxWidth().background(Scrim, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (code.kind == FeedbackKind.POSITIVE) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            null, tint = color, modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(code.problem(), color = color, style = MaterialTheme.typography.bodyMedium)
            Text(code.instruction(), style = MaterialTheme.typography.titleLarge)
        }
        if (code.kind != FeedbackKind.QUALITY) {
            Text(stringResource(R.string.session_confidence, (confidence * 100).toInt()),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
