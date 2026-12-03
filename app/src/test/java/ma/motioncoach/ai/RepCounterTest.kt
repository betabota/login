package ma.motioncoach.ai

import ma.motioncoach.ai.analysis.Phase
import ma.motioncoach.ai.analysis.RepCounter
import ma.motioncoach.ai.analysis.RepCounterConfig
import ma.motioncoach.ai.analysis.RepEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class RepCounterTest {
    private val cfg = RepCounterConfig(extendedAngle = 160f, startDescentAngle = 150f, minRepAngle = 130f)

    private fun run(traj: List<Pair<Long, Float>>, counter: RepCounter = RepCounter(cfg)): Pair<RepCounter, List<RepEvent>> {
        val events = traj.mapNotNull { (t, a) -> counter.update(a, t) }
        return counter to events
    }

    @Test fun countsCleanReps() {
        val (c, events) = run(SyntheticPose.trajectory(10, 175f, 90f, 1200, 900))
        assertEquals(10, c.count)
        assertEquals(10, events.filterIsInstance<RepEvent.Completed>().size)
        assertEquals(10, events.filterIsInstance<RepEvent.BottomReached>().size)
    }

    @Test fun noDoubleCountWithNoise() {
        val rnd = Random(42)
        val noisy = SyntheticPose.trajectory(8, 172f, 95f, 1200, 900).map { (t, a) -> t to a + rnd.nextFloat() * 8f - 4f }
        val (c, _) = run(noisy)
        assertEquals(8, c.count)
    }

    @Test fun jitterAroundTopIsIgnored() {
        val traj = (0 until 300).map { i -> i * 33L to 158f + (i % 7) * 1.5f }
        val (c, _) = run(traj)
        assertEquals(0, c.count)
        assertEquals(0, c.partials)
    }

    @Test fun shallowMovementsArePartial() {
        val (c, events) = run(SyntheticPose.trajectory(4, 175f, 140f, 1000, 800))
        assertEquals(0, c.count)
        assertEquals(4, c.partials)
        assertEquals(4, events.filterIsInstance<RepEvent.Partial>().size)
    }

    @Test fun doesNotCountFromInitialCrouch() {
        // Starts at the bottom: the first ascent must not be counted.
        val traj = listOf(0L to 90f, 500L to 120f, 1000L to 170f) + SyntheticPose.trajectory(2, 170f, 90f, 1000, 800).map { (t, a) -> t + 1100 to a }
        val (c, _) = run(traj)
        assertEquals(2, c.count)
    }

    @Test fun measuresDescentAndAscentDuration() {
        val (_, events) = run(SyntheticPose.trajectory(1, 175f, 90f, 1500, 1000))
        val rep = events.filterIsInstance<RepEvent.Completed>().single()
        assertEquals(90f, rep.minAngle, 1f)
        // Descent is measured from crossing 150° to the minimum, so it is shorter than the full 1500 ms.
        assert(rep.descentMs in 900..1500) { "descent=${rep.descentMs}" }
        assert(rep.ascentMs in 500..1000) { "ascent=${rep.ascentMs}" }
    }

    @Test fun tooFastIsRejected() {
        val traj = listOf(0L to 175f, 50L to 140f, 100L to 100f, 150L to 140f, 200L to 175f)
        val (c, _) = run(traj)
        assertEquals(0, c.count)
        assertEquals(1, c.partials)
    }

    @Test fun abortResetsToIdle() {
        val c = RepCounter(cfg)
        c.update(175f, 0); c.update(120f, 500)
        assertEquals(Phase.DESCENT, c.phase)
        c.abort()
        assertEquals(Phase.IDLE, c.phase)
        c.update(170f, 3000)
        assertEquals(Phase.TOP, c.phase)
        assertEquals(0, c.count)
    }
}
