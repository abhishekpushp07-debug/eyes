package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Op
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.EndingTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents

/**
 * `title.pack` without its later episodes. What the engine reads by type is cut by type: the row of an episode in the
 * manifest and the catalog, a file that comes from a left-out episode or opens in one, old messages of a thread only such
 * an episode opens or of a day after the last released one, and a place or a picture only such an episode names. A file
 * that is open from the start stays, because a released episode must play as it does in the whole title. The cast and the
 * lexicon stay too: any released line may need them. The table of endings goes as a whole until the season it closes is
 * released to its last episode. Every table this program does not know goes through [LaterRows].
 * What it cannot decide it keeps, and counts in [notes].
 */
internal class TitleCut(
    private val whole: TitlePack,
    private val kept: List<EpisodeFile>,
    private val gone: List<EpisodeFile>,
) {
    private val said = kept.flatMapTo(mutableSetOf()) { it.words }
    private val saidLater = gone.flatMapTo(mutableSetOf()) { it.words }
    private val episodes = Names.apart(kept.flatMap { it.names }, gone.flatMap { it.names })
    private val pins = split((kept + gone).flatMap { it.pins })
    private val endings = EndingTable.TABLE.of(whole)
    private val phones = PhonesTable.TABLE.of(whole)

    /** The phones that a released episode puts into his hand. */
    private val held = phones?.let { all -> kept.flatMapTo(mutableSetOf()) { it.phones(all) } }.orEmpty()
    private val ended =
        endings != null && endings.areReached(kept.map { it.number }, gone.map { it.number })

    val title: TitlePack
    val notes: List<String>

    init {
        val files = whole.files?.let(::files)
        // The thread of an app, such as `files`, is no secret and is called like a field of half the tables.
        val talks = whole.cast.threads.filter { it.kind != ThreadKind.APP }
        val threads = split(talks.map { it.id.value }, files?.json()?.words().orEmpty())
        val places = split(whole.places.keys)
        val seeds = whole.seeds?.let { seeds(it, threads.gone) }
        val typed =
            whole
                .copy(
                    files = files,
                    seeds = seeds,
                    places = whole.places - places.gone,
                    assets = emptyMap(),
                    tables = phones(files) - setOfNotNull(ENDINGS.takeIf { endings != null }),
                ).json()
        val listed = typed.mapValues { (key, value) -> if (key in LISTS) seasons(value.jsonObject) else value }
        val assets = split(whole.assets.keys, JsonObject(listed.filterKeys { it in TYPED }).words(plainKeys = false))
        val digests = Names.apart(whole.assets.of(assets.kept), whole.assets.of(assets.gone))
        val people = split(whole.cast.contacts.map { it.id.value })
        val papers = Names.apart(files.ids(), whole.files.ids())
        val things = listOf(people, threads, places, pins, assets, digests, papers).reduce(Names::plus)
        val rows = LaterRows(episodes, things)
        val shown = JsonObject(listed.mapValues { (key, value) -> if (key in TYPED) value else rows.tables(value) })
        val short = Json.decodeFromJsonElement(TitlePack.serializer(), shown.with(PICTURES, pictures(shown)))
        title = if (ended) short.copy(tables = short.tables + whole.tables.filterKeys { it == ENDINGS }) else short
        val names = if (ended) NONE else endings?.endings.orEmpty().size
        notes =
            if (gone.isEmpty() && names == NONE) {
                emptyList()
            } else {
                listOf(leftOut(rows.cut + names)) +
                    undecided(shown, rows, talks.size - threads.kept.size)
            }
    }

    /** Which of these names a released episode (or [also], what the title itself says) says, and which only a later one. */
    private fun split(
        ids: Collection<String>,
        also: Set<String> = emptySet(),
    ): Names {
        val (here, rest) = ids.partition { said.nameThe(it) || also.nameThe(it) }
        return Names(here.toSet(), rest.filterTo(mutableSetOf()) { saidLater.nameThe(it) })
    }

    private fun Map<String, String>.of(ids: Set<String>): List<String> = filterKeys { it in ids }.values.toList()

    /** The manifest and the catalog list the same seasons. A season without a released episode is not named either. */
    private fun seasons(list: JsonObject): JsonObject {
        val released = kept.groupBy({ it.season }, { it.pack.header.episode })
        val seasons =
            list.getValue("seasons").jsonArray.map { it.jsonObject }.mapNotNull { season ->
                val numbers = released[season.getValue("id").jsonPrimitive.content] ?: return@mapNotNull null
                val rows = season.getValue("episodes").jsonArray
                season.with("episodes", JsonArray(rows.filter { it.jsonObject.number() in numbers }))
            }
        return list.with("seasons", JsonArray(seasons))
    }

    private fun JsonObject.number() = getValue("number").jsonPrimitive.int

    /**
     * The tables with only those phones that he holds in a released episode. The owner of another one may be known from the
     * first evening, but that he will hold it, and what it looks like, is a thing of its own evening. When an episode names a
     * chat of it, the row says no more than where that chat lies: without it the chat would lie on every phone. A folder that
     * went with its last file is not named by its phone either.
     */
    private fun phones(files: FileDirectory?): Map<String, JsonObject> {
        val devices = phones?.devices ?: return whole.tables
        val there = files?.folders.orEmpty().mapTo(mutableSetOf()) { it.id }
        val rows =
            devices.mapNotNull { phone ->
                when {
                    phone.id in held -> phone.copy(folders = phone.folders.filter(there::contains))
                    phone.threads.any { it.value in said } -> Device(phone.id, phone.owner, phone.threads)
                    else -> null
                }
            }
        if (rows.isEmpty()) return whole.tables - PHONES
        return whole.tables + (PHONES to PhonesTable.TABLE.encode(PhonesTable(rows)))
    }

    /** A folder goes with its phone, or it would lie on another one and be read there long before its evening. */
    private fun isThere(folder: String): Boolean = phones == null || phones.deviceOfFolder(folder).id in held

    private fun files(all: FileDirectory): FileDirectory {
        val files =
            all.files.filter { isThere(it.details.folder) }.filter { file ->
                val row = Json.encodeToJsonElement(FileDef.serializer(), file).jsonObject
                val gate = JsonArray(listOf(row.getValue("source"), row.getValue("visibleFrom")))
                gate.words(plainKeys = false).none { it in episodes.gone || it in pins.gone }
            }
        val folders = all.folders.filter { isThere(it.id) }
        val (used, unused) = folders.partition { folder -> all.files.any { it.details.folder == folder.id } }
        return FileDirectory(unused + used.filter { folder -> files.any { it.details.folder == folder.id } }, files)
    }

    /** The phone reads old messages only while their numbers run without a gap up to -1, and no pack points at one. */
    private fun seeds(
        all: SeedHistory,
        later: Set<String>,
    ): SeedHistory? {
        val end = kept.maxOf { StoryInstant(it.pack.header.date, StoryClock(LAST_MINUTE)) }
        val rows = all.entries.filter { it.thread.value !in later && (gone.isEmpty() || it.at <= end) }
        val earlier = all.earlier.filterKeys { it.value !in later }
        if (rows.isEmpty() && earlier.isEmpty()) return null
        return SeedHistory(rows.mapIndexed { index, row -> row.copy(seq = index.toLong() - rows.size) }, earlier)
    }

    private fun pictures(title: JsonObject): JsonObject {
        val here = said + title.words(plainKeys = false)
        val anywhere = here + saidLater + JsonObject(whole.json() - PICTURES).words()
        val nobody = whole.assets.keys.filterNot { anywhere.nameThe(it) }
        if (nobody.isNotEmpty()) refuse("No episode and nothing in the title names: ${nobody.joinToString()}")
        return JsonObject(whole.assets.filterKeys { here.nameThe(it) }.mapValues { JsonPrimitive(it.value) })
    }

    private fun leftOut(rows: Int): String {
        val counts =
            listOf(
                "episodes" to gone.size,
                "pictures and sounds" to whole.assets.size - title.assets.size,
                "places" to whole.places.size - title.places.size,
                "files" to whole.files
                    ?.files
                    .orEmpty()
                    .size -
                    title.files
                        ?.files
                        .orEmpty()
                        .size,
                "old messages" to whole.seeds
                    ?.entries
                    .orEmpty()
                    .size -
                    title.seeds
                        ?.entries
                        .orEmpty()
                        .size,
                "rows of tables" to rows,
            )
        return "Left out: " + counts.joinToString { (what, count) -> "$what $count" }
    }

    private fun undecided(
        title: JsonObject,
        rows: LaterRows,
        threads: Int,
    ): List<String> {
        val cast = whole.cast
        val people =
            cast.contacts.count { person ->
                val names = listOf(person.id.value, person.name) + person.aliases
                person.kind != ContactKind.ME && names.none { name -> said.any { name in it } }
            }
        val shared =
            this.title.seeds
                ?.entries
                .orEmpty()
                .count { it.thread.value in saidLater }
        val places = JsonObject(title - setOf("cast", PICTURES)).mapValues { rows.left(it.value.words()) }
        val tables = (title - TYPED).values.filterIsInstance<JsonObject>().flatMap { it.entries }
        return listOf(
            people to "people of the cast are named by no released episode, and their names are in the build",
            threads to "threads of the cast are named by no released episode, and their titles are in the build",
            shared to "old messages stand in threads that a later episode names too",
        ).plus(places.map { (key, count) -> count to "names from later episodes still stand in $key" })
            .plus(kept.map { rows.left(it.words) to "names from later episodes still stand in ${it.slot}" })
            .plus(
                tables.map { (name, table) ->
                    rows.unsure(table) to
                        "rows of $name name no episode, and they are in the build"
                },
            ).filter { (count, _) -> count > NONE }
            .map { (count, what) -> "Please look: $count $what" }
    }

    private companion object {
        const val NONE = 0
        const val LAST_MINUTE = 1439
        const val PICTURES = "assets"
        val ENDINGS = EndingTable.TABLE.name
        val LISTS = setOf("manifest", "catalog")
        val TYPED = LISTS + setOf("cast", "lexicon", "places", PICTURES, "release", "contentHash", "seeds", "files")
    }
}

/** The table names its last episode without a season. While a left-out one has that number too, nothing is told. */
internal fun EndingTable.areReached(
    kept: Collection<Int>,
    gone: Collection<Int>,
): Boolean = after in kept && after !in gone

internal fun TitlePack.json() = Json.encodeToJsonElement(TitlePack.serializer(), this).jsonObject

private fun FileDirectory?.ids(): List<String> = this?.files.orEmpty().map { it.id.value }

private fun FileDirectory.json() = Json.encodeToJsonElement(FileDirectory.serializer(), this)

/** The compiler gives the depth map of a picture its name with an ending. Nobody else says that name. */
internal fun Set<String>.nameThe(id: String): Boolean = id in this || id.removeSuffix(".depth") in this

private fun JsonObject.with(
    key: String,
    value: JsonElement,
): JsonObject = JsonObject(this + (key to value))

/** Every phone that he holds in this episode: the first one, one that lay away, and one that is handed over. */
private fun EpisodeFile.phones(all: PhonesTable): Set<PhoneId> {
    val turns = PhoneTurns.TABLE.of(pack) ?: return all.devices.mapTo(mutableSetOf()) { it.id }
    val handed =
        pack.ops
            .filterIsInstance<Op.Sys>()
            .filter { it.event.kind == StoryEvents.HANDOVER }
            .mapNotNull { it.event.fields["phone"] }
            .map(::PhoneId)
    return (turns.away.map { it.phone } + turns.phone + handed).toSet()
}

private val PHONES = PhonesTable.TABLE.name
