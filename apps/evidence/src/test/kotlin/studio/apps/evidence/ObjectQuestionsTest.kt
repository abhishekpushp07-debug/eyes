package studio.apps.evidence

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.apps.evidence.objectviewer.ObjectQuestions
import studio.apps.evidence.objectviewer.SessionHotspots
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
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
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class ObjectQuestionsTest {
    private val id = TitleId("sample")
    private val box = AssetId("box")
    private val photo = AssetId("photo")
    private val pack = episode(OPENING)

    @Test
    fun twoToolsAcceptEveryPartButTheNextPhotoCannotArmTheBox() {
        session().use { run ->
            val player = run.director
            val bridge = player.bridge(pack)
            val first = assertNotNull(bridge.bind(player.state.value))
            bridge.confirm(first, box, "back")
            run.advanceUntilIdle()
            assertEquals(
                "inspect",
                player.state.value.interaction
                    ?.tool,
            )
            val retry = assertNotNull(bridge.bind(player.state.value))
            bridge.confirm(retry, box, "front")
            run.advanceUntilIdle()
            assertEquals(
                "locate",
                player.state.value.interaction
                    ?.tool,
            )
            val second = assertNotNull(bridge.bind(player.state.value))
            bridge.confirm(second, box, "front")
            run.advanceUntilIdle()
            assertEquals(
                "locate",
                player.state.value.interaction
                    ?.tool,
            )
            assertNull(bridge.bind(player.state.value))
            assertNull(player.state.value.lastRejection)
        }
    }

    @Test
    fun aDifferentEpisodeOrReplayCannotReuseTheBinding() {
        session().use { run ->
            val player = run.director
            assertNull(player.bridge(null).bind(player.state.value))
            assertNull(player.bridge(episode(OPENING.inc())).bind(player.state.value))
            val old = player.bridge(pack)
            val token = assertNotNull(old.bind(player.state.value))
            player.intent(Intent.StartEpisode(OPENING))
            player.intent(Intent.Unlock())
            run.advanceUntilIdle()
            val replay = player.state.value
            old.confirm(token, box, "front")
            run.advanceUntilIdle()
            assertSame(replay, player.state.value)
            assertNull(old.bind(replay))
            assertNotNull(player.bridge(pack).bind(replay))
        }
    }

    private fun TitleSession.bridge(source: EpisodePack?): SessionHotspots {
        val scope = ObjectQuestions(this, box, source)
        return SessionHotspots(this, scope::accepts, box, setOf("front", "back"))
    }

    private fun session(): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title(), pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also {
            it.advanceUntilIdle()
            it.director.intent(Intent.SetPace(Pace.INSTANT))
            it.director.intent(Intent.Unlock())
            it.advanceUntilIdle()
        }

    private fun title(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(id, "test", OPENING, api, seasons = emptyList())
        val cast = Cast(listOf(Contact(ContactId("player"), "test", kind = ContactKind.ME)))
        val catalog = CatalogEntry(id, "test", OPENING, "", null, emptyList(), api)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
    }

    private fun episode(number: Int): EpisodePack {
        val date = StoryDate(YEAR, MONTH, DAY)
        val header = PackHeader(id, SeasonId("s1"), number, "test", date, "", release = true)
        val questions = listOf(ask("inspect", box), ask("locate", box), ask("locate", photo))
        return EpisodePack(header, questions.indices.map { Op.Ask(it) } + Op.Lock("test", true), questions)
    }

    private fun ask(
        tool: String,
        asset: AssetId,
    ): InteractionDef {
        val match = OptionDef("A", targets = listOf(Target.Hotspot(asset, "front")))
        return InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Pick", null, listOf(match))
    }

    private companion object {
        const val OPENING = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
    }
}
