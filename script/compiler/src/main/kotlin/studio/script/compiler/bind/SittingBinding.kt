package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.story.Sitting

/** The finished episode a sitting is read against. Its anchors become the numbers of that episode. */
internal class SittingScope(
    val anchors: Anchors,
    val file: BindingFile,
    val cast: Cast,
    val episode: LoweredEpisode,
)

internal data class BoundSitting(
    val id: String,
    val sitting: Sitting,
    val block: BindingBlock,
)

/** Every mistake of one block is reported at once, so that the writer mends it in one go. */
internal fun SittingScope.readSitting(block: BindingBlock): Outcome<BoundSitting> = SittingBinding(this, block).read()

/** The question of a move opens its own tool, unless the writer's keyword already chose one. */
internal fun Sitting.performed(questions: List<InteractionDef>): List<InteractionDef> {
    val kinds = moves.associate { it.ask to it.kind }
    return questions.mapIndexed { index, question ->
        val kind = kinds[index]
        if (kind == null || kind == Sitting.MoveKind.QUESTION || question.tool != null) return@mapIndexed question
        with(question) {
            InteractionDef(Presentation.TOOL, kind.name.lowercase(), resolve, prompt, anchor, options, closesAt)
        }
    }
}

/** The ordinary target reader, asked for one item that belongs to no option. */
internal fun SittingScope.proof(
    raw: String,
    question: Item.Choice,
): Target? {
    val tool = BindingBlock(JsonObject(mapOf("tool" to JsonPrimitive("exhibit"))), question.ref)
    val option = mapOf(FIRST to OptionBinding(false, null, listOf(raw)))
    val request = InteractionBinding(question, null, null, option, null, tool)
    return TargetBinding(anchors, file)
        .resolve(request)
        .getOrNull()
        ?.get(FIRST)
        ?.singleOrNull()
}

private const val FIRST = 1

private class SittingBinding(
    private val scope: SittingScope,
    private val block: BindingBlock,
) {
    private val problems = mutableListOf<Problem>()
    private val pack = scope.episode.pack
    private val files =
        scope.anchors.directory
            ?.byId
            .orEmpty()

    fun read(): Outcome<BoundSitting> {
        val id = block.words("id", "A sitting")
        val from = block.place("from", "The sitting")
        val until = block.place("until", "The sitting")
        if (from >= until &&
            until != NOWHERE
        ) {
            block.refuse("until must come after from: the sitting ends before it begins")
        }
        val sitting =
            Sitting(
                name = block.words("name", "A sitting"),
                kind = block.word("kind", "The sitting"),
                from = from,
                until = until,
                seats = block.children("seat").map(::seat),
                moves = block.children("move").map(::move),
                degrees = block.children("degree").map(::degree),
                floors =
                    block.children("floor").map {
                        Sitting.Floor(it.place("from", "A floor"), it.person("who", "A floor"))
                    },
                custody = (block.data["custody"] as? JsonObject)?.let { custody(BindingBlock(it, block.ref)) },
                voices = voices(),
            )
        return if (problems.isEmpty()) Outcome.Ok(BoundSitting(id, sitting, block)) else Outcome.Err(problems)
    }

    private fun seat(row: BindingBlock): Sitting.Seat {
        val who = row.person("who", "A seat")
        val contact = scope.cast.contacts.find { it.id == who }
        val names = listOfNotNull(contact?.name) + contact?.aliases.orEmpty()
        val role = row.words("role", "The seat of $who")
        return Sitting.Seat(who, role, row.word("side", "The seat of $who"), row["mark"].orEmpty(), names.distinct())
    }

    private fun move(row: BindingBlock): Sitting.Move {
        val question = scope.anchors.choice(row).checked("A move") as? Item.Choice
        val ask = question?.let { asked(it) } ?: NOWHERE
        val name = "The move \"${row["at"]}\""
        val kind = row.word<Sitting.MoveKind>("kind", name)
        if (kind in papers && pack.interactions.getOrNull(ask)?.present == Presentation.PROOF) {
            row.refuse("$name offers [pin] options. Write them as [ok] or [x] and name the papers as targets")
        }
        return Sitting.Move(
            ask = ask,
            kind = kind,
            voices = row.voices(kind, name),
            strikes = row.strings("strikes").map { row.option(question, it) },
            answers = row.children("answer").map { answer(it, question) },
        )
    }

    private fun BindingBlock.voices(
        kind: Sitting.MoveKind,
        where: String,
    ): Int {
        val least = if (kind == Sitting.MoveKind.CHAIN) CHAIN else ONE
        val voices = (this["voices"] ?: return least).toIntOrNull() ?: NOWHERE
        if (voices < least) refuse("$where needs voices = $least or more")
        return voices
    }

    private fun answer(
        row: BindingBlock,
        question: Item.Choice?,
    ): Sitting.Answer {
        val raw = row.words("item", "An answer")
        val item = question?.let { scope.proof(raw, it) }
        if (item == null &&
            raw.isNotEmpty()
        ) {
            row.refuse("Unknown paper $raw. Write it like pin(P01), file(receipt) or line(receipt, 4)")
        }
        val option = row.option(question, row.words("option", "An answer"))
        return Sitting.Answer(option, row.person("by", "An answer"), item ?: Target.Pick(NOWHERE))
    }

    private fun degree(row: BindingBlock): Sitting.Degree {
        val id = row.words("id", "A degree")
        val condition = row["when"]?.let { FlagExpr.parse(it).checked("The degree $id, when = \"$it\"") }
        for (flag in condition?.flags.orEmpty()) {
            if (flag !in
                scope.anchors.tree.flags.flags
            ) {
                row.refuse("The degree $id asks for $flag, which no option sets")
            }
        }
        return Sitting.Degree(id, row.words("words", "The degree $id"), condition)
    }

    private fun custody(row: BindingBlock): Sitting.Custody {
        val custody = Sitting.Custody(row.person("who", "custody"), row.instant("since"), row.instant("until"))
        if (custody.since > custody.until) row.refuse("custody ends before it begins. Check since and until")
        return custody
    }

    private fun voices(): Map<String, String> {
        val table = block.data["voices"] as? JsonObject ?: return emptyMap()
        for ((item, voice) in table) {
            val name = (voice as? JsonPrimitive)?.content.orEmpty()
            if (!isPaper(item) && !isNumber(item)) {
                block.refuse("voices: $item is no pin, no file and no unknown number of this title")
            }
            if (scope.cast.contacts.none { it.id.value == name } && !isPaper(name)) {
                block.refuse("voices: $item speaks as $name, which is no contact and no paper. ${people()}")
            }
        }
        return table.mapValues { (_, voice) -> (voice as? JsonPrimitive)?.content.orEmpty() }
    }

    /** `caller = "P07"`: the number is his whose voice P07 has, from the moment the player holds P07. */
    private fun isNumber(id: String): Boolean =
        scope.cast.contacts.any { it.id.value == id && it.kind == ContactKind.UNKNOWN_NUMBER } ||
            scope.cast.threads.any { it.id.value == id && it.kind == ThreadKind.UNKNOWN_NUMBER }

    private fun isPaper(id: String): Boolean = PinId(id) in scope.anchors.tree.pins.pins || AssetId(id) in files

    private fun asked(choice: Item.Choice): Int? =
        pack.ops.indices.firstNotNullOfOrNull { pc ->
            (pack.ops[pc] as? Op.Ask)?.interaction?.takeIf { scope.episode.sources.refs[pc] == choice.ref }
        }

    private fun BindingBlock.option(
        question: Item.Choice?,
        start: String,
    ): Int {
        val options = question?.options.orEmpty()
        val found = options.indices.singleOrNull { start.isNotBlank() && options[it].label.startsWith(start) }
        if (found == null && question != null) {
            refuse("\"$start\" must begin exactly one option of \"${question.prompt}\"")
        }
        return found ?: NOWHERE
    }

    private fun BindingBlock.place(
        key: String,
        where: String,
    ): Int {
        val raw = words(key, where).ifEmpty { return NOWHERE }
        val item = scope.anchors.at(raw, ref).checked("$where, $key") ?: return NOWHERE
        val pc =
            scope.episode.sources.refs
                .indexOf(item.ref)
        if (pc == NOWHERE) refuse("$where, $key: line ${item.ref.line} plays nothing by itself. Take the line after it")
        return pc
    }

    private fun BindingBlock.person(
        key: String,
        where: String,
    ): ContactId {
        val id = words(key, where)
        if (id.isNotEmpty() && scope.cast.contacts.none { it.id.value == id }) {
            refuse("$where, $key: nobody in cast.toml has the id $id. ${people()}")
        }
        return ContactId(id)
    }

    private fun BindingBlock.instant(key: String): StoryInstant {
        val raw = words(key, "custody")
        val date = StoryDate.parse(raw.substringBeforeLast(' ')).getOrNull()
        val clock = StoryClock.parse(raw.substringAfterLast(' ')).getOrNull()
        if (date != null && clock != null) return StoryInstant(date, clock)
        if (raw.isNotEmpty()) refuse("custody, $key: write the day and the time like 29 Feb 2028 06:00")
        return StoryInstant(DAWN)
    }

    private inline fun <reified E : Enum<E>> BindingBlock.word(
        key: String,
        where: String,
    ): E {
        val known = enumValues<E>()
        val found = known.find { it.name.lowercase() == this[key] }
        if (found == null) refuse("$where needs $key, one of ${known.joinToString { it.name.lowercase() }}")
        return found ?: known.first()
    }

    private fun BindingBlock.words(
        key: String,
        where: String,
    ): String {
        val value = this[key].orEmpty()
        if (value.isBlank()) refuse("$where needs $key")
        return value
    }

    private fun BindingBlock.refuse(message: String) {
        problems.add(invalid(ref, message, ProblemCode.BIND_SITTING_INVALID))
    }

    private fun <T> Outcome<T>.checked(where: String): T? {
        problemsOrEmpty().mapTo(problems) { it.copy(message = "$where: ${it.message}", ref = it.ref ?: block.ref) }
        return getOrNull()
    }

    private fun people(): String = "Known are " + scope.cast.contacts.joinToString { it.id.value }

    private companion object {
        const val NOWHERE = -1
        const val ONE = 1
        const val CHAIN = 2
        const val DAWN = 0L
        val papers = setOf(Sitting.MoveKind.EXHIBIT, Sitting.MoveKind.CHAIN)
    }
}
