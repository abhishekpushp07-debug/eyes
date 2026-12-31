package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChannelFixture.Companion.TOVE
import studio.apps.chat.ChannelFixture.Companion.TOVE_CHAT
import studio.apps.chat.live.ticksNow
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.LocalSign
import studio.apps.chat.thread.SignWords
import studio.apps.chat.thread.shownSign
import studio.apps.chat.thread.threadHeader
import studio.engine.director.Pace
import studio.engine.director.Receipt
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val AGAIN = "online, and online on another device"
private const val FRAME_MS = 16L

/** Two frames for the way from the session to the glass. */
private const val SLACK_MS = 48L

/** The road from a running story to the word under the name: the player writes, she answers fast, the word stays. */
@Suppress("MagicNumber") // Moments in milliseconds and places in a story of five ops.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignSessionTest {
    private val title = ChannelFixture().title
    private val words =
        HeaderWords("online", { it }, { it.joinToString() }, { a, b -> "$a $b" }, SignWords(AGAIN, AGAIN))
    private val actions = HeaderActions("Back", {}, {}, "", "")
    private val here = mutableStateOf(HeaderState(sampleRow(1).label.copy(title = "Tove"), online = true))

    /** Somebody else has her account open until op [until]. At the end the story waits for the player's next message. */
    private fun episode(until: Int?): EpisodePack {
        val rule =
            WatchRule("desk", ContactId("ona"), TOVE, listOf(TOVE_CHAT), WatchWay.LINKED, until = until)
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(TOVE_CHAT)),
                Op.Say(TOVE, Body.Text("Where?")),
                Op.Say(ContactId("player"), Body.Text("Jetty.")),
                Op.Say(TOVE, Body.Text("Ok.")),
                Op.Say(ContactId("player"), Body.Text("Third stone.")),
                Op.Lock("Done", true),
            )
        val tables = WatchTable.TABLE.run { mapOf(name to encode(WatchTable(listOf(rule)))) }
        return EpisodePack(ArtworkEpisode().pack.header, ops, direction = tables).withHashes()
    }

    /** What was seen and heard in each frame after the player's message left, and how many messages stood in the chat. */
    private class Moment(
        val ms: Long,
        val word: Boolean,
        val voice: String,
        val rows: Int,
    )

    private fun moments(
        until: Int? = null,
        pace: Pace = Pace.NORMAL,
        late: Boolean = false,
    ): List<Moment> {
        val pack = episode(until)
        val found = mutableListOf<Moment>()
        started(title, pack, pace).use { time ->
            if (late) {
                time.director.intent(Intent.Play(Input.Send))
                time.advance(FRAME_MS)
            }
            val host = RouteHost(InstalledChat(time.director, title, pack).host, AppId("chat")) {}
            withConversation(content = {
                StudioTheme {
                    CompositionLocalProvider(LocalSign provides host.shownSign(TOVE_CHAT)) {
                        actions.threadHeader(here, sampleStyle(), words, null) {}
                    }
                }
            }) { view ->
                view.settleChat()
                if (!late) time.director.intent(Intent.Play(Input.Send))
                repeat(600) {
                    time.advance(FRAME_MS)
                    view.settleChat(1)
                    val rows =
                        time.director.state.value.view
                            .items(OpContext.InThread(TOVE_CHAT))
                            .size
                    if (rows > 1) found += view.moment(found.size * FRAME_MS, rows)
                }
            }
        }
        return found
    }

    private fun ComposeView.moment(
        ms: Long,
        rows: Int,
    ): Moment {
        val nodes = chatNodes()
        val heading = nodes.single { SemanticsProperties.Heading in it.config }.chatLabel()
        val region = nodes.single { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
        return Moment(ms, heading == "Tove $AGAIN", region.chatLabel().orEmpty(), rows)
    }

    @Test
    fun herAnswerComesSoonerAndTheWordStaysItsFourSeconds() {
        val all = moments()
        val answer = all.first { it.rows == 3 }.ms
        val word = all.filter { it.word }
        assertTrue(answer in 300L..3_500L, "she answers while the word stands: $answer")
        assertTrue(word.first().ms in 240L..240L + SLACK_MS, "${word.first().ms}")
        assertTrue(word.last().ms - word.first().ms in 4_000L - SLACK_MS..4_000L + SLACK_MS, "${word.last().ms}")
        val voice = all.filter { it.voice.isNotEmpty() }
        assertEquals(setOf(AGAIN), voice.map { it.voice }.toSet())
        assertTrue(voice.first().ms - answer in 1_240L - SLACK_MS..1_240L + SLACK_MS, "${voice.first().ms}")
    }

    /** At the fastest pace her answer stands there in the same frame as his message. The word comes and has its time. */
    @Test
    fun anAnswerInTheSameMomentDoesNotSwallowTheWord() {
        val all = moments(pace = Pace.INSTANT)
        assertEquals(3, all.first().rows, "his message and her answer come together")
        val word = all.filter { it.word }
        assertTrue(word.isNotEmpty(), "the word never comes")
        assertTrue(word.first().ms in 240L - FRAME_MS..240L + SLACK_MS, "${word.first().ms}")
        assertTrue(word.last().ms - word.first().ms in 4_000L - SLACK_MS..4_000L + SLACK_MS, "${word.last().ms}")
        assertEquals(1, all.zipWithNext().count { (a, b) -> a.voice.isEmpty() && b.voice.isNotEmpty() }, "said once")
        assertTrue(
            moments(until = 3, pace = Pace.INSTANT).none { it.word || it.voice.isNotEmpty() },
            "a window that shut",
        )
    }

    /** Whoever opens the conversation when all of it is over sees nothing that is over. */
    @Test
    fun anOldMessageBringsNoWord() {
        val all = moments(pace = Pace.INSTANT, late = true)
        assertEquals(3, all.first().rows)
        assertTrue(all.none { it.word || it.voice.isNotEmpty() })
    }

    @Test
    fun withItsWindowTheWordGoesAtOnceAndIsNotSpoken() {
        val all = moments(until = 3)
        val answer = all.first { it.rows == 3 }.ms
        assertTrue(all.any { it.word } && all.none { it.word && it.ms > answer + SLACK_MS })
        assertTrue(all.all { it.voice.isEmpty() })
    }

    /** What stands beside his message until she answers, in this order. Somebody has her account open until op [until]. */
    private fun ticks(until: Int?): List<Receipt> {
        val pack = episode(until)
        val found = linkedSetOf<Receipt>()
        started(title, pack, Pace.NORMAL).use { time ->
            val playback =
                checkNotNull(RouteHost(InstalledChat(time.director, title, pack).host, AppId("chat")) {}.playback)
            time.director.intent(Intent.Play(Input.Send))
            repeat(600) {
                time.advance(FRAME_MS)
                val rows =
                    time.director.state.value.view
                        .items(OpContext.InThread(TOVE_CHAT))
                if (rows.size == 2) playback.ticksNow(TOVE_CHAT).receipts[rows.last().seq]?.let(found::add)
            }
        }
        return found.toList()
    }

    /** She has not even looked. With the window shut before he writes, his message waits for her as any other. */
    @Test
    fun theTickBesideHisMessageTurnsBeforeSheAnswers() {
        assertEquals(listOf(Receipt.READ), ticks(until = null))
        val alone = ticks(until = 2)
        assertTrue(alone.size > 1 && alone.first() != Receipt.READ, "She reads it when she comes, not before: $alone")
    }
}
