package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.model.Cast
import studio.script.model.TitleManifest

public sealed interface Context {
    public data class InThread(
        val id: ThreadId,
    ) : Context

    public data class InApp(
        val id: AppId,
    ) : Context

    public data object InScene : Context
}

public object ContextResolver {
    public fun resolve(
        episode: EpisodeAst,
        manifest: TitleManifest,
        cast: Cast,
    ): Checked<Map<SourceRef, Context>> {
        val cursor = ContextCursor(manifest, cast)
        val contexts =
            buildMap {
                for (item in episode.items) put(item.ref, cursor.assign(item))
            }
        return Checked(contexts, cursor.warnings)
    }
}

/** Follow file order, including switches inside alternatives. The raw thread register stays untouched. */
private class ContextCursor(
    private val manifest: TitleManifest,
    private val cast: Cast,
) {
    val warnings = mutableListOf<Problem>()
    private var current: Context = Context.InScene
    private var inside = false
    private var inherited = false
    private val ledger = manifest.apps.find { it.kind == "ledger" }
    private val openings =
        manifest.eventPatterns
            .filter { it.kind in setOf("ledger.open", "scene.open") }
            .map { it.kind to Regex(it.pattern) }

    fun assign(item: Item): Context {
        when (item) {
            is Item.BranchOpen -> inside = true
            is Item.BranchClose -> inside = false
            is Item.ThreadSwitch -> switch(item.name.trim())
            is Item.Event -> event(item.text)
            is Item.Message, is Item.Choice, is Item.Pin -> if (!inside && inherited) warn(item.ref)
            is Item.Note, is Item.Notif, is Item.LedgerLine -> Unit
        }
        return current
    }

    private fun switch(name: String) {
        val app = manifest.apps.find { it.label == name }
        current =
            if (app == null) {
                Context.InThread(cast.thread(name)?.id ?: ThreadId(Slug.of(name)))
            } else {
                Context.InApp(app.id)
            }
        inherited = inside && current is Context.InThread
    }

    private fun event(text: String) {
        val kind = openings.firstOrNull { it.second.matches(text) }?.first
        when {
            kind == "scene.open" -> {
                current = Context.InScene
            }

            ledger != null && (kind == "ledger.open" || text == "${ledger.label} · your day page") -> {
                current = Context.InApp(ledger.id)
            }

            else -> {
                return
            }
        }
        inherited = false
    }

    private fun warn(ref: SourceRef) {
        warnings.add(
            Problem(
                ProblemCode.SEMANTIC_CONTEXT_LEAK,
                Severity.WARNING,
                "Repeat the thread heading after the branch to make the destination explicit",
                ref,
            ),
        )
    }
}
