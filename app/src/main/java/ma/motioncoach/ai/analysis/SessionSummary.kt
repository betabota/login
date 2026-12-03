package ma.motioncoach.ai.analysis

/** Aggregates repetitions into objective session measures and one experimental heuristic score. */
data class SessionSummary(
    val reps: Int,
    val partialReps: Int,
    val durationMs: Long,
    val correctionsCount: Int,
    val avgMinPrimaryAngle: Float?,
    val bestMinPrimaryAngle: Float?,
    val avgDescentMs: Long?,
    val avgRepDurationMs: Long?,
    val faultCounts: Map<Fault, Int>,
    /** Experimental: % of counted reps with no detected fault. Not a validated measure. */
    val techniqueScore: Int?,
) {
    companion object {
        fun from(
            reps: List<RepRecord>,
            partialReps: Int,
            durationMs: Long,
            correctionsCount: Int,
            faultCounts: Map<Fault, Int>,
        ): SessionSummary = SessionSummary(
            reps = reps.size,
            partialReps = partialReps,
            durationMs = durationMs,
            correctionsCount = correctionsCount,
            avgMinPrimaryAngle = reps.takeIf { it.isNotEmpty() }?.map { it.minPrimaryAngle }?.average()?.toFloat(),
            bestMinPrimaryAngle = reps.minOfOrNull { it.minPrimaryAngle },
            avgDescentMs = reps.takeIf { it.isNotEmpty() }?.map { it.descentMs }?.average()?.toLong(),
            avgRepDurationMs = reps.takeIf { it.isNotEmpty() }?.map { it.durationMs }?.average()?.toLong(),
            faultCounts = faultCounts,
            techniqueScore = reps.takeIf { it.isNotEmpty() }?.let { r -> r.count { it.faults.isEmpty() } * 100 / r.size },
        )
    }
}
