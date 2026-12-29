package studio.app.book3

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.TitleId
import studio.panel.AfterQuestion
import studio.panel.PanelDay
import studio.panel.PanelDesk
import studio.panel.PanelLine
import studio.panel.PanelNow
import studio.panel.PanelReply
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.panel.ShownLine
import studio.platform.AssetPackSource
import studio.script.model.ir.EpisodePack
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Invitation
import studio.ui.settings.panel.AfterState
import studio.ui.settings.panel.DoorState
import studio.ui.settings.panel.ReplyState
import studio.ui.settings.panel.episodeToAskAbout
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.ContinuationInterceptor

/**
 * What the app adds to the panel: what stands before the library, a desk while an invited player is in a title, and the
 * one thread on which both work. In a build without doors nobody waits, no desk is made and no file is written.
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
    private var passing: Job? = null

    /** Known only after the first [pass]. Before it there is nothing to ask anybody. */
    @Volatile private var invited = false
    private val current = MutableStateFlow<PanelDesk?>(null)

    /** For what outlives the screen that asked for it: a tap in the second in which the phone is put away. */
    private val afterwards = CoroutineScope(SupervisorJob() + writer)

    val steps = PanelSteps()

    /** Null for everybody who was not invited, and as long as no title is open. */
    val desk: StateFlow<PanelDesk?> = current.asStateFlow()

    /** Comes back when nothing stands before the library any more. In a build without doors that is at once. */
    suspend fun pass() {
        if (!withContext(writer) { packs.sealed }) return
        invited = true
        // Turning the phone ends the one who waits here and not what he waits for: what was typed stays.
        val walk = passing?.takeIf { it.isActive } ?: afterwards.launch { for (id in packs.titles()) come(id) }
        passing = walk
        walk.join()
    }

    private suspend fun come(id: TitleId) {
        if (packs.lock(id) != null) {
            val door = PanelStep.Door(id, packs.lost(id), DoorState { code, yes -> knock(id, code, yes) })
            steps.take { door }
        }
        steps.take {
            val replies = replies(id).takeIf { it.isNotEmpty() }
            replies?.let { PanelStep.Answers(id, ReplyState(it) { one -> atDesk(id) { desk -> desk.read(one) } }) }
        }
        steps.take { questions(id) }
    }

    /** Never on top of an ending: he is asked when he has left it, or when he opens the app again. */
    fun ask(id: TitleId): Job? = if (invited) afterwards.launch { steps.take { questions(id) } } else null

    private suspend fun questions(id: TitleId): PanelStep? {
        val (at, open) = deskOf(id)?.let(::toAsk) ?: return null
        val state =
            AfterState(
                open,
                { question, answer -> atDesk(id) { it.answered(at, question, answer) } },
                { text, ticked -> atDesk(id) { it.say(PanelWords(at, now().day, text, ticked)) } },
            )
        return PanelStep.Questions(id, state)
    }

    private fun toAsk(desk: PanelDesk): Pair<PanelLine, List<AfterQuestion>>? {
        val at = episodeToAskAbout(desk.page.value, endingInSight = false) ?: return null
        return desk.open(at).takeIf { it.isNotEmpty() }?.let { at to it }
    }

    /** True when his code opens the door. His yeses are written before he sees the first thing of the story. */
    suspend fun knock(
        id: TitleId,
        invitation: Invitation,
        yes: PanelYes,
    ): Boolean {
        if (!packs.admit(id, invitation)) return false
        withContext(writer) { deskOf(id)?.agree(yes) }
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
    fun atDesk(
        id: TitleId,
        work: (PanelDesk) -> Unit,
    ) {
        afterwards.launch { deskOf(id)?.let(work) }
    }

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

    companion object {
        /** This looks at no file yet. Whether the build is sealed is asked in [pass], away from the first picture. */
        fun of(
            context: Context,
            packs: PackSource,
            dispatchers: AppDispatchers,
        ): PanelHost? {
            val assets = packs as? AssetPackSource ?: return null
            return PanelHost(assets, dispatchers, File(context.noBackupFilesDir, "panel"))
        }
    }
}

private const val ALONE = 1

private fun today() = PanelNow(PanelDay(LocalDate.now().toEpochDay().toInt()), System.currentTimeMillis())
