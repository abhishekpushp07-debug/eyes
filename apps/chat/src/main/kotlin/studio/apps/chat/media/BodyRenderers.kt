package studio.apps.chat.media

import androidx.compose.runtime.Stable
import studio.kernel.Outcome
import studio.kernel.Registry

/** Keep the callable type intact so Compose render functions and size policies can be registered together. */
internal data class BodyRenderer<Render : Any, Measure : Any>(
    val render: Render,
    val reserve: Measure,
)

@Stable
internal class BodyRenderers<Render : Any, Measure : Any> private constructor(
    private val entries: Registry<String, BodyRenderer<Render, Measure>>,
    private val fallback: BodyRenderer<Render, Measure>,
) {
    operator fun get(kind: String): BodyRenderer<Render, Measure> = entries[kind] ?: fallback

    companion object {
        private val builtIns =
            listOf("text", "photo", "album", "voice", "forward", "doc", "location", "ride", "loop", "film")

        fun <Render : Any, Measure : Any> build(
            fallback: BodyRenderer<Render, Measure>,
            standard: (String) -> BodyRenderer<Render, Measure>,
            extensions: List<Pair<String, BodyRenderer<Render, Measure>>> = emptyList(),
        ): Outcome<BodyRenderers<Render, Measure>> =
            Registry
                .build<String, BodyRenderer<Render, Measure>> {
                    for (kind in builtIns) register(kind, standard(kind))
                    for ((kind, renderer) in extensions) register(kind, renderer)
                }.map { BodyRenderers(it, fallback) }
    }
}
