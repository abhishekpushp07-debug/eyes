package studio.surfaces.paper

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.Pace
import studio.engine.paper.Papers
import studio.engine.session.Intent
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
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperSheet
import studio.testkit.VirtualDirector
import java.io.File
import kotlin.coroutines.ContinuationInterceptor

/** The three written notes of the fixture title in a real session that asks whether one hand wrote two of them. */
internal class HandNotes(
    earlier: String,
    later: String,
    claim: String,
    vararg places: String,
) : AutoCloseable {
    private val date = StoryDate(YEAR, ONE, ONE)
    private val manifest = TitleManifest(TitleId("notes"), "Notes", ONE, ONE, seasons = emptyList())
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val answer = SetOf(places.map { Target.Hotspot(AssetId(later), it) }.toSet(), OWED)
    private val ask =
        InteractionDef(
            Presentation.TOOL,
            "compare",
            Resolution.RETRY,
            "Did one hand write both notes?",
            null,
            listOf(OptionDef("Yes", targets = listOf(Target.Against(ClaimId(claim), answer)))),
        )
    private val question =
        mapOf("form" to "hand", "earlier" to earlier, "later" to later).mapValues { JsonPrimitive(it.value) }
    private val pack =
        EpisodePack(
            header,
            listOf(Op.Ask(NONE), Op.Lock("", true)),
            listOf(ask),
            direction = mapOf("choice.0" to JsonObject(question)),
            tables =
                mapOf(
                    "papers" to
                        PAPERS.encode(
                            NAMES.keys.associate { AssetId(it) to PaperSheet(features = traits(it)) },
                        ),
                ),
        )
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title(), pack, clock, dispatcher = dispatcher)
            },
            TitleSession::state,
        )
    private val session = time.director

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        time.advanceUntilIdle()
    }

    val answered: Boolean get() = session.state.value.interaction == null

    /** Answers that the engine has weighed. */
    var tried: Int = NONE
        private set

    fun desk(submit: (Target) -> Unit = ::submit): PaperDesk {
        val prompt = checkNotNull(session.state.value.interaction)
        val asked = checkNotNull(Papers.question(session, session.state.value, prompt))
        return PaperDesk(prompt.prompt, "hand", asked, { pictures[it] }, { _, _ -> null }, submit)
    }

    fun submit(target: Target) {
        session.intent(Intent.Play(Input.Submit(NONE, target)))
        time.advanceUntilIdle()
        check(session.state.value.lastRejection == null) { "The engine cannot weigh $target" }
        tried++
    }

    override fun close() = time.close()

    private fun title(): TitlePack {
        val files =
            NAMES.map { (id, name) ->
                FileDef(
                    AssetId(id),
                    FileDetails("box", name, date),
                    FileContent.Image(AssetId(id)),
                    FileVisibility.Always,
                )
            }
        return TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "You", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("box", "Box")), files),
        )
    }

    companion object {
        private const val YEAR = 2030
        private const val NONE = 0
        private const val ONE = 1
        private const val OWED = 3
        private val NAMES =
            mapOf(
                "note-a" to "Note from March",
                "note-b" to "Note from the depot",
                "note-c" to "Note from May",
            )
        private val folder = File("../titles/_fixtures/p59/assets/img/e1")
        private val pictures: Map<String, ImageBitmap> by lazy {
            NAMES.keys.associateWith { BitmapFactory.decodeFile("$folder/$it.webp").asImageBitmap() }
        }

        fun picture(note: String): ImageBitmap = pictures.getValue(note)

        private val word = Regex("(id|name|look|value) = \"(.*)\"")
        private val place = Regex("\\[([\\d.]+), ([\\d.]+), ([\\d.]+), ([\\d.]+)]")

        /** The block that tools/assets/paper/hand.py wrote beside the picture. */
        private fun traits(note: String): List<PaperFeature> =
            File(folder, "$note.paper.toml").readText().split("[[paper.feature]]").drop(ONE).map { block ->
                val (id, name, look, value) =
                    word
                        .findAll(
                            block.replace("\\\"", "'"),
                        ).map { it.groupValues.last() }
                        .toList()
                val places =
                    place
                        .findAll(block)
                        .map { it.groupValues.drop(ONE).map(String::toDouble) }
                        .map { (x, y, width, height) -> PaperBox(x, y, width, height) }
                PaperFeature(id, name, look, value, places.toList())
            }
    }
}
