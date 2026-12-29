package studio.app.book3

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.TitleId
import studio.panel.PanelDay
import studio.panel.PanelDesk
import studio.panel.PanelNow
import studio.panel.PanelReply
import studio.panel.PanelYes
import studio.panel.ShownLine
import studio.platform.AssetPackSource
import studio.script.model.ir.EpisodePack
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Invitation
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.ContinuationInterceptor

/**
 * What the app adds to the panel: the door before the library, a desk while an invited player is in a title, and the one
 * thread on which both work. In a build without doors nobody waits, no desk is made and no file is written.
 */
internal class PanelHost(
    private val packs: AssetPackSource,
    dispatchers: AppDispatchers,
    private val folder: File,
    private val now: () -> PanelNow = ::today,
) {
    private val writer = (dispatchers.io[ContinuationInterceptor] as CoroutineDispatcher).limitedParallelism(ALONE)
    private var title: TitleId? = null
    private var open: Pair<EpisodeKey, EpisodePack?>? = null
    private val closed = MutableStateFlow<TitleId?>(null)
    private val current = MutableStateFlow<PanelDesk?>(null)

    /** The title that waits for an invitation. */
    val door: StateFlow<TitleId?> = closed.asStateFlow()

    /** Null for everybody who was not invited, and as long as no title is open. */
    val desk: StateFlow<PanelDesk?> = current.asStateFlow()

    /** Comes back when every title of this build can be read. That is at once, except for the first time of a player. */
    suspend fun pass() {
        for (id in packs.titles()) {
            if (packs.lock(id) == null) continue
            closed.value = id
            closed.first { it != id }
        }
    }

    /** True when the door is open. His yeses are written before he sees the first thing of the story. */
    suspend fun knock(
        invitation: Invitation,
        yes: PanelYes,
    ): Boolean {
        val id = closed.value ?: return true
        if (!packs.admit(id, invitation)) return false
        withContext(writer) { deskOf(id)?.agree(yes) }
        closed.value = null
        return true
    }

    /** Watches one playback until it is cancelled. [episode] gives the pack that the player has open. */
    suspend fun play(
        id: TitleId,
        session: TitleSession,
        episode: suspend (EpisodeKey) -> EpisodePack?,
    ): Unit =
        withContext(writer) {
            val desk = deskOf(id) ?: return@withContext
            desk.back()
            title = id
            current.value = desk
            try {
                coroutineScope { watch(desk, session, episode) }
            } finally {
                desk.leave()
                close()
            }
        }

    private suspend fun CoroutineScope.watch(
        desk: PanelDesk,
        session: TitleSession,
        episode: suspend (EpisodeKey) -> EpisodePack?,
    ) {
        launch { session.cues.collect { desk.hear(it.id) } }
        session.state.collect { state ->
            if (state.episode != open?.first) open = state.episode to episode(state.episode)
            desk.see(state)
        }
    }

    /** Everything that a tap changes goes through here, because the disk is never touched while the phone draws. */
    suspend fun <T> atDesk(work: (PanelDesk) -> T): T? = withContext(writer) { current.value?.let(work) }

    /** What the writer answers in this build to somebody who was lost at that place. */
    suspend fun replies(id: TitleId): List<PanelReply> {
        val build =
            packs
                .beside(id, PanelReply.FILE)
                ?.decodeToString()
                ?.let(PanelReply::read)
                .orEmpty()
        return withContext(writer) { deskOf(id)?.replies(build).orEmpty() }
    }

    /** He leaves the panel. True when neither a page of his nor the key of his door is left on this phone. */
    suspend fun leave(id: TitleId): Boolean =
        withContext(writer) {
            val gone = deskOf(id)?.forget() != false
            close()
            packs.dismiss(id) && gone
        }

    private fun close() {
        title = null
        open = null
        current.value = null
    }

    /** What the panel knows lies on the disk, so a desk that is not in use can be made again at any time. */
    private suspend fun deskOf(id: TitleId): PanelDesk? {
        val mark = packs.door(id)?.let { BuildMark.of(it.mark) } ?: return null
        val place = ShownLine { key -> open?.takeIf { it.first == key }?.second }
        return current.value?.takeIf { title == id } ?: PanelDesk(File(folder, id.value), mark, place, now)
    }
}

private const val ALONE = 1

private fun today() = PanelNow(PanelDay(LocalDate.now().toEpochDay().toInt()), System.currentTimeMillis())
