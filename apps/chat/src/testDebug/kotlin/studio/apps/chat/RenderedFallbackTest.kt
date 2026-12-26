package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.FallbackUse
import studio.apps.chat.timeline.LocalRenderedFallbacks
import studio.apps.chat.timeline.RenderedFallbacks
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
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
            val expected = expectedUses(session.state.value)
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

    private fun expectedUses(state: SessionState): Set<FallbackUse> {
        val rows = state.view.items(fixture.context)
        val event = rows.filterIsInstance<Item.Pill>().single { it.event.kind == "extension.test" }
        val media =
            rows.filterIsInstance<Item.Bubble>().single {
                (it.body as? Body.Media)?.kind == "extension.picture"
            }
        val episode = state.episode.episode
        return setOf(
            FallbackUse(state.playback, episode, event.seq, "event", "extension.test"),
            FallbackUse(state.playback, episode, media.seq, "body", "extension.picture"),
        )
    }

    private companion object {
        const val FIRST = 0
        const val SHARED_LABELS = 2
        const val HEIGHT = 1300
        const val FRAMES = 24
        const val MOUNTS = 2
    }
}
