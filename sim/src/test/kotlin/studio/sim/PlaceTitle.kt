package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.place.Places
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.scene.PlaceRef
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable
import studio.testkit.Fixtures
import java.nio.file.Files

/**
 * The fixture title with its place. The compiler does not know `[[place]]` yet, so the bind file waits in `stand-in` and
 * is read here. Once `Binder` calls `bindPlaces`, it moves to `seasons/s1`, and [bound] is what the compiler gives.
 */
internal object PlaceTitle {
    private val folder = Fixtures.repoRoot().resolve("titles/_fixtures/p68")
    private val inputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p68")).getOrNull())
    private val written = Files.readString(folder.resolve("stand-in/e1.bind.toml"))
    private val asset = checkNotNull(AssetId.of("storeroom").getOrNull())
    private val row = Regex("""^(\w+) = "?(.+?)"?$""", RegexOption.MULTILINE)
    private val quoted = Regex(""""([^"]+)"""")
    private val spot = Regex("""hotspot\(storeroom, ([^)]+)\)""")

    val title: TitlePack = inputs.title

    /** The script alone, as a title is played on its first day. */
    val plain: EpisodePack = inputs.episodes.single()

    val place: PlaceRef by lazy {
        val made = folder.resolve("assets/place/storeroom.json")
        val drawn = Files.readString(if (Files.exists(made)) made else folder.resolve("stand-in/storeroom.json"))
        val labels =
            Regex("""\{ id = "([^"]+)", label = "([^"]+)"""").findAll(written).associate { found ->
                found.groupValues.let { (_, id, label) -> id to label }
            } + (asset.value to "The store room")
        val reader =
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            }
        reader.decodeFromJsonElement(PlaceRef.serializer(), reader.parseToJsonElement(drawn).labelled(labels))
    }

    val bound: EpisodePack by lazy {
        val pin = checkNotNull(PinId.of("P05").getOrNull())
        val asked = written.blocks("choice")
        val blocks =
            asked.associate { block ->
                val fields = block.fields()
                val question = plain.interactions.indexOfFirst { it.prompt.startsWith(fields.getValue("at")) }
                val pc = plain.ops.indexOfFirst { it is Op.Ask && it.interaction == question }
                val limit = JsonPrimitive(fields.getValue("missLimit").toInt())
                "choice.$pc" to JsonObject(mapOf("missLimit" to limit))
            }
        val answers =
            written.blocks("choice.option").associate { it.fields().getValue("at") to it.targets() }
        with(plain) {
            EpisodePack(
                header,
                ops,
                interactions.map { it.answered(answers) },
                pages,
                pins,
                places,
                assets,
                direction + blocks,
            )
        }.withTables(
            emptyMap(),
            PlaceTable.TABLE.run { mapOf(name to encode(PlaceTable(listOf(PlaceEntry(pin, place))))) },
        )
    }

    /** The drawing knows names, the bind file says what they are called. */
    private fun JsonElement.labelled(labels: Map<String, String>): JsonElement =
        when (this) {
            is JsonArray -> {
                JsonArray(map { it.labelled(labels) })
            }

            is JsonObject -> {
                val label = labels[(this["id"] as? JsonPrimitive)?.content]
                JsonObject(
                    mapValues {
                        it.value.labelled(
                            labels,
                        )
                    } + listOfNotNull(label?.let { "label" to JsonPrimitive(it) }),
                )
            }

            else -> {
                this
            }
        }

    private fun String.blocks(kind: String): List<String> = "\n$this".split("\n[[$kind]]\n").let { it - it.first() }

    private fun String.fields(): Map<String, String> =
        row.findAll(substringBefore("\n[[")).associate { it.groupValues.let { (_, key, value) -> key to value } }

    private fun String.targets(): List<Target> =
        quoted
            .findAll(substringAfter("targets = [").substringBefore("\n[["))
            .map { it.groupValues.last() }
            .filter { "hotspot(" in it }
            .map { text ->
                val names = spot.findAll(text).map { it.groupValues.last() }.toList()
                val tape = if (text.startsWith("set(")) Places.answer(place, Places.Ask.TAPE, names) else null
                tape ?: Target.Hotspot(asset, names.single())
            }.toList()

    private fun InteractionDef.answered(answers: Map<String, List<Target>>): InteractionDef =
        InteractionDef(present, tool, resolve, prompt, anchor, options.map { it.answered(answers) }, closesAt)

    private fun OptionDef.answered(answers: Map<String, List<Target>>): OptionDef {
        val targets = answers.entries.single { label.startsWith(it.key) }.value
        return OptionDef(label, say, result, pins, targets, flags, meters, outcome, glyph)
    }
}
