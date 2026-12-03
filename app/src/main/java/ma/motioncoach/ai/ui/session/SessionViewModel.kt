package ma.motioncoach.ai.ui.session

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ma.motioncoach.ai.analysis.AnalysisState
import ma.motioncoach.ai.analysis.ExerciseAnalyzers
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.analysis.SessionSummary
import ma.motioncoach.ai.analysis.UserLevel
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.data.MotionRepository
import ma.motioncoach.ai.data.ProfileEntity
import ma.motioncoach.ai.data.SessionPerformance
import ma.motioncoach.ai.pose.PoseDetection
import ma.motioncoach.ai.pose.PoseModel

data class SessionUiState(
    val analysis: AnalysisState,
    val pose: PoseFrame? = null,
    val countdown: Int = COUNTDOWN_S,
    val elapsedMs: Long = 0,
    val fps: Float = 0f,
    val latencyMs: Float = 0f,
    val delegate: String = "",
    val error: String? = null,
    val saving: Boolean = false,
) {
    val analyzing: Boolean get() = countdown == 0

    companion object { const val COUNTDOWN_S = 5 }
}

/**
 * Owns the analysis of one live session. Pose results arrive on MediaPipe's result thread and are
 * processed there (rule evaluation takes microseconds); the UI only observes [state].
 */
class SessionViewModel(
    private val repo: MotionRepository,
    val exercise: ExerciseType,
) : ViewModel() {

    private var level = UserLevel.BEGINNER
    private var analyzer = ExerciseAnalyzers.create(exercise, level)
    private val _state = MutableStateFlow(SessionUiState(AnalysisState(exercise)))
    val state: StateFlow<SessionUiState> = _state.asStateFlow()

    private val _profile = MutableStateFlow<ProfileEntity?>(null)
    val profile: StateFlow<ProfileEntity?> = _profile.asStateFlow()
    val model: PoseModel get() = if (_profile.value?.useFullModel == true) PoseModel.FULL else PoseModel.LITE

    private var startedAtWall = 0L
    private var startedAtRealtime = 0L
    private var frames = 0
    private var latencySum = 0.0
    private var confidenceSum = 0.0
    private var confidenceFrames = 0
    private var fpsWindowStart = 0L
    private var fpsWindowFrames = 0
    private var timerJob: Job? = null
    private var profileLoaded = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = profileLoaded.asStateFlow()

    init {
        viewModelScope.launch {
            val p = repo.getProfile()
            _profile.value = p
            level = p?.level?.let { UserLevel.valueOf(it) } ?: UserLevel.BEGINNER
            analyzer = ExerciseAnalyzers.create(exercise, level)
            profileLoaded.value = true
            startCountdown()
        }
    }

    private fun startCountdown() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (i in SessionUiState.COUNTDOWN_S downTo 1) {
                _state.update { it.copy(countdown = i) }
                delay(1_000)
            }
            synchronized(this@SessionViewModel) {
                analyzer.reset()
                startedAtWall = System.currentTimeMillis()
                startedAtRealtime = SystemClock.elapsedRealtime()
                frames = 0; latencySum = 0.0; confidenceSum = 0.0; confidenceFrames = 0
            }
            _state.update { it.copy(countdown = 0) }
            while (true) {
                _state.update { it.copy(elapsedMs = SystemClock.elapsedRealtime() - startedAtRealtime) }
                delay(500)
            }
        }
    }

    fun setDelegate(name: String) = _state.update { it.copy(delegate = name) }

    fun onError(message: String) = _state.update { it.copy(error = message) }

    fun onDetection(d: PoseDetection) {
        val now = SystemClock.elapsedRealtime()
        if (fpsWindowStart == 0L) fpsWindowStart = now
        fpsWindowFrames++
        var fps = _state.value.fps
        if (now - fpsWindowStart >= 1_000) {
            fps = fpsWindowFrames * 1000f / (now - fpsWindowStart)
            fpsWindowStart = now
            fpsWindowFrames = 0
        }
        val analysis = synchronized(this) {
            val a = analyzer.process(d.frame, d.frameTimestampMs)
            val latency = (SystemClock.elapsedRealtime() - d.captureRealtimeMs).toFloat()
            if (_state.value.analyzing) {
                frames++
                latencySum += latency
                if (a.quality == null) { confidenceSum += a.confidence; confidenceFrames++ }
            }
            a
        }
        val latency = (SystemClock.elapsedRealtime() - d.captureRealtimeMs).toFloat()
        _state.update {
            it.copy(
                analysis = if (it.analyzing) analysis else analysis.copy(repCount = 0, partialReps = 0, feedback = analysis.feedback),
                pose = d.frame,
                fps = fps,
                latencyMs = if (it.latencyMs == 0f) latency else it.latencyMs * 0.9f + latency * 0.1f,
            )
        }
    }

    /** Saves the session and returns its id (or null if the session never started). */
    fun finish(onSaved: (Long?) -> Unit) {
        if (_state.value.saving) return
        timerJob?.cancel()
        if (!_state.value.analyzing) { onSaved(null); return }
        _state.update { it.copy(saving = true) }
        val (summary, reps, perf) = synchronized(this) {
            val reps = analyzer.reps()
            val st = _state.value.analysis
            Triple(
                SessionSummary.from(
                    reps = reps,
                    partialReps = st.partialReps,
                    durationMs = SystemClock.elapsedRealtime() - startedAtRealtime,
                    correctionsCount = st.correctionsCount,
                    faultCounts = analyzer.faultCounts(),
                ),
                reps,
                SessionPerformance(
                    avgLatencyMs = if (frames > 0) (latencySum / frames).toFloat() else null,
                    avgFps = _state.value.fps.takeIf { it > 0f },
                    avgConfidence = if (confidenceFrames > 0) (confidenceSum / confidenceFrames).toFloat() else null,
                    model = model.name,
                    delegate = _state.value.delegate,
                ),
            )
        }
        viewModelScope.launch {
            val id = repo.saveSession(exercise, level, startedAtWall, summary, reps, perf)
            onSaved(id)
        }
    }
}
