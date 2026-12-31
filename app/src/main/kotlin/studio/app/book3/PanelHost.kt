package studio.app.book3

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
import studio.script.model.words.P57Words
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
internal class PanelHost private constructor(
    private val packs: AssetPackSource,
    dispatchers: AppDispatchers,
    place: Lazy<File>,
    private val now: () -> PanelNow,
) {
    constructor(packs: AssetPackSource, dispatchers: AppDispatchers, folder: File, now: () -> PanelNow = ::today) :
        this(packs, dispatchers, lazyOf(folder), now)

    // Android makes this folder as soon as somebody asks for its name, so nobody asks on the first thread.
    private val folder: File by place
    private val writer = (dispatchers.io[ContinuationInterceptor] as CoroutineDispatcher).limitedParallelism(ALONE)
    private var title: TitleId? = null
    private var open: Pair<EpisodeKey, EpisodePack?>? = null

    /** Known only after the first [pass]. Before it there is nothing to ask anybody. */
    @Volatile private var invited = false
    private val current = MutableStateFlow<PanelDesk?>(null)

    /** For what outlives the screen that asked for it: a tap in the second in which the phone is put away. */
    private val afterwards = CoroutineScope(SupervisorJob() + writer)

    val steps = PanelSteps()
    private val inside = MutableStateFlow<Set<TitleId>>(emptySet())
    private val opened = MutableStateFlow<PanelPage?>(null)

    /** The titles in which he is an invited player, and his page of one of them when he looks at it. */
    val invitedTo: StateFlow<Set<TitleId>> = inside.asStateFlow()
    val page: StateFlow<PanelPage?> = opened.asStateFlow()

    /** Null for everybody who was not invited, and as long as no title is open. */
    val desk: StateFlow<PanelDesk?> = current.asStateFlow()

    /**
     * Comes back when nothing stands before the library any more. In a build without doors that is at once. Whoever is on
     * his way back into the story, [returning] to a title, is asked nothing before he is there.
     */
    suspend fun pass(returning: String? = null) {
        if (!withContext(writer) { packs.sealed }) {
            // An app for everybody over the build of a tester: it could neither show him his page nor take it away.
            afterwards.launch { if (packs.dismissAll()) folder.deleteRecursively() }
            return
        }
        invited = true
        // Turning the phone ends the one who waits here and not what he waits for: what was typed stays.
        afterwards.launch { for (id in packs.titles()) come(id, id.value == returning) }.join()
    }

    private suspend fun come(
        id: TitleId,
        returning: Boolean,
    ) {
        steps.take {
            val open = packs.lock(id) == null
            if (open && !unsaid(id)) return@take null
            PanelStep.Door(id, whyAgain(id, open), DoorState { code, yes -> knock(id, code, yes) })
        }
        if (packs.door(id) != null) inside.update { it + id }
        if (!returning) talk(id)
    }

    /** What the writer answered comes before what he is asked, and nothing comes over his page. */
    private suspend fun talk(id: TitleId) {
        steps.take {
            val replies = replies(id).takeIf { it.isNotEmpty() && opened.value == null }
            replies?.let { PanelStep.Answers(id, ReplyState(it) { one -> atDesk(id) { desk -> desk.read(one) } }) }
        }
        steps.take { questions(id) }
    }

    private suspend fun whyAgain(
        id: TitleId,
        open: Boolean,
    ): String? =
        when {
            open && deskOf(id)?.let { it.page.value.paper.aside } == true -> P57Words.DOOR_PAGE
            open || packs.lost(id) -> P57Words.DOOR_KEY
            else -> null
        }

    /** The door is open and his page does not say what he promised: it was lost or could not be written. */
    private suspend fun unsaid(id: TitleId): Boolean =
        deskOf(id)?.let {
            it.page.value.yes.promise == null
        } == true

    /** Never on top of an ending: he is asked when he has left it, or when he opens the app again. */
    fun ask(id: TitleId): Job? = if (invited) afterwards.launch { talk(id) } else null

    private suspend fun questions(id: TitleId): PanelStep? {
        if (opened.value != null) return null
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

    /**
     * True when his code opens the door. His yeses are written before it counts as open, and a screen that goes away in
     * this second does not part the one from the other.
     */
    suspend fun knock(
        id: TitleId,
        invitation: Invitation,
        yes: PanelYes,
    ): Boolean =
        afterwards
            .async {
                packs.admit(id, invitation) { door ->
                    withContext(writer) { BuildMark.of(door.mark)?.let { desk(id, it).agree(yes) } }
                }
            }.await()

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

    fun openPage(id: TitleId) {
        afterwards.launch { opened.value = deskOf(id)?.let { PanelPage(id, it, afterwards) { leave(id) } } }
    }

    fun closePage() {
        opened.value = null
    }

    /** Hands over his page exactly as he can read it, without the words that he has not ticked, and with today's day. */
    suspend fun save(
        id: TitleId,
        write: (String) -> Boolean,
    ): Boolean =
        withContext(writer) {
            deskOf(id)?.handOver()?.let(write) == true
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
            (gone && packs.dismiss(id)).also { if (it) inside.update { all -> all - id } }
        }

    private fun close() {
        title = null
        open = null
        current.value = null
    }

    /** What the panel knows lies on the disk, so a desk that is not in use can be made again at any time. */
    private suspend fun deskOf(id: TitleId): PanelDesk? {
        val mark = packs.door(id)?.let { BuildMark.of(it.mark) } ?: return null
        val used =
            current.value?.takeIf { title == id } ?: opened.value?.takeIf { it.title == id && !it.state.gone }?.desk
        return used ?: desk(id, mark)
    }

    private fun desk(
        id: TitleId,
        mark: BuildMark,
    ) = PanelDesk(File(folder, id.value), mark, ShownLine { key -> open?.takeIf { it.first == key }?.second }, now)

    companion object {
        /** This looks at no file yet. Whether the build is sealed is asked in [pass], away from the first picture. */
        fun of(
            context: Context,
            packs: PackSource,
            dispatchers: AppDispatchers,
        ): PanelHost? {
            val assets = packs as? AssetPackSource ?: return null
            return PanelHost(assets, dispatchers, lazy { File(context.noBackupFilesDir, "panel") }, ::today)
        }
    }
}

private const val ALONE = 1

private fun today() = PanelNow(PanelDay(LocalDate.now().toEpochDay().toInt()), System.currentTimeMillis())
