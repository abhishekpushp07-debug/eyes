package studio.surfaces.paper

import androidx.compose.runtime.Composable
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene

/** Two papers that belong together: a tear closes on its other half, a folded sheet goes into its envelope. */
@Composable
internal fun CompareKit.fitSurface(scene: CompareScene) {
    val question = paperQuestion(scene)
    val torn = question?.held?.torn
    val folds = question?.held?.folds
    when {
        question == null || question.others.isEmpty() -> fallback.Surface(scene.request, scene.host)
        torn != null -> tornSurface(scene, question, torn)
        folds != null -> foldSurface(scene, question, folds)
        else -> fallback.Surface(scene.request, scene.host)
    }
}
