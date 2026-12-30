package studio.apps.social.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.RunningPhone
import studio.apps.social.SocialHost
import studio.apps.social.ann
import studio.apps.social.at
import studio.apps.social.beam
import studio.apps.social.ben
import studio.apps.social.booth
import studio.apps.social.evening
import studio.apps.social.lineAt
import studio.apps.social.me
import studio.apps.social.onScreen
import studio.apps.social.played
import studio.apps.social.press
import studio.apps.social.said
import studio.apps.social.say
import studio.apps.social.spokenIn
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.StreamState
import studio.engine.social.Social
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class StreamPageTest {
    private var room by mutableStateOf(RoomSamples.live.copy(said = RoomSamples.said.take(3).toPersistentList()))

    @Test
    fun whatIsWrittenKeepsItsOrderAndOnlyTheNewestIsAnnounced() =
        page {
            assertEquals(listOf("louder", "who is behind you", "turn the lamp"), order())
            assertEquals("In the room. " + spoken(2), announced().last())
            room = room.copy(said = RoomSamples.said)
            advance(64)
            assertEquals(listOf("louder", "who is behind you", "turn the lamp", "I know that ring"), order())
            assertEquals(listOf(RoomSamples.beats[1], "In the room. " + spoken(3)), announced())
        }

    @Test
    fun thePlaceOfThePictureTellsItsNewestBeatAndThenItsEnd() =
        page {
            assertEquals(RoomSamples.beats[1], announced().first())
            room = room.copy(state = RoomState.Ended("23:40"))
            advance(64)
            assertEquals("Ann ended this at 23:40. It was not saved.", announced().first())
            assertFalse(said().any { "watching" in it }, "nobody watches what is over")
            assertEquals(3, order().size, "what was written stays to be read")
        }

    /** The words are longer than the screen, and he has not gone up to read. */
    @Test
    fun aNewLineComesIntoSightByItself() {
        val many = List(20) { RoomSamples.said[0].copy(id = "early $it") }
        room = room.copy(said = many.toPersistentList())
        page {
            room = room.copy(said = (many + RoomSamples.said[3]).toPersistentList())
            advance(64)
            assertEquals("I know that ring", order().last())
        }
    }

    /** Every state of the evening is drawn, and none shows a beat that the story has not told yet. */
    @Test
    fun anEmptyRoomIsThereUntilItIsOver() {
        room = RoomSamples.live.copy(said = persistentListOf())
        page {
            assertTrue("In the room" in announced())
            room = room.copy(state = RoomState.Ended("23:40"))
            advance(64)
            assertFalse("In the room" in announced())
        }
    }

    @Test
    fun noBeatIsShownBeforeItsTime() =
        played(evening, beam, Pace.NORMAL) {
            time.director.intent(Intent.Focus(OpContext.InApp(beam)))
            val steps = mutableSetOf<Int>()
            repeat(ROUNDS) {
                time.advance(STEP)
                screen.advance(STEP)
                val told = beats()
                assertEquals(told, BEATS.filter { it in screen.said() })
                steps += told.size
            }
            assertEquals(setOf(0, 1, 2), steps)
        }

    @Test
    fun theRoomRunsInTheMountedAppUntilItsEnd() =
        played(evening, beam) {
            turnTo(OpContext.InApp(beam))
            assertTrue(sees("Ann ended this at 23:40. It was not saved."), "${screen.said()}")
            assertTrue(sees("Ben, 23:31. louder"))
            assertFalse(sees("Later") || sees("watching"))
            screen.press("Ben, 23:31. louder")
            settle()
            touch("Keep")
            assertTrue(sees("louder. Kept"), "${screen.said()}")
        }

    /** Ten minutes after its end the room is empty while he stands in it. Not even a link to one of its lines opens it again. */
    @Test
    fun noWayLeadsBackIn() =
        played(evening, beam) {
            turnTo(OpContext.InApp(beam))
            touch("Post")
            assertTrue(sees("Nobody is live."), "${screen.said()}")
            assertFalse(sees("louder") || sees("Much later"))
            follow(booth, 3)
            assertTrue(sees("Nobody is live.") && !sees("louder"))
        }

    private fun RunningPhone.beats(): List<String> =
        (Social.room(frame, beam).state as? StreamState.Live)?.caption.orEmpty().toList()

    private fun page(check: SocialHost.() -> Unit) =
        onScreen({ StudioTheme { spokenIn(ENGLISH) { StreamPage(room, {}) } } }) {
            advance(64)
            check()
        }

    private fun SocialHost.announced(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    /** From top to bottom, without the heading that tells the newest once more. */
    private fun SocialHost.order(): List<String> {
        val rows = nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == null }
        return rows
            .sortedBy { it.boundsInRoot.top }
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            .mapNotNull { row -> WRITTEN.find { it in row } }
    }

    private fun spoken(n: Int) = with(RoomSamples.said[n]) { "${by.from.name}, ${by.minute}. $words" }

    private companion object {
        const val ROUNDS = 400
        const val STEP = 64L
        val WRITTEN = listOf("louder", "who is behind you", "turn the lamp", "I know that ring")
        val BEATS = listOf("Ann holds up a key", "It is wet")

        fun notice(
            text: String,
            minute: Int,
        ) = Op.Sys(SysEvent("app.notice", mapOf("app" to "Beam", "text" to text)), at(23, minute))

        val evening =
            evening(
                Op.Enter(OpContext.InThread(booth)),
                notice("Ann is live · 61 watching", 30),
                say(ben, "louder", 23, 31),
                Op.Narrate(BEATS, at(23, 32)),
                notice("It has ended", 40),
                say(ann, "Later", 23, 42),
                say(me, "Mine", 23, 43),
                say(ann, "Much later", 23, 55),
                say(me, "Held", 23, 56),
                Op.Lock("Night", true),
                streams =
                    StreamTable(
                        listOf(
                            StreamDef(
                                beam,
                                lineAt(1),
                                listOf(lineAt(3)),
                                end = lineAt(4),
                                counts = listOf(StreamCount(lineAt(1), viewers = 61)),
                            ),
                        ),
                    ),
            )
    }
}
