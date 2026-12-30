package studio.apps.files

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.files.list.FileQueries
import studio.engine.query.fileAnswers
import studio.engine.query.routeAnswer
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.Registry
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test

internal class FilesRegistrationTest {
    private val app = AppDef(AppId("archive"), "files", "A")
    private val route = AppRoute(app.id)
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
    private val date = StoryDate(YEAR, ONE, ONE)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val pin = PinId("proof")
    private val id = AssetId("image")
    private val gate = FileVisibility.Granted(pin, header.season)
    private val file = FileDef(id, FileDetails("a", "A", date), FileContent.Image(id), gate)
    private val all = FileDirectory(listOf(FileFolder("a", "A")), listOf(file))
    private val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val cast = Cast(listOf(player), emptyList())
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false, files = all)
    private val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("B")))
    private val ops = listOf(Op.Grant(pin, GrantMode.AUTO), Op.Ask(ZERO), Op.Lock("", true))
    private val episode = EpisodePack(header, ops, listOf(ask), pins = listOf(PinDef(pin, "", "")))
    private val hidden = FileDirectory(emptyList(), emptyList())
    private val visible = MutableStateFlow<FileDirectory?>(hidden)
    private val events = mutableListOf<FileDef>()

    @Test
    fun appRegistrationRechecksTheRevealedInventoryBeforeOpeningAViewer() {
        title.playing(episode).use { run ->
            val host = title.filesHost(run.director)
            val plugin = plugin(run.director)
            val registry = Registry.build<String, AppPlugin> { register(plugin.kind, plugin) }.getOrNull()
            check(registry?.get(app.kind) === plugin && plugin.badge(run.director.state.value) == ZERO)
            val before = checkNotNull(plugin.page(route, host, visible.value))
            check(before.files.entries.isEmpty() && !before.open(id) && events.isEmpty())
            visible.value = all
            check(!before.open(id))
            val after = checkNotNull(plugin.page(route, host, visible.value))
            check(after.files.entries.single() === file && after.open(id) && events.single() === file)
            visible.value = hidden
            check(!after.open(id) && events.size == ONE)
            host.close()
        }
    }

    @Test
    fun fileAnswersExpireWithTheFrameAndDisappearBehindPausedOrOrdinaryQuestions() {
        title.playing(episode).use { run ->
            check(run.director.fileAnswers(run.director.state.value) == null)
        }
        val option = OptionDef("B", targets = listOf(Target.Text("b")))
        val prompt = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, listOf(option))
        val sample = EpisodePack(header, listOf(Op.Ask(ZERO), Op.Lock("", true)), listOf(prompt))
        title.playing(sample).use { run ->
            val session = run.director
            val active = session.state.value
            val answers = checkNotNull(session.fileAnswers(active))
            check(answers.text && !answers.line && !answers.gap && !answers.row && !answers.message)
            session.intent(Intent.Pause)
            run.advanceUntilIdle()
            val paused = session.state.value
            check(paused !== active && paused.decisionContext == null)
            check(session.fileAnswers(active)?.text == true)
            val late = Input.Submit(ZERO, Target.Text("b"))
            check(!session.routeAnswer(active, late, { error("a miss") }) { error("sent") })
            check(session.fileAnswers(paused) == null)
        }
    }

    @Test
    fun mountedDirectoryRejectsOtherApplicationsAndExpiresOnLeavingFiles() {
        // A grant before the first Enter starts a scene, which owns focus until it ends.
        val files = OpContext.InApp(app.id)
        val mounted = EpisodePack(header, listOf(Op.Enter(files)) + ops, listOf(ask), pins = episode.pins)
        title.playing(mounted).use { run ->
            val session = run.director
            val previous = session.state.value
            check(FilesPage.open(session, title) == null)
            session.intent(Intent.Focus(files))
            run.advanceUntilIdle()
            val frame = session.state.value
            check(frame.director.focus == files)
            val page = checkNotNull(FilesPage.open(session, title))
            check(page.attached(app.id, frame) && page.directory === session.revealedFiles(frame))
            check(page.open(id) === file)
            check(!page.attached(AppId("elsewhere"), frame) && !page.attached(app.id, previous))
            check(page.open(AssetId("foreign")) == null)
            session.intent(Intent.Focus(null))
            run.advanceUntilIdle()
            check(page.directory == null && page.open(id) == null)
            check(!page.attached(app.id, frame) && FilesPage.open(session, title) == null)
        }
    }

    @Test
    fun rejectForeignRoutesSubstitutedContentsAndDetachedControls() {
        title.playing(episode).use { run ->
            val host = title.filesHost(run.director)
            val plugin = plugin(run.director)
            visible.value = FileDirectory(all.folders, listOf(file.copy(details = file.details.copy(name = "B"))))
            check(plugin.page(route, host, visible.value) == null)
            visible.value = all
            check(plugin.page(AppRoute(AppId("elsewhere")), host, all) == null)
            check(plugin.page(AppRoute(app.id, ThreadId("image")), host, all) == null)
            val page = checkNotNull(plugin.page(route, host, all))
            check(!page.open(AssetId("other")))
            host.close()
            check(!page.open(id) && plugin.page(route, host, all) == null && events.isEmpty())
        }
    }

    @Test
    fun queriesUseOnlyTheRevealedSnapshotAndCancelQueuedIndexing() =
        runBlocking {
            val tasks = ArrayDeque<Runnable>()
            val queue =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: CoroutineContext,
                        block: Runnable,
                    ) {
                        tasks.add(block)
                    }
                }
            val queries =
                FileQueries(queue) { item ->
                    events.add(item)
                    listOf("receipt")
                }
            val lookup = queries.forDirectory(all)
            val stale = launch(start = CoroutineStart.UNDISPATCHED) { check(lookup("receipt").isEmpty()) }
            stale.cancel()
            tasks.removeFirst().run()
            stale.join()
            check(stale.isCancelled && events.isEmpty())
            val current =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    check(lookup("receipt")["a"]?.single()?.file === file)
                    check(lookup("received").isEmpty())
                    check(queries.forDirectory(hidden)("receipt").isEmpty())
                }
            repeat(THREE) {
                tasks.removeFirst().run()
                kotlinx.coroutines.yield()
            }
            current.join()
            check(events.single() == file && tasks.isEmpty())
        }

    private fun plugin(session: TitleSession) =
        FilesPlugin(
            labelKey = app.kind,
            queries = FileQueries(EmptyCoroutineContext) { emptyList() },
            directory = { host: AppPluginHost ->
                if (host is SessionPhoneHost<*, *, *> && host.attachedTo(session)) visible else null
            },
            activate = { _, hit -> events.add(hit.file) },
        )

    private companion object {
        const val YEAR = 2024
        const val ZERO = 0
        const val THREE = 3
        const val ONE = 1
    }
}
