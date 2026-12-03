package ma.motioncoach.ai.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val level: String,
    val voiceFeedback: Boolean = false,
    val useGpu: Boolean = false,
    val useFullModel: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sessions", indices = [Index("exercise"), Index("startedAt")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exercise: String,
    val level: String,
    val startedAt: Long,
    val durationMs: Long,
    val reps: Int,
    val partialReps: Int,
    val correctionsCount: Int,
    val avgMinAngle: Float?,
    val bestMinAngle: Float?,
    val avgDescentMs: Long?,
    val avgRepDurationMs: Long?,
    /** Experimental heuristic, see SessionSummary.techniqueScore. */
    val techniqueScore: Int?,
    /** Encoded as "FAULT=count;FAULT=count". */
    val faultCounts: String,
    val avgLatencyMs: Float?,
    val avgFps: Float?,
    val avgConfidence: Float?,
    val model: String,
    val delegate: String,
)

@Entity(
    tableName = "reps",
    foreignKeys = [ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("sessionId")],
)
data class RepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val repIndex: Int,
    val minAngle: Float,
    val descentMs: Long,
    val ascentMs: Long,
    val maxTrunkLean: Float?,
    val faults: String,
)

object FaultCodec {
    fun encode(counts: Map<String, Int>): String = counts.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun decode(s: String): Map<String, Int> = s.split(";").filter { it.contains("=") }.associate {
        val (k, v) = it.split("=")
        k to (v.toIntOrNull() ?: 0)
    }
}
