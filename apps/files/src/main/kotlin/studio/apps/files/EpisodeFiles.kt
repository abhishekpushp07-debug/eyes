package studio.apps.files

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import studio.apps.files.archive.ArchiveActions
import studio.apps.files.archive.ArchiveCover
import studio.apps.files.archive.ArchiveShelf
import studio.apps.files.archive.ArchiveShelves
import studio.apps.files.archive.RevealedArchive
import studio.apps.files.archive.SavedPlace
import studio.apps.files.archive.archiveScreen
import studio.apps.files.archive.openSession
import studio.apps.files.calls.CallSource
import studio.apps.files.calls.callPage
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.SearchedPaper
import studio.apps.files.doc.savedLines
import studio.apps.files.doc.searchedPaper
import studio.apps.files.list.FileHit
import studio.apps.files.list.FileQueries
import studio.apps.files.list.FilesList
import studio.apps.files.list.hits
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogTable
import studio.apps.files.log.register
import studio.apps.files.paper.Liftable
import studio.apps.files.paper.LiftableImage
import studio.apps.files.paper.inHand
import studio.engine.query.fileAnswers
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.examine.mayShow
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.evidenceViewer
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.rememberAsked
import studio.ui.phone.shell.rememberSubmission
import kotlin.coroutines.CoroutineContext

private typealias FileAnswer = (Target) -> Unit

public fun filesApp(
    session: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
    background: CoroutineContext,
): AppPlugin = EpisodeFiles(session, title, pack, background)

private class EpisodeFiles(
    val session: TitleSession,
    val title: TitlePack,
    val pack: EpisodePack,
    val background: CoroutineContext,
) : AppPlugin {
    override val kind = "files"
    override val labelKey = "app.files"
    override val defaultIcon get() = Icons.Folder

    private val shelves = ArchiveShelves { ArchiveShelf(background, ::archive) }

    override fun badge(state: SessionState) = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val frame by session.state.collectAsState()
        if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(session)) return
        // The title of the host has the look of the phone in his hand. It is another object there, and the same story.
        if (title.manifest.id != host.title.manifest.id) return
        if (!accepts(route, frame)) return
        val initialPlayback = remember(session, route) { frame.playback }
        val directory = session.openFiles(frame) ?: return
        var selected by rememberSaveable(frame.playback, route, stateSaver = directory.hits()) {
            val address = route.at?.takeIf { initialPlayback == frame.playback }
            mutableStateOf(address?.let { FilesPage.open(session, title)?.archive(it) })
        }
        val hit = selected?.takeIf { row -> directory.files.any { it === row.file } }
        val plugin =
            remember(frame.playback, route, directory) {
                val books = shelves.of(frame.playback)
                val queries = FileQueries(background) { file -> lines(file, books) }
                FilesPlugin(labelKey, { null }, { _, row -> selected = row }, queries, session)
            }
        if (hit == null) {
            plugin.Screen(route, host)
        } else {
            PageBackHandler { if (selected === hit) selected = null }
            withFileVisit({ selected === hit }) {
                Column(Modifier.fillMaxSize()) {
                    fileActionButton(Studio.lexicon.text(LexKeys.FILES_TITLE), null) { selected = null }
                    // What a page remembers of its place is saved under the file. The next one begins at its own beginning.
                    key(hit.file.id.value) { if (mayShow(Target.File(hit.file.id))) reading(hit, frame, host) }
                }
            }
        }
    }

    private fun accepts(
        route: AppRoute,
        frame: SessionState,
    ): Boolean {
        if (route.thread != null) return false
        if (route.at != null && frame.director.focus != OpContext.InApp(route.app)) return false
        return title.manifest.apps.any { it.id == route.app && it.kind == kind }
    }

    private fun lines(
        file: FileDef,
        books: ArchiveShelf,
    ): List<String> =
        when (val content = file.source) {
            is FileContent.Document -> {
                pack.documentPages(content).flatMap { it.lines.map { row -> row.text } }
            }

            is FileContent.Log -> {
                LogTable.of(pack, content).lines
            }

            is FileContent.OldChat -> {
                books
                    .read(file)
                    ?.book
                    ?.lines
                    .orEmpty()
            }

            is FileContent.Image -> {
                emptyList()
            }
        }

    @Composable
    private fun reading(
        hit: FileHit,
        frame: SessionState,
        host: AppPluginHost,
    ) {
        val file = hit.file
        val kinds = session.rememberAsked(frame) { fileAnswers(it) }
        val send = session.rememberSubmission(frame)
        val answer: FileAnswer? =
            remember(send) { send?.let { hand -> { target -> hand { Input.Submit(it, target) } } } }
        when (val content = file.source) {
            is FileContent.Document -> {
                val line = kinds?.line == true
                document(hit, content, frame, line, answer.takeIf { line || kinds?.text == true })
            }

            is FileContent.Log -> {
                val answers =
                    LogAnswers(
                        row = answer.takeIf { kinds?.row == true },
                        gap = answer.takeIf { kinds?.gap == true },
                    )
                // A stretch between two rows is asked for on the ordinary page.
                val record = LogTable.record(pack, content).takeIf { answers.gap == null }
                callPage(session, title.cast, CallSource(file.id, record, hit.line), answers.row) {
                    register(hit, pack, content, answers)
                }
            }

            is FileContent.OldChat -> {
                oldChat(hit, content.id, frame, kinds?.message == true)
            }

            is FileContent.Image -> {
                image(host, file, content)
            }
        }
    }

    @Composable
    private fun document(
        hit: FileHit,
        content: FileContent.Document,
        frame: SessionState,
        line: Boolean,
        submit: FileAnswer?,
    ) {
        evidenceViewer()
        val file = hit.file
        val pages = remember(content) { pack.documentPages(file).toPersistentList() }
        val pin =
            frame.view.offers.entries
                .singleOrNull { it.value.source == "file(${file.id.value})" }
                ?.key
        val scope = rememberCoroutineScope()
        val selectors = remember(session) { session.selectors }
        val save: ((Target.Line) -> Unit)? =
            when {
                pin != null -> { _ -> session.sendFile(frame, Input.PinIt(pin)) }
                !selectors.canSavePin() -> null
                else -> { target -> scope.launch { session.setLinePin(frame, target, true) } }
            }
        val pins = frame.viewState.linePins
        val saved =
            remember(file.id, pins, pin) {
                if (pin == null) pins.savedLines(file.id) else persistentSetOf()
            }
        if (pages.isEmpty()) {
            Text(Studio.lexicon.text(LexKeys.FILES_EMPTY))
        } else {
            Liftable(file.id.value, { pages.getOrNull(it)?.let { page -> pack.inHand(file, it, page) } }) { lift ->
                val actions = DocumentActions(save, submit, line, saved, lift)
                searchedPaper(SearchedPaper(title, file.id, pages), background, actions, hit.documentLocation())
            }
        }
    }

    @Composable
    private fun oldChat(
        hit: FileHit,
        thread: ThreadId,
        frame: SessionState,
        asked: Boolean,
    ) {
        val file = hit.file
        val books = shelves.of(frame.playback)
        var reading by remember(books, file) { mutableStateOf(books.ready(file.id)) }
        LaunchedEffect(books, file) { reading = books.open(file) }
        val book = reading?.archive
        val send = session.rememberSubmission(frame).takeIf { asked }
        val user = title.cast.contacts.single { it.kind == ContactKind.ME }
        val actions =
            ArchiveActions(
                { seq -> book?.save(seq)?.let { session.sendFile(frame, it) } },
                remember(send, book) { send?.let { hand -> { seq -> hand { book?.answer(seq, it) } } } },
                hit.line,
                SavedPlace(frame.viewState.scroll[thread]) { row, height ->
                    session.intent(Intent.Scroll(thread, row, frame.playback, height))
                },
            )
        archiveScreen(ArchiveCover(file.details.name, file.details.date), reading, user.id, actions)
    }

    @Composable
    private fun image(
        host: AppPluginHost,
        file: FileDef,
        content: FileContent.Image,
    ) {
        evidenceViewer()
        evidenceButton(LocalArgumentLinks.current?.offer(Target.File(file.id)))
        val service = (host.services as? ImageServices)?.images
        val asset = pack.header.assetRefs.firstOrNull { it.id == content.id.value }
        if (asset != null && service != null) {
            pack.LiftableImage(file, asset, service)
        } else {
            Text(file.details.name)
        }
    }

    /** A file that is revealed later leaves an open book alone. Only the book's own file can close it. */
    private fun archive(
        file: FileDef,
        alive: () -> Unit,
    ): RevealedArchive? {
        val visible = FilesList.project(listOf(file), FileDef::id) { true }
        val hidden = FilesList.project(listOf(file), FileDef::id) { false }
        return RevealedArchive.openSession(file.id, session, alive) {
            val shown = session.revealedFiles(session.state.value)?.files.orEmpty()
            if (shown.any { it === file }) visible else hidden
        }
    }
}
