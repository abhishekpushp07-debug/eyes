package studio.engine.paper

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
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
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** One question about paper, asked at once. A file named "hidden..." waits for a pin that nobody holds. */
@Suppress("MagicNumber") // One made-up day.
internal class PaperDesk(
    private val sheets: Map<String, PaperSheet>,
    private val targets: List<Target> = listOf("lower", "envelope").map { Target.File(AssetId(it)) },
    private val pages: Map<String, List<String>> = emptyMap(),
    private val wrong: List<Target> = emptyList(),
) {
    private val app = AppDef(AppId("archive"), "files", "Records")
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), apps = listOf(app))
    private val date = StoryDate(2030, 1, 1)
    private val header = PackHeader(manifest.id, SeasonId("s"), EPISODE, "", date, "")

    private fun file(
        id: String,
        source: FileContent,
    ): FileDef {
        val later = FileVisibility.Granted(PinId("later"), header.season)
        val visible = if (id.startsWith("hidden")) later else FileVisibility.Always
        return FileDef(AssetId(id), FileDetails("box", id, date), source, visible)
    }

    private fun title(): TitlePack {
        val documents =
            pages.map { (id, lines) ->
                val origin = FileOrigin(header.season, if (id.startsWith("old")) EARLIER else EPISODE)
                file(id, FileContent.Document(id, origin, lines.size))
            }
        val pictures = (sheets.keys + "view" - pages.keys).map { file(it, FileContent.Image(AssetId(it))) }
        return TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("box", "Box")), documents + pictures),
        )
    }

    private fun episode(
        question: Map<String, JsonElement>,
        table: JsonObject,
    ): EpisodePack {
        val options =
            listOf(OptionDef("A", targets = targets), OptionDef("B", result = ChoiceResult.WRONG, targets = wrong))
        val ask = InteractionDef(Presentation.TOOL, "compare", Resolution.RETRY, "?", null, options)
        val texts = pages.entries.associate { (id, lines) -> "doc.$id" to JsonObject(mapOf("pages" to words(lines))) }
        val direction = texts + ("choice.0" to JsonObject(question)) + (PaperTable.NAME to table)
        val ops = listOf(Op.Ask(0), Op.Lock("End", true))
        return EpisodePack(header, ops, listOf(ask), direction = direction)
    }

    fun <T> ask(
        vararg question: Pair<String, Any>,
        table: JsonObject =
            studio.script.model.story.PAPERS
                .encode(sheets.mapKeys { AssetId(it.key) }),
        check: TitleSession.(SessionState) -> T,
    ): T {
        val fields = question.associate { (key, value) -> key to (value as? JsonElement ?: JsonPrimitive("$value")) }
        val pack = episode(fields, table)
        val run =
            VirtualDirector(
                { scope, clock ->
                    val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title(), pack, clock, dispatcher = worker)
                },
                TitleSession::state,
            )
        return run.use {
            it.director.intent(Intent.SetPace(Pace.INSTANT))
            it.director.intent(Intent.Unlock())
            it.advanceUntilIdle()
            it.director.check(it.director.state.value)
        }
    }

    companion object {
        private const val EARLIER = 1
        private const val EPISODE = 2

        fun words(lines: List<String>): JsonArray = JsonArray(lines.map(::JsonPrimitive))

        fun claim(
            id: String,
            quote: String,
        ): JsonObject = JsonObject(mapOf("id" to JsonPrimitive(id), "from" to JsonPrimitive("text(\"$quote\")")))
    }
}
