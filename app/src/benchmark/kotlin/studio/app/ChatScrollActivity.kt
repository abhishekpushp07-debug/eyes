package studio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import studio.apps.chat.BenchmarkConversation

/** Isolated from the player graph so the measured list never loads a title or opens a save. */
public class ChatScrollActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BenchmarkConversation() }
    }
}
