package studio.script.compiler

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.bind.SceneTargetBinding
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.report.PlaceBrief
import studio.script.model.PlaceDef
import studio.script.model.ir.Target

class PlaceBriefTest {
    @get:Rule val temp = TemporaryFolder()
    private val dir get() = temp.root.toPath()
    private val art = AssetId("wide")
    private val detail = AssetId("detail")
    private val room = PlaceDef(PlaceId("room"), "Room", art, AssetId("depth"), "hum")
    private val ref = SourceRef("sample", 7)
    private val option = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "Long label", "", emptyList(), ref)
    private val items = listOf(
        Item.Note("  A, \"B\"  ", false, ref),
        Item.Event("One. Two.", ref.copy(line = 8)),
        Item.Choice("?", listOf(option), ref.copy(line = 9)),
    )
    private val scene = SceneBinding(0, null, room.id, null, "in-hand", "free", "none", ref)
    private val run = SceneBinding.bind(items, mapOf(room.id to room), listOf(scene), emptyMap()) { null }
        .getOrNull()!!.single()

    private fun visit(number: Int, asset: AssetId? = null, index: Int = 0) = PlaceBrief.visit(
        EpisodeAst(number, "", StoryDate(2020, 1, 1), "", items), run, asset,
        mapOf(2 to SceneTargetBinding.Bound(mapOf("edge" to index), true)),
        { (it as? Item.Note)?.text }, { it.text.substringBefore(" ") },
    )

    @Test fun sevenPlacesPreserveSourceAndRegionZero() {
        val places = listOf(room) + (1..6).map { PlaceDef(PlaceId("p$it"), "P") }
        val visits = places.map { visit(2).copy(place = it.id) }
        assertEquals(PlaceBrief.Counts(6, 0), PlaceBrief.write(dir, places, visits, setOf(art)))
        for (kind in listOf("art", "sound")) {
            val rows = Files.readAllLines(dir.resolve("place-$kind.csv")).drop(1)
            assertEquals(7, rows.size)
            assertTrue(rows.all { it.endsWith("\"2:7,2:8,2:9\",\"  A, \"\"B\"\"  \",\"One.\"") })
            if (kind == "art") assertTrue(rows.first().contains("\"true\",\"edge: Long label\",\"false\""))
        }
        assertEquals("\"6\",\"0\"", Files.readAllLines(dir.resolve("place-release.csv")).last())
    }

    @Test fun overrideUsesSeparateArtAndSharedRoomTone() {
        val visits = listOf(visit(1), visit(2, detail), visit(3, detail))
        assertEquals(PlaceBrief.Counts(0, 1), PlaceBrief.write(dir, listOf(room), visits, setOf(art)))
        val rows = Files.readString(dir.resolve("place-art.csv"))
        assertEquals(1, Regex("\"detail\"").findAll(rows).count())
        assertTrue(rows.contains("\"2:7,2:8,2:9,3:7,3:8,3:9\""))
        assertTrue(rows.contains("\"1:7,1:8,1:9,2:7,2:8,2:9,3:7,3:8,3:9\""))
        val audio = Files.readString(dir.resolve("place-sound.csv"))
        assertTrue(audio.contains("\"hum\",\"1:7,1:8,1:9,2:7,2:8,2:9,3:7,3:8,3:9\""))
        assertTrue(audio.contains("\"One.\nOne.\nOne.\""))
    }

    @Test fun coverageCountsQuestionsInsteadOfRegionsAcrossOverrides() {
        val source = items.take(2) + Item.Choice("?", listOf(option, option.copy(label = "Second")), ref)
        val span = SceneBinding.bind(source, mapOf(room.id to room), listOf(scene), emptyMap()) { null }
            .getOrNull()!!.single()
        fun bound(number: Int, override: AssetId?): PlaceBrief.Visit {
            val image = override ?: art
            val regions = listOf("edge", "center")
            val result = SceneTargetBinding.bind(
                span, source, 2, room, override, regions.map { Target.Hotspot(image, it) },
                mapOf(image to regions), setOf(art), ref,
            ).getOrNull()!!
            return PlaceBrief.visit(
                EpisodeAst(number, "", StoryDate(2020, 1, 1), "", source), span, override,
                mapOf(2 to result), { null }, { null },
            )
        }
        val visits = listOf(bound(1, null), bound(2, detail), bound(3, detail))
        val unused = PlaceDef(PlaceId("other"), "Other")
        PlaceBrief.write(dir, listOf(room, unused), visits, setOf(art))
        assertEquals(
            listOf("\"room\",\"3\",\"2\"", "\"other\",\"0\",\"0\""),
            Files.readAllLines(dir.resolve("place-coverage.csv")).drop(1),
        )
    }

    @Test fun rejectUnboundRowsBeforeWriting() {
        assertFailsWith<IllegalArgumentException> { visit(1, index = 1) }
        assertFailsWith<IllegalArgumentException> { PlaceBrief.write(dir, emptyList(), listOf(visit(1)), emptySet()) }
        assertTrue(temp.root.list()!!.isEmpty())
    }
}
