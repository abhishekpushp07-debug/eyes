package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ScenePlaybackTest {
    private val title = sample(referenceId).first
    private val source = sample(referenceId).second
    private val place = PlaceId("station")
    private val beats = listOf("Arrive", "Wait", "Leave")
    private val thread = title.cast.threads.first()
    private val ops =
        listOf(
            Op.Scene(place, beats),
            Op.Enter(OpContext.InThread(thread.id)),
            Op.Say(
                title.cast.contacts
                    .first { it.kind != ContactKind.ME && it.id in thread.members }
                    .id,
                Body.Text("After"),
            ),
            Op.Lock("Finish", true),
        )
    private val pack = EpisodePack(source.header, ops)

    @Test
    fun oneTapRevealsOneBeatWithoutPublishingTheRemainder() {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val gap = title.manifest.pacing.bubbleGapMs
        val simulation =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
                { it.state },
            )
        simulation.use { time ->
            val loop = time.director
            loop.onStep(step)
            time.advance(gap)
            assertEquals(HEADER, loop.state.value.revealed)
            assertTrue(checkNotNull(loop.state.value.scene).partialBeats.isEmpty())
            for (prefix in HEADER until beats.size) {
                loop.hurry()
                time.advance(ZERO_MS)
                val state = loop.state.value
                assertEquals(HEADER, state.revealed)
                assertEquals(beats.take(prefix), state.scene?.partialBeats?.toList())
                assertTrue(state.notices.isEmpty())
                assertEquals(HEADER, RevealedWorld(step.world, state.revealed).items(OpContext.InScene).size)
            }
            loop.pause()
            time.advance(gap)
            assertEquals(HEADER, loop.state.value.revealed)
            loop.resume()
            time.advance(gap)
            val lastBeat = loop.state.value
            assertEquals(HEADER.inc(), lastBeat.revealed)
            assertTrue(checkNotNull(lastBeat.scene).partialBeats.isEmpty())
            loop.hurry()
            time.advance(ZERO_MS)
            val phone = loop.state.value
            assertEquals(HEADER.inc(), phone.revealed)
            assertNull(phone.scene)
            assertEquals(DirectorMode.WAITING_FOCUS, phone.mode)
            assertEquals(OpContext.InThread(thread.id), phone.notices.single().context)
        }
    }

    @Test
    fun restoringPartwayThroughANarrationDoesNotRepeatTheFirstBeat() {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val gap = title.manifest.pacing.bubbleGapMs
        val point =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
                { it.state },
            ).use { time ->
                time.director.onStep(step)
                time.advance(gap + gap)
                time.director.snapshot()
            }
        assertEquals(beats.take(HEADER), point.scene?.partialBeats?.toList())
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, restored = point) },
            { it.state },
        ).use { time ->
            time.director.onStep(step)
            time.advance(gap)
            val current = time.director.state.value
            assertEquals(HEADER, current.revealed)
            assertEquals(beats.dropLast(HEADER), current.scene?.partialBeats?.toList())
            time.advance(
                gap +
                    title.manifest.pacing.ceilMs
                        .dec(),
            )
            assertEquals(HEADER.inc(), time.director.state.value.revealed)
            assertNotNull(time.director.state.value.scene)
            time.advance(TICK)
            assertNull(time.director.state.value.scene)
        }
    }

    @Test
    fun everyLineCanBeReadBeforeTheNextOneJoinsIt() {
        lines().use { time ->
            time.advance(title.manifest.pacing.bubbleGapMs + title.manifest.pacing.bubbleGapMs)
            for (shown in HEADER until LINES) {
                assertEquals(shown, time.shownLines())
                time.advance(LINE_MS.dec())
                assertEquals(shown, time.shownLines(), "Line ${shown.inc()} came before line $shown could be read")
                time.advance(TICK)
            }
            assertEquals(LINES, time.shownLines())
        }
    }

    @Test
    fun aTapSkipsTheReadingOfOneLineAndARestoredLineIsReadAgain() {
        val point =
            lines().use { time ->
                time.advance(title.manifest.pacing.bubbleGapMs + title.manifest.pacing.bubbleGapMs)
                for (shown in HEADER until LINES.dec()) {
                    assertEquals(shown, time.shownLines())
                    time.director.hurry()
                    time.advance(ZERO_MS)
                }
                assertEquals(LINES.dec(), time.shownLines())
                time.advance(LINE_MS.dec())
                time.director.snapshot()
            }
        lines(point).use { time ->
            time.advance(LINE_MS.dec())
            assertEquals(LINES.dec(), time.shownLines())
            time.advance(TICK)
            assertEquals(LINES, time.shownLines())
        }
    }

    /** The lines lie in one narration, across two and in a call. All take the same time to read. */
    private fun lines(restored: DirectorSnapshot? = null): VirtualDirector<RevealLoop, DirectorState> {
        val line = "w".repeat((LINE_MS / SECOND_MS * title.manifest.pacing.maxCps).toInt())
        val call = Op.Sys(SysEvent("call.missed", mapOf("text" to line)))
        val rows = listOf(Op.Narrate(listOf(line, line)), Op.Narrate(listOf(line)), call, Op.Narrate(listOf("End")))
        val episode = EpisodePack(source.header, listOf(Op.Scene(place, emptyList())) + rows)
        return play(episode, restored)
    }

    private fun VirtualDirector<RevealLoop, DirectorState>.shownLines(): Int {
        val screen = director.state.value
        // Rows: the place, two lines in one, one, the call, the end.
        val rows = listOf(ZERO, ZERO, TWO, THREE, FOUR, LINES)[screen.revealed]
        return rows + (screen.scene?.partialBeats?.size ?: ZERO)
    }

    @Test
    fun aPlacePinOrEventGetsTheWholeReadingIntervalBeforeTheNotice() {
        val profile = title.manifest.pacing
        val rows = listOf(Op.Scene(place, emptyList()), Op.Grant(source.pins.first().id), Op.Sys(SysEvent("message")))
        for (row in rows) {
            singleRow(row, profile).use { time ->
                time.advance(profile.bubbleGapMs + profile.ceilMs.dec())
                val screen = time.director.state.value
                assertEquals(HEADER, screen.revealed)
                assertNotNull(screen.scene)
                assertTrue(screen.notices.isEmpty())
                time.advance(TICK)
                assertNull(time.director.state.value.scene)
                assertTrue(
                    time.director.state.value.notices
                        .isEmpty(),
                )
                time.advanceUntilIdle()
                assertEquals(
                    OpContext.InThread(thread.id),
                    time.director.state.value.notices
                        .single()
                        .context,
                )
            }
        }
    }

    @Test
    fun aShortProfileOrFasterPlaybackStillLeavesTimeToRead() {
        val row = Op.Scene(place, emptyList())
        val profile = title.manifest.pacing
        for (timing in listOf(profile, profile.copy(ceilMs = SHORT_MS))) {
            singleRow(row, timing).use { time ->
                time.advance(timing.bubbleGapMs)
                if (timing == profile) time.director.setPace(Pace.FAST)
                time.advance(MIN_READ_MS.dec())
                assertNotNull(time.director.state.value.scene)
                time.advance(TICK)
                assertNull(time.director.state.value.scene)
            }
        }
    }

    @Test
    fun theMandatoryHoldCountsTowardReadingTimeAcrossAPause() {
        val profile = title.manifest.pacing
        beforeLock().use { time ->
            val loop = time.director
            time.advance(profile.bubbleGapMs + profile.lockHoldMs.dec())
            loop.hurry()
            time.advance(ZERO_MS)
            assertEquals(DirectorMode.HOLDING, loop.state.value.mode)
            time.advance(TICK)
            loop.pause()
            time.advance(profile.ceilMs)
            loop.resume()
            time.advance(profile.ceilMs - profile.lockHoldMs - TICK)
            assertNotNull(loop.state.value.scene)
            time.advance(TICK)
            assertNull(loop.state.value.scene)
            assertEquals("End", loop.state.value.lockText)
        }
    }

    @Test
    fun afterRestoreATapSkipsTheRemainingReadWithoutRepeatingTheMandatoryHold() {
        val profile = title.manifest.pacing
        val point =
            beforeLock().use { time ->
                time.advance(profile.bubbleGapMs + profile.lockHoldMs)
                time.director.snapshot()
            }
        assertEquals(profile.lockHoldMs, point.elapsedHoldMs)
        beforeLock(point).use { time ->
            time.advance(ZERO_MS)
            assertNotNull(time.director.state.value.scene)
            time.director.hurry()
            time.advance(ZERO_MS)
            assertNull(time.director.state.value.scene)
            assertEquals("End", time.director.state.value.lockText)
        }
    }

    private fun beforeLock(restored: DirectorSnapshot? = null): VirtualDirector<RevealLoop, DirectorState> {
        val episode = EpisodePack(source.header, listOf(Op.Scene(place, emptyList()), Op.Lock("End", true)))
        return play(episode, restored)
    }

    private fun play(
        episode: EpisodePack,
        restored: DirectorSnapshot?,
    ): VirtualDirector<RevealLoop, DirectorState> {
        val time =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, episode, clock, locked = false, restored = restored) },
                { it.state },
            )
        time.director.onStep(CheckedVm.run(episode, World.start(title, episode)))
        return time
    }

    private fun singleRow(
        row: Op,
        profile: PacingProfile,
    ): VirtualDirector<RevealLoop, DirectorState> {
        val episode = EpisodePack(source.header, listOf(row) + ops.drop(HEADER), pins = source.pins)
        val time =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, episode, clock, locked = false, profile = profile) },
                { it.state },
            )
        time.director.onStep(CheckedVm.run(episode, World.start(title, episode)))
        return time
    }

    private companion object {
        const val TICK = 1L
        const val MIN_READ_MS = 2_500L
        const val SHORT_MS = 1_000L
        const val HEADER = 1
        const val ZERO_MS = 0L
        const val LINE_MS = 5_000L
        const val SECOND_MS = 1_000L
        const val ZERO = 0
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val LINES = 5
    }
}
