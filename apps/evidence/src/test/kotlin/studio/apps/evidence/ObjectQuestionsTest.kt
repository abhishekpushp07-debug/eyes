package studio.apps.evidence

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.objectviewer.ObjectDescription
import studio.apps.evidence.objectviewer.ObjectEntry
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectQuestions
import studio.apps.evidence.objectviewer.SessionHotspots
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.render.scene3d.api.ViewerState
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectQuestionsTest {
    private val id = TitleId("sample")
    private val box = AssetId("box")
    private val photo = AssetId("photo")
    private val pack = episode(OPENING)

    @Test
    fun aRestoredAnswerWaitsForTheNewFrameAndRequiresFreshConfirmation() {
        session().use { run ->
            val player = run.director
            val frame = player.state.value
            val held = sampleInventory(OPENING).single().copy(player = false)
            val scope = player.selectors::clueScope
            val saved = BoardClue(held, scope)
            saved.preview("box", "front", false, FIRST_PAGE)
            val board = BoardState(listOf(held))
            val clue = assertNotNull(BoardClue.restore(saved.save(), board, scope))
            val sample = SampleObject(enabled = false)
            val detail = ObjectDescription("Box", "Two sides")
            val source = ObjectQuestions(player, box, pack)
            val pin = ObjectPin(detail, sample.pin.model, emptyList(), sample.scene, source)
            val entry = ObjectEntry(pin, clue)
            entry.restore(true, SampleObject.FULL)
            val open = assertNotNull(entry.opening)
            entry.bind(open, frame)
            assertNull(open.state.answer)
            assertEquals(saved.save(), clue.save())
            open.update(ViewerState.Showing, SampleObject.FRAME)
            entry.bind(open, frame)
            run.advanceUntilIdle()
            assertSame(frame, player.state.value)
            assertEquals("front", open.state.answer)
            open.state.dismissAnswer()
            entry.bind(open, frame)
            assertNull(open.state.answer)
            open.state.select("front")
            open.state.confirm()
            run.advanceUntilIdle()
            entry.bind(open, player.state.value)
            assertNull(clue.save())
            assertNull(open.state.answer)
            entry.dispose()
        }
    }

    @Test
    fun restoringAThreeDimensionalPickShowsItsSideBeforeAskingForConfirmation() {
        session().use { run ->
            val player = run.director
            val frame = player.state.value
            val held = sampleInventory(OPENING).single().copy(player = false)
            val scope = player.selectors::clueScope
            val saved = BoardClue(held, scope)
            saved.preview("box", "back", false, FIRST_PAGE)
            val clue = assertNotNull(BoardClue.restore(saved.save(), BoardState(listOf(held)), scope))
            val sample = SampleObject(enabled = false)
            val source = ObjectQuestions(player, box, pack)
            val detail = ObjectDescription("Box", "Two sides")
            val pin = ObjectPin(detail, sample.pin.model, boxImages(), sample.scene, source)
            val entry = ObjectEntry(pin, clue)
            entry.restore(false, SampleObject.FULL)
            val open = assertNotNull(entry.opening)
            entry.bind(open, frame)
            run.advanceUntilIdle()
            assertSame(frame, player.state.value)
            assertEquals("back", open.state.answer)
            assertEquals("back", pin.stills[open.photos.index].asset.value)
            open.photos.page(FIRST_PAGE)
            entry.bind(open, frame)
            assertNull(open.state.answer)
            assertEquals(FIRST_PAGE, open.photos.index)
            entry.dispose()
        }
    }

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
        const val FIRST_PAGE = 0
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
    }
}
