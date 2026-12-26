package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.FallbackUse
import studio.apps.chat.timeline.LocalRenderedFallbacks
import studio.apps.chat.timeline.RenderedFallbacks
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RenderedFallbackTest {
    private val fixture = MediaSessionFixture()
    private val player =
        fixture.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val sender =
        fixture.cast.contacts
            .first { it.id != player }
            .id
    private val fields = mapOf("text" to "Shared label")
    private val pack =
        EpisodePack(
            fixture.pack.header.copy(assetRefs = emptyList()),
            listOf(
                Op.Enter(fixture.context),
                Op.Sys(SysEvent("extension.test", fields)),
                Op.Sys(SysEvent("email", fields)),
                Op.Sys(SysEvent("draft.deleted", fields)),
                Op.Sys(SysEvent("extension.empty", mapOf("text" to "  "))),
                Op.Say(sender, Body.Media("photo")),
                Op.Say(sender, Body.Media("voice")),
                Op.Say(sender, Body.Media("extension.picture")),
                Op.Say(player, Body.Text("Continue")),
                Op.Lock("End", true),
            ),
        )

    @Test
    fun onlyCommittedGenericRowsCountEvenAfterRemount() {
        val stats = RenderedFallbacks()
        val mount = mutableIntStateOf(FIRST)
        val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
        val route =
            AppRoute(
                fixture.cast.threads
                    .single()
                    .host,
                fixture.thread,
            )
        fixture.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(fixture.context))
            run.advanceUntilIdle()
            val expected = expectedUses(session.state.value.playback)
            assertTrue(stats.snapshot().isEmpty())
            InstalledChat(session, fixture.title, pack).host.use { host ->
                withConversation(ChatViewport(height = HEIGHT), content = {
                    StudioTheme(reduceMotion = true) {
                        CompositionLocalProvider(LocalRenderedFallbacks provides stats) {
                            key(mount.intValue) { plugin.Screen(route, host) }
                        }
                    }
                }) { view ->
                    repeat(MOUNTS) {
                        mount.intValue = it
                        view.settleChat(FRAMES)
                        val drawn = view.chatTexts()
                        assertEquals(SHARED_LABELS, drawn.count { it == "Shared label" })
                        assertEquals(expected, stats.snapshot())
                    }
                }
            }
        }
    }

    @Test
    fun archivedAndCurrentPillsWithTheSameSequenceCountSeparately() {
        val archived = Op.Sys(SysEvent("extension.test", mapOf("text" to "Archived label")))
        val current = Op.Sys(SysEvent("extension.test", fields))
        val enter = Op.Enter(fixture.context)
        val end = Op.Lock("Done", true)
        val previous = EpisodePack(pack.header, listOf(enter, archived, end)).withHashes()
        val next =
            EpisodePack(
                pack.header.copy(episode = NEXT),
                listOf(enter, current, Op.Say(player, Body.Text("Continue")), end),
            ).withHashes()
        val stats = RenderedFallbacks()
        val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
        val thread = fixture.cast.threads.single()
        val route = AppRoute(thread.host, thread.id)
        archivedSession(previous, next).use { time ->
            val session = time.director
            val run = time.openNext()
            val old = FallbackUse(run, previous.header.episode, EVENT_SEQ, "event", "extension.test")
            InstalledChat(session, fixture.title, next).host.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) {
                        CompositionLocalProvider(LocalRenderedFallbacks provides stats) { plugin.Screen(route, host) }
                    }
                }) { view ->
                    time.advanceUntilIdle()
                    view.layoutChat()
                    val drawn = view.chatTexts()
                    assertTrue("Archived label" in drawn && "Shared label" in drawn)
                    assertEquals(setOf(old, old.copy(episode = NEXT)), stats.snapshot())
                }
            }
        }
    }

    private fun MediaSession.openNext(): Long {
        fun open() {
            director.intent(Intent.SetPace(Pace.INSTANT))
            director.intent(Intent.Unlock())
            director.intent(Intent.Focus(fixture.context))
            advanceUntilIdle()
        }

        open()
        assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        director.intent(Intent.StartEpisode(NEXT))
        advanceUntilIdle()
        open()
        assertEquals(NEXT, director.state.value.episode.episode)
        return director.state.value.playback
    }

    private fun archivedSession(
        previous: EpisodePack,
        next: EpisodePack,
    ) = MediaSession(
        { scope, clock ->
            val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(
                scope,
                fixture.title,
                previous,
                clock,
                dispatcher = queue,
                episodes = { if (it == NEXT) next else previous },
                storage = SessionStorage(AtomicStore(ExchangeDisk()), queue),
            )
        },
        { it.state },
    )

    private fun expectedUses(playback: Long): Set<FallbackUse> {
        val episode = pack.header.episode
        return setOf(
            FallbackUse(playback, episode, EVENT_SEQ, "event", "extension.test"),
            FallbackUse(playback, episode, BODY_SEQ, "body", "extension.picture"),
        )
    }

    private companion object {
        // Enter emits no row. Four events and two registered media rows precede the unknown body.
        const val NEXT = 2
        const val EVENT_SEQ = 1
        const val BODY_SEQ = 7
        const val FIRST = 0
        const val SHARED_LABELS = 2
        const val HEIGHT = 1300
        const val FRAMES = 24
        const val MOUNTS = 2
    }
}
