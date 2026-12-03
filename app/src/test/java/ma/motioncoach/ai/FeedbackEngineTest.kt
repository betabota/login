package ma.motioncoach.ai

import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.analysis.QualityIssue
import ma.motioncoach.ai.feedback.FeedbackCode
import ma.motioncoach.ai.feedback.FeedbackEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedbackEngineTest {
    @Test fun sameMessageIsThrottled() {
        val e = FeedbackEngine()
        e.onFault(Fault.FAST_DESCENT, 0, 1f)
        e.onFault(Fault.FAST_DESCENT, 1000, 1f)
        e.onFault(Fault.FAST_DESCENT, 2000, 1f)
        assertEquals(1, e.correctionsCount)
        e.onFault(Fault.FAST_DESCENT, 3100, 1f)
        assertEquals(2, e.correctionsCount)
    }

    @Test fun differentMessagesRespectMinimumGap() {
        val e = FeedbackEngine()
        e.onFault(Fault.SQUAT_DEPTH, 0, 1f)
        e.onFault(Fault.FAST_DESCENT, 500, 1f)
        assertEquals(FeedbackCode.SQUAT_DEPTH, e.current?.code)
        e.onFault(Fault.FAST_DESCENT, 1300, 1f)
        assertEquals(FeedbackCode.FAST_DESCENT, e.current?.code)
    }

    @Test fun qualityIssueMustPersist() {
        val e = FeedbackEngine()
        e.onQuality(QualityIssue.OUT_OF_FRAME, 0, 0.5f)
        e.onQuality(QualityIssue.OUT_OF_FRAME, 300, 0.5f)
        assertNull(e.current)
        e.onQuality(QualityIssue.OUT_OF_FRAME, 700, 0.5f)
        assertEquals(FeedbackCode.STEP_BACK, e.current?.code)
        assertEquals(0, e.correctionsCount) // framing messages are not technique corrections
    }

    @Test fun flickeringIssueIsNotReported() {
        val e = FeedbackEngine()
        for (t in 0L..2000L step 100) e.onQuality(if ((t / 100) % 2 == 0L) QualityIssue.TOO_FAR else null, t, 0.5f)
        assertNull(e.current)
    }
}
