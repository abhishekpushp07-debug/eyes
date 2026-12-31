package studio.engine.query

import studio.engine.paper.Papers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperTable

/** Everything in the answer lies on a revealed paper of this very question. Whether it is right is asked later. */
internal fun TitleSession.visiblePaperTarget(
    frame: SessionState,
    prompt: InteractionView,
    target: Target,
): Boolean {
    val question = Papers.question(this, frame, prompt) ?: return false
    val against = target as? Target.Against
    val given = against?.target ?: target
    val proof = given as? SetOf
    val paired = question.form in PAIRED
    val claim = against?.claim
    val said = if (paired) claim in VERDICTS else claim == null || question.words.any { it.first == claim }
    if (!said || paired != (proof != null)) return false
    val things = proof?.items ?: setOf(given)
    return things.size >= question.owed(claim) && frame.places(question).containsAll(things)
}

private fun SessionState.places(question: Papers.Question): Set<Target> =
    with(question) {
        when (form) {
            in PAIRED -> {
                others.flatMapTo(mutableSetOf()) { on(it, shared(held, it)) }
            }

            "light" -> {
                on(
                    held,
                    held.relief
                        ?.dents
                        .orEmpty()
                        .map { it.id },
                )
            }

            "layers" -> {
                on(
                    held,
                    held.layers
                        ?.layers
                        .orEmpty()
                        .map { it.id },
                )
            }

            "fit" -> {
                others.mapTo(mutableSetOf()) { Target.File(it.file) }
            }

            else -> {
                (others + held).flatMapTo(mutableSetOf()) { sheet -> on(sheet, sheet.bars.map { it.id }) }
            }
        }
    }

/** The places that both papers show, by the rule that worked out what proves it. */
private fun SessionState.shared(
    held: Papers.Sheet,
    other: Papers.Sheet,
): Collection<String> {
    val records = view.pack?.let(PAPERS::of).orEmpty()
    return records[other.file]?.let { records[held.file]?.shared(it) }?.keys.orEmpty()
}

private fun on(
    sheet: Papers.Sheet,
    places: Collection<String>,
): Set<Target> = places.mapTo(mutableSetOf()) { Target.Hotspot(sheet.file, it) }

private val PAIRED = setOf("hand", "machine")
private val VERDICTS = setOf(PaperTable.SAME, PaperTable.APART)
