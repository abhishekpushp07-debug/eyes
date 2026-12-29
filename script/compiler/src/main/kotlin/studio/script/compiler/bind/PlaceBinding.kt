package studio.script.compiler.bind

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.assets.PlaceBudget
import studio.script.model.nearestKey
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.RoomThings
import studio.script.model.scene.SpotOpens
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandingPoint
import studio.script.model.scene.TapePoint
import studio.script.model.story.PartName
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceRow
import studio.script.model.story.PlaceRows
import studio.script.model.story.PlaceTable

/** The pins the player can hold up to this episode, and one way to read a file of `assets/place` by its name. */
internal class PlaceScope(
    val pins: Set<PinId>,
    val open: (String) -> ByteArray?,
)

/** The writer gives names to a drawing that came out of the model. No coordinate is ever written by hand. */
internal fun bindPlaces(
    rows: PlaceRows,
    scope: PlaceScope,
    at: (String) -> SourceRef?,
): Outcome<PlaceTable> {
    val problems = mutableListOf<Problem>()

    fun reader(
        path: String,
        id: AssetId,
        names: List<PartName>,
    ) = PlaceReader(id.value, names, scope) { problems.add(it.copy(ref = at(path))) }
    val rooms = rows.place.mapIndexedNotNull { i, row -> reader("place[$i]", row.id, row.names).place(row) }
    val drawings = rows.plan.mapIndexedNotNull { i, row -> reader("plan[$i]", row.id, row.names).plan() }
    val broken = problems.any { it.severity == Severity.ERROR }
    return if (broken) Outcome.Err(problems) else Outcome.Ok(PlaceTable(rooms, drawings), problems)
}

private const val SHOWN = 3
private val labelled = setOf("stands", "spots", "tape", "areas", "marks", "openings")
private val drawing = Json { explicitNulls = false }

/** Every sentence says what is wrong and what to do about it. */
private class PlaceReader(
    private val asset: String,
    private val names: List<PartName>,
    private val scope: PlaceScope,
    private val problem: (Problem) -> Unit,
) {
    private val labels = names.associate { it.id to it.label }

    private fun report(
        sentence: String,
        code: ProblemCode = ProblemCode.BIND_INVALID,
        severity: Severity = Severity.ERROR,
    ) {
        problem(Problem(code, severity, sentence))
    }

    fun plan(): FloorPlan? {
        val plan = read(FloorPlan.serializer()) ?: return null
        return plan.takeIf { named(it.names()) && sound(it.faults()) }
    }

    fun place(row: PlaceRow): PlaceEntry? {
        val known = row.pin in scope.pins
        if (!known) report("No pin '${row.pin}' up to this episode. Give one the player gets")
        if (row.label.isBlank()) report("'$asset' needs a label. A screen reader speaks it")
        // The complaint is made; the drawing itself is read as if it had one.
        val drawn = read(PlaceRef.serializer(), "label" to JsonPrimitive(row.label.ifBlank { asset })) ?: return null
        val things = drawn.things.spots.map(PlaceSpot::id)
        val names = things + drawn.things.tape.map(TapePoint::id) + drawn.stands.map(StandingPoint::id)
        if (!named(names + drawn.floors.flatMap { it.names() })) return null
        val links = links(things.toSet())
        if (!sound(drawn.faults()) || !pictured(drawn) || !known) return null
        val spots = drawn.things.spots.map { it.copy(opens = links[it.id]) }
        return PlaceEntry(
            row.pin,
            PlaceRef(drawn.id, row.label, drawn.floors, drawn.stands, RoomThings(spots, drawn.things.tape)),
        )
    }

    private fun <T> read(
        shape: KSerializer<T>,
        vararg head: Pair<String, JsonElement>,
    ): T? {
        val file = "$asset.json"
        val again = "Run tools/place/place.sh $asset"
        val bytes = scope.open(file)
        if (bytes == null) {
            report("assets/place/$file is missing. $again", ProblemCode.ASSET_MISSING)
            return null
        }
        return try {
            val tree = Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject ?: JsonObject(emptyMap())
            require(tree["id"] == JsonPrimitive(asset))
            drawing.decodeFromJsonElement(shape, JsonObject(tree.speaking("") as JsonObject + head))
        } catch (_: IllegalArgumentException) {
            report("assets/place/$file cannot be read. $again again", ProblemCode.ASSET_INVALID)
            null
        }
    }

    /** The file has no words. Each named part gets the label of the writer, or an empty one that is reported. */
    private fun JsonElement.speaking(list: String): JsonElement =
        when (this) {
            is JsonArray -> {
                JsonArray(map { it.speaking(list) })
            }

            is JsonObject -> {
                val fields = mapValues { (key, value) -> value.speaking(key) }
                val label = labels[(this["id"] as? JsonPrimitive)?.content].orEmpty()
                JsonObject(if (list in labelled) fields + ("label" to JsonPrimitive(label)) else fields)
            }

            is JsonPrimitive -> {
                this
            }
        }

    /** A slip of the pen is reported as such, not as a missing label besides. */
    private fun named(known: List<String>): Boolean {
        val unknown = labels.keys - known.toSet()
        val mute = known.distinct().filter { labels[it].isNullOrBlank() }
        when {
            unknown.isNotEmpty() -> {
                val near = unknown.joinToString { "'$it' (the nearest is '${nearestKey(it, known)}')" }
                report("Not in $asset: $near", ProblemCode.BIND_ANCHOR_NOT_FOUND)
            }

            mute.isNotEmpty() -> {
                report("No label in $asset: ${mute.joinToString()}. A screen reader speaks it")
            }

            else -> {
                return true
            }
        }
        return false
    }

    private fun sound(faults: List<String>): Boolean {
        if (faults.isNotEmpty()) {
            val more = if (faults.size > SHOWN) " and ${faults.size - SHOWN} more" else ""
            report("$asset cannot be played. ${faults.take(SHOWN).joinToString("; ")}$more. Draw it again")
        }
        return faults.isEmpty()
    }

    /** The stills carry a phone without 3D. The model itself may be absent, then everybody sees the stills. */
    private fun pictured(place: PlaceRef): Boolean {
        val pictures = place.stands.flatMap { listOfNotNull(it.pictures?.still, it.pictures?.round) }
        val absent = pictures.map(StandPicture::asset).filter { scope.open("$it.webp") == null }
        if (absent.isNotEmpty()) {
            val files = absent.joinToString { "$it.webp" }
            report("Missing in assets/place: $files. Run tools/place/place.sh $asset", ProblemCode.ASSET_MISSING)
        }
        val model = scope.open("$asset.glb")
        if (model == null) {
            report(
                "$asset.glb is missing, so every phone shows the stills",
                ProblemCode.ASSET_MISSING,
                Severity.WARNING,
            )
        }
        val over = PlaceBudget.problems(place, scope.open)
        over.forEach { report(it, ProblemCode.ASSET_TOO_LARGE) }
        return absent.isEmpty() && over.isEmpty()
    }

    private fun links(things: Set<String>): Map<String, SpotOpens> =
        buildMap {
            for (name in names) {
                val opens = name.opens() ?: continue
                when {
                    name.id !in things -> {
                        report("'${name.id}' is no thing in $asset, so it opens nothing. Leave opens and note out")
                    }

                    // The name alone would tell a reader of the pack what is still to come.
                    opens is SpotOpens.Pin && opens.id !in scope.pins -> {
                        report("'${name.id}' opens ${opens.id}, and nobody has that yet. Name a pin up to this episode")
                    }

                    else -> {
                        put(name.id, opens)
                    }
                }
            }
        }

    private fun FloorPlan.names(): List<String> =
        walls.flatMap { wall -> wall.openings.map { it.id } } + areas.map { it.id } + marks.map { it.id }
}
