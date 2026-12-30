package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Recap
import studio.engine.director.RevealLoop
import studio.engine.world.World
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
import kotlin.test.assertTrue

internal class PauseResumeTest {
    private val profile = PacingProfile(bubbleGapMs = FULL, minTypingMs = FULL)

    @Test
    fun aPausedGapResumesWithExactlySixHundredMillisecondsLeft() {
        timingDirector(profile).use { v ->
            v.advance(ELAPSED)
            v.director.pause()
            v.advance(AWAY)
            assertEquals(DirectorMode.PAUSED, v.director.state.value.mode)
            assertEquals(NONE, v.director.state.value.revealed)
            v.director.resume()
            v.advance(REMAINING.dec())
            assertEquals(NONE, v.director.state.value.revealed)
            v.advance(TICK)
            assertEquals(FIRST, v.director.state.value.revealed)
            assertEquals(FULL + AWAY, v.timeline().first { it.state.revealed == FIRST }.atMs)
        }
    }

    @Test
    fun interruptedTypingRestartsFromTheBeginning() {
        timingDirector(profile, bubbles = true).use { v ->
            v.advance(FULL + ELAPSED)
            assertTrue(
                v.director.state.value.typing
                    .isNotEmpty(),
            )
            v.director.pause()
            v.advance(AWAY)
            assertEquals(DirectorMode.PAUSED, v.director.state.value.mode)
            v.director.resume()
            v.advance(FULL.dec())
            assertEquals(NONE, v.director.state.value.revealed)
            assertTrue(
                v.director.state.value.typing
                    .isNotEmpty(),
            )
            v.advance(TICK)
            assertEquals(FIRST, v.director.state.value.revealed)
            assertTrue(
                v.director.state.value.typing
                    .isEmpty(),
            )
        }
    }

    @Test
    fun onlyAnAbsenceLongerThanTheCeilingShowsTheRecap() {
        timingDirector(profile).use { time ->
            val hours = Recap.RETURN_AFTER_MS
            for (duration in listOf(TICK, profile.ceilMs, profile.ceilMs.inc(), hours, hours.inc())) {
                time.director.pause()
                time.advance(duration)
                time.director.resume()
                time.advance(NONE.toLong())
                val recap = time.director.state.value.recap
                assertEquals(duration.takeIf { it > profile.ceilMs }, recap?.awayMs)
                assertEquals(duration > hours, recap?.page == true)
            }
        }
    }

    private companion object {
        const val FIRST = 1
        const val NONE = 0
        const val TICK = 1L
        const val FULL = 1_000L
        const val ELAPSED = 400L
        const val REMAINING = 600L
        const val AWAY = 5_000L
    }
}

/** A real VM step ending at a choice so that no later lock or composer adds another wait. */
internal fun timingDirector(
    profile: PacingProfile,
    count: Int = ONE_ITEM,
    bubbles: Boolean = false,
    holdSeconds: Int? = null,
): VirtualDirector<RevealLoop, DirectorState> {
    val (title, base) = sample()
    val speaker = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    val context =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    val line = if (bubbles) Op.Say(speaker.id, Body.Text("A")) else Op.Sys(SysEvent("ledger.open"))
    val ops = listOf(Op.Enter(context)) + List(count) { line } + Op.Ask(FIRST_CHOICE)
    val direction =
        if (holdSeconds == null) {
            emptyMap()
        } else {
            mapOf("stage.${ops.indexOf(line)}" to buildJsonObject { put("hold", holdSeconds) })
        }
    val pack = EpisodePack(base.header, ops, base.interactions, direction = direction)
    val step = CheckedVm.run(pack, World.start(title, pack))
    assertEquals(count, step.world.seq)
    return VirtualDirector(
        { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false, profile = profile) },
        { it.state },
    ).also {
        it.director.focus(context)
        it.director.onStep(step)
        it.advance(START_TIME)
    }
}

private const val ONE_ITEM = 1
private const val FIRST_CHOICE = 0
private const val START_TIME = 0L
