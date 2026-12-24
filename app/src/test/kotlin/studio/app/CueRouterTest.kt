package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.app.cues.CuePair
import studio.app.cues.CueRouter
import studio.app.cues.CueTarget

internal class CueRouterTest {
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
