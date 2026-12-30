package studio.ui.phone.examine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Recap
import studio.engine.phone.examination
import studio.engine.phone.on
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Device
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram
import studio.ui.phone.OpeningSlot
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A phone with five minutes: a conversation takes three, the first picture one, the second one the last. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Story minutes and clock steps are written where they are read.
internal class ExaminedHostTest {
    private val spare = PhoneId("spare")
    private val pictures = listOf("one", "two", "three").map { Target.File(AssetId(it)) }
    private val day = StoryDate(2024, 2, 10)
    private val frames = ViewFrames()
    private var page by mutableStateOf<Target?>(null)
    private var drawn by mutableIntStateOf(0)
    private var start by mutableIntStateOf(0)
    private var sleep: (Long) -> Unit = {}

    private val program =
        NoticeProgram(
            listOf(
                Op.Enter(group),
                Op.Say(sender, Body.Text("Yours for an hour"), at(530)),
                Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "spare", "holder" to player.value)), at(540)),
                Op.Enter(chat),
                Op.Say(sender, Body.Text("The shelf is empty"), at(541)),
                Op.Ask(0),
            ),
            follow = false,
        )
    private val title =
        program.title.copy(
            files =
                FileDirectory(
                    listOf(FileFolder("papers", "Papers")),
                    pictures.map { file ->
                        val details = FileDetails("papers", "Page ${file.id.value}", day)
                        FileDef(file.id, details, FileContent.Image(file.id), FileVisibility.Always)
                    },
                ),
            tables =
                PhonesTable(
                    listOf(
                        Device(PhoneId("own"), player, listOf(group.id)),
                        Device(
                            spare,
                            sender,
                            listOf(chat.id),
                            names =
                                mapOf(sender to "Me"),
                        ),
                    ),
                ).let { mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(it)) },
        )
    private val exam = Exam(spare, 5, note = "Item 4", custodian = sender)
    private val episode =
        program.episode
            .run {
                val end = mapOf("choice.5" to JsonObject(mapOf("onTimeout" to JsonPrimitive(0))))
                EpisodePack(header, ops, interactions, direction = end)
            }.withTables(
                mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("own"), player))),
                mapOf(
                    ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(exam))),
                ),
            )

    private fun at(minute: Int) = StoryInstant(StoryDate(2024, 2, 10), StoryClock(minute))

    @Test
    fun `one page is one look however often it is drawn, and the last page may be read to its end`() =
        play { view, step ->
            val session = this

            fun left() = session.examination(session.state.value, title)?.left
            assertEquals(2, left(), "The conversation took three")
            page = pictures[0]
            repeat(10) {
                drawn++
                step(16)
            }
            assertEquals(1, left())
            assertTrue(view.says("1 min bacha"))
            assertTrue(view.says("Zimma: ${title.cast.contacts.single { it.id == sender }.name}"))
            page = pictures[1]
            step(100)
            assertEquals(0, left())
            step(60_000)
            assertTrue(view.says("Page two") && view.says("Time khatam"), "Nobody loses the line he reads")
            assertNotNull(state.value.interaction, "The story has heard nothing")
            page = pictures[2]
            step(100)
            assertFalse(view.says("Page three"), "Nothing new opens")
            assertNull(state.value.interaction, "The story knows that the time is over")
            assertNull(left(), "The phone is gone")
        }

    @Test
    fun `whoever turns away has a moment to see why the phone goes`() =
        play { view, step ->
            page = pictures[0]
            step(100)
            page = pictures[1]
            step(100)
            page = null
            step(500)
            assertTrue(view.says("Time khatam"))
            assertNotNull(state.value.interaction, "The story has heard nothing")
            step(2_000)
            assertNull(state.value.interaction, "The story knows that the time is over")
            assertFalse(view.says("Time khatam"))
        }

    @Test
    fun `an app that starts again after the time is over opens the page that was read and nothing new`() {
        play { view, step ->
            spend(step)
            start++
            step(60_000)
            assertTrue(view.says("Page two"), "Nobody loses the line he reads")
            assertNotNull(state.value.interaction, "The story has heard nothing")
        }
        // The new page is there in the first frame, or a finger is quicker than the strip.
        listOf(0L, 500L).forEach { finger ->
            play { view, step ->
                spend(step)
                page = pictures[2].takeIf { finger == 0L }
                start++
                step(finger)
                page = pictures[2]
                step(100)
                assertFalse(view.says("Page three"), "Nothing new opens after $finger ms")
                assertNull(state.value.interaction, "The story knows that the time is over")
            }
        }
    }

    /** The recap of a night lies over the whole phone, and what is under it is not drawn. He has not turned away from it. */
    @Test
    fun `a night away does not cost him the page he was reading`() =
        play { view, step ->
            spend(step)
            intent(Intent.Pause)
            step(100)
            sleep(Recap.RETURN_AFTER_MS + 1_000)
            intent(Intent.Resume)
            step(100)
            assertNotNull(state.value.director.recap, "The day begins with what he has seen before")
            page = null
            step(60_000)
            assertNotNull(state.value.interaction, "The story has heard nothing")
            intent(Intent.DismissRecap(state.value.playback))
            page = pictures[1]
            step(60_000)
            assertTrue(view.says("Page two"), "It lies there as he left it")
            page = null
            step(5_000)
            assertNull(state.value.interaction, "Now he has turned away")
        }

    /** Somebody rings him up in the moment that shows why the phone goes. It is his again when he comes back. */
    @Test
    fun `whoever is called away in that moment still sees why the phone goes`() =
        play { view, step ->
            spend(step)
            page = null
            step(500)
            intent(Intent.Pause)
            step(60_000)
            intent(Intent.Resume)
            step(500)
            assertTrue(view.says("Time khatam"))
            assertNotNull(state.value.interaction, "The story has heard nothing")
            step(2_000)
            assertNull(state.value.interaction, "The story knows that the time is over")
        }

    /** The phone took the app away over night. First he sees what was before, and the strange phone lies under it. */
    @Test
    fun `an app that was ended over night keeps the page he was reading`() =
        OpeningSlot(title, episode).use { slot ->
            val evening = slot.open()
            evening.takesTheSpare(slot.timer::advanceUntilIdle)
            evening.intent(Intent.Focus(null))
            for (thing in listOf(Target.Thread(chat.id)) + pictures.take(2)) {
                evening.intent(Intent.Look(evening.state.value.playback, thing))
            }
            slot.timer.advanceUntilIdle()
            assertEquals(0, evening.examination(evening.state.value, title)?.left)
            evening.intent(Intent.Pause)
            slot.timer.advanceUntilIdle()
            slot.flush(evening)
            slot.release(evening)
            slot.timer.setEpochMs(slot.timer.clock.epochMs() + Recap.RETURN_AFTER_MS + 1_000)
            page = null
            slot.open().shown(slot.timer::advanceUntilIdle) { view, step ->
                assertNotNull(state.value.restoredRecap, "The day begins with what he has seen before")
                step(60_000)
                assertNotNull(state.value.interaction, "The story has heard nothing")
                intent(Intent.DismissRecap(state.value.playback))
                page = pictures[1]
                step(100)
                step(60_000)
                assertTrue(view.says("Page two"), "It lies there as he left it")
                page = null
                step(5_000)
                assertNull(state.value.interaction, "Now he has turned away")
            }
        }

    private fun spend(step: (Long) -> Unit) =
        pictures.take(2).forEach {
            page = it
            step(100)
        }

    private fun ComposeView.says(words: String): Boolean =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { words in it.text } == true
        }

    /** The conversation is left for the pictures, as a finger would do it. */
    private fun play(walk: TitleSession.(ComposeView, (Long) -> Unit) -> Unit) =
        program.session(episode, title).use { time ->
            sleep = time::advance
            page = null
            time.director.takesTheSpare(time::advanceUntilIdle)
            time.director.shown(time::advanceUntilIdle, walk)
        }

    private fun TitleSession.takesTheSpare(idle: () -> Unit) {
        // His own phone first, then the one that is handed to him.
        repeat(2) {
            intent(Intent.Unlock())
            idle()
        }
        intent(Intent.Focus(chat))
        idle()
        assertNotNull(examination(state.value, title))
    }

    private fun TitleSession.shown(
        idle: () -> Unit,
        walk: TitleSession.(ComposeView, (Long) -> Unit) -> Unit,
    ) = frames.mount { view ->
        val session = this
        view.setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                    key(start) {
                        examinedPhone(session, title.on(spare), cast = title.cast) {
                            val shown = page
                            Text("$drawn")
                            if (shown != null && mayShow(shown)) Text("Page ${(shown as Target.File).id.value}")
                        }
                    }
                }
            }
        }
        val step = { millis: Long ->
            frames.advance(millis)
            idle()
            frames.advance(32)
            (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        step(100)
        intent(Intent.Focus(null))
        step(100)
        walk(view, step)
    }
}
