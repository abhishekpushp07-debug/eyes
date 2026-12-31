package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChannelFixture.Companion.TOVE
import studio.apps.chat.ChannelFixture.Companion.TOVE_CHAT
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.rememberDirectorReceipts
import studio.engine.director.Pace
import studio.engine.director.Receipt
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.AttentionMode
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.script.model.words.P53Words
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.apps.chat.list.Receipt as Tick

private const val FRAME_MS = 16L

/** From a story with a second device to the glass, on the pages the phone itself opens. Nothing is put in by hand. */
@Suppress("MagicNumber") // Frames, and the messages of one small conversation.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WatchedRoadTest {
    private val title = ChannelFixture().title
    private val player = ContactId("player")

    /** Somebody has the account of [whose] open from the first line to the last. */
    private fun episode(
        whose: ContactId,
        vararg ops: Op,
    ): EpisodePack {
        val rule = WatchRule("desk", ContactId("ona"), whose, listOf(TOVE_CHAT), WatchWay.LINKED)
        val tables = WatchTable.TABLE.run { mapOf(name to encode(WatchTable(listOf(rule)))) }
        val all = listOf(Op.Enter(OpContext.InThread(TOVE_CHAT))) + ops + Op.Lock("Done", true)
        return EpisodePack(ArtworkEpisode().pack.header, all, direction = tables).withHashes()
    }

    private fun hers(vararg before: Op) =
        episode(
            TOVE,
            Op.Say(TOVE, Body.Text("Where?")),
            *before,
            Op.Say(player, Body.Text("Jetty.")),
            Op.Say(player, Body.Text("Hello?")),
        )

    private fun MediaSession.page(
        title: TitlePack,
        pack: EpisodePack,
        route: AppRoute,
        check: (ComposeView) -> Unit,
    ) {
        val phone = InstalledChat(director, title, pack)
        val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
        withConversation(content = { StudioTheme(reduceMotion = true) { plugin.Screen(route, phone.host) } }) { view ->
            view.settleChat()
            check(view)
        }
        phone.host.close()
    }

    private fun SemanticsNode.lines() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    /** What the header says from the moment he sends, one after the other. */
    private fun headings(vararg before: Op): List<String> {
        val pack = hers(*before)
        val found = linkedSetOf<String>()
        started(title, pack, Pace.NORMAL).use { time ->
            time.page(title, pack, AppRoute(AppId("chat"), TOVE_CHAT)) { view ->
                fun heading() = view.chatNodes().single { SemanticsProperties.Heading in it.config }.chatLabel()
                found += heading().orEmpty()
                time.director.intent(Intent.Play(Input.Send))
                repeat(40) {
                    time.advance(FRAME_MS)
                    view.settleChat(1)
                    found += heading().orEmpty()
                }
                val line = Words.of("en").text(P53Words.ONLINE_ELSEWHERE, "online" to "online")
                assertTrue(view.chatNodes().none { line in it.lines() }, "the heading says it, so the line does not")
            }
        }
        return found.toList()
    }

    @Test
    fun theHeaderOfTheChatSaysItWhetherSheIsThereOrNot() {
        val who = "who" to "Tove"
        val here = headings(Op.Sys(SysEvent("presence.online", mapOf(who))))
        assertEquals(listOf("Tove, online", "Tove, ${Words.of("en").text(P53Words.ONLINE_AGAIN)}"), here)
        val (before, after) = headings(Op.Sys(SysEvent("presence.seen", mapOf(who, "when" to "18.24"))))
        assertEquals("Tove, last seen 18.24", before)
        assertTrue("online" in after, "She is gone, and somebody is there all the same: $after")
    }

    /** He stands in the chat while he writes: the tick turns under his eyes and not only at the next visit. */
    @Test
    fun theTickTurnsWhileHeLooksAtIt() {
        val pack = hers()
        started(title, pack, Pace.NORMAL).use { time ->
            val playback = ChatPlayback(time.director, time.director.state.value.playback)
            lateinit var ticks: Receipts
            withConversation(content = { ticks = rememberDirectorReceipts(playback, TOVE_CHAT) }) { view ->
                time.director.intent(Intent.Play(Input.Send))
                repeat(20) {
                    time.advance(FRAME_MS)
                    view.settleChat(1)
                }
                val now = time.director.state.value
                val message =
                    now.view
                        .items(OpContext.InThread(TOVE_CHAT))
                        .last()
                        .seq
                assertTrue(now.director.receipts[message] != Receipt.READ, "She herself has not read it")
                assertEquals(Tick.READ, ticks.status(message.toLong()))
            }
        }
    }

    /** The tablet at home has opened what is new here. The number says two all the same, and he hears both. */
    @Test
    fun theListKeepsTheNumberOfWhatTheTabletHasOpened() {
        val free =
            title.manifest.run {
                TitleManifest(
                    id,
                    name,
                    version,
                    engineApi,
                    seasons = seasons,
                    apps = apps,
                    attention = AttentionMode.FREE,
                )
            }
        val pack =
            episode(
                player,
                Op.Say(TOVE, Body.Text("Where?")),
                Op.Say(TOVE, Body.Text("Say it.")),
                Op.Say(player, Body.Text("Jetty.")),
            )
        val title = title.copy(manifest = free)
        opened(title, pack).use { time ->
            time.page(title, pack, AppRoute(AppId("chat"))) { view ->
                val row = view.chatNodes().mapNotNull { it.chatLabel() }.single { it.startsWith("Tove") }
                assertEquals("Tove, Say it., 2 new, already opened", row)
            }
        }
    }

    /** The phone is open and he has not gone into any chat. */
    private fun opened(
        title: TitlePack,
        pack: EpisodePack,
    ): MediaSession =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { time ->
            val steps =
                listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InApp(AppId("chat"))))
            for (step in steps) {
                time.director.intent(step)
                time.advanceUntilIdle()
            }
        }
}
