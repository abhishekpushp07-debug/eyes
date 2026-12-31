package studio.app

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.app.cues.CuePair
import studio.app.cues.CueRouter
import studio.app.cues.CueTarget
import studio.app.cues.Delivery
import studio.app.cues.deliveryFor
import studio.app.cues.resolveCue
import studio.engine.director.DirectorMode
import studio.engine.session.SessionStatus
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.DirectedOverride

internal class CueRouterTest {
    @Test
    fun everyStudioTokenAndDirectorEventResolvesForBothAttentionStates() {
        val events =
            listOf(
                "message.sent",
                "message.incoming",
                "message.elsewhere",
                "member.removed",
                "pin.saved",
                "card.earned",
                "reminder",
                "call",
                "episode.end",
                "fx.shake",
                "sting.removed",
            )
        for (focused in listOf(false, true)) {
            for (id in Sounds.all + events) {
                val pair = requireNotNull(resolveCue(id, focused))
                assertTrue(pair.sound in Sounds.all)
                assertEquals(id, pair.sound in untouched, pair.haptic == null)
            }
            assertEquals(CuePair(Sounds.right, "confirm"), resolveCue("proof.confirm", focused))
            assertEquals(CuePair(Sounds.wrong, "reject"), resolveCue("proof.reject", focused))
            assertEquals(CuePair(null, null), resolveCue("none", focused))
            assertEquals(null, resolveCue("ui.unknown", focused))
        }
        assertEquals(CuePair(Sounds.receive, null), resolveCue("message.incoming", true))
        assertEquals(CuePair(Sounds.removed, "thud"), resolveCue("fx.shake", false))
        assertEquals(CuePair(Sounds.call, "ring"), resolveCue("call", false))
    }

    // A message in front of his eyes needs no touch. The page of a call gives each ring its own touch, with the sound,
    // and the ring at the other end cannot be felt: a touch from here would be a second one, or a wrong one. The room of a
    // hearing does the same with a paper that lands: its knock and its one tick come together from there (HushTest).
    private val untouched = setOf(Sounds.receive, Sounds.ring, Sounds.ringback, Sounds.paper)

    private val calls = mutableListOf<String>()
    private val target =
        object : CueTarget {
            override fun sound(id: String) {
                calls.add(id)
            }

            override fun haptic(id: String) {
                calls.add(id)
            }

            override fun bed(
                id: String?,
                fadeMs: Int,
            ) {
                calls.add("bed")
            }

            override fun tension(level: Float) {
                calls.add("level")
            }
        }
    private val router =
        CueRouter<Int>(
            resolve = { id, focused ->
                when {
                    id != "a" -> null
                    focused -> CuePair("tick", null)
                    else -> CuePair("tone", "pulse")
                }
            },
            output = target,
            debugUnknown = { calls.add(it) },
        )

    @Test
    fun shellTokensDoNotInventSecondTouchesOrBypassPause() {
        val live = CueRouter<Int>(::resolveCue, target)
        live.signal(Sounds.unlock)
        live.signal("soft")
        live.signal("tick")
        live.signal("confirm")
        live.signal("reject")
        live.paused = true
        live.signal(Sounds.lock)
        live.signal("confirm")
        live.paused = false
        live.restoring = true
        live.signal("thud")
        live.signal("reject")
        assertEquals(listOf(Sounds.unlock, "soft", "tick", "confirm", "reject"), calls)
    }

    @Test
    fun directedOverridesRespectContactDefaultsExplicitSilenceAndTheRinger() {
        val alert = DirectedOverride(Sounds.reminder, "pair")
        router.live("a", false, Delivery.BOTH, alert)
        router.live("a", false, Delivery.VIBRATE, alert)
        router.live("a", false, Delivery.SILENT, alert)
        router.live("a", false, Delivery.BOTH, DirectedOverride(null, ""))
        router.live("a", false, Delivery.BOTH, DirectedOverride("", null))
        router.live("a", false, Delivery.BOTH, DirectedOverride("", ""))
        router.paused = true
        router.live("a", false, Delivery.BOTH, alert)
        assertEquals(listOf(Sounds.reminder, "pair", "pair", "tone", "pulse"), calls)
    }

    @Test
    fun systemRingerAppliesToArrivalsBeforeTheContactOverrideAndNeverReplays() {
        val live = CueRouter<Int>(::resolveCue, target)
        val incoming = "message.elsewhere"
        live.cue(Sounds.notify, FIRST, false, deliveryFor(incoming) { AudioManager.RINGER_MODE_VIBRATE })
        live.cue(incoming, SECOND, false, deliveryFor(incoming) { AudioManager.RINGER_MODE_SILENT })
        live.cue(incoming, SECOND, false)
        live.cue("pin.saved", null, true, deliveryFor("pin.saved") { error("not an arrival") })
        assertEquals(listOf("soft", Sounds.pin, "confirm"), calls)
    }

    @Test
    fun liveVisualEventsKeepTheirDistinctTouchesWhenTheRingerOnlyVibrates() {
        val live = CueRouter<Int>(::resolveCue, target)
        val events = listOf("message.incoming", "message.elsewhere", "member.removed", "pin.saved", "reminder", "call")
        for (id in events) {
            val delivery = deliveryFor(id) { AudioManager.RINGER_MODE_VIBRATE }
            live.live(id, id == "message.incoming", delivery)
        }
        assertEquals(listOf("soft", "thud", Sounds.pin, "confirm", "heartbeat", "ring"), calls)
    }

    @Test
    fun aSinglePublishedFrameCanContainSeveralIndependentReveals() {
        val live = CueRouter<Int>(::resolveCue, target)
        live.live("message.incoming", true, Delivery.BOTH)
        live.live("member.removed", false, Delivery.BOTH)
        live.live("pin.saved", false, Delivery.BOTH)
        live.paused = true
        live.live("call", false, Delivery.BOTH)
        assertEquals(listOf(Sounds.receive, Sounds.removed, "thud", Sounds.pin, "confirm"), calls)
    }

    @Test
    fun onlyTheLiveFinalLockCanSoundAtTheEndOfAnEpisode() {
        val final = SessionStatus.EPISODE_ENDED
        assertTrue(visibleForCue(final, DirectorMode.HOLDING))
        assertTrue(visibleForCue(final, DirectorMode.ENDED, "episode.end"))
        assertFalse(visibleForCue(final, DirectorMode.ENDED, "message.incoming"))
        assertFalse(visibleForCue(final, DirectorMode.PAUSED, "episode.end"))
        assertFalse(visibleForCue(SessionStatus.CLOSED, DirectorMode.ENDED, "episode.end"))
    }

    @Test
    fun attentionIsResolvedOnceForBothPaths() {
        router.cue("a", FIRST, true)
        router.cue("a", FIRST, false)
        assertEquals(listOf("tick"), calls)
        router.cue("a", SECOND, false)
        router.cue("a", SECOND, true)
        assertEquals(listOf("tick", "tone", "pulse"), calls)
    }

    @Test
    fun noReplayAfterRestoreOrPauseAndUnknownIdsLogOnce() {
        router.restoring = true
        repeat(COUNT) { router.cue("a", it, false) }
        router.restoring = false
        repeat(COUNT) { router.cue("a", it, true) }
        router.paused = true
        router.cue("a", null, false)
        router.bed(null, FIRST)
        router.tension(MAX)
        assertTrue(calls.isEmpty())
        router.paused = false
        router.cue("?", null, false)
        router.cue("?", null, false)
        assertEquals(listOf("?"), calls)
    }

    @Test
    fun soundCallbackCanPauseOrRestoreBeforeThePairedHaptic() {
        var interrupt: (() -> Unit)? = null
        val output =
            object : CueTarget by target {
                override fun sound(id: String) {
                    target.sound(id)
                    interrupt?.invoke()
                }
            }
        val active = CueRouter<Int>({ _, _ -> CuePair("tone", "pulse") }, output)
        interrupt = { active.paused = true }
        active.cue("a", FIRST, false)
        active.paused = false
        active.cue("a", FIRST, false)
        interrupt = { active.restoring = true }
        active.cue("a", SECOND, false)
        active.restoring = false
        interrupt = null
        active.cue("a", SECOND, false)
        assertEquals(listOf("tone", "tone"), calls)
        active.cue("a", null, false)
        assertEquals(listOf("tone", "tone", "tone", "pulse"), calls)
    }

    @Test
    fun restorationDuringResolutionSuppressesBothOutputsAndConsumesTheItem() {
        var interrupt: (() -> Unit)? = null
        val active =
            CueRouter<Int>(
                resolve = { _, _ ->
                    interrupt?.invoke()
                    CuePair("tone", "pulse")
                },
                output = target,
            )
        interrupt = { active.restoring = true }
        active.cue("a", FIRST, false)
        active.restoring = false
        interrupt = null
        active.cue("a", FIRST, false)
        assertTrue(calls.isEmpty())
        active.cue("a", SECOND, false)
        assertEquals(listOf("tone", "pulse"), calls)
    }

    private companion object {
        const val COUNT = 200
        const val FIRST = 0
        const val SECOND = 1
        const val MAX = 1f
    }
}
