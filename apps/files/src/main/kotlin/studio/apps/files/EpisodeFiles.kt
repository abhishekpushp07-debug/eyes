package studio.apps.files

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.files.archive.ArchiveActions
import studio.apps.files.archive.RevealedArchive
import studio.apps.files.archive.archiveScreen
import studio.apps.files.archive.openSession
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.apps.files.doc.savedLines
import studio.apps.files.list.FileHit
import studio.apps.files.list.FileQueries
import studio.apps.files.list.FilesList
import studio.apps.files.log.LogEntry
import studio.apps.files.log.logScreen
import studio.apps.files.log.withMatch
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PageBackHandler
import kotlin.coroutines.CoroutineContext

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

    override fun badge(state: SessionState) = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val frame by session.state.collectAsState()
        if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(session) || title !== host.title) return
        if (route.thread != null || title.manifest.apps.none { it.id == route.app && it.kind == kind }) return
        val directory = session.revealedFiles(frame) ?: return
        var selected by remember(frame.playback, route) { mutableStateOf<FileHit?>(null) }
        val hit = selected?.takeIf { row -> directory.files.any { it === row.file } }
        val plugin =
            remember(frame.playback, route, directory) {
                val queries = FileQueries(background) { file -> lines(file, directory.files) }
                FilesPlugin(labelKey, { null }, { _, row -> selected = row }, queries, session)
            }
        if (hit == null) {
            plugin.Screen(route, host)
        } else {
            PageBackHandler { selected = null }
            Column(Modifier.fillMaxSize()) {
                QuietButton(Studio.lexicon.text(LexKeys.FILES_TITLE), { selected = null })
                reading(hit, frame, host)
            }
        }
    }

    private fun lines(
        file: FileDef,
        directory: List<FileDef>,
    ): List<String> =
        when (val content = file.source) {
            is FileContent.Document -> {
                pages(content).flatMap { it.lines.map { row -> row.text } }
            }

            is FileContent.Log -> {
                log(content).map { it.time.format() + " " + it.text }
            }

            is FileContent.OldChat -> {
                archive(file, directory)?.days.orEmpty().flatMap { day ->
                    day.messages.map { it.text }
                }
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
        val ask = frame.interaction?.takeIf { it.present == Presentation.TOOL || it.present == Presentation.ACTION }
        val kinds = ask?.let { pack.interactions[it.index].options.flatMap { row -> row.targets } }.orEmpty()
        val answer: (
            (
                Target,
            ) -> Unit
        )? = ask?.let { open -> { target -> send(frame, Input.Submit(open.index, target)) } }
        when (val content = file.source) {
            is FileContent.Document -> {
                document(hit, content, frame, kinds, answer)
            }

            is FileContent.Log -> {
                val rows = remember(content, hit.line) { log(content).withMatch(hit.line) }
                val send = answer.takeIf { kinds.any { it is LogRowTarget || it is Target.Time } }
                val headers =
                    persistentListOf(Studio.lexicon.text(LexKeys.SEARCH_TIME), Studio.lexicon.text(LexKeys.FILES_ENTRY))
                logScreen(file.id, rows, headers, submit = send)
            }

            is FileContent.OldChat -> {
                oldChat(hit, frame, ask?.index?.takeIf { kinds.any { it is Target.Message } })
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
        kinds: List<Target>,
        answer: ((Target) -> Unit)?,
    ) {
        val file = hit.file
        val pages = remember(content) { pages(content).toPersistentList() }
        val line = kinds.any { it is Target.Line }
        val submit = answer.takeIf { line || kinds.any { it is Target.Text } }
        val pin =
            frame.view.offers.entries
                .singleOrNull { it.value.source == "file(${file.id.value})" }
                ?.key
        val scope = rememberCoroutineScope()
        val selectors = remember(session) { session.selectors }
        val save: ((Target.Line) -> Unit)? =
            when {
                pin != null -> { _ -> send(frame, Input.PinIt(pin)) }
                !selectors.canSavePin() -> null
                else -> { target -> scope.launch { session.setLinePin(frame, target, true) } }
            }
        val pins = frame.viewState.linePins
        val saved =
            remember(file.id, pins, pin) {
                if (pin == null) pins.savedLines(file.id) else persistentSetOf()
            }
        val actions = DocumentActions(save, submit, line, saved)
        if (pages.isEmpty()) {
            Text(Studio.lexicon.text(LexKeys.FILES_EMPTY))
        } else {
            documentScreen(file.id, pages, actions, hit.documentLocation())
        }
    }

    @Composable
    private fun oldChat(
        hit: FileHit,
        frame: SessionState,
        question: Int?,
    ) {
        val file = hit.file
        val current = session.revealedFiles(frame) ?: return
        val book = remember(file, current) { archive(file, current.files) } ?: return
        val user = title.cast.contacts.single { it.kind == ContactKind.ME }
        val actions =
            ArchiveActions(
                { seq -> book.save(seq)?.let { send(frame, it) } },
                question?.let { index ->
                    { seq -> book.answer(seq, index)?.let { send(frame, it) } }
                },
                hit.line,
            )
        archiveScreen(file.details.name, remember(book) { book.days.toPersistentList() }, user.id, actions)
    }

    @Composable
    private fun image(
        host: AppPluginHost,
        file: FileDef,
        content: FileContent.Image,
    ) {
        evidenceButton(LocalArgumentLinks.current?.offer(Target.File(file.id)))
        val service = (host.services as? ImageServices)?.images
        val asset = pack.header.assetRefs.firstOrNull { it.id == content.id.value }
        if (asset != null && service != null) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                service.Image(
                    PhoneImage(asset),
                    IntSize(constraints.maxWidth, constraints.maxHeight),
                    Modifier.fillMaxSize(),
                    file.details.name,
                )
            }
        } else {
            Text(file.details.name)
        }
    }

    private fun archive(
        file: FileDef,
        directory: List<FileDef>,
    ): RevealedArchive? {
        val visible = FilesList.project(directory, FileDef::id) { true }
        val hidden = FilesList.project(directory, FileDef::id) { false }
        return RevealedArchive.openSession(file.id, session) {
            if (session.revealedFiles(session.state.value)?.files === directory) visible else hidden
        }
    }

    private fun send(
        frame: SessionState,
        input: Input,
    ) {
        if (session.revealedFiles(frame) != null) session.playFrom(frame, input) { _, _ -> }
    }

    private fun pages(source: FileContent.Document): List<TypedPage> {
        if (!current(source.origin)) return emptyList()
        val record = pack.direction["doc.${source.id}"] ?: return emptyList()
        val template = DocTemplates.resolve((record["template"] as? JsonPrimitive)?.content ?: "typewriter")
        val raw = record["pages"] as? JsonArray ?: return emptyList()
        return raw.map { TypedPage(template, listOf((it as? JsonPrimitive)?.content ?: return emptyList())) }
    }

    private fun log(source: FileContent.Log): List<LogEntry> {
        if (!current(source.origin)) return emptyList()
        val raw = pack.direction["log.${source.id}"]?.get("rows") as? JsonArray ?: return emptyList()
        return raw.map { row ->
            val entry = row as? JsonObject ?: return emptyList()
            val time = (entry["time"] as? JsonPrimitive)?.content ?: return emptyList()
            val text = (entry["text"] as? JsonPrimitive)?.content ?: return emptyList()
            LogEntry(StoryClock.parse(time).getOrNull() ?: return emptyList(), text)
        }
    }

    private fun current(origin: FileOrigin) =
        origin.season == pack.header.season && origin.episode == pack.header.episode
}
