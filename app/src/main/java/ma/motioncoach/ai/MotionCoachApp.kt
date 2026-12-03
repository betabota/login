package ma.motioncoach.ai

import android.app.Application
import ma.motioncoach.ai.data.AppDatabase
import ma.motioncoach.ai.data.MotionRepository

class MotionCoachApp : Application() {
    lateinit var repository: MotionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = MotionRepository(AppDatabase.build(this))
    }
}
