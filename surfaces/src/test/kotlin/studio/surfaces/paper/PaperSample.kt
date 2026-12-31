package studio.surfaces.paper

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.Papers
import studio.engine.query.ArgumentFile
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Target
import studio.script.model.story.PaperBar
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSize
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import studio.ui.phone.paper.TypedPaper
import studio.ui.phone.paper.TypedSheet
import studio.ui.phone.plugin.ComparisonPaper
import java.io.File
import kotlin.math.sin

/** Papers of nobody, for pictures and gestures. */
@Suppress("MagicNumber") // Sizes of real paper and invented teeth.
internal object PaperSample {
    val letter =
        listOf(
            "To the depot, night desk.",
            "",
            "The grey parcel came at eight. Nobody had signed for it. The list by the counter was empty.",
            "",
            "Please keep the book open. We will send somebody before noon. He will ask for the red key.",
            "",
            "The weather is good here. Greetings to the day shift.",
        )
    private val receipt =
        listOf(
            "Received by the clerk ██████ at the gate.",
            "Two boxes went to ████ on Monday.",
            "The van came back empty at 18:30.",
        )
    private val words = listOf("Norton", "Weatherby", "Lee").map { ClaimId(it.lowercase()) to it }
    private val teeth = List(48) { 0.022 * sin(it * 0.35) + 0.008 * sin(it * 1.9) + 0.005 * sin(it * 4.3) }
    private val other = List(48) { 0.024 * sin(it * 0.29 + 2) + 0.008 * sin(it * 1.6) + 0.005 * sin(it * 4.7) }

    val torn: Papers.Question by lazy {
        val half = PaperSize(210, 148)
        Papers.Question(
            "fit",
            sheet("upper", "Upper half", letter.take(3), half, torn = TornEdge(TornEdge.Side.BOTTOM, teeth)),
            listOf(
                sheet("far", "Half from the bin", letter.takeLast(3), half, torn = TornEdge(TornEdge.Side.TOP, other)),
                sheet("near", "Half from the coat", letter.drop(3), half, torn = TornEdge(TornEdge.Side.TOP, teeth)),
            ),
        )
    }

    /** A small page torn from top to bottom. [mine] is the side on which the held piece is torn. */
    fun upright(mine: TornEdge.Side = TornEdge.Side.RIGHT): Papers.Question {
        val half = PaperSize(74, 148)
        val short = letter.map { it.take(18) }
        return Papers.Question(
            "fit",
            sheet("upper", "Upper half", short, half, torn = TornEdge(mine, teeth)),
            listOf(sheet("near", "Half from the coat", short, half, torn = TornEdge(mine.opposite, teeth))),
        )
    }

    val folded: Papers.Question by lazy { folded(PaperFolds(listOf(1.0 / 3, 2.0 / 3))) }

    /** Folded over and over again: once from the top, once from the side. */
    val crossed: Papers.Question by lazy { folded(PaperFolds(listOf(1.0 / 2), listOf(1.0 / 2))) }

    fun folded(folds: PaperFolds): Papers.Question =
        Papers.Question(
            "fit",
            sheet("letter", "Letter", letter, folds = folds),
            listOf(
                sheet("small", "Small envelope", listOf("Night desk"), PaperSize(162, 114), envelope = true),
                sheet("long", "Long envelope", listOf("Night desk"), PaperSize(220, 110), envelope = true),
            ),
        )

    val covered: Papers.Question by lazy { covered(receipt) }

    fun covered(page: List<String>): Papers.Question =
        Papers.Question("bars", sheet("receipt", "Receipt", page), words = words)

    val copies: Papers.Question by lazy {
        val before = receipt.map { it.replace("██████", "Norton") }
        Papers.Question(
            "bars",
            sheet("first", "Copy of March", before),
            listOf(sheet("second", "Copy of May", receipt)),
        )
    }

    /** A name with vowel signs, one with a half letter as well, and one that is too long. */
    val hindi: Papers.Question by lazy {
        val page = listOf("चौकीदार ███ ने पर्ची ली।", "दो डिब्बे ██ के पास गए।", "गाड़ी 18:30 पर ख़ाली लौटी।")
        val names = mapOf("short" to "पिता", "right" to "रुक्मिणी", "long" to "सत्यवती")
        Papers.Question("bars", sheet("slip", "रसीद", page), words = names.map { (id, name) -> ClaimId(id) to name })
    }

    val machines: Papers.Question by lazy {
        machines(TypeHabits(14, 150, 2, "e", "t", "1."), TypeHabits(9, 150, 2, "e", null, "1)"))
    }

    fun machines(
        first: TypeHabits,
        second: TypeHabits,
        other: List<String> = letter.reversed(),
    ): Papers.Question =
        Papers.Question(
            "machine",
            sheet("first", "Letter", letter, machine = first),
            listOf(sheet("second", "Statement", other, machine = second)),
            owed = listOf("same", "apart").associate { ClaimId(it) to 2 },
        )

    /** A sheet from under the pad: `tools/assets/paper/relief.py` pressed the two lines into it. */
    val pressed: Papers.Question by lazy {
        pressed(
            number,
            PaperDent(
                "time",
                "at 18:30",
                PaperBox(0.3467, 0.5213, 0.4583, 0.1147),
                listOf(PaperLight.LEFT, PaperLight.RIGHT),
            ),
        )
    }
    val number = PaperDent("number", "No 3864", PaperBox(0.1475, 0.2987, 0.5258, 0.15))

    fun pressed(vararg dents: PaperDent): Papers.Question {
        val stills = PaperLight.entries.associateWith { AssetId("pad-${it.name.lowercase()}") }
        return Papers.Question("light", scan("pad", "Pad", PaperRelief(AssetId("pad-heights"), stills, dents.toList())))
    }

    /** `tools/assets/paper/layers.py` put the three things into it. */
    val lit: Papers.Question by lazy {
        val layers =
            listOf(
                PaperLayer(
                    "wheel",
                    PaperLayer.Kind.WATERMARK,
                    AssetId("slip-wheel"),
                    "a wheel with six spokes",
                    PaperBox(0.5333, 0.6467, 0.3658, 0.2927),
                    0,
                    50,
                ),
                PaperLayer(
                    "note",
                    PaperLayer.Kind.SECOND_INK,
                    AssetId("slip-note"),
                    "and one more by night",
                    PaperBox(0.1108, 0.388, 0.8042, 0.1107),
                    35,
                    80,
                ),
                PaperLayer(
                    "line",
                    PaperLayer.Kind.RUBBED_OUT,
                    AssetId("slip-line"),
                    "Take it back on Tuesday",
                    PaperBox(0.0875, 0.5193, 0.8533, 0.124),
                    65,
                    95,
                ),
            )
        Papers.Question("layers", scan("slip", "Receipt", layers = PaperLayers(layers)))
    }

    fun desk(
        question: Papers.Question,
        key: String = question.held.file.value,
        prompt: String = "Which one belongs to it?",
        submit: (Target) -> Unit = {},
    ): PaperDesk =
        PaperDesk(
            prompt,
            key,
            question,
            { picture(it) },
            ::page,
            submit,
        )

    @Composable
    fun picture(name: String): ImageBitmap? =
        remember(name) {
            File("../titles/_fixtures/p59/assets/img/e1/$name.webp")
                .takeIf(File::exists)
                ?.let { BitmapFactory.decodeFile(it.path) }
                ?.asImageBitmap()
        }

    private fun scan(
        id: String,
        name: String,
        relief: PaperRelief? = null,
        layers: PaperLayers? = null,
    ): Papers.Sheet {
        val file = AssetId(id)
        val details = FileDetails("Desk", name, StoryDate(2024, 3, 4))
        val source = made(FileDef(file, details, FileContent.Image(file), FileVisibility.Always), emptyList())
        return Papers.Sheet(file, source, PaperSize(120, 150), relief = relief, layers = layers)
    }

    /** The engine alone may say what a player has. A sample may not, so it goes round. */
    private fun made(
        source: FileDef,
        passages: List<Pair<Target, String>>,
    ): ArgumentFile =
        ArgumentFile::class.java.declaredConstructors
            .first()
            .newInstance(source, "plain", passages.toPersistentList()) as ArgumentFile

    @Suppress("LongParameterList") // Named at every call.
    private fun sheet(
        id: String,
        name: String,
        lines: List<String>,
        size: PaperSize = PaperSize(),
        machine: TypeHabits? = null,
        torn: TornEdge? = null,
        folds: PaperFolds? = null,
        envelope: Boolean = false,
    ): Papers.Sheet {
        val file = AssetId(id)
        val origin = FileOrigin(SeasonId("s1"), 1)
        val details = FileDetails("Desk", name, StoryDate(2024, 3, 4))
        val source = FileDef(file, details, FileContent.Document(id, origin, lines.size), FileVisibility.Always)
        val passages = lines.mapIndexed { index, text -> (Target.Line(file, index + 1) as Target) to text }
        return Papers.Sheet(
            file,
            made(source, passages),
            size,
            emptyList(),
            machine,
            null,
            null,
            torn,
            folds,
            envelope,
            PaperBar.of(lines),
        )
    }

    private fun page(
        sheet: Papers.Sheet,
        words: Lexicon,
    ): ComparisonPaper {
        val lines =
            sheet.source.passages
                .map { it.second }
                .toImmutableList()
        return ComparisonPaper(persistentMapOf(words.text("common.done") to ""), 1) {
            typed(TypedPaper(lines, sheet.size, TypeHabits()))
        }
    }

    @Composable
    private fun typed(paper: TypedPaper) {
        TypedSheet(paper)
    }
}
