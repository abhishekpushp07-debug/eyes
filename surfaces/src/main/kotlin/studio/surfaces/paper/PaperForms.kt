package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.paper.Papers
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene

/** The way from an open question to its paper. The engine gives no question whose papers lack what their form shows. */
@Composable
internal fun CompareKit.paperForm(scene: CompareScene) {
    val question =
        remember(scene.state, scene.request) { Papers.question(session, scene.state, scene.request.interaction) }
    if (question == null) {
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
    desk.paperTool()
}

private val forms: Map<String, @Composable PaperDesk.() -> Unit> =
    mapOf(
        "light" to { lightSurface() },
        "layers" to { layerSurface() },
        "hand" to { handSurface() },
        "bars" to { barSurface() },
        "machine" to { machineSurface() },
        "fit" to { fitSurface() },
    )

@Composable
internal fun PaperDesk.paperTool() {
    forms[question.form]?.invoke(this)
}

internal val paperForms: Set<String> = forms.keys

/** Two papers that belong together: a tear closes on its other half, a folded sheet goes into its envelope. */
@Composable
private fun PaperDesk.fitSurface() {
    val torn = question.held.torn
    val folds = question.held.folds
    if (torn != null) tornSurface(torn) else folds?.let { foldSurface(it) }
}
