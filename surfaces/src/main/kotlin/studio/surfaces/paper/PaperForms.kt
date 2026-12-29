package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.paper.Papers
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene

/** The way from an open question to its paper. What cannot be laid on the table is answered on the card. */
@Composable
internal fun CompareKit.paperForm(scene: CompareScene) {
    val question =
        remember(scene.state, scene.request) { Papers.question(session, scene.state, scene.request.interaction) }
    val form = question?.let { forms[it.form]?.takeIf { form -> form.fits(it) } }
    if (question == null || form == null) {
        fallback.Surface(scene.request, scene.host)
        return
    }
    val desk =
        remember(question, scene, this) {
            PaperDesk(
                scene.request.interaction.prompt,
                scene.key,
                question,
                image,
                { sheet, words -> papers?.invoke(sheet.source, words) },
            ) { scene.submit(this, it) }
        }
    form.draw(desk)
}

/** One form of the question. It [fits] only papers that carry what it shows. */
private class PaperForm(
    val fits: Papers.Question.() -> Boolean,
    val draw: @Composable PaperDesk.() -> Unit,
)

private val forms =
    mapOf(
        "bars" to PaperForm({ held.bars.isNotEmpty() }) { barSurface() },
        "machine" to PaperForm({ listOf(held, others.firstOrNull()).all { it?.machine != null } }) { machineSurface() },
        "fit" to PaperForm({ others.isNotEmpty() && (held.torn ?: held.folds) != null }) { fitSurface() },
    )

internal val paperForms: Set<String> = forms.keys

/** Two papers that belong together: a tear closes on its other half, a folded sheet goes into its envelope. */
@Composable
private fun PaperDesk.fitSurface() {
    val torn = question.held.torn
    val folds = question.held.folds
    if (torn != null) tornSurface(torn) else folds?.let { foldSurface(it) }
}
