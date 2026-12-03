package ma.motioncoach.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ma.motioncoach.ai.ui.AppNavigation
import ma.motioncoach.ai.ui.theme.MotionCoachTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MotionCoachTheme { AppNavigation() } }
    }
}
