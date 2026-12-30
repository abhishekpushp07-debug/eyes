package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.PictureFacts
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.media.PictureAnswers
import studio.ui.phone.media.SheetLine
import studio.ui.phone.media.rememberPictureAnswers
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a picture may answer, while the story is busy for a moment. A new set of answers throws an open question away. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Pages, questions and moments are counted.
internal class PictureAnswersTest {
    private val picture = AssetId("gate")
    private val seen = mutableListOf<PictureAnswers>()
    private val line = SheetLine(PictureFacts.Field.entries.last(), "File", "1")
    private var misses = 0

    @Test
    fun whileTheStoryIsBusyThePictureKeepsItsAnswers() =
        asked { run ->
            busy(run) {}
            assertEquals(1, seen.distinct().size)
        }

    /** A line that nobody asked for. Nobody tells him that his yes was lost, so it is not lost. */
    @Test
    fun aYesInAMomentWhenTheStoryDoesNotWaitCountsWhenItDoes() =
        asked { run ->
            val yes = checkNotNull(seen.last().sheet(picture).press(line))
            busy(run) {
                assertTrue(yes())
                settleShell()
                assertEquals(0, misses)
            }
            assertEquals(1, misses)
        }

    /** The question stays open beside a conversation. While a line is told there, the story takes no answer. */
    @Test
    fun whileALineIsToldThePictureKeepsItsAnswersAndAYesWaits() {
        val talk = listOf(player, sender, player).map { Op.Say(it, Body.Text("Look")) }
        asked(listOf(Op.Enter(chat), Op.Ask(0)) + talk, Resolution.OPTIONAL) { run ->
            val yes = checkNotNull(seen.last().sheet(picture).press(line))
            run.director.intent(Intent.Focus(chat))
            run.advanceUntilIdle()
            run.director.intent(Intent.Play(Input.Send))
            run.advance(1L)
            assertNull(run.director.state.value.interaction, "Somebody is typing")
            assertTrue(
                run.director.state.value
                    .stillAsks(0),
            )
            settleShell()
            assertEquals(1, seen.distinct().size)
            assertTrue(yes())
            assertEquals(0, misses)
            run.advanceUntilIdle()
            settleShell()
            assertEquals(1, misses)
        }
    }

    private fun ComposeView.busy(
        run: VirtualDirector<TitleSession, SessionState>,
        meanwhile: () -> Unit,
    ) {
        run.director.intent(Intent.Pause)
        run.advanceUntilIdle()
        settleShell()
        meanwhile()
        run.director.intent(Intent.Resume)
        run.advanceUntilIdle()
        settleShell()
    }

    private fun asked(
        ops: List<Op> = listOf(Op.Enter(OpContext.InScene), Op.Ask(0)),
        resolve: Resolution = Resolution.COMMIT,
        play: ComposeView.(VirtualDirector<TitleSession, SessionState>) -> Unit,
    ) {
        val story = NoticeProgram(ops, follow = false)
        val wanted =
            DetailTarget(
                picture,
                PictureFacts.Field.entries
                    .first()
                    .wire,
            )
        val options = listOf(OptionDef("Found", targets = listOf(wanted)))
        val ask = InteractionDef(Presentation.TOOL, "search", resolve, "When?", null, options)
        val episode = EpisodePack(story.episode.header, story.episode.ops, listOf(ask))
        story.session(episode).use { run ->
            run.advance(0L)
            run.director.intent(Intent.Unlock())
            run.advanceUntilIdle()
            withShell({
                CompositionLocalProvider(LocalAnswerMiss provides { misses++ }) {
                    val answers = rememberPictureAnswers(run.director)
                    SideEffect { seen += answers }
                }
            }) { view -> view.play(run) }
        }
    }
}
