package studio.script.compiler

import studio.kernel.AssetId
import studio.script.compiler.report.MediaKind
import studio.script.compiler.report.mediaRows
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Question numbers of the sample.
internal class EpisodeMediaTest {
    private val rows = MediaSample.pack().mediaRows().associateBy { it.item }

    @Test
    fun everyMovingThingHasOneRowWithItsPlainFormAndItsQuestions() {
        assertEquals(listOf("call", "north", "room", "box"), rows.keys.toList())
        assertEquals(MediaKind.entries.toSet(), rows.values.mapTo(mutableSetOf()) { it.kind })
        val room = rows.getValue("room")
        assertEquals(setOf("room", "room-round"), room.rich)
        assertEquals(setOf("room-door"), room.plain.files)
        assertEquals(setOf("lamp", "crate", "by-door"), room.plain.names.keys)
        assertEquals(listOf(0), room.questions)
        assertEquals(listOf(2), rows.getValue("box").questions)
        assertEquals(setOf("box-front", "box-back"), rows.getValue("box").plain.files)
        assertEquals(emptyList(), rows.getValue("call").questions)
    }

    @Test
    fun aFilmOnAWallIsPartOfTheWallAndIsCountedOnce() {
        val wall = rows.getValue("north")
        assertEquals(setOf("cart"), wall.rich)
        assertEquals(setOf("yard-quiet", "gate-quiet", "cart-poster", "cart-strip"), wall.plain.files)
    }

    @Test
    fun aPlainPictureGivesOnlyWhatItShows() {
        val room = rows.getValue("room")
        val lamp = Target.Hotspot(AssetId("room"), "lamp")
        val hidden = Target.Hotspot(AssetId("room"), "drawer")
        assertTrue(room.gives(lamp) && room.gives(Target.Against(ClaimId("c1"), lamp)))
        assertFalse(room.gives(hidden) || room.gives(Target.Against(ClaimId("c1"), hidden)))
        assertFalse(room.gives(Target.Sequence(listOf(lamp, hidden))))
        assertTrue(room.gives(Target.Hotspot(AssetId("elsewhere"), "drawer")))
    }

    @Test
    fun aWordThatIsAlsoTheNameOfAThingIsNotThatThing() {
        val room = rows.getValue("room")
        val words = listOf(Target.Hotspot(AssetId("yard"), "room"), Target.Text("room"))
        assertFalse(room.isAbout(OptionDef("Yes", targets = words)))
        assertTrue(room.isAbout(OptionDef("Yes", targets = words + Target.Hotspot(AssetId("room"), "lamp"))))
    }

    @Test
    fun anEpisodeWithoutAnyHasNoRow() {
        val plain = MediaSample.pack().run { EpisodePack(header, ops, interactions) }
        assertEquals(emptyList(), plain.mediaRows())
    }
}
