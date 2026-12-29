package studio.ui.phone

import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.ThreePhones.Companion.SETTLE
import studio.ui.phone.phone.handOver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a player hears who does not see the change. Frames of 16 ms are counted. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class HandOverVoiceTest {
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$THREE/title.pack")).getOrNull())
    private val episodes =
        listOf("e01", "e02").map { checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$THREE/s1/$it.pack")).getOrNull()) }
    private val words = Words.of(null)

    @Test
    fun everyChangeOfTheSeasonIsSaidInItsOwnWords() {
        val hour =
            listOf(
                "This is Kit's phone. It is 09:10.",
                // Only who said yes has held Kit's phone, and then Ash's is taken up again.
                "This is Ash's phone. It is 09:12.",
                "This is Nell's phone. It is 09:10. The clock went back. 2 messages came.",
                "This is Nell's phone. It is 09:30.",
                "This is Kit's phone. It is 09:35. One message came.",
            )
        val night =
            listOf(
                "This is Ash's phone. It is 00:10. 4 messages came.",
                "This is Nell's phone. It is 06:30.",
            )
        assertEquals(listOf(hour, night), season(episodes) { it })
    }

    /** In the second episode alone nobody has spoken of Ash before his phone is there. */
    @Test
    fun nobodyIsNamedWhomTheStoryHasNotShown() {
        val (_, night) = season(episodes) { Social.Past.None }
        assertEquals("This is another phone. It is 00:10. 4 messages came.", night.first())
        assertEquals("This is Nell's phone. It is 06:30.", night.last())
    }

    @Test
    fun oneLineIsHeardInTheDarkAndADoubleTapWhereItStandsTakesThePhone() =
        changed(reduced = false) { time, view ->
            val heard = (1..WHOLE).firstOrNull { view.settleShell(1).let { told() == 1 } }
            assertTrue(assertNotNull(heard) < RAISED, "Frame $heard")
            assertFalse(view.shellNodes().any { "Unlock" in view.actions(it) }, "It is not there yet")
            repeat(WHOLE) {
                view.settleShell(1)
                assertEquals(listOf(LINE), view.reads(), "Frame $it")
            }
            assertEquals(1, told())
            take(time, view)
        }

    @Test
    fun withReducedMotionTheLineComesAtOnce() =
        changed(reduced = true) { time, view ->
            view.settleShell(READER)
            assertEquals(1, told())
            assertEquals(listOf(LINE), view.reads())
            take(time, view)
        }

    private fun take(
        time: VirtualDirector<TitleSession, SessionState>,
        view: ComposeView,
    ) {
        val place = view.shellNodes().single { it.says(LINE) }
        assertEquals(listOf("Unlock"), view.actions(place))
        val reader = view.getChildAt(0).accessibilityNodeProvider
        assertTrue(assertNotNull(reader.createAccessibilityNodeInfo(place.id)).isFocused)
        assertTrue(reader.performAction(place.id, AccessibilityNodeInfo.ACTION_CLICK, null))
        time.advance(1)
        view.settleShell(SETTLE)
        assertFalse(time.director.state.value.director.locked)
        assertEquals(emptyList(), view.shellNodes().filter { it.says(LINE) })
        assertEquals(1, told())
    }

    /** From here on every event counts. */
    private fun changed(
        reduced: Boolean,
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) {
        enableAccessibility(touchExploration = true)
        val rig = ThreePhones()
        rig.onPhone(rig.devices.first().id, reduced = reduced) { time, view ->
            time.open(view, "Are you coming?")
            before += told()
            time.advanceUntilIdle()
            check(time, view)
        }
    }

    private var before = 0

    /** How often a reader was sent to a place, and so read it out. The view around it reports itself too, without a word. */
    private fun told(): Int {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        val sent =
            shadowOf(manager).sentAccessibilityEvents.filter {
                it.eventType ==
                    AccessibilityEvent.TYPE_VIEW_FOCUSED
            }
        return sent.count { it.className == View::class.java.name } - before
    }

    /** Everything that speaks without being asked, once for each reason: it has the focus, or it would announce itself. */
    private fun ComposeView.reads(): List<String> =
        shellNodes().flatMap { node ->
            val focused = node.config.getOrNull(SemanticsProperties.Focused) == true
            val announced =
                listOf(SemanticsProperties.LiveRegion, SemanticsProperties.PaneTitle).count {
                    it in
                        node.config
                }
            List(announced + if (focused) 1 else 0) { node.config[SemanticsProperties.ContentDescription].single() }
        }

    private fun ComposeView.actions(node: SemanticsNode): List<String> =
        getChildAt(0)
            .accessibilityNodeProvider
            .createAccessibilityNodeInfo(node.id)
            ?.actionList
            .orEmpty()
            .filter { it.id == AccessibilityNodeInfo.ACTION_CLICK }
            .map { it.label.toString() }

    /** Both episodes with the first reply each time. The line of each change, as it is said the moment the phone is there. */
    private fun season(
        packs: List<EpisodePack>,
        known: (Social.Past) -> Social.Past,
    ): List<List<String>> =
        OpeningSlot(title, *packs.toTypedArray()).use { slot ->
            val session = slot.open()
            packs.map { pack ->
                if (pack.header.episode > FIRST) session.intent(Intent.StartEpisode(pack.header.episode))
                var past = Social.Past.None
                slot.timer.advance(NOW)
                slot.timer.scope.launch { past = Social.past(session) }
                slot.timer.advance(NOW)
                slot.episode(session, pack) { frame, hour -> words.handOver(title, frame, known(past), hour) }
            }
        }

    private fun OpeningSlot.episode(
        session: TitleSession,
        pack: EpisodePack,
        say: (SessionState, StoryInstant?) -> String,
    ): List<String> {
        val lines = mutableListOf<String>()
        var last = session.state.value
        timer
            .observe(session.state) { frame ->
                if (frame.episode == last.episode && Phones.inHand(frame)?.since != Phones.inHand(last)?.since) {
                    lines += say(frame, last.view.storyClock)
                }
                last = frame
            }.also { listening ->
                repeat(STEPS) {
                    timer.advanceUntilIdle()
                    if (session.state.value.status != SessionStatus.EPISODE_ENDED) session.step(pack)
                }
                listening.cancel()
            }
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        return lines
    }

    /** Whatever the story waits for: a hand on the lock, a look at a chat, a reply or the right message. */
    private fun TitleSession.step(pack: EpisodePack) {
        val frame = state.value
        val director = frame.director
        val question = frame.view.interaction
        when {
            director.locked -> intent(Intent.Unlock(director.notices.lastOrNull()))
            director.mode == DirectorMode.WAITING_FOCUS -> intent(Intent.Focus(director.notices.last().context))
            director.ready != null -> intent(Intent.Play(Input.Send))
            question != null -> intent(Intent.Play(frame.answer(pack, question)))
        }
    }

    private fun SessionState.answer(
        pack: EpisodePack,
        question: InteractionView,
    ): Input {
        question.options.firstOrNull()?.let { return Input.Choose(question.index, it.index) }
        val right = pack.interactions[question.index].options.first { it.result == ChoiceResult.RIGHT }
        val message = right.targets.first() as Target.Message
        val row = view.items(OpContext.InThread(message.thread)).first { message.fragment in it.toString() }
        return Input.Submit(question.index, message.thread, row.seq)
    }

    private companion object {
        const val THREE = "build/titles/three"
        const val LINE = "This is another phone. It is 09:05. One message came."
        const val FIRST = 1
        const val NOW = 0L
        const val STEPS = 60

        // The phone is raised from 1500 ms on and held at 2400 ms. A reader learns of a new place within 100 ms.
        const val RAISED = 93
        const val WHOLE = 160
        const val READER = 30
    }
}
