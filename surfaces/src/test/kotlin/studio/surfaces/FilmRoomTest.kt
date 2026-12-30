package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.InteractionView
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.surfaces.film.FilmPlugin
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/**
 * The rule for a page with a question (decision 167): what leads on keeps its place, and the words scroll. The smallest
 * phone, the largest letters, and a question twice as long as the longest of our practice titles.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Sizes of the smallest phone.
internal class FilmRoomTest {
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)

    private object Nothing : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text("a list")
    }

    private object Quiet : SurfaceHost<Target> {
        override fun submit(target: Target) = Unit

        override fun choose(optionIndex: Int) = Unit

        override fun dismiss() = Unit
    }

    private fun page(
        ask: String,
        right: Target,
        play: FilmPhone.() -> Unit,
    ) {
        val question = Asked(ask, LONG, OptionDef("There", result = ChoiceResult.RIGHT, targets = listOf(right)))
        AskedTitle.session(FilmTable(listOf(Yard.film, Yard.second)), listOf(question)).use { time ->
            val plugin = FilmPlugin(time.director, engine, Nothing) { null }
            var asked by mutableStateOf<InteractionView?>(time.director.state.value.interaction)
            filmPhone(2f, high = ROOM, content = {
                asked?.let { plugin.Surface(SurfaceRequest(plugin.kind, it), Quiet) }
            }) {
                play()
                asked = null
            }
        }
    }

    private fun FilmPhone.everythingIsInReach(least: Int) {
        val hands = nodes().filter { it.clickable || SemanticsActions.SetProgress in it.config || it.said in HELD }
        for (one in hands) {
            val place = one.boundsInRoot
            val whole = place.top >= 0 && place.bottom <= ROOM && place.right <= 360 && place.height >= 48
            assertTrue("${one.said} ${one.label} $place", whole)
        }
        val below = hands.filter { it.said !in PICTURE }.sortedBy { it.boundsInRoot.top }
        for ((one, next) in below.zipWithNext()) {
            val apart = one.boundsInRoot.intersect(next.boundsInRoot).run { width <= 0 || height <= 0 }
            assertTrue("${one.said} ${one.boundsInRoot} lies on ${next.said} ${next.boundsInRoot}", apart)
        }
        val picture = nodes().first { it.said in PICTURE }.boundsInRoot.height
        assertTrue("the picture has $picture left", picture >= least)
        assertTrue("the question cannot be read to its end", nodes(false).any { it.holdsTheQuestion() })
    }

    /** It is whole, or the place it stands in can be moved. */
    private fun SemanticsNode.holdsTheQuestion(): Boolean {
        if (label != LONG) return false
        val moves = generateSequence(this) { it.parent }.any { SemanticsActions.ScrollBy in it.config }
        return moves || size.height <= boundsInRoot.height + 1
    }

    @Test
    fun aMoment() = page("film(yard)", Moment(Yard.film.id, 70, 10)) { everythingIsInReach(90) }

    @Test
    fun aStretch() = page("film(yard)", Stretch(Yard.film.id, 70, 90)) { everythingIsInReach(60) }

    @Test
    fun twoTakes() = page("film(yard,yard-two)", Moment(Yard.film.id, 70, 10)) { everythingIsInReach(60) }

    @Test
    fun aFilmThatCannotBeRead() =
        page("film(yard)", Moment(Yard.film.id, 70, 10)) {
            (engine.at(ClipRole.MAIN) as FakePlayback).fail("NO_FILE")
            turn(5)
            everythingIsInReach(60)
        }

    private companion object {
        /** What the smallest phone, 568 high, leaves to a tool. */
        const val ROOM = 520

        /** The longest in our practice titles has 73 letters. */
        const val LONG =
            "Did one and the same person write the note that lay on the counter this morning and the other note, " +
                "the one without a name that was under the door?"
        val PICTURE = setOf("Play", "Pause")
        val HELD = setOf("This moment", "This is my answer")
    }
}
