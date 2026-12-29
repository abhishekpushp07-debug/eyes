package studio.surfaces

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.script.model.story.FilmTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** One question about one film or wall. */
internal class Asked(
    val artifact: String,
    val prompt: String,
    vararg val options: OptionDef,
)

/** A made-up title with one chat. Its films are shown there, then it asks, one question after the other. */
@Suppress("MagicNumber") // Made-up days and lengths.
internal object AskedTitle {
    private val self = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val other = Contact(ContactId("sender"), "Nia")
    private val thread =
        ThreadDef(ThreadId("nia"), "Nia", ThreadKind.CHAT, "Nia", AppId("chat"), listOf(self.id, other.id))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val cast = Cast(listOf(self, other), listOf(thread))
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    private val chat = OpContext.InThread(thread.id)
    private val day = StoryDate(2026, 1, 1)

    private fun pack(
        films: FilmTable,
        tables: Map<String, JsonObject>,
        asks: List<Asked>,
    ): EpisodePack {
        val shown = Op.Say(other.id, Body.Media("video", seconds = 10, assets = films.films.map { it.id }))
        val before = listOf(Op.Enter(chat), shown)
        val artifacts =
            asks.withIndex().associate { (index, ask) ->
                "choice.${before.size + index}" to buildJsonObject { put("artifact", ask.artifact) }
            }
        return EpisodePack(
            PackHeader(manifest.id, SeasonId("s"), 1, "", day, ""),
            before + asks.indices.map(Op::Ask) + Op.Lock("", true),
            asks.map { ask ->
                val tool = Presentation.TOOL
                InteractionDef(tool, "film", Resolution.COMMIT, ask.prompt, null, ask.options.toList())
            },
            direction = artifacts + tables + ("films" to FilmTable.TABLE.encode(films)),
        )
    }

    /** The session stands at the first question. */
    fun session(
        films: FilmTable,
        asks: List<Asked>,
        tables: Map<String, JsonObject> = emptyMap(),
    ) = VirtualDirector(
        { scope, clock ->
            val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack(films, tables, asks), clock, dispatcher = queue)
        },
        { it.state },
    ).also { time ->
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) {
            time.director.intent(intent)
            time.advanceUntilIdle()
        }
    }
}
