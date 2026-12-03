package ma.motioncoach.ai.data

import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.analysis.Metric
import ma.motioncoach.ai.analysis.RepRecord
import ma.motioncoach.ai.analysis.SessionSummary
import ma.motioncoach.ai.analysis.UserLevel

/** Performance measures recorded during a live session. */
data class SessionPerformance(
    val avgLatencyMs: Float?,
    val avgFps: Float?,
    val avgConfidence: Float?,
    val model: String,
    val delegate: String,
)

class MotionRepository(private val db: AppDatabase) {
    private val sessions = db.sessionDao()
    private val profiles = db.profileDao()

    val profile = profiles.observe()
    val allSessions = sessions.observeAll()
    fun recentSessions(limit: Int = 5) = sessions.observeRecent(limit)

    suspend fun saveProfile(profile: ProfileEntity) = profiles.upsert(profile)
    suspend fun getProfile() = profiles.get()

    suspend fun saveSession(
        exercise: ExerciseType,
        level: UserLevel,
        startedAt: Long,
        summary: SessionSummary,
        reps: List<RepRecord>,
        performance: SessionPerformance,
    ): Long {
        val entity = SessionEntity(
            exercise = exercise.name,
            level = level.name,
            startedAt = startedAt,
            durationMs = summary.durationMs,
            reps = summary.reps,
            partialReps = summary.partialReps,
            correctionsCount = summary.correctionsCount,
            avgMinAngle = summary.avgMinPrimaryAngle,
            bestMinAngle = summary.bestMinPrimaryAngle,
            avgDescentMs = summary.avgDescentMs,
            avgRepDurationMs = summary.avgRepDurationMs,
            techniqueScore = summary.techniqueScore,
            faultCounts = FaultCodec.encode(summary.faultCounts.mapKeys { it.key.name }),
            avgLatencyMs = performance.avgLatencyMs,
            avgFps = performance.avgFps,
            avgConfidence = performance.avgConfidence,
            model = performance.model,
            delegate = performance.delegate,
        )
        val repEntities = reps.map {
            RepEntity(
                sessionId = 0,
                repIndex = it.index,
                minAngle = it.minPrimaryAngle,
                descentMs = it.descentMs,
                ascentMs = it.ascentMs,
                maxTrunkLean = it.metricMax[Metric.TRUNK_LEAN],
                faults = it.faults.joinToString(",") { f -> f.name },
            )
        }
        return sessions.insertWithReps(entity, repEntities)
    }

    suspend fun session(id: Long) = sessions.get(id)
    suspend fun reps(sessionId: Long) = sessions.reps(sessionId)
    suspend fun previous(session: SessionEntity) = sessions.previous(session.exercise, session.startedAt)
    suspend fun deleteSession(id: Long) = sessions.delete(id)

    suspend fun deleteAllData() {
        sessions.deleteAll()
        profiles.deleteAll()
    }

    /** CSV export of a session's repetitions, for the validation protocol. */
    suspend fun exportCsv(sessionId: Long): String {
        val s = sessions.get(sessionId) ?: return ""
        val header = "session_id,exercise,level,started_at,rep_index,min_angle_deg,descent_ms,ascent_ms,max_trunk_lean_deg,faults"
        val rows = sessions.reps(sessionId).map {
            listOf(
                s.id, s.exercise, s.level, s.startedAt, it.repIndex, "%.1f".format(java.util.Locale.US, it.minAngle),
                it.descentMs, it.ascentMs, it.maxTrunkLean?.let { v -> "%.1f".format(java.util.Locale.US, v) } ?: "",
                it.faults.replace(",", "|"),
            ).joinToString(",")
        }
        return (listOf(header) + rows).joinToString("\n")
    }
}
