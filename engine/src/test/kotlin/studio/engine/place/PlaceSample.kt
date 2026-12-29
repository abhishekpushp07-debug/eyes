package studio.engine.place

import studio.engine.EngineFixture
import studio.engine.sample
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint
import studio.script.model.scene.RoomThings
import studio.script.model.scene.SpotOpens
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
import studio.script.model.scene.StandingPoint
import studio.script.model.scene.TapePoint
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable

/** A room of four by three metres with three things, two stands and four points for the tape. */
@Suppress("MagicNumber") // Fixed room.
internal object PlaceSample {
    val key = PinId("P05")
    val later = PinId("P07")
    val list = AssetId("list")
    private val things = listOf("box", "sack", "book")
    private val points = listOf("gap-left", "gap-right", "box-left", "box-right")

    private fun still(stand: String) =
        StandPicture(
            AssetId("cell-$stand"),
            (things + points).mapIndexed { i, id -> ImageRegion(id, "rect", listOf(0.1 * i, 0.1, 0.1, 0.1), id) },
        )

    fun at(
        x: Int,
        up: Int = 0,
    ) = RoomPoint("ground", PlanPoint(x, 100), up)

    val cell =
        PlaceRef(
            AssetId("cell"),
            "The cell",
            listOf(FloorPlan("ground", PlanFrame(400, 300), emptyList())),
            listOf("a", "b").map { StandingPoint(it, it, at(50, 160), 0, StandPictures(still(it))) },
            RoomThings(
                listOf(
                    PlaceSpot("box", "Box", at(100), 30, SpotOpens.Pin(later)),
                    PlaceSpot("sack", "Sack", at(200), 30, SpotOpens.Note("Empty")),
                    PlaceSpot("book", "Book", at(300), 30, SpotOpens.File(list)),
                ),
                listOf(
                    TapePoint("gap-left", "Gap, left", at(100)),
                    TapePoint("gap-right", "Gap, right", at(160)),
                    TapePoint("box-left", "Box, left", at(200)),
                    TapePoint("box-right", "Box, right", at(320)),
                ),
            ),
        )

    fun ask(vararg options: Target?) =
        InteractionDef(
            Presentation.TOOL,
            "place",
            Resolution.RETRY,
            "Where?",
            null,
            options.mapIndexed { i, target -> OptionDef("Option $i", targets = listOfNotNull(target)) },
        )

    /** A step to take, the key, one question, the later pin and one more step. */
    fun episode(
        question: InteractionDef,
        place: PlaceRef = cell,
    ): EngineFixture {
        val (title, source) = sample()
        val step = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("On")))
        val ops =
            listOf(Op.Enter(OpContext.InScene), Op.Ask(0), Op.Grant(key), Op.Ask(1), Op.Grant(later), Op.Ask(2)) +
                Op.Lock("End", true)
        val pins = listOf(key, later).map { PinDef(it, it.value, "A thing to keep") }
        val pack = EpisodePack(source.header, ops, listOf(step, question, step), pins = pins)
        return title to
            pack.withTables(
                emptyMap(),
                PlaceTable.TABLE.run {
                    mapOf(name to encode(PlaceTable(listOf(PlaceEntry(key, place)))))
                },
            )
    }
}
