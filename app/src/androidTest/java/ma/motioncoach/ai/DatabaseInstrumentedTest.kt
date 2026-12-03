package ma.motioncoach.ai

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.analysis.SquatAnalyzer
import ma.motioncoach.ai.analysis.SessionSummary
import ma.motioncoach.ai.data.AppDatabase
import ma.motioncoach.ai.data.MotionRepository
import ma.motioncoach.ai.data.SessionPerformance
import ma.motioncoach.ai.analysis.UserLevel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseInstrumentedTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: MotionRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
        repo = MotionRepository(db)
    }

    @After fun tearDown() = db.close()


    private fun summary(reps: Int): Pair<SessionSummary, List<ma.motioncoach.ai.analysis.RepRecord>> {
        val a = SquatAnalyzer()
        SyntheticPose.trajectory(reps, 175f, 90f, 1500, 900).forEach { (t, k) ->
            val r = ((175f - k) / 85f).coerceIn(0f, 1f)
            a.process(SyntheticPose.squat(k, 5f + 25f * r, 5f + 25f * r, t), t)
        }
        return SessionSummary.from(a.reps(), 0, 30_000, 0, a.faultCounts()) to a.reps()
    }

    private val perf = SessionPerformance(42f, 25f, 0.9f, "LITE", "CPU")

    @Test fun saveCompareExportAndDelete() = runBlocking {
        val (s1, r1) = summary(3)
        val (s2, r2) = summary(5)
        val id1 = repo.saveSession(ExerciseType.SQUAT, UserLevel.BEGINNER, 1_000, s1, r1, perf)
        val id2 = repo.saveSession(ExerciseType.SQUAT, UserLevel.BEGINNER, 2_000, s2, r2, perf)

        val second = repo.session(id2)!!
        assertEquals(5, second.reps)
        assertEquals(5, repo.reps(id2).size)
        assertEquals(id1, repo.previous(second)!!.id)
        assertNull(repo.previous(repo.session(id1)!!))

        val csv = repo.exportCsv(id2).lines()
        assertEquals(6, csv.size)
        assertTrue(csv[0].startsWith("session_id,exercise"))

        repo.deleteSession(id1)
        assertEquals(listOf(id2), repo.allSessions.first().map { it.id })
        assertTrue(repo.reps(id1).isEmpty()) // reps cascade-deleted
        repo.deleteAllData()
        assertTrue(repo.allSessions.first().isEmpty())
    }
}
