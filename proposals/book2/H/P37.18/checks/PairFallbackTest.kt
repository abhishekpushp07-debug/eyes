package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.card.ObjectPinCard
import studio.apps.evidence.card.ObjectPinCard.Origin
import studio.apps.evidence.card.ObjectPinCard.State
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.Side
import studio.render.scene3d.api.ViewPose

/** A synthetic caller which needs both slots live or declines the launch. */
internal class PairFallbackTest {
    @Test
    fun oneByteTooMuchReleasesTheFirstSlotBeforeReturningToTheOriginalStill() {
        val opening = Origin("p", "z", "front")
        val pose = ViewPose(0f, 0f, 1f, opening.state, 0f, 0f)
        fun item(id: String, still: String) =
            ObjectPair.Item(id, 1.0, pose, listOf(ObjectPair.Still(still, pose)), 32L)

        for (peak in listOf(109_999_999L, 110_000_000L)) {
            val loads = mutableListOf<Side>()
            val fallback = mutableListOf<Origin>()
            val slots = ObjectPair.BufferViewer(
                sharedBytes = { peak - 2 * 32 - 4 },
                layout = { _, _ -> ObjectPair.Growth(32, 4) },
                load = { side, _, _, _ -> loads.add(side) },
            )
            lateinit var tap: () -> Unit
            lateinit var pair: ObjectPair
            val host = object : ObjectPinCard.Host {
                override val canTurn = true
                override fun detail(origin: Origin, view: () -> Unit) {
                    tap = view
                }

                override fun tryViewer(origin: Origin): Boolean {
                    assertEquals(opening, origin)
                    pair = ObjectPair(
                        item(origin.pin, origin.still), item("q", "other"), ObjectPair.Tier.Reference, slots,
                    )
                    val live = pair.frames(100.0).all { it.live }
                    if (!live) pair.close()
                    return live
                }

                override fun stills(origin: Origin) {
                    Side.entries.forEach { assertNull(slots.pixels(it)) }
                    fallback.add(origin)
                }
            }
            val card = ObjectPinCard({ it }, host).bind("p", listOf(State("z", listOf("front", "side"))))!!
            card.open()
            val stale = tap
            card.open()
            stale()
            assertTrue(loads.isEmpty())
            tap()
            tap()
            val fits = peak < 110_000_000L
            assertEquals(if (fits) Side.entries else listOf(Side.Upper), loads)
            assertEquals(if (fits) emptyList() else listOf(opening), fallback)
            pair.close()
        }
    }
}
