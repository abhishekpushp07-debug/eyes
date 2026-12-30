package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.Appearance
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.story.SuspectBook
import studio.script.model.story.SuspectTable

/** Who stands behind each name of a night. No name stands for two people. */
internal fun makeSuspects(
    input: SeasonInput,
    into: MadeTables,
) {
    val rows =
        input.books
            .of(SuspectBook.TABLE)
            ?.value
            ?.suspect ?: return
    val people = rows.associate { input.source.known(it) to it.contact }
    for (pack in input.episodes.map { it.pack }) {
        val nights =
            pack.nights().map { index ->
                SuspectTable.Night(index, pack.interactions[index].options.mapNotNull { people[it.label] })
            }
        if (nights.isNotEmpty()) into.put(pack.header.episode, SuspectTable.TABLE, SuspectTable(nights))
    }
}

private fun EpisodePack.nights() = interactions.indices.filter { interactions[it].tool == SuspectTable.NIGHT }

/** As the player knows him: a stranger who writes from a number is that number, whatever the cast calls him. */
internal fun TitleSource.known(row: SuspectBook.Row): String {
    val contact = cast.contacts.first { it.id == row.contact }
    val number = cast.threads.firstOrNull { it.kind == ThreadKind.UNKNOWN_NUMBER && contact.id in it.members }
    return row.name ?: number?.title?.takeIf { contact.kind == ContactKind.UNKNOWN_NUMBER } ?: contact.name
}

/** The flags that a name sets, read before any line has its number. The script may ask for one from the next evening on. */
internal fun TitleSource.flagsOfTheNight(): Map<FlagId, Appearance> {
    val toml = book[SuspectBook.TABLE.name]?.let { TomlSource.read(it).getOrNull() } ?: return emptyMap()
    val rows = (toml.data["suspect"] as? JsonArray).orEmpty().map { it as? JsonObject }
    return rows
        .mapIndexedNotNull { index, row ->
            val flag = row.text("flag")?.let { FlagId.of(it).getOrNull() } ?: return@mapIndexedNotNull null
            val first =
                FIRST_LINE_OF
                    .find(row.text("from").orEmpty())
                    ?.groupValues
                    ?.last()
                    ?.toIntOrNull() ?: FIRST
            flag to Appearance(first, SourceRef(FILE, toml.line("suspect[$index].flag")))
        }.toMap()
}

private fun JsonObject?.text(key: String): String? = (this?.get(key) as? JsonPrimitive)?.content

private const val FILE = "book/suspects.toml"
private const val FIRST = 1
private val FIRST_LINE_OF = Regex("""^(?:[a-z0-9-]+\s+)?e(\d+)\s""")
