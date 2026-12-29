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
import studio.script.compiler.assets.PlaceBudget
import studio.script.model.ir.Target
import studio.script.model.nearestKey
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.RoomThings
import studio.script.model.scene.SpotOpens
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandingPoint
import studio.script.model.scene.TapePoint
import studio.script.model.story.PlaceEntry

public data class BoundPlaces(
    val places: List<PlaceEntry>,
    val plans: List<FloorPlan>,
)

/** What this episode may name, and one way to read a file of `assets/place` by its name. */
internal class PlaceScope(
    val pins: Set<PinId>,
    val files: Set<AssetId>,
    val open: (String) -> ByteArray?,
)

/** The writer gives names to a drawing that came out of the model. No coordinate is ever written by hand. */
internal fun bindPlaces(
    places: List<BindingBlock>,
    plans: List<BindingBlock>,
    scope: PlaceScope,
): Outcome<BoundPlaces> {
    val problems = mutableListOf<Problem>()
    val rooms = places.mapNotNull { PlaceReader(it, scope, problems).place() }
    val drawings = plans.mapNotNull { PlaceReader(it, scope, problems).plan() }
    for (block in (places + plans).groupBy { it["asset"] }.values.flatMap { it.drop(ONCE) }) {
        problems.add(invalid(block.ref, "'${block["asset"]}' is bound twice", ProblemCode.BIND_DUPLICATE_KEY))
    }
    val broken = problems.any { it.severity == Severity.ERROR }
    return if (broken) Outcome.Err(problems) else Outcome.Ok(BoundPlaces(rooms, drawings), problems)
}

private const val ONCE = 1
private const val PAIR = 2
private const val SHOWN = 3
private val labelled = setOf("stands", "spots", "tape", "areas", "marks", "openings")
private val link = Regex("""(note|pin|file)\((.+)\)""")
private val drawing = Json { explicitNulls = false }

/** Every sentence says what is wrong and what to do about it. */
private class PlaceReader(
    private val block: BindingBlock,
    private val scope: PlaceScope,
    private val problems: MutableList<Problem>,
) {
    private val asset = block["asset"].orEmpty()
    private val names = block.children("names")
    private val labels = names.associate { it["id"].orEmpty() to it["label"].orEmpty() }

    private fun report(
        sentence: String,
        code: ProblemCode = ProblemCode.BIND_INVALID,
        severity: Severity = Severity.ERROR,
    ) {
        problems.add(Problem(code, severity, sentence, block.ref))
    }

    fun plan(): FloorPlan? {
        val plan = read(FloorPlan.serializer()) ?: return null
        return plan.takeIf { named(it.names()) && sound(it.faults()) }
    }

    fun place(): PlaceEntry? {
        val pin = scope.pins.find { it.value == block["pin"] }
        if (pin == null) report("No pin '${block["pin"].orEmpty()}' up to this episode. Give one the player gets")
        val label = block["label"].orEmpty()
        if (label.isBlank()) report("'$asset' needs a label. A screen reader speaks it")
        // The complaint is made; the drawing itself is read as if it had one.
        val drawn = read(PlaceRef.serializer(), "label" to JsonPrimitive(label.ifBlank { asset })) ?: return null
        val things = drawn.things.spots.map(PlaceSpot::id)
        val names = things + drawn.things.tape.map(TapePoint::id) + drawn.stands.map(StandingPoint::id)
        if (!named(names + drawn.floors.flatMap { it.names() })) return null
        val links = links(things.toSet())
        if (!sound(drawn.faults()) || !pictured(drawn) || pin == null) return null
        val spots = drawn.things.spots.map { it.copy(opens = links[it.id]) }
        return PlaceEntry(
            pin,
            PlaceRef(drawn.id, label, drawn.floors, drawn.stands, RoomThings(spots, drawn.things.tape)),
        )
    }

    private fun <T> read(
        shape: KSerializer<T>,
        vararg head: Pair<String, JsonElement>,
    ): T? {
        val file = "$asset.json"
        val again = "Run tools/place/place.sh $asset"
        val bytes = AssetId.of(asset).getOrNull()?.let { scope.open(file) }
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
        val twice = names.groupingBy { it["id"].orEmpty() }.eachCount().filterValues { it > ONCE }
        val unknown = labels.keys - known.toSet()
        val mute = known.distinct().filter { labels[it].isNullOrBlank() }
        when {
            unknown.isNotEmpty() -> {
                val near = unknown.joinToString { "'$it' (the nearest is '${nearestKey(it, known)}')" }
                report("Not in $asset: $near", ProblemCode.BIND_ANCHOR_NOT_FOUND)
            }

            twice.isNotEmpty() -> {
                report("Named twice in $asset: ${twice.keys.joinToString()}. Keep one", ProblemCode.BIND_DUPLICATE_KEY)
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
                val id = name["id"].orEmpty()
                val written = name["opens"] ?: continue
                val opens = written.opens()
                when {
                    id !in things -> {
                        report("'$id' is no thing in $asset, so it opens nothing. Leave opens out")
                    }

                    opens == null -> {
                        report(
                            "'$id' opens $written. Write note(\"..\"), a pin(P07) or a file(id) up to here",
                        )
                    }

                    else -> {
                        put(id, opens)
                    }
                }
            }
        }

    private fun String.opens(): SpotOpens? {
        val (kind, value) = link.matchEntire(trim())?.destructured ?: return null
        val quoted = value.length > "\"\"".length && value.startsWith('"') && value.endsWith('"')
        return when (kind) {
            "note" -> value.takeIf { quoted }?.let { SpotOpens.Note(it.removeSurrounding("\"")) }
            "pin" -> scope.pins.find { it.value == value }?.let(SpotOpens::Pin)
            else -> scope.files.find { it.value == value }?.let(SpotOpens::File)
        }
    }

    private fun FloorPlan.names(): List<String> =
        walls.flatMap { wall -> wall.openings.map { it.id } } + areas.map { it.id } + marks.map { it.id }
}

/**
 * One question asks for one thing: a touch, a stand or a length. With two forms in one question the phone would show
 * the first, and the player could never give the other.
 */
internal fun BindingBlock.checkPlace(
    targets: Map<Int, List<Target>>,
    places: List<PlaceRef>,
): Problem? {
    val forms = targets.values.flatten().map { target -> places.firstNotNullOfOrNull { it.form(target) } }
    return when {
        null in forms -> invalid(ref, "Name a thing or a stand of a bound place, or two different points of its tape")
        forms.distinct().size > ONCE -> invalid(ref, "Ask for one of these: ${forms.distinct().joinToString()}")
        else -> null
    }
}

private fun PlaceRef.form(target: Target): String? {
    val ends = if (target is Target.Sequence) target.items else listOf(target)
    val names = ends.map { (it as? Target.Hotspot)?.takeIf { spot -> spot.asset == id }?.region }
    return when {
        target is Target.Sequence -> "a length".takeIf { names.toSet().size == PAIR && names.all(::measured) }
        things.spots.any { it.id == names.single() } -> "a touch"
        stands.any { it.id == names.single() } -> "a stand"
        else -> null
    }
}

private fun PlaceRef.measured(name: String?): Boolean = things.tape.any { it.id == name }
