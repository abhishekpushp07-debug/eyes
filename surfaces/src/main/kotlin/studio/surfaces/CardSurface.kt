package studio.surfaces

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.InteractionView
import studio.kernel.Registry
import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.ui.phone.plugin.SurfaceHost

/** Only visible labels leave the query. The shell translates positions into script indices. */
@Stable
internal class MountedCard private constructor(
    val prompt: DecisionPrompt,
    val rows: ImmutableList<DecisionRow<Int>>,
    private val host: SurfaceHost<*>,
) {
    // The session layer owns single-flight delivery, dismissal and retry on a rejected press.
    fun choose(position: Int) {
        if (rows.getOrNull(position)?.enabled == true) host.choose(position)
    }

    companion object {
        fun bind(
            view: InteractionView,
            host: SurfaceHost<*>,
            keywords: Set<String>,
        ): MountedCard? {
            if (view.options.isEmpty()) return null
            val prompt = DecisionPrompt.parse(view.prompt, keywords)
            val rows =
                view.options.mapIndexed { position, option ->
                    DecisionRow(position, option.label, !option.tried)
                }
            return MountedCard(prompt, rows.toPersistentList(), host)
        }
    }
}

internal fun interface CardRenderer {
    fun mount(
        view: InteractionView,
        host: SurfaceHost<*>,
    ): MountedCard?
}

internal fun Registry.Builder<String, CardRenderer>.installCard(toolKeywords: Set<String>) {
    val keywords = toolKeywords.toSet()
    register("card", CardRenderer { view, host -> MountedCard.bind(view, host, keywords) })
}
