package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.Outcome
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.seal.SealedPack

/** What a tester gets: the title as if its later episodes had never been written. */
internal class ReleasedTitle(
    val folder: TitleFolder,
    /** Which key a file needs: that of its episode, of the first episode that names the picture, or of the title. */
    val slots: Map<String, String>,
    val episodes: List<String>,
    /** For the writer, in counts. A build server prints them, and its log may be public. */
    val notes: List<String>,
)

/** One episode of a compiled folder and every name it says. The season's pin texts stand in every pack: not counted. */
internal class EpisodeFile(
    val slot: String,
    val pack: EpisodePack,
    shown: Set<String>,
) {
    val path = "$slot.pack"
    val season = slot.substringBefore('/')
    private val number = pack.header.episode
    private val body = pack.json()
    val words = JsonObject(body - PINS).words()
    val pins = pack.pins.map { it.id.value }

    /** How a pack may call this episode. words() hears an origin as `s1/3`, or `/3` where it has no season. */
    val names =
        shown + setOf(pack.header.name, pack.header.logline, slot, "$season/e$number", "$season/$number", "/$number")

    fun isCalled(name: String): Boolean = name == slot || name == "$season/e$number"

    /**
     * The compiler writes the texts of all pins of a season into each of its episodes. A pin that no released episode of
     * the season names keeps its place, because saves count on it, and loses its words.
     */
    fun withoutLaterPins(kept: List<EpisodeFile>): ByteArray? {
        val named = kept.filter { it.season == season }.flatMapTo(mutableSetOf()) { it.words }
        if (pins.all { it in named }) return null
        val rows =
            body.getValue(PINS).jsonArray.map { row ->
                val pin = row.jsonObject
                val known = pin.getValue("id").jsonPrimitive.content in named
                if (known) pin else JsonObject(pin + BLANK.associateWith { JsonPrimitive("") })
            }
        return PackCodec.V1.encode(
            Json.decodeFromJsonElement(
                EpisodePack.serializer(),
                JsonObject(body + (PINS to JsonArray(rows))),
            ),
        )
    }

    companion object {
        private const val PINS = "pins"
        private val BLANK = listOf("title", "description")

        /** In the order of play, which is the order of the manifest and of `catalog.days`. */
        fun all(folder: TitleFolder): List<EpisodeFile> =
            folder.pack.manifest.seasons.flatMap { season ->
                season.episodes.map { episode ->
                    val slot = season.id.value + "/e" + episode.number.toString().padStart(DIGITS, '0')
                    val expect = PackExpectation(folder.pack.manifest.id, season.id, episode.number, folder.pack.cast)
                    val pack = folder.files["$slot.pack"]?.let { PackReader.read(it, expect).getOrNull() }
                    val shown = setOfNotNull(episode.id.value, episode.name, episode.logline)
                    EpisodeFile(slot, pack ?: refuse("$slot.pack does not open"), shown)
                }
            }

        private const val DIGITS = 2
    }
}

internal fun EpisodePack.json(): JsonObject =
    Json.parseToJsonElement(CanonicalJson.encode(EpisodePack.serializer(), this).decodeToString()).jsonObject

/** Leaves out every episode after [through] and everything only they name. The rules stand at [TitleCut] and [LaterRows]. */
internal fun TitleFolder.releasedThrough(through: String): ReleasedTitle {
    val all = EpisodeFile.all(this)
    val last = all.indexOfFirst { it.isCalled(through) }
    if (last !in all.indices) refuse("There is no episode $through here, only ${all.joinToString { it.slot }}")
    val kept = all.take(last.inc())
    val cut = TitleCut(pack, kept, all.drop(last.inc()))
    val title = cut.title
    val days = files[CATALOG_DAYS] ?: refuse("$CATALOG_DAYS is missing")
    if (days.size != all.size * Int.SIZE_BYTES) refuse("$CATALOG_DAYS does not match the episodes")
    val packs = kept.associate { it.path to (it.withoutLaterPins(kept) ?: files.getValue(it.path)) }
    val pictures = title.assets.entries.groupBy({ ASSETS + it.value }, { it.key })
    val media = pictures.keys.associateWith { files[it] ?: refuse("The index does not hold $it") }
    val shared = mapOf(TITLE_PACK to title.encode(), CATALOG_DAYS to days.copyOf(kept.size * Int.SIZE_BYTES))
    val slots =
        shared.mapValues { SealedPack.TITLE_SLOT } + kept.associate { it.path to it.slot } +
            pictures.mapValues { (_, ids) ->
                kept.find { episode -> ids.any(episode.words::nameThe) }?.slot ?: SealedPack.TITLE_SLOT
            }
    val folder = TitleFolder(title, shared + packs + media)
    folder.mustOpen(kept.size)
    return ReleasedTitle(folder, slots, kept.map { it.slot }, cut.notes)
}

/** The phone's own rules, tried here, so that a wrong cut is found on this computer and not on a tester's phone. */
private fun TitleFolder.mustOpen(episodes: Int) {
    val read = PackReader.readTitle(files.getValue(TITLE_PACK), pack.manifest.id)
    if (read !is Outcome.Ok || EpisodeFile.all(this).size != episodes) refuse("The shortened title does not open")
}
