package studio.surfaces.paper

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.Pace
import studio.engine.query.InteractionView
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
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
import studio.surfaces.ToolStorage
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** One question as a writer binds it, with the answer that the script takes. */
@Suppress("LongParameterList") // Named at every call.
internal class PaperAsk(
    form: String,
    held: String,
    answer: Target,
    later: String? = null,
    words: List<String> = emptyList(),
    prompt: String = "Which one belongs to it?",
) {
    val asked =
        InteractionDef(
            Presentation.TOOL,
            "compare",
            Resolution.RETRY,
            prompt,
            null,
            listOf(OptionDef("Yes", targets = listOf(answer))),
        )
    val fields: Map<String, JsonElement> =
        buildMap {
            put("form", JsonPrimitive(form))
            put("earlier", JsonPrimitive(held))
            later?.let { put("later", JsonPrimitive(it)) }
            put("claim", JsonArray(words.map(::claim)))
        }

    private fun claim(word: String) =
        JsonObject(mapOf("id" to JsonPrimitive(word.lowercase()), "from" to JsonPrimitive("text(\"$word\")")))
}

/** Papers of nobody in a real session: one question after the other, weighed by the engine. */
internal class PaperSession(
    sheets: Map<FileDef, PaperSheet>,
    asks: List<PaperAsk>,
    pages: Map<AssetId, List<String>> = emptyMap(),
) : AutoCloseable {
    private val manifest = TitleManifest(TitleId("papers"), "Papers", ONE, ONE, seasons = emptyList())
    private val header = PackHeader(manifest.id, SeasonId("s1"), ONE, "", StoryDate(YEAR, ONE, ONE), "")
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "You", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files =
                FileDirectory(
                    sheets.keys
                        .map { it.details.folder }
                        .distinct()
                        .map { FileFolder(it, it) },
                    sheets.keys.toList(),
                ),
        )
    val pack =
        EpisodePack(
            header,
            asks.indices.map(Op::Ask) + Op.Lock("", true),
            asks.map(PaperAsk::asked),
            direction =
                asks.withIndex().associate { (index, ask) -> "choice.$index" to JsonObject(ask.fields) } +
                    pages.entries.associate { (id, lines) ->
                        "doc.$id" to
                            JsonObject(mapOf("pages" to JsonArray(listOf(JsonPrimitive(lines.joinToString("\n"))))))
                    } + (PaperTable.NAME to PAPERS.encode(sheets.mapKeys { it.key.id })),
        )
    private val disk = ToolStorage()
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                val storage = SessionStorage(AtomicStore(disk), dispatcher)
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher, storage = storage)
            },
            TitleSession::state,
        )
    val session: TitleSession = time.director

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        time.advanceUntilIdle()
    }

    /** The open question, or null when every one of them is answered. */
    val prompt: InteractionView? get() = session.state.value.interaction

    /** What the phone would find after a restart: every file with its text. */
    fun saved(): Map<String, String> = disk.list().associateWith { checkNotNull(disk.read(it)).decodeToString() }

    /** A new frame that asks the same question. */
    fun publish() {
        val before = session.state.value
        session.intent(Intent.CoachSeen(before.playback, checkNotNull(prompt).index, "compare"))
        time.advanceUntilIdle()
        check(session.state.value !== before && session.state.value.interaction == before.interaction)
    }

    fun submit(target: Target) {
        session.intent(Intent.Play(Input.Submit(checkNotNull(prompt).index, target)))
        time.advanceUntilIdle()
        check(session.state.value.lastRejection == null) { "The engine cannot weigh $target" }
    }

    override fun close() = time.close()

    private companion object {
        const val YEAR = 2030
        const val ONE = 1
    }
}
