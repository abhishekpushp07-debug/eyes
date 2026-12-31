package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChannelFixture.Companion.NEXT
import studio.apps.chat.ChannelFixture.Companion.ONA_TEXTS
import studio.apps.chat.ChannelFixture.Companion.TOVE
import studio.apps.chat.ChannelFixture.Companion.TOVE_CHAT
import studio.apps.chat.ChannelFixture.Companion.WAIT
import studio.apps.chat.ChannelFixture.Companion.WORDS
import studio.apps.chat.composer.liveConversation
import studio.engine.director.Pace
import studio.engine.query.Watch
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val HERE = "Send here to Tove"
private const val ELSEWHERE = "Send another way, 2 more"
private const val FRAME_MS = 16L
private const val SETTLE = 250
private const val LONG_MS = 600_000L

@Suppress("MagicNumber") // Counted inputs and frames.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelComposerTest {
    private val sheets = mutableListOf<SurfaceRequest>()
    private val shown = mutableStateOf(TOVE_CHAT)

    private fun ChannelFixture.play(
        pace: Pace = Pace.INSTANT,
        still: Boolean = false,
        settle: Boolean = true,
        skin: ChatKind = ChatKind.CHAT,
        check: ComposeView.(MediaSession) -> Unit,
    ) = asked(pace).use { time ->
        val owner = time.director
        val graph = InstalledChat(owner, title, pack)
        val routes =
            object : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
                override fun showSurface(request: SurfaceRequest) {
                    sheets.add(request)
                }
            }
        val host = SessionPhoneHost(owner, title, routes, graph.services) {}
        withConversation(content = {
            CompositionLocalProvider(LocalChatSkin provides Skin.forKind(skin)) {
                StudioTheme(reduceMotion = still) { key(shown.value) { liveConversation(host, shown.value) {} } }
            }
        }) { view ->
            if (settle) view.run(time)
            view.check(time)
        }
    }

    private fun ComposeView.run(time: MediaSession) {
        repeat(SETTLE) {
            time.advance(FRAME_MS)
            settleChat(1)
        }
        layoutChat()
    }

    private fun ComposeView.labels() = chatNodes().mapNotNull { it.chatLabel() }

    private fun ComposeView.click(label: String): () -> Boolean =
        assertNotNull(
            chatNodes()
                .single { it.chatLabel() == label }
                .config
                .getOrNull(SemanticsActions.OnClick)
                ?.action,
        )

    /** The question still stands, unanswered, and nothing was said anywhere. */
    private fun MediaSession.open(): Boolean {
        val frame = director.state.value
        return frame.interaction?.tool == "channel" && said(TOVE_CHAT).isEmpty() && said(ONA_TEXTS).isEmpty()
    }

    @Test
    fun oneTapSendsTheWordsHere() {
        for (pace in listOf(Pace.INSTANT, Pace.NORMAL)) {
            ChannelFixture().play(pace) { time ->
                assertTrue(labels().any { WORDS in it })
                assertTrue(click(HERE)())
                run(time)
                assertEquals(listOf(WORDS), time.said(TOVE_CHAT))
                assertEquals(
                    NEXT,
                    time.director.state.value.director.ready
                        ?.text,
                    "the next message waits for the player",
                )
                assertTrue(labels().any { NEXT in it })
                assertTrue(sheets.isEmpty())
                assertFalse(HERE in labels() || ELSEWHERE in labels())
            }
        }
    }

    @Test
    fun theSecondTapIsTheLastOne() {
        ChannelFixture(saidIn = ONA_TEXTS).play(Pace.NORMAL) { time ->
            val asked = time.director.state.value
            assertTrue(click(ELSEWHERE)())
            assertEquals("channel", sheets.single().kind)
            assertEquals(asked.interaction, sheets.single().interaction)
            time.focus(null)
            assertTrue(Watch.send(time.director, time.director.state.value, Target.Thread(ONA_TEXTS)))
            time.advance(FRAME_MS)
            shown.value = ONA_TEXTS
            settleChat(2)
            assertTrue(labels().any { WORDS in it }, "the other conversation opens with the words in its composer")
            time.focus(ONA_TEXTS)
            run(time)
            assertEquals(listOf(WORDS), time.said(ONA_TEXTS))
            assertTrue(time.said(TOVE_CHAT).isEmpty())
        }
    }

    @Test
    fun backFromTheSheetKeepsTheWords() {
        ChannelFixture().play { time ->
            assertTrue(click(ELSEWHERE)())
            time.focus(null)
            run(time)
            time.focus(TOVE_CHAT)
            run(time)
            assertTrue(labels().any { WORDS in it })
            assertTrue(HERE in labels() && ELSEWHERE in labels())
            assertTrue(time.open())
        }
    }

    @Test
    fun nothingIsSentWhileTheSheetIsOpenAndNoTimerSendsIt() {
        ChannelFixture().play { time ->
            val send = click(HERE)
            time.advance(LONG_MS)
            run(time)
            assertTrue(time.open())
            time.focus(null)
            assertTrue(send(), "the press arrives and changes nothing")
            run(time)
            assertTrue(time.open())
        }
    }

    @Test
    fun wordsThatCannotGoOutHereLeaveTheLineThatOpensTheSheet() {
        val ways = listOf(Target.Thread(ONA_TEXTS), ContactTarget(TOVE))
        ChannelFixture(saidIn = ONA_TEXTS, ways = ways).play {
            assertFalse(labels().any { WORDS in it })
            SemanticDriver(this).tap("Tell her where it is.")
            assertEquals("channel", sheets.single().kind)
        }
    }

    @Test
    fun whenEveryOtherWayIsGoneTheSecondButtonIsGoneToo() {
        ChannelFixture(ways = listOf(Target.Thread(TOVE_CHAT))).play {
            assertTrue(HERE in labels())
            assertFalse(labels().any { it.startsWith("Send another") })
        }
    }

    @Test
    fun whileTheSignStandsTheWordsStopAtAThirdAndNothingIsSent() {
        ChannelFixture(watched = true).play(Pace.NORMAL, settle = false) { time ->
            val first = written(WORDS)
            val seen = mutableListOf<String>()
            val spoken = mutableSetOf<String>()
            repeat(SETTLE) {
                time.advance(FRAME_MS)
                settleChat(1)
                val now = written(WORDS)
                assertEquals(first.size, now.size, "the words take their whole room at once")
                assertEquals(WORDS, now.layoutInput.text.text)
                seen += now.black()
                spoken += labels().filter { WORDS in it }
            }
            assertEquals(seen.sortedBy { it.length }, seen, "nothing that was typed is taken back")
            assertTrue(seen.distinct().size > 5, "it does not type: $seen")
            assertEquals("The spare key", seen.last())
            time.advance(LONG_MS)
            run(time)
            assertEquals("The spare key", written(WORDS).black())
            assertEquals(listOf(WAIT), time.said(TOVE_CHAT))
            assertEquals(1, spoken.size, "one sentence, and not once for each letter: $spoken")
            assertTrue(WORDS in spoken.single() && "not sent" in spoken.single(), "$spoken")
        }
    }

    @Test
    fun withLessMotionTheWordsStandAtTheThirdFromTheFirstFrame() {
        ChannelFixture(watched = true).play(Pace.NORMAL, still = true, settle = false) { time ->
            repeat(SETTLE) {
                assertEquals("The spare key", written(WORDS).black())
                time.advance(FRAME_MS)
                settleChat(1)
            }
        }
    }

    /** The button is as good as ever, it only does not call. */
    @Test
    fun sendIsCalmWhileTheSignStandsAndSendsWithOneTapAllTheSame() {
        var loud = 0
        ChannelFixture().play(Pace.NORMAL) { loud = disc(HERE) }
        for (still in listOf(false, true)) {
            for (early in listOf(false, true)) {
                ChannelFixture(watched = true).play(Pace.NORMAL, still, settle = !early) { time ->
                    assertFalse(near(loud, disc(HERE)), "Send is the one loud button")
                    assertTrue(ELSEWHERE in labels())
                    assertTrue(click(HERE)())
                    run(time)
                    assertEquals(listOf(WAIT, WORDS), time.said(TOVE_CHAT))
                    assertTrue(sheets.isEmpty())
                }
            }
        }
    }

    @Test
    fun theOtherWaysStandOpenWhileTheSignStands() {
        ChannelFixture(watched = true).play(Pace.NORMAL) { time ->
            val before = written(WORDS).black()
            assertTrue(click(ELSEWHERE)())
            assertEquals("channel", sheets.single().kind)
            time.focus(null)
            run(time)
            time.focus(TOVE_CHAT)
            run(time)
            assertEquals(before, written(WORDS).black(), "back from the sheet it is the same picture")
            assertTrue(HERE in labels() && ELSEWHERE in labels())
            assertEquals(listOf(WAIT), time.said(TOVE_CHAT))
        }
    }

    /** The pages of the text messages never say who is online, so nothing there would tell him why the words stop. */
    @Test
    fun whereTheHeaderCannotShowTheSignTheWordsDoNotStop() {
        ChannelFixture(watched = true).play(Pace.NORMAL, settle = false, skin = ChatKind.MESSAGES) { time ->
            assertTrue(Watch.sign(time.director.state.value, TOVE_CHAT) != null, "the story has one")
            assertEquals(WORDS, written(WORDS).black())
            assertTrue("Your message, $WORDS" in labels(), "${labels()}")
        }
    }

    @Test
    fun withoutASignAllTheWordsStandThereAtOnce() {
        ChannelFixture().play(Pace.NORMAL, settle = false) {
            assertEquals(WORDS, written(WORDS).black())
            assertTrue("Your message, $WORDS" in labels(), "${labels()}")
        }
    }
}
