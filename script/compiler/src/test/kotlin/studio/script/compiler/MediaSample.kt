package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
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
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
import studio.script.model.scene.StandingPoint
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable

/** One episode with a room, an object, a film in a chat and a wall of two cameras. Each has one question or none. */
@Suppress("MagicNumber") // Fixed sample.
internal object MediaSample {
    private val door = RoomPoint("ground", PlanPoint(100, 100), 100)

    /** The room shows [seen] in its only still. */
    fun room(vararg seen: String = arrayOf("lamp", "crate")): PlaceRef {
        val regions = seen.map { ImageRegion(it, "rect", listOf(0.1, 0.1, 0.2, 0.2), it) }
        val pictures = StandPictures(StandPicture(AssetId("room-door"), regions), StandPicture(AssetId("room-round")))
        val spots = listOf("lamp", "crate").map { PlaceSpot(it, it, door, 20) }
        val stand = StandingPoint("by-door", "By the door", door, 0, pictures)
        val floor = FloorPlan("ground", PlanFrame(400, 400), emptyList())
        return PlaceRef(AssetId("room"), "A room", listOf(floor), listOf(stand), RoomThings(spots))
    }

    fun film(id: String): FilmDef =
        FilmDef(
            AssetId(id),
            FilmSize(100, 25, 960, 540),
            FilmStills(AssetId("$id-poster"), FilmStrip(AssetId("$id-strip"), 2, 2)),
        )

    private val quiet = WallFeed("yard", "Yard", FeedCamera(AssetId("yard-quiet")))
    private val busy =
        WallFeed("gate", "Gate", FeedCamera(AssetId("gate-quiet")), FeedRecord(listOf(FeedFilm(AssetId("cart"), 0))))
    private val wall = WallSpec("north", 1, WallSpan(StoryInstant(1_000), 60_000), listOf(quiet, busy))

    private val box =
        """{"pin":"P01","asset":"box","stills":[
            {"asset":"box-front","regions":[{"id":"front","coords":[0.5,0.5,0.1]}]},{"asset":"box-back"}]}"""

    private fun touch(
        asset: String,
        vararg names: String,
    ) = InteractionDef(
        Presentation.TOOL,
        "touch",
        Resolution.RETRY,
        "Which one?",
        null,
        names.map { OptionDef(it, targets = listOf(Target.Hotspot(AssetId(asset), it))) },
    )

    fun pack(
        place: PlaceRef = room(),
        films: List<FilmDef> = listOf(film("call"), film("cart")),
        header: PackHeader = header(),
        side: String = "front",
        touched: String = "crate",
    ): EpisodePack =
        EpisodePack(
            header,
            listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true)),
            listOf(touch("room", touched, "lamp"), touch("elsewhere", "door"), touch("box", side)),
            direction = mapOf("model.0" to Json.parseToJsonElement(box) as JsonObject),
        ).withTables(
            emptyMap(),
            mapOf(
                FilmTable.TABLE.run { name to encode(FilmTable(films)) },
                WallTable.TABLE.run { name to encode(WallTable(listOf(wall))) },
                PlaceTable.TABLE.run { name to encode(PlaceTable(listOf(PlaceEntry(PinId("P05"), place)))) },
            ),
        )

    fun header(
        release: Boolean = false,
        refs: List<AssetRef> = listOf(AssetRef("photo", "image", false)),
    ) = PackHeader(TitleId("sample"), SeasonId("s1"), 3, "Third", StoryDate(2028, 1, 1), "A header")
        .copy(release = release, assetRefs = refs)

    private val sizes =
        mapOf(
            "place/room.glb" to 1_200,
            "place/room-round.webp" to 240,
            "place/room-door.webp" to 140,
            "model/box.glb" to 500,
            "img/e3/box-front.webp" to 90,
            "img/e3/box-back.webp" to 90,
            "img/e3/photo.webp" to 300,
            "clip/e3/call.mp4" to 900,
            "clip/e3/call.large.mp4" to 2_500,
            "img/e3/call-poster.webp" to 60,
            "img/e3/call-strip.webp" to 200,
            "clip/e3/cart.mp4" to 700,
            "clip/e3/cart.large.mp4" to 2_000,
            "img/e3/cart-poster.webp" to 50,
            "img/e3/cart-strip.webp" to 180,
            "img/e3/yard-quiet.webp" to 80,
            "img/e3/gate-quiet.webp" to 80,
        )

    /** The folder of the title in kilobytes, with [change] over it. A size below nought takes the file away. */
    fun files(change: Map<String, Int> = emptyMap()): List<AssetFile> =
        (sizes + change).filterValues { it >= 0 }.map { (path, size) ->
            AssetFile("assets/$path", "any", size * 1_000L, path, AssetFacts())
        }
}
