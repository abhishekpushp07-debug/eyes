package studio.ui.phone

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.Watch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.DeviceName
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.shell.AskedPermission
import studio.ui.phone.shell.askedPermission
import studio.ui.phone.shell.permission
import studio.ui.phone.shell.wordsBefore
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val WANTS = "Read your texts and put what matters on the trip card"
private const val ASKS = "The ticket asks for your texts."

/** An app asks in the middle of a conversation. Later the story asks once more, and the player can take it back. */
@Suppress("MagicNumber") // Two questions and the places of five messages.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AskedPermissionTest {
    private val request =
        SysEvent(
            "perm.request",
            mapOf(
                "app" to "Ticket",
                "perms" to WANTS.replaceFirstChar(Char::lowercaseChar),
            ),
        )
    private val asks = question(Presentation.DIALOG, ASKS, "Allow" to "GRANTED", "Not now" to "REFUSED")
    private val later = question(Presentation.CARD, "Look at the page again?", "Take it back" to "BACK", "No" to "KEPT")
    private val told = Op.Sys(SysEvent("watch.seen", mapOf("rule" to "ticket", "thread" to chat.id.value)))
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Before.")),
            Op.Sys(request),
            Op.Ask(0),
            Op.Say(sender, Body.Text("After.")),
            told,
            Op.Ask(1),
            Op.Say(sender, Body.Text("At the end.")),
            told,
            Op.Lock("End", true),
        )
    private val fixture = NoticeProgram(ops, follow = false)

    private fun question(
        present: Presentation,
        prompt: String,
        vararg answers: Pair<String, String>,
    ): InteractionDef {
        val options = answers.map { (label, flag) -> OptionDef(label, flags = listOf(FlagId(flag))) }
        return InteractionDef(present, null, Resolution.COMMIT, prompt, null, options)
    }

    private fun episode(past: Boolean): EpisodePack {
        val given = FlagExpr.parse("GRANTED-BACK").getOrNull()
        val rule =
            WatchRule("ticket", sender, player, listOf(chat.id), WatchWay.GRANTED, given = given, past = past)
        return EpisodePack(
            fixture.episode.header,
            ops,
            listOf(asks, later),
            direction =
                DeviceNames.TABLE.run {
                    mapOf(name to encode(DeviceNames(mapOf("ticket" to DeviceName("Ticket", "reads your texts")))))
                } + WatchTable.TABLE.run { mapOf(name to encode(WatchTable(listOf(rule)))) },
        ).withHashes()
    }

    /** The story after [answers], one for each question it has reached. */
    private fun after(
        vararg answers: Int,
        past: Boolean = false,
        check: (SessionState) -> Unit,
    ) = VirtualDirector(
        { scope, clock ->
            val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, fixture.title, episode(past), clock, dispatcher = worker)
        },
        { it.state },
    ).use { time: VirtualDirector<TitleSession, SessionState> ->
        val actor = time.director
        actor.intent(Intent.SetPace(Pace.INSTANT))
        time.advanceUntilIdle()
        val notices = actor.state.value.director.notices
        actor.intent(Intent.Unlock(notices.last()))
        time.advanceUntilIdle()
        for (answer in answers) {
            val asked = assertNotNull(actor.state.value.interaction)
            actor.intent(Intent.Play(Input.Choose(asked.index, answer)))
            time.advanceUntilIdle()
        }
        check(actor.state.value)
    }

    /** Which of the messages on the screen the app has read. */
    private fun SessionState.read(): List<Boolean> {
        val rows = view.items(chat)
        val row = rows.last { (it as? Item.Pill)?.event?.kind == "watch.seen" }
        val seen = assertNotNull(Watch.seen(this, row.seq))
        return rows.filterIsInstance<Item.Bubble>().map { it.seq in seen }
    }

    @Test
    fun theAppSpeaksForItselfBeforeTheStoryAsks() =
        after { frame ->
            val asked = assertNotNull(frame.interaction)
            val shown = asked.permission(request, "Ticket")
            assertEquals(AskedPermission("Ticket", WANTS, ASKS, persistentListOf("Allow", "Not now")), shown)
            assertNull(asked.permission(null, "Ticket"), "an ordinary dialog stays one")
            assertNull(asked.permission(SysEvent("perm.request", mapOf("perms" to " ")), "Ticket"))
            assertTrue(Watch.devices(frame).isEmpty())
        }

    /** The dialog covers the page on which it stood, and it is what the request is about. */
    @Test
    fun whatTheAppShowedRightBeforeStandsInTheDialog() {
        val fields = mapOf("app" to "Ticket", "text" to "Trip card “Summer” · Ona, Rask · still valid")
        val asked = Item.Pill(8, null, request)
        val rows = listOf(Item.Pill(7, null, SysEvent("app.notice", fields)), asked)
        val lines = rows.wordsBefore(1, "Ticket")
        assertEquals(listOf("Trip card “Summer”", "Ona, Rask · still valid"), lines)
        assertEquals(emptyList(), rows.wordsBefore(1, "Weather"), "another app has shown it")
        assertEquals(emptyList(), listOf(asked).wordsBefore(0, "Ticket"))
        val dialog = AskedPermission("Ticket", WANTS, ASKS, persistentListOf("Allow", "Not now"), lines)
        withShell({ StudioTheme { askedPermission(dialog, {}) {} } }) { view ->
            val all = lines + WANTS + ASKS
            assertEquals(1, view.shellText().count { text -> all.all { it in text } }, "it is read out in one go")
        }
    }

    @Test
    fun whoAllowsItOpensTheWindowForWhatComesAndForNothingThatStoodThere() =
        after(0) { frame ->
            assertEquals(listOf(false, true), frame.read())
            val row = Watch.devices(frame).single()
            assertEquals(listOf("Ticket", "reads your texts"), listOf(row.name, row.place))
            assertTrue(row.app && row.open)
            assertEquals(0, row.answer, "the story asks, so it can be taken back")
        }

    @Test
    fun withThePastItAlsoReadsWhatStoodThere() =
        after(0, past = true) { frame -> assertEquals(listOf(true, true), frame.read()) }

    @Test
    fun whoRefusesHasNothingOnThePage() =
        after(1) { frame ->
            assertEquals(listOf(false, false), frame.read())
            assertTrue(Watch.devices(frame).isEmpty())
        }

    @Test
    fun whatWasTakenBackReadsNoMoreAndStaysOnThePageAsShut() {
        after(0, 0) { frame ->
            assertEquals(listOf(false, true, false), frame.read())
            assertEquals(listOf(false to null), Watch.devices(frame).map { it.open to it.answer })
        }
        after(0, 1) { frame ->
            assertEquals(listOf(false, true, true), frame.read())
            assertEquals(listOf(true to null), Watch.devices(frame).map { it.open to it.answer })
        }
    }

    @Test
    fun bothAnswersAreOfOneSizeWhateverTheySay() {
        val heights = mutableListOf<Float>()
        for (labels in listOf(
            persistentListOf("Allow", "Not now"),
            persistentListOf("Yes", "Not before the train has left"),
            persistentListOf("Yes", "Not before the train has left and somebody in Norrby has opened the gate"),
        )) {
            val taken = mutableListOf<Int>()
            withShell({
                StudioTheme { askedPermission(AskedPermission("Ticket", WANTS, ASKS, labels), taken::add) {} }
            }) { view ->
                val answers = view.answers()
                assertEquals(labels, answers.map { it.text() })
                assertEquals(1, answers.map { it.boundsInRoot.size }.toSet().size)
                heights += answers.first().boundsInRoot.height
                assertEquals(1, answers.map { it.boundsInRoot.left }.toSet().size)
                answers.forEach { assertTrue(it.config[SemanticsActions.OnClick].action?.invoke() == true) }
                assertEquals(listOf(0, 1), taken)
                assertEquals(1, view.shellText().count { WANTS in it && ASKS in it }, "it is read out in one go")
            }
        }
        assertTrue(heights.last() > heights.first(), "the last answer takes two lines, and the short one grows with it")
    }

    private fun ComposeView.answers(): List<SemanticsNode> =
        shellNodes().filter { it.config.getOrNull(SemanticsActions.OnClick) != null }

    private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
}
