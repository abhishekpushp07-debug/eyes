package studio.engine.search

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorMode
import studio.engine.files.RevealedFiles
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import java.lang.ref.WeakReference

/**
 * Confine to the renderer thread. Mount once on every save load, branch change or episode restart.
 * Even remounting the same actor invalidates all previously handed out controls.
 */
internal class SaveSearch {
    private var active: Binding? = null

    fun mount(
        session: TitleSession,
        title: TitlePack,
        files: () -> RevealedFiles,
    ): Mounted {
        val owner = Mounted()
        active = Binding(owner, session, title, files)
        return owner
    }

    inner class Mounted internal constructor() : AutoCloseable {
        private val current: Binding? get() = active?.takeIf { it.owner === this }

        override fun close() {
            if (current != null) active = null
        }

        fun query(request: Query<Ctx>): List<Hit<Ctx>> {
            val source = current ?: return emptyList()
            val result = source.query(request)
            return if (current === source) result else emptyList()
        }

        /** Call on transcript expansion. Invoke the returned action only after the text was displayed. */
        fun transcript(
            expected: SessionState,
            seq: Int,
        ): (() -> Boolean)? {
            val source = current ?: return null
            val scope = source.files()
            if (!source.matches(expected) || expected.transcript(seq) == null || current !== source) return null
            return acknowledgement(WeakReference(expected), WeakReference(scope), seq)
        }

        private fun acknowledgement(
            frame: WeakReference<SessionState>,
            scope: WeakReference<RevealedFiles>,
            seq: Int,
        ): () -> Boolean =
            confirm@{
                val expected = frame.get() ?: return@confirm false
                frame.clear()
                val source = current ?: return@confirm false
                val files = scope.get() ?: return@confirm false
                source.confirm(expected, files, seq) && current === source
            }
    }

    private class Binding(
        val owner: Mounted,
        val session: TitleSession,
        title: TitlePack,
        val files: () -> RevealedFiles,
    ) {
        private val index = SessionSearch(session, title, files)
        private val shown = mutableMapOf<Pair<Ctx, Int>, DisplayedText>()
        private var inventory: RevealedFiles? = null
        private var indexed = WeakReference<SessionState>(null)

        fun matches(expected: SessionState): Boolean = session.state.value === expected

        fun confirm(
            expected: SessionState,
            scope: RevealedFiles,
            seq: Int,
        ): Boolean {
            if (files() !== scope || !matches(expected)) return false
            val part = expected.transcript(seq) ?: return false
            if (!sync(expected, scope)) return false
            val key = part.context to seq
            if (key in shown) return true
            shown[key] = part
            indexed.clear()
            if (sync(expected, scope)) return true
            shown.remove(key)
            return false
        }

        fun query(request: Query<Ctx>): List<Hit<Ctx>> {
            val expected = session.state.value
            if (!sync(expected, files())) return emptyList()
            return index.query(request).takeIf { matches(expected) }.orEmpty()
        }

        private fun sync(
            expected: SessionState,
            scope: RevealedFiles,
        ): Boolean {
            if (inventory !== scope) {
                inventory = scope
                shown.clear()
                indexed.clear()
            }
            if (indexed.get() === expected) return matches(expected)
            indexed.clear()
            if (!index.refresh(displayed = shown.values.toList())) return false
            if (files() !== scope || !matches(expected)) return false
            indexed = WeakReference(expected)
            return true
        }
    }
}

/** The session owns this display receipt. It is never written into a save or shared between playbacks. */
internal class ShownTranscripts {
    private val empty = persistentMapOf<Int, DisplayedText>()
    private var playback: Long? = null
    private var shown = empty

    @Synchronized
    fun snapshot(frame: SessionState): PersistentMap<Int, DisplayedText> =
        if (frame.playback == playback) shown else empty

    @Synchronized
    fun confirm(
        owner: TitleSession,
        frame: SessionState,
        item: Item.Bubble,
        text: String,
    ): Boolean {
        if (owner.state.value !== frame || !frame.readable()) return false
        val current = snapshot(frame)
        val displayed = frame.transcript(item.seq)?.takeIf { it.source === item } ?: return false
        if (current[item.seq]?.source === item) return current[item.seq]?.text == text
        val exact = displayed.shownAs(text) ?: return false
        if (owner.state.value !== frame) return false
        playback = frame.playback
        shown = current.putting(item.seq, exact)
        return true
    }

    private fun SessionState.readable(): Boolean =
        status == SessionStatus.PLAYING && !director.locked && director.gate == null &&
            director.mode != DirectorMode.PAUSED
}

private fun SessionState.transcript(seq: Int): DisplayedText? {
    val context = director.focus as? OpContext.InThread ?: return null
    if (view.incomingMessages()[context.id]?.binarySearch(seq)?.let { it >= FIRST_INDEX } != true) return null
    val rows = view.items(context)
    val row = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble ?: return null
    return DisplayedText.transcript(context, row)
}

private const val FIRST_INDEX = 0
