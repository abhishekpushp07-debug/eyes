package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ThreadNames
import studio.script.model.TitleManifest

public data class Appearance(
    val episode: Int,
    val ref: SourceRef,
)

public data class ThreadTable(
    val threads: Map<ThreadId, ThreadDef>,
    val first: Map<ThreadId, Appearance>,
    val problems: List<Problem>,
)

public object ThreadResolver {
    public fun resolve(
        episodes: List<EpisodeAst>,
        manifest: TitleManifest,
        cast: Cast,
        strict: Boolean = false,
    ): ThreadTable {
        val collector = ThreadCollector(manifest, cast, strict)
        for (episode in episodes.sortedBy { it.number }) {
            for (item in episode.items.filterIsInstance<Item.ThreadSwitch>()) {
                collector.record(item.name.trim(), Appearance(episode.number, item.ref))
            }
        }
        return collector.table()
    }
}

private class ThreadCollector(
    private val manifest: TitleManifest,
    private val cast: Cast,
    private val strict: Boolean,
) {
    private val threads = mutableMapOf<ThreadId, ThreadDef>()
    private val first = mutableMapOf<ThreadId, Appearance>()
    private val problems = mutableListOf<Problem>()
    private val declared = cast.threads.associateBy { it.id }

    fun table(): ThreadTable = ThreadTable(threads.toMap(), first.toMap(), problems.toList())

    fun record(
        written: String,
        at: Appearance,
    ) {
        val known = cast.thread(written)
        val id = known?.id ?: cast.idOf(written, manifest.vocab)
        val previous = declared[id] ?: threads[id]
        if (previous != null && previous.written != written && !previous.isLineOf(written)) {
            problems.add(
                Problem(
                    ProblemCode.SEMANTIC_THREAD_COLLISION,
                    Severity.ERROR,
                    "Two thread headings share an identifier. Rename one heading or assign distinct IDs.",
                    at.ref,
                ),
            )
            return
        }
        if (id in first) return
        val thread = known ?: previous ?: create(written, id, at.ref)
        threads[id] = thread
        first[id] = at
    }

    /** Two names of one person ring the same line. Any other two headings are two conversations. */
    private fun ThreadDef.isLineOf(written: String): Boolean =
        kind == ThreadKind.CALL && ThreadNames.classify(written, manifest.vocab).value.kind == ThreadKind.CALL

    private fun create(
        written: String,
        id: ThreadId,
        ref: SourceRef,
    ): ThreadDef {
        val name = ThreadNames.classify(written, manifest.vocab).value
        val call = name.kind == ThreadKind.CALL
        // The heading of a call names its one member. There is nothing left to declare.
        if (!call) problems.add(undeclared(ref))
        val hostKind =
            when (name.kind) {
                ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER -> "messages"
                ThreadKind.CALL -> "calls"
                else -> "chat"
            }
        val app = manifest.apps.find { it.label == written } ?: manifest.apps.find { it.kind == hostKind }
        val members = if (call) listOfNotNull(cast.caller(name.title)) else emptyList()
        return ThreadDef(id, written, name.kind, name.title, app?.id ?: AppId(hostKind), members)
    }

    private fun undeclared(ref: SourceRef): Problem =
        Problem(
            ProblemCode.SEMANTIC_THREAD_UNDECLARED,
            if (strict) Severity.ERROR else Severity.WARNING,
            "Declare the thread in the cast to supply its members and host app.",
            ref,
        )
}
