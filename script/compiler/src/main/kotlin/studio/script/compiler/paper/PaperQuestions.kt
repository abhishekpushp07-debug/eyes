package studio.script.compiler.paper

import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.invalid
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.PaperBar
import studio.script.model.story.PaperTable

/** Whether the player can find and prove what a question about papers asks of him. */
internal class PaperQuestions(
    private val records: Map<AssetId, PaperRecord>,
) {
    fun fault(
        question: BindingBlock,
        answer: Target,
    ): Problem? {
        val form = question["form"].takeIf { it in PaperTable.FORMS } ?: return null
        val earlier = question.paper("earlier")
        val later = question.paper("later")
        val against = answer as? Target.Against
        if (form == "hand" || form == "machine") {
            val told = groundless(against, earlier, later, form == "machine") ?: return null
            return invalid(question.ref, told, ProblemCode.STORY_PAPER_NO_GROUND)
        }
        val things = things(form, earlier, later)
        val words = question.children("claim").mapNotNull { it["id"] }.map(::ClaimId)
        val lies = (against?.target ?: answer) in things && (against == null || against.claim in words)
        if (lies) return null
        val told = "Nobody can give this answer to a question of the form $form about ${earlier?.file}: $answer"
        return invalid(question.ref, told, ProblemCode.BIND_PAPER_UNKNOWN)
    }

    /** Whoever hears the page hears every look at once, so none may hold the words of an option. */
    fun told(
        question: BindingBlock,
        labels: List<String>,
    ): List<Problem> {
        if (question["form"] !in PaperTable.FORMS) return emptyList()
        return listOfNotNull(question.paper("earlier"), question.paper("later")).flatMap { paper ->
            paper.sheet.features.mapNotNull { trait ->
                val label = labels.firstOrNull { trait.look.holds(it) } ?: return@mapNotNull null
                paper.wrong("the look of ${trait.id} says \"$label\", which is an answer to a question about it")
            }
        }
    }

    private fun String.holds(label: String): Boolean {
        val words = Fold.normalize(label)
        return words.isNotEmpty() && " $words " in " ${Fold.normalize(this)} "
    }

    /** The papers without which the table does not open: those the question names, and for a fit one that is right. */
    fun needs(
        question: BindingBlock,
        options: List<OptionDef>,
    ): List<Set<Target.File>> {
        val form = question["form"].takeIf { it in PaperTable.FORMS } ?: return emptyList()
        val named =
            listOfNotNull(
                question.paper("earlier"),
                question.paper("later"),
            ).map { setOf(Target.File(it.file)) }
        if (form != "fit") return named
        val right = options.filter { it.result != ChoiceResult.WRONG }.flatMap { it.targets }
        return named.plusElement(
            right.map { (it as? Target.Against)?.target ?: it }.filterIsInstance<Target.File>().toSet(),
        )
    }

    private fun BindingBlock.paper(key: String): PaperRecord? = this[key]?.let { records[AssetId(it)] }

    /** What lies on the table and can be handed in. */
    private fun things(
        form: String,
        held: PaperRecord?,
        later: PaperRecord?,
    ): Set<Target> =
        when (form) {
            "light" -> {
                held
                    ?.on(
                        held.sheet.relief
                            ?.dents
                            .orEmpty()
                            .map { it.id },
                    ).orEmpty()
            }

            "layers" -> {
                held
                    ?.on(
                        held.sheet.layers
                            ?.layers
                            .orEmpty()
                            .map { it.id },
                    ).orEmpty()
            }

            "bars" -> {
                listOfNotNull(held, later).flatMap { it.on(it.bars()) }.toSet()
            }

            "fit" -> {
                records.values
                    .filter { held != null && it.meets(held) }
                    .map { Target.File(it.file) }
                    .toSet()
            }

            else -> {
                emptySet()
            }
        }

    private fun PaperRecord.on(places: List<String>): Set<Target> = places.map { Target.Hotspot(file, it) }.toSet()

    private fun PaperRecord.bars(): List<String> = PaperBar.of(page.lines()).map(PaperBar::id)

    private fun PaperRecord.meets(held: PaperRecord): Boolean {
        val tear = held.sheet.torn
        return if (tear != null) sheet.torn?.faces(tear) == true else held.sheet.folds != null && sheet.envelope
    }

    private fun groundless(
        answer: Target.Against?,
        earlier: PaperRecord?,
        later: PaperRecord?,
        machine: Boolean,
    ): String? {
        val claim = answer?.claim?.takeIf { it == PaperGround.SAME || it == PaperGround.APART }
        if (claim == null || earlier == null || later == null || earlier === later) {
            return "A hand or a machine is proved on two papers, earlier and later, with same(..) or apart(..)"
        }
        val papers = listOf(earlier, later)
        val letters = if (machine) papers.flatMap { it.sheet.letters() } else emptyList()
        val unseen = letters.filter { letter -> papers.any { letter !in it.page } }
        return PaperGround.of(claim, earlier.sheet, later.sheet).fault(answer.target, later.file)
            ?: "$unseen must stand on both pages, or nobody sees which machine spoils it".takeIf { unseen.isNotEmpty() }
    }
}
