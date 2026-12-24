package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.apps.files.doc.comparisonPages
import studio.engine.director.Pace
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.compare.selection
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** Two explicitly visible documents use the same title projection and Files adapter as the phone. */
internal class PaperFixture(
    filled: Boolean,
) : AutoCloseable {
    private val date = StoryDate(YEAR, ONE, ONE)
    private val manifest = TitleManifest(TitleId("paper"), "Library", ONE, ONE, seasons = emptyList())
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val origin = FileOrigin(header.season, ONE)
    private val first = file("slip", ArgumentSample.SLIP)
    private val next = file("log", ArgumentSample.SERVICE)
    private val hidden = file("private", "Other notes", FileVisibility.AtAnchor(origin, ONE))
    private val directory = FileDirectory(listOf(FileFolder("work", "Library")), listOf(first, next, hidden))
    private val player = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(player), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = directory,
        )
    private val choice =
        InteractionDef(
            Presentation.TOOL,
            "compare",
            Resolution.COMMIT,
            ArgumentSample.CHOOSE,
            null,
            listOf(OptionDef("Compare", targets = listOf(Target.File(next.id)))),
        )
    private val records =
        mapOf(
            "choice.0" to
                buildJsonObject {
                    put("form", "pick")
                    put("reference", "file(slip)")
                    putJsonArray("kinds") { add(JsonPrimitive("document")) }
                },
            "doc.slip" to record("plain", ArgumentSample.SLIP, ArgumentSample.CARD_LINE, ArgumentSample.CART_LINE),
            "doc.log" to
                record("typewriter", ArgumentSample.SERVICE, ArgumentSample.GATE_LINE, ArgumentSample.DESK_LINE),
        )
    private val pack = EpisodePack(header, listOf(Op.Ask(ZERO), Op.Lock("", true)), listOf(choice), direction = records)
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    private val owner = time.director

    init {
        owner.intent(Intent.SetPace(Pace.INSTANT))
        owner.intent(Intent.Unlock())
        owner.intent(Intent.Resume)
        time.advanceUntilIdle()
    }

    private val frame = owner.state.value
    val files = owner.argumentFiles(frame)
    val render = comparisonPages(owner, pack)
    private val question = checkNotNull(frame.argumentView(checkNotNull(frame.interaction)))
    val selection = question.selection(files, render)

    init {
        check(files.size == TWO && selection.left != null)
        val picker = selection.picker
        if (filled) check(picker.pick(picker.candidates.single()))
    }

    fun assertPublication() {
        val current = checkNotNull(owner.revealedFiles(frame)).files
        check(current.size == TWO && files.all { entry -> current.any { it === entry.file } })
        val words = Lexicons.defaults
        val entry = files.single { it.file.id == first.id }
        val paper = checkNotNull(render(entry, words))
        check(paper.details.size == FIELDS && paper.pages == ONE)
        check(
            paper.details[words.text(LexKeys.COMPARE_PAPER_FACE)] ==
                words.text(LexKeys.COMPARE_PAPER_SERIF),
        )
        val stale = EpisodePack(header.copy(episode = TWO), pack.ops, pack.interactions, direction = records)
        val staleSource = comparisonPages(owner, stale)
        check(staleSource(entry, words) == null)
        val unavailable = question.selection(files, staleSource)
        check(unavailable.left == null && unavailable.picker.candidates.isEmpty())
        val extra =
            record(
                "plain",
                ArgumentSample.SLIP,
                ArgumentSample.CARD_LINE,
                ArgumentSample.CART_LINE + "\nPrivate",
            )
        val changed = records + ("doc.slip" to extra)
        val other = EpisodePack(header, pack.ops, pack.interactions, direction = changed)
        val mismatched = comparisonPages(owner, other)
        check(mismatched(entry, words) == null)
        val shown = question.selection(files, mismatched)
        check(
            shown.left == null && shown.picker.candidates
                .single()
                .title == ArgumentSample.SERVICE,
        )
    }

    override fun close() = time.close()

    private fun file(
        id: String,
        name: String,
        visibility: FileVisibility = FileVisibility.Always,
    ): FileDef =
        FileDef(
            AssetId(id),
            FileDetails("work", name, date),
            FileContent.Document(id, origin, LINES),
            visibility,
        )

    private fun record(
        template: String,
        label: String,
        detail: String,
        note: String,
    ) = buildJsonObject {
        put("template", template)
        val rows = listOf(ArgumentSample.LIBRARY, label, ArgumentSample.DATE, detail, note)
        putJsonArray("pages") { add(JsonPrimitive(rows.joinToString("\n"))) }
    }

    private companion object {
        const val YEAR = 2028
        const val LINES = 5
        const val FIELDS = 4
    }
}

@Composable
internal fun rememberPapers(filled: Boolean): PaperFixture {
    val fixture = remember(filled) { PaperFixture(filled) }
    DisposableEffect(fixture) { onDispose(fixture::close) }
    return fixture
}
