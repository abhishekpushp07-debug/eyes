package studio.surfaces.paper

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.kernel.StoryDate
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperSheet
import java.io.File

/** The three written notes of the fixture title in a real session that asks whether one hand wrote two of them. */
internal class HandNotes(
    earlier: String,
    later: String,
    claim: String,
    vararg places: String,
) : AutoCloseable {
    private val answer = SetOf(places.map { Target.Hotspot(AssetId(later), it) }.toSet(), OWED)
    private val ask =
        PaperAsk(
            "hand",
            earlier,
            Target.Against(ClaimId(claim), answer),
            later,
            prompt = "Did one hand write both notes?",
        )
    private val papers = PaperSession(sheets, listOf(ask))

    val answered: Boolean get() = papers.prompt == null

    /** Answers that the engine has weighed. */
    var tried: Int = NONE
        private set

    fun desk(submit: (Target) -> Unit = ::submit): PaperDesk {
        val prompt = checkNotNull(papers.prompt)
        val asked = checkNotNull(Papers.question(papers.session, papers.session.state.value, prompt))
        return PaperDesk(prompt.prompt, "hand", asked, { pictures[it] }, { _, _ -> null }, submit)
    }

    fun submit(target: Target) {
        papers.submit(target)
        tried++
    }

    override fun close() = papers.close()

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

        /** The notes as the script would carry them. */
        val sheets: Map<FileDef, PaperSheet> by lazy {
            NAMES.entries.associate { (note, name) ->
                val file = AssetId(note)
                val details = FileDetails("box", name, StoryDate(YEAR, ONE, ONE))
                val page = FileDef(file, details, FileContent.Image(file), FileVisibility.Always)
                page to PaperSheet(features = traits(note))
            }
        }
        private val folder = File("../titles/_fixtures/p59/assets/img/e1")
        private val pictures: Map<String, ImageBitmap> by lazy {
            NAMES.keys.associateWith { BitmapFactory.decodeFile("$folder/$it.webp").asImageBitmap() }
        }

        fun picture(note: String): ImageBitmap = pictures.getValue(note)

        private val word = Regex("(id|name|look|value) = \"(.*)\"")
        private val place = Regex("\\{ x = ([\\d.]+), y = ([\\d.]+), width = ([\\d.]+), height = ([\\d.]+) }")

        /** The block that tools/assets/paper/hand.py wrote beside the picture. */
        private fun traits(note: String): List<PaperFeature> =
            File(folder, "$note.paper.toml").readText().split("[[papers.$note.features]]").drop(ONE).map { block ->
                val (id, name, look, value) =
                    word
                        .findAll(
                            block.replace("\\\"", "'"),
                        ).map { it.groupValues.last() }
                        .toList()
                val places =
                    place.findAll(block).map { found ->
                        val (x, y, width, height) = found.groupValues.drop(ONE).map(String::toDouble)
                        PaperBox(x, y, width, height)
                    }
                PaperFeature(id, name, look, value, places.toList())
            }
    }
}
