package studio.engine.session

import studio.engine.query.NotebookPage
import studio.engine.query.signedPage
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.EpisodePack

/** One selected session. Persist each episode's signed pages in the same replacement as its compact result. */
internal class PageBoundary(
    initial: Snapshot,
    count: Int,
    roster: SeasonRoster,
    pack: (EpisodeKey) -> SeasonFlow.Pack,
    opening: (Next.Episode) -> World,
    replace: (Snapshot, Snapshot) -> Unit,
) {
    /** The trusted ending or original replay supplies both the expected identity and the checked terminal world. */
    class Evidence(
        val source: Checkpoint,
        val result: EpisodeResult,
        val originalHash: String,
        val consumed: Int,
        val committed: Set<Int>,
        val pack: EpisodePack,
        val world: World,
    ) {
        internal fun project(expected: Checkpoint, key: EpisodeKey, compact: EpisodeResult): List<NotebookPage>? {
            if (source !== expected || result !== compact || consumed != compact.replay.codes.size) return null
            val header = pack.header
            if (originalHash.isBlank() || header.contentHash != originalHash) return null
            if (EpisodeKey(header.title, header.season, header.episode) != key || world.episode != key) return null
            val terminal = world.result ?: return null
            if (world.status != Status.ENDED || terminal.attempts != compact.attempts) return null
            if (terminal.stats != compact.stats) return null
            if (terminal.carry != compact.carry && (compact.carry.patience.isNotEmpty() ||
                    terminal.carry.copy(patience = compact.carry.patience) != compact.carry)) return null
            // World.finish leaves replay metadata empty until compaction.
            if (terminal.replay != Replay() && terminal.replay != compact.replay) return null
            if (world.pages.keys != committed) return null
            return buildList {
                for (number in world.pages.keys.sortedDescending()) {
                    val entry = world.pages.getValue(number)
                    if (entry.total != entry.values.size || entry.correct !in 0..entry.total) return null
                    val page = pack.signedPage(world, number) ?: return null
                    val words = page.written ?: return null
                    if (words.isEmpty() || words.any { it.isBlank() } || page.bank != words) return null
                    if (words.size != page.lines.sumOf { line -> line.count { it == null } }) return null
                    add(page)
                }
            }
        }
    }

    class Snapshot private constructor(val checkpoint: Checkpoint, val pages: List<NotebookPage>) {
        internal fun advance(updated: Checkpoint, signed: List<NotebookPage>?): Snapshot {
            check(updated.between == (signed != null))
            return Snapshot(updated, if (signed.isNullOrEmpty()) pages else buildList {
                addAll(signed)
                addAll(pages)
            })
        }

        companion object {
            /** A missing or incompatible original is unresolved, distinct from a verified episode with no page. */
            fun restore(checkpoint: Checkpoint, verified: (Stored) -> Evidence?): Snapshot? {
                val pages = buildList {
                    for (row in checkpoint.results.asReversed()) {
                        val signed = verified(row)?.project(checkpoint, row.key, row.result) ?: return null
                        addAll(signed)
                    }
                }
                return Snapshot(checkpoint, pages)
            }
        }
    }

    private var retained = initial
    private var pending: List<NotebookPage>? = null
    private val writer = SeasonBoundary(initial.checkpoint, count, roster, pack, opening) { old, updated ->
        check(old === retained.checkpoint)
        val next = retained.advance(updated, pending)
        replace(retained, next)
        retained = next
    }

    val snapshot: Snapshot get() {
        check(writer.checkpoint === retained.checkpoint)
        return retained
    }

    fun finish(
        result: EpisodeResult,
        evidence: Evidence,
        history: Iterable<SeasonRow>,
        revealed: Set<Int>,
    ): Outcome<Next> {
        check(pending == null)
        val source = snapshot.checkpoint
        val key = checkNotNull(source.current).key
        // Reserve the writer before inspecting external evidence, even for episodes with no pages.
        pending = emptyList()
        try {
            pending = evidence.project(source, key, result)
                ?: return Outcome.Err(
                    listOf(Problem(ProblemCode.ENGINE_INVARIANT, Severity.ERROR, "Invalid signed pages")),
                )
            return writer.finish(source, key, result, history, revealed)
        } finally {
            pending = null
        }
    }

    fun handover(): EpisodeHandover = writer.handover()

    fun start(observed: Snapshot, key: EpisodeKey): World? =
        if (observed === snapshot) writer.start(observed.checkpoint, key) else null
}
