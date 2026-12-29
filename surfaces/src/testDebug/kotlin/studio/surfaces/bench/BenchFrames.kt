package studio.surfaces.bench

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Every picture of the bench by its name, so that the reference and a quick look on a desk draw the same thing. */
@Suppress("MagicNumber")
internal val benchFrames: Map<String, @Composable () -> Unit> =
    mapOf(
        "strip" to { stripFrame(BenchFixture.TONE, Hands()) },
        "strip-voice-half" to { stripFrame(BenchFixture.TONE, Hands(voice = 50f)) },
        "strip-voice-gone" to { stripFrame(BenchFixture.TONE, Hands(voice = 0f)) },
        "strip-first-instant" to { stripFrame(0L, Hands()) },
        "strip-last-instant" to { stripFrame(BenchFixture.bench.lengthMs, Hands()) },
    )

@Composable
@Suppress("MagicNumber")
private fun stripFrame(
    placeMs: Long,
    hands: Hands,
) {
    val scene = benchScene()
    val reel = remember { Reel(placeMs) }
    Column {
        strip(scene, reel, { hands }, Modifier.fillMaxWidth().height(200.dp))
        stripMap(scene, reel, { hands })
    }
}
