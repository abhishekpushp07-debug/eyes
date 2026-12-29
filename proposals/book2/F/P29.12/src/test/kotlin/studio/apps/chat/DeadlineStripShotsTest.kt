package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.apps.chat.live.DeadlineStrip
import studio.apps.chat.live.DeadlineStrip.Site
import studio.kernel.StoryInstant

/** Draw arguments for the future Android goldens. */
internal class DeadlineStripShotsTest {
    private val strip = DeadlineStrip(1000, 1000, StoryInstant(125)).apply { anchor(0, 1000, Any()) }

    private fun line(ms: Long, reduced: Boolean = false, header: Boolean = true) = buildList {
        strip.draw(header, reduced, { ms }) { site, fraction, alert -> add(Triple(site, fraction, alert)) }
    }.single()

    @Test fun fullHalfLastFifthAndTravellingBar() {
        assertEquals("02:05", strip.titleLabel)
        assertEquals(Triple(Site.HEADER, 1f, false), line(0))
        assertEquals(Triple(Site.HEADER, 0.5f, false), line(500))
        assertEquals(Triple(Site.HEADER, 0.201f, false), line(799))
        assertEquals(Triple(Site.HEADER, 0.2f, true), line(800))
        assertEquals(Triple(Site.QUESTION_BAR, 0.2f, true), line(800, header = false))
    }

    @Test fun reducedMotionStepsOnlyOnTenthsOnEitherSurface() {
        for (header in listOf(false, true)) {
            val levels = (0L..1000L).map { line(it, true, header).second }.distinct()
            assertEquals((10 downTo 0).map { it / 10f }, levels)
        }
        assertEquals(Triple(Site.HEADER, 0.6f, false), line(499, true))
        assertEquals(Triple(Site.HEADER, 0.5f, false), line(500, true))
        assertEquals(Triple(Site.HEADER, 0.1f, true), line(999, true))
    }
}
