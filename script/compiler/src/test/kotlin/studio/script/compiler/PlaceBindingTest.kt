package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BoundPlaces
import studio.script.compiler.bind.PlaceScope
import studio.script.compiler.bind.bindPlaces
import studio.script.compiler.bind.checkPlace
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.Target
import studio.script.model.scene.SpotOpens
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path

internal class PlaceBindingTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val asset = requireNotNull(AssetId.of("cell").getOrNull())
    private val files = listOfNotNull(AssetId.of("stock-list").getOrNull()).toSet()
    private val shipped = setOf("cell.json", "cell-a.webp", "cell.glb")

    private fun blocks(
        kind: String,
        text: String,
    ): List<BindingBlock> {
        val path = temporary.newFile().toPath()
        Files.writeString(path, text)
        return path.blocks(kind)
    }

    private fun bind(
        text: String,
        there: Set<String> = shipped,
        room: String = ROOM,
    ): Outcome<BoundPlaces> {
        val contents = mapOf("cell.json" to room.encodeToByteArray(), "cell.glb" to placeBytes())
        val scope = PlaceScope(pins, files) { name -> (contents[name] ?: byteArrayOf()).takeIf { name in there } }
        return bindPlaces(blocks("place", text), blocks("plan", text), scope)
    }

    @Test
    fun theWriterOnlyNamesWhatTheDrawingHolds() {
        val bound = bind(BLOCK)
        val entry = requireNotNull(bound.getOrNull()).places.single()
        assertEquals(emptyList<Any>(), bound.problemsOrEmpty())
        assertEquals("P05", entry.pin.value)
        assertEquals("The cell", entry.place.label)
        val box =
            entry.place.things.spots
                .single()
        assertEquals("A box", box.label)
        assertEquals(SpotOpens.Note("Nailed shut"), box.opens)
        val floor = entry.place.floors.single()
        assertEquals(
            "The door",
            floor.walls
                .first()
                .openings
                .single()
                .label,
        )
        assertEquals("The table", floor.marks.single().label)
        for (link in listOf("pin(P06)" to SpotOpens.Pin::class, "file(stock-list)" to SpotOpens.File::class)) {
            val other = bind(BLOCK.replace("""note("Nailed shut")""", link.first))
            val opens =
                requireNotNull(other.getOrNull())
                    .places
                    .single()
                    .place.things.spots
                    .single()
                    .opens
            assertEquals(link.second, requireNotNull(opens)::class)
        }
    }

    @Test
    fun eachMistakeIsOneSentenceWithItsLineAndTheWayOut() {
        val mistakes =
            listOf(
                Triple("""label = "A box"""", """label = """"", "No label in cell: box. A screen reader speaks it"),
                Triple("""id = "box"""", """id = "bux"""", "Not in cell: 'bux' (the nearest is 'box')"),
                Triple("""pin = "P05"""", """pin = "P09"""", "No pin 'P09' up to this episode"),
                Triple("""label = "The cell"""", """label = """"", "'cell' needs a label"),
                Triple("""id = "box"""", """id = "a"""", "Named twice in cell: a. Keep one"),
                Triple("note(\"Nailed shut\")", "pin(P08)", "'box' opens pin(P08). Write"),
                Triple("note(\"Nailed shut\")", "Nailed shut", "'box' opens Nailed shut. Write"),
                Triple(
                    """asset = "cell"""",
                    """asset = "hall"""",
                    "assets/place/hall.json is missing. Run tools/place",
                ),
            )
        for ((right, wrong, sentence) in mistakes) refused(bind(BLOCK.replace(right, wrong)), sentence)
        refused(
            bind(BLOCK, shipped - "cell-a.webp"),
            "Missing in assets/place: cell-a.webp. Run tools/place/place.sh cell",
        )
        val shared = ROOM.replace("\"cell-a\"", "\"cell\"")
        refused(bind(BLOCK, room = shared), "cell cannot be played. 'cell': a name stands")
        refused(bind(BLOCK, room = "{"), "assets/place/cell.json cannot be read. Run tools/place/place.sh cell again")
        refused(bind(BLOCK, room = ROOM.replace("\"up\":160", "\"up\":900")), "cell cannot be played. a: the point")
    }

    @Test
    fun withoutItsModelAPlaceStillPlays() {
        val bound = bind(BLOCK, shipped - "cell.glb")
        assertNotNull(bound.getOrNull())
        val problem = bound.problemsOrEmpty().single()
        assertEquals(Severity.WARNING, problem.severity)
        assertEquals("cell.glb is missing, so every phone shows the stills", problem.message)
    }

    @Test
    fun aDrawingNeedsNoModelAndNoPin() {
        val named = """names = [{ id = "door", label = "The door" }, { id = "table", label = "The table" }]"""
        val bound = bind("[[plan]]\nasset = \"cell\"\n$named", setOf("cell.json"), "{\"id\":\"cell\",$FLOOR}")
        val plan = requireNotNull(bound.getOrNull()) { bound.problemsOrEmpty().toString() }.plans.single()
        assertEquals(
            "The door",
            plan.walls
                .first()
                .openings
                .single()
                .label,
        )
        assertEquals("cell", plan.id)
    }

    @Test
    fun aPlaceIsBoundOnce() {
        val twice = bind(BLOCK + "\n" + BLOCK).problemsOrEmpty().single()
        assertEquals("'cell' is bound twice", twice.message)
        assertEquals(LINES_LATER, twice.ref?.line)
    }

    @Test
    fun oneQuestionAsksForOneThing() {
        val places = requireNotNull(bind(BLOCK).getOrNull()).places.map { it.place }
        val question = blocks("choice", "[[choice]]\ntool = \"place\"").single()

        fun spot(name: String) = Target.Hotspot(asset, name)

        fun check(vararg options: Target): String? =
            question.checkPlace(options.withIndex().associate { (i, target) -> i to listOf(target) }, places)?.message
        val length = Target.Sequence(listOf(spot("left"), spot("right")))
        assertNull(check(spot("box")))
        assertNull(check(spot("a")))
        assertNull(check(length))
        assertEquals("Ask for one of these: a touch, a length", check(spot("box"), length))
        val unnamed = "Name a thing or a stand of a bound place, or two different points of its tape"
        val wrong = listOf(spot("left"), spot("door"), Target.Sequence(listOf(spot("left"), spot("left"))))
        for (target in wrong) assertEquals(unnamed, check(spot("box"), target))
    }

    @Test
    fun theStoreRoomBinds() {
        val bound = bindStoreRoom(Fixtures.repoRoot().resolve("titles/_fixtures/p68"))
        val room = requireNotNull(bound.getOrNull()) { bound.problemsOrEmpty().toString() }.places.single().place
        assertTrue(room.things.spots.size >= SPOTS && room.things.tape.size >= TAPE && room.stands.size >= STANDS)
        assertEquals(
            "Hatch",
            room.things.spots
                .single { it.id == "hatch" }
                .label,
        )
    }

    private fun refused(
        bound: Outcome<BoundPlaces>,
        sentence: String,
    ) {
        assertNull(bound.getOrNull())
        val problem = bound.problemsOrEmpty().single()
        assertTrue(problem.message, problem.message.startsWith(sentence))
        assertEquals(FIRST_LINE, problem.ref?.line)
    }
}

private fun Path.blocks(kind: String): List<BindingBlock> {
    val source = requireNotNull(TomlSource.read(this).getOrNull())
    return (source.data[kind] as? JsonArray).orEmpty().mapIndexed { i, block ->
        BindingBlock(block as JsonObject, SourceRef(fileName.toString(), source.line("$kind[$i]")))
    }
}

private val pins = listOf("P05", "P06").mapNotNull { PinId.of(it).getOrNull() }.toSet()

internal fun bindStoreRoom(title: Path): Outcome<BoundPlaces> {
    val written = title.resolve("seasons/s1/e1.bind.toml").blocks("place")
    return bindPlaces(written, emptyList(), PlaceScope(pins, emptySet(), placeFiles(title)))
}

/** What `tools/place` made, when it is there. Until then the drawing written by hand and an empty picture for each name. */
internal fun placeFiles(title: Path): (String) -> ByteArray? {
    val made = title.resolve("assets/place")
    if (Files.isDirectory(made)) return { name -> made.resolve(name).takeIf(Files::exists)?.let(Files::readAllBytes) }
    val drawn = title.resolve("stand-in")
    return { name ->
        if (name.endsWith(".webp")) {
            byteArrayOf()
        } else {
            drawn.resolve(name).takeIf(Files::exists)?.let(Files::readAllBytes)
        }
    }
}

private const val SPOTS = 6
private const val TAPE = 8
private const val STANDS = 4
private const val FIRST_LINE = 1
private const val LINES_LATER = 11
private const val BLOCK = """[[place]]
pin = "P05"
asset = "cell"
label = "The cell"
names = [
  { id = "box", label = "A box", opens = 'note("Nailed shut")' }, { id = "left", label = "Left end" },
  { id = "right", label = "Right end" }, { id = "a", label = "By the door" },
  { id = "door", label = "The door" }, { id = "table", label = "The table" },
]
"""
private const val FLOOR =
    """"frame":{"width":400,"depth":300,"north":0,"base":0,"height":250},"walls":[
{"id":"south","from":{"x":0,"y":0},"to":{"x":400,"y":0},"openings":[{"id":"door","kind":"door","start":50,"width":90}]},
{"id":"east","from":{"x":400,"y":0},"to":{"x":400,"y":300},"openings":[]},
{"id":"north","from":{"x":400,"y":300},"to":{"x":0,"y":300},"openings":[]},
{"id":"west","from":{"x":0,"y":300},"to":{"x":0,"y":0},"openings":[]}],
"areas":[],"marks":[{"id":"table","kind":"thing","outline":[{"x":300,"y":200},{"x":350,"y":200},{"x":350,"y":250}]}]"""
private const val ROOM = """{"id":"cell","floors":[{"id":"ground",$FLOOR}],
"stands":[{"id":"a","eye":{"floor":"ground","at":{"x":60,"y":60},"up":160},"facing":45,"pictures":{"still":{"asset":"cell-a",
"regions":[{"id":"box","shape":"rect","coords":[0.1,0.1,0.2,0.2]},{"id":"left","shape":"rect","coords":[0.4,0.1,0.2,0.2]},
{"id":"right","shape":"rect","coords":[0.7,0.1,0.2,0.2]}]}}}],
"things":{"spots":[{"id":"box","at":{"floor":"ground","at":{"x":200,"y":200},"up":20},"reach":60}],
"tape":[{"id":"left","at":{"floor":"ground","at":{"x":150,"y":200},"up":0}},
{"id":"right","at":{"floor":"ground","at":{"x":210,"y":200},"up":0}}]}}"""
