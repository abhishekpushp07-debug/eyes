package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import studio.ui.kit.Studio

/** Two hours a player could know, and the bench with them. Only one of them belongs to the tone. */
@Suppress("MagicNumber")
internal val knownHours =
    persistentListOf(
        SoundHour(
            "siren",
            "Factory siren, on the notice",
            StoryClock(16 * 60 + 20),
            Target.Message(ThreadId("board"), "siren"),
        ),
        SoundHour("lamps", "Street lamps go on", StoryClock(18 * 60 + 5), Target.Message(ThreadId("board"), "lamps")),
    )

@Suppress("MagicNumber")
internal val hourFrames: Map<String, @Composable () -> Unit> =
    mapOf(
        "hours-slips" to { hoursFrame(null) },
        "hours-laid" to { hoursFrame(SoundClock(knownHours.first(), 9_000L)) },
        "hours-slid-on" to { hoursFrame(SoundClock(knownHours.first(), 9_000L), placeMs = 11_000L) },
    )

@Composable
@Suppress("MagicNumber")
private fun hoursFrame(
    set: SoundClock?,
    placeMs: Long = BenchFixture.TONE,
) {
    val scene = benchScene()
    val reel = remember { Reel(placeMs) }
    var clock by remember { mutableStateOf(set) }
    val hands = Hands(voice = 0f)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            strip(scene, reel, { hands }, Modifier.fillMaxSize())
            laidHour(clock, reel, scene.lengthMs, Modifier.fillMaxSize())
        }
        stripMap(scene, reel, { hands })
        hourAxis(clock, scene.lengthMs)
        hourRail(knownHours, clock, { clock = clock.pressed(it, reel.placeMs) }, Modifier.padding(top = 8.dp))
        faders(LayerKind.entries.toPersistentList(), { hands }, {}, Modifier.padding(Studio.dimens.space16, 8.dp))
    }
}
