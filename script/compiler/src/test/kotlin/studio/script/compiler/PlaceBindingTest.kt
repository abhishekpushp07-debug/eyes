package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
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
import studio.script.compiler.bind.PlaceScope
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.bindPlaces
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.SpotOpens
import studio.script.model.story.PlaceRows
import studio.script.model.story.PlaceTable
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PlaceBindingTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val asset = requireNotNull(AssetId.of("cell").getOrNull())
    private val shipped = setOf("cell.json", "cell-a.webp", "cell.glb")

    private fun bind(
        text: String,
        there: Set<String> = shipped,
        room: String = ROOM,
    ): Outcome<PlaceTable> {
        val contents = mapOf("cell.json" to room.encodeToByteArray(), "cell.glb" to placeBytes())
        val scope = PlaceScope(pins) { name -> (contents[name] ?: byteArrayOf()).takeIf { name in there } }
        val path = temporary.newFile().toPath().also { Files.writeString(it, text) }
        return bindRows(path, scope)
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
        for (link in listOf(
            "pin(P06)" to SpotOpens.Pin(PinId("P06")),
            "file(list)" to SpotOpens.File(AssetId("list")),
        )) {
            val other = requireNotNull(bind(BLOCK.replace(NOTE, "opens = \"${link.first}\"")).getOrNull())
            assertEquals(
                link.second,
                other.places
                    .single()
                    .place.things.spots
                    .single()
                    .opens,
            )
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
                Triple(
                    """{ id = "a",""",
                    """{ id = "a", note = "Here",""",
                    "'a' is no thing in cell, so it opens nothing",
                ),
                Triple(NOTE, "opens = \"pin(P08)\"", "'box' opens P08, and nobody has that yet"),
                Triple(
                    """id = "cell"""",
                    """id = "hall"""",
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
        val bound = bind("[[plan]]\nid = \"cell\"\n$named", setOf("cell.json"), "{\"id\":\"cell\",$FLOOR}")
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

    @Test
    fun anAnswerInARoomNamesItsParts() {
        val row = "[[place]]\nid = \"cell\"\nnames = [{ id = \"box\" }, { id = \"left\" }, { id = \"right\" }]"
        val scope = TargetScope(firstAnchors, bindingFile(row), firstAnchors.tree.apps)

        fun read(raw: String) = scope.target(raw, SourceRef("a.toml", FIRST_LINE))

        fun spot(name: String) = Target.Hotspot(AssetId("cell"), name)
        assertEquals(spot("box"), read("spot(cell, box)"))
        assertEquals(SetOf(setOf(spot("right"), spot("left"))), read("length(cell, left, right)"))
        val wrong =
            listOf("spot(cell, bax)", "spot(hall, box)", "spot(cell)", "spot(cell, box, left)", "spot()") +
                listOf(
                    "length(cell, left)",
                    "length(cell, left, left)",
                    "length(cell, left, up)",
                    "length(cell, left, box, right)",
                )
        for (raw in wrong) {
            assertNull(read(raw), raw)
            assertContains(scope.advice(raw), TargetHeads.all.getValue(raw.substringBefore('(')).example)
        }
    }

    private fun refused(
        bound: Outcome<PlaceTable>,
        sentence: String,
    ) {
        assertNull(bound.getOrNull())
        val problem = bound.problemsOrEmpty().single()
        assertTrue(problem.message, problem.message.startsWith(sentence))
        assertEquals(FIRST_LINE, problem.ref?.line)
    }
}

/** The rows alone. A title that is compiled whole looks its pins and files up as well. */
private fun bindRows(
    file: Path,
    scope: PlaceScope,
): Outcome<PlaceTable> {
    val source = requireNotNull(TomlSource.read(file).getOrNull())
    val own = JsonObject(source.data.filterKeys { it == "place" || it == "plan" })
    val rows = Json.decodeFromJsonElement<PlaceRows>(own.withTargets(""))
    return bindPlaces(rows, scope) { SourceRef(file.fileName.toString(), source.line(it)) }
}

private val link = Regex("""(pin|file)\((.+)\)""")

private fun JsonElement.withTargets(key: String): JsonElement =
    when (this) {
        is JsonObject -> {
            JsonObject(mapValues { (name, value) -> value.withTargets(name) })
        }

        is JsonArray -> {
            JsonArray(map { it.withTargets(key) })
        }

        is JsonPrimitive -> {
            val found = link.matchEntire(content).takeIf { key == "opens" } ?: return this
            val (kind, id) = found.destructured
            Json.encodeToJsonElement<Target>(if (kind == "pin") Target.Pin(PinId(id)) else Target.File(AssetId(id)))
        }
    }

private val pins = listOf("P05", "P06").mapNotNull { PinId.of(it).getOrNull() }.toSet()

internal fun bindStoreRoom(title: Path): Outcome<PlaceTable> =
    bindRows(title.resolve("seasons/s1/e1.bind.toml"), PlaceScope(pins, placeFiles(title)))

/** What `tools/place` made. */
internal fun placeFiles(title: Path): (String) -> ByteArray? =
    { name -> title.resolve("assets/place/$name").takeIf(Files::exists)?.let(Files::readAllBytes) }

private const val SPOTS = 6
private const val TAPE = 8
private const val STANDS = 4
private const val FIRST_LINE = 1
private const val NOTE = "note = \"Nailed shut\""
private const val BLOCK = """[[place]]
pin = "P05"
id = "cell"
label = "The cell"
names = [
  { id = "box", label = "A box", note = "Nailed shut" }, { id = "left", label = "Left end" },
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
