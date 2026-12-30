package studio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import studio.apps.social.BenchmarkFeed

/** Isolated from the player graph, as [ChatScrollActivity] is. */
public class FeedScrollActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BenchmarkFeed() }
    }
}
