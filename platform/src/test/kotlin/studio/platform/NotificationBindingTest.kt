package studio.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import studio.engine.director.Gate
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class NotificationBindingTest {
    private val id = TitleId("fixture")
    private val manifest = TitleManifest(id, "Fixture", FIRST, EngineApi.CURRENT, seasons = emptyList())
    private val entry = CatalogEntry(id, "Fixture", FIRST, "", null, emptyList(), EngineApi.CURRENT)
    private val player = Contact(ContactId("me"), "Player", kind = ContactKind.ME)
    private val cast = Cast(listOf(player), emptyList())
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(id, SeasonId("s1"), FIRST, "Test", StoryDate(YEAR, FIRST, FIRST), "")
    private val pack = EpisodePack(header, listOf(Op.Lock("End", true)))
    private val gate = Gate(DEADLINE, "Not display copy")

    @Test
    fun liveGateSelectsOnlyTheNeutralFallbackAndCancelsOnExpiry() {
        val calls = mutableListOf<String>()
        val observed =
            PlatformNotifications(
                NoOpSystemNotifier(
                    scheduled = { title, at, body -> calls.add("$title $at $body") },
                    cancelled = { calls.add("cancel $it") },
                ),
            )
        val simulation =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, clock, dispatcher = dispatcher, gate = gate)
                },
                { it.state },
            )
        simulation.use { time ->
            val production =
                time.scope.launch {
                    PlatformNotifications().bind(
                        id,
                        time.director,
                        time.clock,
                        "Reminder",
                    )
                }
            val probe = time.scope.launch { observed.bind(id, time.director, time.clock, "Reminder") }
            time.advance(DEADLINE.dec())
            assertEquals(listOf("fixture 1000 Reminder"), calls)
            time.advance(TICK)
            assertEquals(listOf("fixture 1000 Reminder", "cancel fixture"), calls)
            time.director.intent(Intent.Close)
            time.advance(TICK)
            assertTrue(probe.isCompleted && production.isCompleted)
        }
    }

    private companion object {
        const val YEAR = 2026
        const val FIRST = 1
        const val TICK = 1L
        const val DEADLINE = 1_000L
    }
}
