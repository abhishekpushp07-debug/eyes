package studio.surfaces.timeline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.story.Way
import studio.script.model.story.clashes
import studio.script.model.story.gaps
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme

/** Benchmark only: the three hundred things on six threads of BigNightTest, without a title and without a save. */
public class TimelineBenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme {
                val view = remember { NightView(crowd()) }
                nightBoard(
                    view,
                    Modifier
                        .fillMaxSize()
                        .background(Studio.colors.surface0)
                        .semantics { testTagsAsResourceId = true }
                        .testTag("timeline_night"),
                )
            }
        }
    }
}

private fun crowd(): Night {
    val evening = StoryInstant(StoryDate(YEAR, ONE, ONE), StoryClock(SIX))
    val facts =
        List(THINGS) {
            LaneFact(
                source = Target.Text("n$it"),
                lane = LaneId("lane${it % LANES}"),
                shown = evening + (it * EVERY % EVENING).toLong(),
                lasts = if (it % STAYS == NONE) STAYS else NONE,
                place = PlaceId(places[it % places.size]),
            )
        }
    val printed = facts.indices.map { it % PRINTS == NONE }
    return Night(
        facts
            .map { it.lane }
            .distinct()
            .map { NightLane(it, it.value) }
            .toImmutableList(),
        facts
            .mapIndexed { index, fact ->
                NightNote("n$index", "n$index", fact.place?.value, CLOCK.takeIf { printed[index] })
            }.toImmutableList(),
        persistentListOf(NightDial(CLOCK, "Gate book", FAST)),
        CrowdReading(facts, printed),
        NightSentences(Words.of("en")),
    )
}

private class CrowdReading(
    private val given: List<LaneFact>,
    private val printed: List<Boolean>,
) : NightReading {
    override fun facts(turned: Set<String>) =
        if (CLOCK in turned) given.mapIndexed { at, it -> if (printed[at]) it.copy(offset = FAST) else it } else given

    override fun silences(turned: Set<String>) = facts(turned).gaps(SHORTEST)

    override fun doubles(turned: Set<String>) = facts(turned).clashes(roads)
}

private const val NONE = 0
private const val ONE = 1
private const val THINGS = 300
private const val LANES = 6
private const val EVERY = 7
private const val STAYS = 9
private const val PRINTS = 4
private const val FAST = -7
private const val SHORTEST = 5
private const val YEAR = 2028

/** Six in the evening, and eight hours from there. */
private const val SIX = 1_080
private const val EVENING = 480
private const val CLOCK = "book"
private const val LONG = 20
private const val SHORT = 15
private val places = listOf("gate", "pier", "hall")
private val roads =
    listOf(Way(PlaceId("gate"), PlaceId("pier"), LONG), Way(PlaceId("pier"), PlaceId("hall"), SHORT))
