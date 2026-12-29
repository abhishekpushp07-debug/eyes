package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.kept
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint
import studio.script.model.scene.RoomThings
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
import studio.script.model.scene.StandingPoint

/**
 * One finger, three ways to see the room. The model finds a name by the nearest hold, a picture by the region under the
 * finger. Only the name goes on, so all roads through the tiers have to end in the same world.
 */
internal class PlaceTiersTest {
    private enum class Tier { FULL, ROUND, STILL }

    private class Hold(
        val id: String,
        val at: RoomPoint,
        val reach: Int,
    )

    private class Touch(
        val ask: Ask,
        vararg val names: String,
    )

    private val title = PlaceTitle.title
    private val pack = PlaceTitle.bound
    private val place = PlaceTitle.place
    private val threes =
        Tier.entries.flatMap { a -> Tier.entries.flatMap { b -> Tier.entries.map { c -> listOf(a, b, c) } } }

    private val right =
        listOf(Touch(Ask.TOUCH, "square"), Touch(Ask.STAND, "c"), Touch(Ask.TAPE, "hatch-a", "hatch-b"))
    private val back =
        listOf(Touch(Ask.TOUCH, "square"), Touch(Ask.STAND, "c"), Touch(Ask.TAPE, "hatch-b", "hatch-a"))
    private val wrong =
        listOf(
            listOf(Touch(Ask.TOUCH, "crate"), Touch(Ask.TOUCH, "ladder"), Touch(Ask.TOUCH, "square")),
            listOf(Touch(Ask.STAND, "b")),
            listOf(
                Touch(Ask.TAPE, "hatch-c", "hatch-a"),
                Touch(Ask.TAPE, "crate-a", "crate-b"),
                Touch(Ask.TAPE, "window-b", "window-a"),
                Touch(Ask.TAPE, "hatch-c", "hatch-b"),
            ),
        )

    private fun PlaceRef.holds(ask: Ask): List<Hold> =
        when (ask) {
            Ask.TOUCH -> things.spots.map { Hold(it.id, it.at, it.reach) }
            Ask.STAND -> stands.map { Hold(it.id, it.eye, NEAR) }
            Ask.TAPE -> things.tape.map { Hold(it.id, it.at, NEAR) }
        }

    /** The finger comes down a little beside the thing. */
    private fun PlaceRef.inModel(
        ask: Ask,
        name: String,
    ): String? {
        val finger =
            holds(ask).first { it.id == name }.at.run {
                copy(
                    at = PlanPoint(at.x + SLIP, at.y - SLIP),
                    up =
                        up + SLIP,
                )
            }
        return holds(ask)
            .filter { distance(it.at, finger) <= it.reach }
            .minByOrNull { distance(it.at, finger) }
            ?.id
    }

    /** A stand is answered from where the player is, so it is known by the picture he sees. */
    private fun PlaceRef.inPicture(
        ask: Ask,
        name: String,
        shown: (StandPictures) -> StandPicture?,
    ): String? {
        val pictures = stands.associate { it.id to it.pictures?.let(shown) }
        if (ask == Ask.STAND) return pictures.entries.single { it.value?.asset == pictures.getValue(name)?.asset }.key
        val picture = pictures.values.filterNotNull().find { seen -> seen.regions.any { it.id == name } } ?: return null
        val (x, y) = picture.regions.first { it.id == name }.inside()
        return picture.regions
            .filter { region -> holds(ask).any { it.id == region.id } && region.covers(x, y) }
            .minByOrNull { it.coords.drop(EDGES).reduce(Double::times) }
            ?.id
    }

    private fun ImageRegion.inside(): Pair<Double, Double> {
        val (x, y, width, height) = coords
        return x + width * ASIDE to y + height * ASIDE
    }

    private fun ImageRegion.covers(
        x: Double,
        y: Double,
    ): Boolean {
        val (left, top, width, height) = coords
        return x in left..left + width && y in top..top + height
    }

    private fun PlaceRef.found(
        tier: Tier,
        ask: Ask,
        name: String,
    ): String? =
        when (tier) {
            Tier.FULL -> inModel(ask, name)
            Tier.ROUND -> inPicture(ask, name) { it.round }
            Tier.STILL -> inPicture(ask, name) { it.still }
        }

    private fun Touch.target(tier: Tier): Target? =
        Places.answer(place, ask, names.map { checkNotNull(place.found(tier, ask, it)) { "$tier $it" } })

    /** Plays the questions in turn, each one wholly in its own tier. */
    private fun world(
        tiers: List<Tier>,
        asked: List<List<Touch>>,
    ): World {
        val given = tiers.zip(asked).flatMap { (tier, touches) -> touches.map { checkNotNull(it.target(tier)) } }
        val end =
            given.fold(Vm.run(pack, World.start(title, pack))) { step, target ->
                val question = (step.block as Block.NeedsChoice).interaction
                checkNotNull(Vm.apply(pack, step.world, Input.Submit(question, target)).getOrNull())
            }
        assertEquals(Block.NeedsSend, end.block)
        return end.world
    }

    /** The one hash of all mixes. */
    private fun hash(asked: List<List<Touch>>): String {
        val hashes = threes.map { WorldHash.of(world(it, asked)) }
        assertEquals(MIXES, hashes.size)
        return hashes.distinct().single()
    }

    @Test
    fun everyMixOfTiersEndsInTheSameWorld() {
        assertEquals(MIXES, threes.distinct().size)
        val good = hash(right.map(::listOf))
        assertEquals("the tape has no direction", good, hash(back.map(::listOf)))
        assertNotEquals("the hash tells right from wrong", good, hash(wrong))
    }

    /** A round strip is low, so a point at its foot may be in none of them. It is never taken for another one. */
    @Test
    fun aTierFindsTheNameOrNothing() {
        for (ask in Ask.entries) {
            for (name in place.holds(ask).map { it.id }) {
                assertEquals(
                    "$ask $name",
                    listOf(name, name),
                    listOf(Tier.FULL, Tier.STILL).map { place.found(it, ask, name) },
                )
                assertTrue("$ask $name", place.found(Tier.ROUND, ask, name) in listOf(name, null))
            }
        }
    }

    @Test
    fun everyOptionCanBeGivenInEveryTier() {
        for (tier in Tier.entries) {
            for (option in pack.interactions.flatMap { it.options }) {
                assertTrue("$tier: ${option.label}", option.targets.any { place.reachable(tier, it) })
            }
        }
    }

    private fun PlaceRef.reachable(
        tier: Tier,
        target: Target,
    ): Boolean {
        val reading = Places.kept(this, target)
        if (reading != null) return listOf(reading.from, reading.to).all { found(tier, Ask.TAPE, it) == it }
        val name = (target as Target.Hotspot).region
        val ask = if (stands.any { it.id == name }) Ask.STAND else Ask.TOUCH
        return found(tier, ask, name) == name
    }

    @Test
    fun aRegionThatIsNoNameOfThePlaceIsRefusedInEveryTier() {
        val strange = place.withStranger()
        for (tier in Tier.entries) {
            val name = checkNotNull(strange.found(tier, Ask.TOUCH, STRANGER)) { "the finger does find it in $tier" }
            for (ask in Ask.entries) assertNull("$tier $ask", Places.answer(place, ask, listOf(name)))
            assertNull(Places.answer(place, Ask.TAPE, listOf(name, "hatch-a")))
        }
    }

    @Test
    fun aNameOfAnotherKindIsNoAnswerEither() {
        val misfits =
            mapOf(
                Ask.TOUCH to listOf(listOf("hatch-a"), listOf("c"), listOf("square", "crate"), emptyList()),
                Ask.STAND to listOf(listOf("square"), listOf("hatch-a"), listOf("a", "c")),
                Ask.TAPE to
                    listOf(listOf("hatch-a"), listOf("hatch-a", "hatch-a"), listOf("hatch", "crate"), listOf("a", "c")),
            )
        for ((ask, given) in misfits) for (names in given) assertNull("$ask $names", Places.answer(place, ask, names))
        assertNotNull(Places.answer(place, Ask.TAPE, listOf("hatch-a", "crate-a")))
    }

    private fun PlaceRef.withStranger(): PlaceRef {
        fun StandPicture.more() = StandPicture(asset, regions + ImageRegion(STRANGER, "rect", CORNER, null))
        val seen =
            stands.map { stand ->
                val pictures = stand.pictures?.let { StandPictures(it.still.more(), it.round?.more()) }
                StandingPoint(stand.id, stand.label, stand.eye, stand.facing, pictures)
            }
        val spots =
            things.spots +
                PlaceSpot(
                    STRANGER,
                    "Shelf",
                    things.spots
                        .first()
                        .at
                        .copy(up = FAR),
                    NEAR,
                )
        return PlaceRef(id, label, floors, seen, RoomThings(spots, things.tape))
    }

    private companion object {
        const val MIXES = 27
        const val STRANGER = "shelf"
        const val NEAR = 25
        const val FAR = 220
        const val SLIP = 4
        const val ASIDE = 0.4
        const val EDGES = 2
        const val EDGE = 0.98
        const val TINY = 0.01
        val CORNER = listOf(EDGE, EDGE, TINY, TINY)
    }
}
