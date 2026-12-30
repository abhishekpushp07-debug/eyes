package studio.app.book3

import androidx.activity.ComponentDialog
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.labels
import studio.app.openTool
import studio.app.tapAt
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmTable
import studio.script.model.story.HeardLine
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The film that Brae sends, in the conversation it was sent in, before anybody has asked about it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FilmChatApp::class, qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Frames of one film and bytes of memory.
internal class FilmChatTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aTouchOnItsPictureRunsTheFilmAndBackIsTheSameLine() =
        frames.filmEvening {
            val line = arrives()
            touched()
            window()
            wait("a film that runs") { shows(PAUSE) && !shows(STILLS) }
            wait("what is heard, in words") { shows(HEARD) }
            val left = stops()
            assertTrue(left > HEARD_AT, "$left")
            back()
            assertEquals(line, row())
            touched()
            repeat(3) {
                settle(10)
                assertEquals(left, stands(), "it does not stand where he left it")
            }
            assertTrue(shows(HEARD))
        }

    /** The question's page and the conversation's know the same place. */
    @Test
    fun theQuestionFindsItWhereTheConversationLeftIt() =
        frames.filmEvening {
            arrives()
            touched()
            wait("what is heard, in words") { shows(HEARD) }
            val left = stops()
            back()
            openTool()
            assertTrue(shows("When has the man with the hat left?"))
            assertEquals(left, stands())
        }

    @Test
    fun aPhoneThatWasEndedComesBackToTheFilmAtItsPlace() =
        frames.filmEvening {
            arrives()
            touched()
            wait("what is heard, in words") { shows(HEARD) }
            val left = stops()
            disturb(Disturbance.RECREATE) {
                wait("the film again") { page() != null && shows(PLAY) }
                assertEquals(left, stands())
            }
            back()
            row()
        }

    /** Nothing runs by itself, and with one that ran when the phone was ended neither. */
    @Test
    fun aFilmThatRanWhenThePhoneWasEndedStands() =
        frames.filmEvening {
            arrives()
            touched()
            wait("what is heard, in words") { shows(HEARD) }
            disturb(Disturbance.RECREATE) {
                wait("the film again") { page() != null && shows(PLAY) }
                val left = stands()
                assertTrue(left > HEARD_AT, "$left")
                settle(30)
                assertEquals(left, stands())
            }
        }

    @Test
    fun withoutADecoderItIsItsStillsAndItsWords() =
        frames.filmEvening(bytes = 1_000_000_000) {
            arrives()
            touched()
            wait("a word about the stills") { shows(STILLS) }
            wait("what is heard, in words") { shows(HEARD) }
            picture("street-strip-like") { checkNotNull(null as Rect?) }
        }

    /** The row with its picture and its length. Its place on the screen. */
    private fun SlicePlayer.arrives(): Rect {
        reachDecision()
        settle()
        assertEquals("When has the man with the hat left?", state.interaction?.prompt)
        val line = row()
        picture("street-poster") { line.copy(bottom = line.top + line.width * SHAPE) }
        assertNull(page())
        return line
    }

    private fun SlicePlayer.row(): Rect {
        wait("the film in the conversation") { all(ROW).size == 1 }
        val node = all(ROW).single()
        assertTrue(node.labels().any { "0:10" in it }, "${node.labels()}")
        return node.boundsInWindow
    }

    private fun SlicePlayer.touched() {
        activity.tapAt(row().center, "the film") { settle() }
        wait("its page") { page() != null && strips().size == 1 }
    }

    private fun SlicePlayer.stops(): Int {
        press("stop", named(PAUSE))
        return stands()
    }

    private fun SlicePlayer.stands(): Int {
        wait("a film that stands") { strips().single().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null }
        return strips()
            .single()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current
            .toInt()
    }

    private fun SlicePlayer.strips() = nodes().filter { SemanticsActions.SetProgress in it.config }

    private fun page() = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }

    private fun SlicePlayer.back() {
        assertIs<ComponentDialog>(page()).onBackPressedDispatcher.onBackPressed()
        wait("the conversation") { page() == null }
        settle()
        assertFalse(shows(HEARD))
    }

    private companion object {
        const val ROW = "Video 0:10"
        const val SHAPE = 9f / 16
        const val PLAY = "Play"
        const val PAUSE = "Pause"
    }
}

/** The film of the title has nothing to hear, so here an engine is heard while the van crosses. */
internal class FilmChatApp : FilmApp() {
    override fun source(): PackSource = HeardPacks(super.source())
}

private class HeardPacks(
    private val packs: PackSource,
) : PackSource by packs {
    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
        packs.episode(key).map { pack ->
            val table = FilmTable.TABLE.of(pack)?.takeIf { key.title == TitleId("p54") } ?: return@map pack
            val line = HeardLine(HEARD_AT, HEARD_AT + HEARD_AT, HEARD)
            val films = table.films.map { film -> film.copy(words = film.words.copy(heard = listOf(line))) }
            pack.copy(direction = pack.direction + ("films" to FilmTable.TABLE.encode(table.copy(films = films))))
        }
}

private const val HEARD = "An engine comes closer"
private const val HEARD_AT = 20
