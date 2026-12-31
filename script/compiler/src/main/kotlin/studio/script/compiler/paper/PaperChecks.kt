package studio.script.compiler.paper

import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.invalid
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperSheet
import studio.script.model.story.TornEdge

/** What a sheet cannot know about itself: whether the other sheets of its episode leave the question fair. */
internal object PaperChecks {
    fun problems(records: List<PaperRecord>): List<Problem> =
        looks(records) + names(records) + letters(records) + tears(records) + envelopes(records) + words(records)

    /** Whoever hears the page has only the words, so they must differ and agree exactly as the values do. */
    private fun looks(records: List<PaperRecord>): List<Problem> {
        val traits = records.flatMap { record -> record.sheet.features.map { it to record } }
        val alike =
            traits.clash(
                { Fold.normalize(it.look) },
                { it.value },
                "looks the same elsewhere with another value",
            )
        return alike +
            traits.clash({ it.value }, { Fold.normalize(it.look) }, "has this value elsewhere with another look")
    }

    private fun List<Pair<PaperFeature, PaperRecord>>.clash(
        one: (PaperFeature) -> String,
        other: (PaperFeature) -> String,
        told: String,
    ): List<Problem> =
        groupBy { (trait, _) -> trait.id to one(trait) }.values.mapNotNull { group ->
            val (first, _) = group.first()
            val (trait, record) = group.lastOrNull { (it, _) -> other(it) != other(first) } ?: return@mapNotNull null
            record.wrong("${trait.id} (\"${trait.look}\") $told")
        }

    /** An answer names a place by its id alone. A dent counts the sides it is seen from, each once. */
    private fun names(records: List<PaperRecord>): List<Problem> =
        records.flatMap { record ->
            val dents =
                record.sheet.relief
                    ?.dents
                    .orEmpty()
            val layers =
                record.sheet.layers
                    ?.layers
                    .orEmpty()
            val ids = record.sheet.features.map { it.id } + dents.map { it.id } + layers.map { it.id }
            val twice = ids.groupBy { it }.filterValues { it.size > ONE }.keys
            twice.map { record.wrong("two things on it have the id $it") } +
                dents.filter { it.sides.distinct() != it.sides }.map {
                    record.wrong(
                        "the dent ${it.id} names a side twice",
                    )
                }
        }

    /** A letter that sinks or prints pale is a habit only where the page shows it. */
    private fun letters(records: List<PaperRecord>): List<Problem> =
        records.flatMap { record ->
            record.sheet.letters().filter { it !in record.page }.map { letter ->
                record.wrong("its machine is known by \"$letter\", which is nowhere on the page")
            }
        }

    /** A torn piece has one other half. Between it and every other piece light must stay, wherever the player shoves it. */
    private fun tears(records: List<PaperRecord>): List<Problem> =
        records.flatMapIndexed { index, piece ->
            val edge = piece.sheet.torn ?: return@flatMapIndexed emptyList()
            val doubles = records.filter { it.sheet.torn?.fits(edge) == true }.drop(ONE)
            val strangers = records.drop(index.inc()).filter { it.sheet.torn?.nearlyFits(edge) == true }
            (doubles + strangers).map {
                val told = "Paper ${it.file} is not the one other half of ${piece.file} but closes on it, or nearly"
                invalid(it.ref, told, ProblemCode.STORY_PAPER_FALSE_FIT)
            }
        }

    private fun TornEdge.nearlyFits(other: TornEdge): Boolean =
        !fits(other) && (-SLIPS..SLIPS).any { step -> touch(other, step * SLIP)?.let { it.gap < OPEN } == true }

    private fun envelopes(records: List<PaperRecord>): List<Problem> {
        val insides = records.filter { it.sheet.envelope }.map { it.sheet.size }
        if (insides.isEmpty()) return emptyList()
        return records.mapNotNull { letter ->
            val packet = letter.sheet.folds?.folded(letter.sheet.size) ?: return@mapNotNull null
            if (insides.any { it.holds(packet) }) return@mapNotNull null
            val told = "Paper ${letter.file} goes into no envelope: folded it is ${packet.width} by ${packet.height} mm"
            invalid(letter.ref, told, ProblemCode.BIND_PAPER_INVALID)
        }
    }

    /** Whoever hears a picture has only the words that were written down for it. What the light finds is not among them. */
    private fun words(records: List<PaperRecord>): List<Problem> =
        records.mapNotNull { record ->
            val sheet = record.sheet
            val written = sheet.words
            val found =
                sheet.relief
                    ?.dents
                    .orEmpty()
                    .map { it.text } +
                    sheet.layers
                        ?.layers
                        .orEmpty()
                        .map { it.text }
            val early = found.firstOrNull { it saidIn written.orEmpty() }
            when {
                record.page.isNotEmpty() -> {
                    "its page has its words, no others beside them".takeIf { written != null }
                }

                written == null -> {
                    UNWRITTEN.takeIf {
                        sheet !=
                            PaperSheet(
                                size = sheet.size,
                                envelope = sheet.envelope,
                            )
                    }
                }

                else -> {
                    early?.let { "its words say \"$it\", which is for the light to find" }
                }
            }?.let(record::wrong)
        }

    private infix fun String.saidIn(words: String): Boolean =
        " ${Fold.normalize(this)} " in " ${Fold.normalize(words)} "

    private const val UNWRITTEN = "it is a picture. Write down in `words` what stands on it, for whoever hears it"
    private const val ONE = 1
    private const val SLIP = 0.005
    private const val SLIPS = 20 // A tenth of the edge to either side.
    private const val OPEN = 3 * TornEdge.CLOSED
}

internal fun PaperRecord.wrong(told: String): Problem =
    invalid(ref, "Paper $file: $told", ProblemCode.BIND_PAPER_INVALID)

/** The letters by which the machine of this sheet is known. */
internal fun PaperSheet.letters(): List<String> = listOfNotNull(machine?.sinks, machine?.worn)
