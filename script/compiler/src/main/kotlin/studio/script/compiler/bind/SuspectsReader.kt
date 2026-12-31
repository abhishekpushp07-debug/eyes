package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagId
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.player
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.Appearance
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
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
    val told = rows.filter { it.told?.season == input.tree.season.id }.groupBy { it.told?.episode }
    for (pack in input.episodes.map { it.pack }) {
        val says =
            told[pack.header.episode].orEmpty().map { SuspectTable.Told(it.contact, checkNotNull(it.told).pc) }
        val nights =
            pack.nights().map { index ->
                SuspectTable.Night(index, pack.interactions[index].options.mapNotNull { people[it.label] })
            }
        if (nights.isNotEmpty() ||
            says.isNotEmpty()
        ) {
            into.put(pack.header.episode, SuspectTable.TABLE, SuspectTable(nights, says))
        }
    }
}

/** "You said so" stands under a message of somebody else, and only where he could have said it on an evening before. */
internal fun suspectProblems(input: SeasonInput): List<Problem> {
    val book = input.books.of(SuspectBook.TABLE) ?: return emptyList()
    val packs = input.episodes.map { it.pack }
    return book.value.suspect.mapIndexedNotNull { index, row ->
        val told = row.told?.takeIf { it.season == input.tree.season.id } ?: return@mapIndexedNotNull null
        val name = input.source.known(row)
        val other =
            book.value.suspect
                .take(index)
                .firstOrNull { it.told == told }
        val before = packs.takeWhile { it.header.episode < told.episode }
        val text =
            when {
                !input.isMessage(packs.first { it.header.episode == told.episode }, told.pc) -> NO_MESSAGE
                other != null -> TAKEN.format(input.source.known(other), name)
                before.none { pack -> pack.nights().any { pack.asks(it, name) } } -> TOO_EARLY.format(name)
                else -> return@mapIndexedNotNull null
            }
        invalid(book.at("suspect[$index].told"), text)
    }
}

private fun EpisodePack.asks(
    night: Int,
    name: String,
) = interactions[night].options.any { it.label == name }

/** Something that another person writes to him, in a chat. */
private fun SeasonInput.isMessage(
    pack: EpisodePack,
    pc: Int,
): Boolean {
    val said = pack.ops[pc] as? Op.Say ?: return false
    val place =
        pack.ops
            .take(pc)
            .filterIsInstance<Op.Enter>()
            .lastOrNull()
            ?.context
    val chat = source.cast.threads.firstOrNull { it.id == (place as? OpContext.InThread)?.id }
    return said.from != source.player && chat != null && chat.kind != ThreadKind.CALL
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
private const val NO_MESSAGE =
    "Under this line nobody reads that he said so. Take a message that somebody else writes to him."
private const val TOO_EARLY =
    "Nobody can have said so yet: no night before this message asks about \"%s\". Take a later message."
private const val TAKEN = "This message says already that it was \"%s\". Take another one for \"%s\"."
private const val FIRST = 1
private val FIRST_LINE_OF = Regex("""^(?:[a-z0-9-]+\s+)?e(\d+)\s""")
