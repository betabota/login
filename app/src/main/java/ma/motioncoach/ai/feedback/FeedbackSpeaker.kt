package ma.motioncoach.ai.feedback

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Optional audio feedback using the on-device Android text-to-speech engine. */
class FeedbackSpeaker(context: Context, locale: Locale = Locale.FRENCH) {
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) ready = true
    }.also { it.language = locale }

    fun speak(text: String) {
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text.hashCode().toString())
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
