package studio.ui.phone

import studio.kernel.ContentHash
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CHECKPOINTS = 6

internal data class OpeningCheckpoint<C : Any>(
    val focus: C?,
    val lock: List<NoticeGroup<C>>,
    val banner: Arrival<C>?,
    val badges: Map<ThreadId, Int>,
    val clock: StoryClock,
)

internal data class OpeningTrace<C : Any>(
    val checkpoints: List<OpeningCheckpoint<C>>,
    val world: ContentHash,
)

/** Compare private local observations without printing names, previews, IDs or hashes into test reports. */
internal object OpeningComparison {
    fun <C : Any> compare(
        engine: OpeningTrace<C>,
        ui: OpeningTrace<C>,
    ) {
        assertEquals(CHECKPOINTS, engine.checkpoints.size, "engine observations")
        assertEquals(CHECKPOINTS, ui.checkpoints.size, "UI observations")
        engine.checkpoints.zip(ui.checkpoints).forEachIndexed { index, (expected, actual) ->
            val at = "checkpoint ${index.inc()}"
            assertTrue(expected.focus == actual.focus, "$at focus")
            assertTrue(expected.lock == actual.lock, "$at lock rows")
            assertTrue(expected.banner == actual.banner, "$at banner")
            assertTrue(expected.badges == actual.badges, "$at badges")
            assertTrue(expected.clock == actual.clock, "$at minute")
        }
        assertTrue(engine.world == ui.world, "opening world hash")
    }
}
