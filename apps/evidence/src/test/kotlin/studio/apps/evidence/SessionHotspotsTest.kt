package studio.apps.evidence

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.SessionHotspots
import studio.apps.evidence.objectviewer.StillsViewer
import studio.engine.director.Pace
import studio.engine.query.InteractionView
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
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

internal class SessionHotspotsTest {
    private val model = AssetId("model")
    private val photo = AssetId("photo")
    private val regions = setOf("front", "back")
    private val id = TitleId("sample")

    @Test
    fun missFromStillsAndSuccessFromTheModelUseDifferentTokensEvenWithTheSamePrompt() {
        session().use { run ->
            val session = run.director
            val bridge = SessionHotspots(session, TOOL, model, regions)
            val viewer = ObjectViewerState(model, false, {}, bridge::confirm)
            val stills = StillsViewer(mapOf(photo to regions), viewer)
            val before = session.state.value
            val first = requireNotNull(bridge.bind(before))
            viewer.question(first)
            stills.visibleImage(photo)
            stills.tapped(photo, "back")
            assertEquals("back", viewer.answer)
            assertSame(before, session.state.value)
            viewer.confirm()
            assertNull(bridge.bind(before))
            bridge.confirm(first, model, "front")
            run.advanceUntilIdle()
            val after = session.state.value
            assertEquals(before.interaction, after.interaction)
            assertNotSame(before.view, after.view)
            assertNull(bridge.bind(before))
            val next = requireNotNull(bridge.bind(after))
            assertNotSame(first, next)
            val scene = ObjectViewerState(model, true, {}, bridge::confirm)
            scene.question(next)
            scene.firstFrame(START)
            scene.picked(requireNotNull(scene.beginPick()), "front")
            scene.confirm()
            run.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            assertNull(session.state.value.lastRejection)
            assertNull(bridge.bind(session.state.value))
        }
    }

    @Test
    fun identicalQuestionAfterReplayDoesNotAcceptAnOldConfirmation() {
        session().use { run ->
            val session = run.director
            val bridge = SessionHotspots(session, TOOL, model, regions)
            val before = session.state.value
            val first = requireNotNull(bridge.bind(before))
            val seen = mutableListOf<InteractionView?>()
            run.observe(session.selectors.interaction) { seen.add(it) }
            session.intent(Intent.StartEpisode(OPENING))
            session.intent(Intent.Unlock())
            run.advanceUntilIdle()
            val replay = session.state.value
            assertEquals(listOf(before.interaction), seen)
            assertNotSame(before.view, replay.view)
            bridge.confirm(first, model, "front")
            val next = requireNotNull(bridge.bind(replay))
            assertNotSame(first, next)
            bridge.confirm(first, model, "front")
            run.advanceUntilIdle()
            assertSame(replay, session.state.value)
            bridge.confirm(next, model, "front")
            run.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    @Test
    fun ownerInvalidatesBeforeQueuingReplayEvenWhenTheOldPromptIsStillPublished() {
        session().use { run ->
            val session = run.director
            val bridge = SessionHotspots(session, TOOL, model, regions)
            val before = session.state.value
            val selected = requireNotNull(bridge.bind(before))
            bridge.close()
            session.intent(Intent.StartEpisode(OPENING))
            session.intent(Intent.Unlock())
            assertSame(before, session.state.value)
            bridge.confirm(selected, model, "front")
            run.advanceUntilIdle()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertNull(session.state.value.lastRejection)
            assertNull(bridge.bind(session.state.value))
        }
    }

    @Test
    fun pauseAndCloseBlockAnswersEvenIfTheSessionRetainsTheLastInteraction() {
        session().use { run ->
            val session = run.director
            val bridge = SessionHotspots(session, TOOL, model, regions)
            val before = session.state.value
            val first = requireNotNull(bridge.bind(before))
            session.intent(Intent.Pause)
            run.advanceUntilIdle()
            bridge.confirm(first, model, "front")
            assertNull(bridge.bind(session.state.value))
            run.advanceUntilIdle()
            assertNull(session.state.value.lastRejection)
            session.intent(Intent.Resume)
            run.advanceUntilIdle()
            val next = requireNotNull(bridge.bind(session.state.value))
            assertNotSame(first, next)
            session.intent(Intent.Close)
            run.advanceUntilIdle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
            assertEquals(before.interaction, session.state.value.interaction)
            assertNull(bridge.bind(session.state.value))
        }
    }

    @Test
    fun onlyTheDeclaredToolCanUseTheOriginalRegionsAndModel() {
        session().use { run ->
            val session = run.director
            val state = session.state.value
            assertNull(SessionHotspots(session, "other", model, regions).bind(state))
            assertNull(SessionHotspots(session, TOOL, model, emptySet()).bind(state))
            val source = regions.toMutableSet()
            val bridge = SessionHotspots(session, TOOL, model, source)
            source.clear()
            source.add("extra")
            val current = requireNotNull(bridge.bind(state))
            bridge.confirm(current, photo, "front")
            bridge.confirm(current, model, "extra")
            run.advanceUntilIdle()
            assertSame(state, session.state.value)
            assertSame(current, bridge.bind(state))
            bridge.confirm(current, model, "front")
            run.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    @Test
    fun queuedReplayRejectsTheOldSubmissionEvenAfterUnlockingTheSameQuestion() {
        session().use { run ->
            val session = run.director
            val receipts = mutableListOf<Boolean>()
            val bridge = SessionHotspots(session, TOOL, model, regions, receipts::add)
            val before = session.state.value
            val first = requireNotNull(bridge.bind(before))
            session.intent(Intent.StartEpisode(OPENING))
            session.intent(Intent.Unlock())
            bridge.confirm(first, model, "front")
            run.advanceUntilIdle()
            val replay = session.state.value
            assertTrue(replay.playback > before.playback)
            assertEquals(before.interaction, replay.interaction)
            assertEquals(listOf(false), receipts)
            assertNull(replay.lastRejection)
            val current = requireNotNull(bridge.bind(replay))
            bridge.confirm(current, model, "front")
            bridge.confirm(current, model, "front")
            run.advanceUntilIdle()
            assertEquals(listOf(false, true), receipts)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    @Test
    fun pauseQueuedBeforeSubmissionReturnsARejectionAndResumeAllowsAFreshPick() {
        session().use { run ->
            val session = run.director
            val receipts = mutableListOf<Boolean>()
            val bridge = SessionHotspots(session, TOOL, model, regions, receipts::add)
            val original = requireNotNull(bridge.bind(session.state.value))
            session.intent(Intent.Pause)
            bridge.confirm(original, model, "front")
            run.advanceUntilIdle()
            assertNull(bridge.bind(session.state.value))
            assertEquals(listOf(false), receipts)
            assertNull(session.state.value.lastRejection)
            session.intent(Intent.Resume)
            run.advanceUntilIdle()
            val current = requireNotNull(bridge.bind(session.state.value))
            bridge.confirm(original, model, "front")
            bridge.confirm(current, model, "front")
            run.advanceUntilIdle()
            assertEquals(listOf(false, true), receipts)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    private fun session(): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title(), episode(), clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { run ->
            run.advanceUntilIdle()
            val before = run.director.state.value
            assertTrue(before.director.locked)
            assertNull(SessionHotspots(run.director, TOOL, model, regions).bind(before))
            run.director.intent(Intent.SetPace(Pace.INSTANT))
            run.director.intent(Intent.Unlock())
            run.advanceUntilIdle()
        }

    private fun title(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(id, "test", VERSION, api, seasons = emptyList())
        val cast = Cast(listOf(Contact(ContactId("player"), "test", kind = ContactKind.ME)))
        val catalog = CatalogEntry(id, "test", VERSION, "", null, emptyList(), api)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
    }

    private fun episode(): EpisodePack {
        val day = StoryDate(YEAR, MONTH, DAY)
        val header = PackHeader(id, SeasonId("s1"), OPENING, "test", day, "", release = true)
        val match = OptionDef("A", targets = listOf(Target.Hotspot(model, "front")))
        val prompt = InteractionDef(Presentation.TOOL, TOOL, Resolution.COMMIT, "Pick", null, listOf(match))
        return EpisodePack(header, listOf(Op.Ask(QUESTION), Op.Lock("test", true)), listOf(prompt))
    }

    private companion object {
        const val TOOL = "spot"
        const val VERSION = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
        const val OPENING = 1
        const val START = 0L
        const val QUESTION = 0
    }
}
