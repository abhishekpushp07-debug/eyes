package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.ArgumentFile
import studio.engine.query.InteractionView
import studio.engine.query.argumentView
import studio.engine.query.filePage
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperBar
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperSize
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits

/**
 * What a page in the hand, or a question about paper, may know. The value of a hand's trait, the options, their results and
 * the right places stay in the engine. Everything here is null until the paper is revealed and once the frame is old.
 */
public object Papers {
    /** Something to look at in a hand. Whether two of them agree is for the player to see. */
    public data class Trait(
        public val id: String,
        public val name: String,
        public val look: String,
        public val places: PersistentList<PaperBox>,
    )

    /** [machine] is what the page is drawn from, and so it is no more than what can be seen on it. */
    @Suppress("LongParameterList") // One optional part for each thing a sheet can carry.
    public class Sheet(
        public val file: AssetId,
        public val source: ArgumentFile,
        public val size: PaperSize,
        traits: List<Trait> = emptyList(),
        public val machine: TypeHabits? = null,
        public val relief: PaperRelief? = null,
        public val layers: PaperLayers? = null,
        public val torn: TornEdge? = null,
        public val folds: PaperFolds? = null,
        public val envelope: Boolean = false,
        bars: List<PaperBar> = emptyList(),
        /** What stands on a picture for every eye. A page has its words in [source]. */
        public val words: String? = null,
    ) {
        public val traits: PersistentList<Trait> = traits.toPersistentList()
        public val bars: PersistentList<PaperBar> = bars.toPersistentList()
    }

    /**
     * [form] is the word of the binding: hand, machine, light, layers, fit or bars. [held] is the paper it calls the earlier
     * one. [others] are the later one or, for a fit, every revealed paper that could belong to the held one, a right one
     * among them.
     */
    public class Question(
        public val form: String,
        public val held: Sheet,
        others: List<Sheet> = emptyList(),
        words: List<Pair<ClaimId, String>> = emptyList(),
        private val owed: Map<ClaimId, Int> = emptyMap(),
    ) {
        public val others: PersistentList<Sheet> = others.toPersistentList()
        public val words: PersistentList<Pair<ClaimId, String>> = words.toPersistentList()

        /**
         * How many places an answer takes. Fewer are not an answer yet, and so they are no miss either. Each verdict owes its own
         * number: to say one hand can take more than to say two. A verdict that nobody wrote owes the least of all.
         */
        public fun owed(said: ClaimId?): Int = owed[said] ?: owed.values.minOrNull() ?: ONE_PLACE
    }

    /**
     * A page of this episode is a sheet even when nothing is hidden in it, so that having one gives nothing away. A picture is
     * a sheet when the writer says so. Null for everything else and in an episode without papers.
     */
    public fun sheet(
        session: TitleSession,
        frame: SessionState,
        file: AssetId,
    ): Sheet? = session.desk(frame)?.sheet(file)

    /** Null also when a paper lacks what is asked of it. The question then goes to its card, where it can be answered. */
    public fun question(
        session: TitleSession,
        frame: SessionState,
        prompt: InteractionView,
    ): Question? {
        val fields = session.argumentView(frame, prompt)?.fields?.takeIf { prompt.tool == TOOL } ?: return null
        val desk = session.desk(frame) ?: return null
        val form = fields.word("form") ?: return null
        val held = fields.word("earlier")?.let { desk.sheet(AssetId(it)) } ?: return null
        val later = fields.word("later")?.let { desk.sheet(AssetId(it)) ?: return null }
        val others =
            if (form ==
                FIT
            ) {
                desk.partners(held).orWait(desk.pack.right(prompt.index))
            } else {
                listOfNotNull(later)
            }
        return Question(form, held, others, fields.words(), desk.pack.owed(prompt.index)).takeIf {
            NEEDS[form]?.invoke(it) ==
                true
        }
    }
}

/** What each form has to find on its papers. A form that is missing here is not about paper. */
private val NEEDS: Map<String, Papers.Question.() -> Boolean> =
    mapOf(
        "hand" to { both { it.traits.isNotEmpty() } },
        "machine" to { both { it.machine != null } },
        "light" to { held.relief != null },
        "layers" to { held.layers != null },
        FIT to { others.isNotEmpty() },
        "bars" to { (others + held).any { it.bars.isNotEmpty() } },
    )

private fun Papers.Question.both(part: (Papers.Sheet) -> Boolean): Boolean = others.any(part) && part(held)

/** The revealed papers of one frame. */
private class RevealedPapers(
    val pack: EpisodePack,
    private val files: List<FileDef>,
    private val records: Map<AssetId, PaperSheet>,
) {
    fun sheet(file: AssetId): Papers.Sheet? = files.firstOrNull { it.id == file }?.let(::sheet)

    private fun sheet(file: FileDef): Papers.Sheet? {
        val page = (file.source as? FileContent.Document)?.origin == FileOrigin(pack.header.season, pack.header.episode)
        val record = records[file.id] ?: PaperSheet().takeIf { page } ?: return null
        val source = pack.filePage(file)
        return Papers.Sheet(
            file.id,
            source,
            record.size,
            record.features.map { Papers.Trait(it.id, it.name, it.look, it.places.toPersistentList()) },
            record.machine,
            record.relief,
            record.layers,
            record.torn,
            record.folds,
            record.envelope,
            PaperBar.of(source.passages.map { it.second }),
            record.words,
        )
    }

    /** The right one lies among everything that has the right shape. */
    fun partners(held: Papers.Sheet): List<Papers.Sheet> {
        val sheets = files.filter { it.id != held.file }.mapNotNull(::sheet)
        return when {
            held.torn != null -> sheets.filter { it.torn?.faces(held.torn) == true }
            held.folds != null -> sheets.filter { it.envelope }
            else -> emptyList()
        }
    }
}

private fun TitleSession.desk(frame: SessionState): RevealedPapers? {
    val pack = frame.view.pack ?: return null
    val records = PAPERS.of(pack) ?: return null
    return revealedFiles(frame)?.let { RevealedPapers(pack, it.files, records) }
}

/** Among wrong pieces alone he could only be wrong. The question waits for its table until a right one has come. */
private fun List<Papers.Sheet>.orWait(right: List<Target>): List<Papers.Sheet> =
    takeIf { pieces -> pieces.any { Target.File(it.file) in right } }.orEmpty()

private fun EpisodePack.right(question: Int): List<Target> =
    interactions[question]
        .options
        .filter { it.result != ChoiceResult.WRONG }
        .flatMap { it.targets }
        .map { (it as? Target.Against)?.target ?: it }

private fun EpisodePack.owed(question: Int): Map<ClaimId, Int> =
    interactions[question]
        .options
        .flatMap { it.targets }
        .filterIsInstance<Target.Against>()
        .mapNotNull { against -> (against.target as? SetOf)?.let { against.claim to it.enough } }
        .groupingBy { it.first }
        .fold(Int.MAX_VALUE) { least, (_, enough) -> minOf(least, enough) }

private fun JsonObject.word(key: String): String? = (get(key) as? JsonPrimitive)?.content?.takeIf(String::isNotBlank)

/** The words a question offers are quoted from the script. */
private fun JsonObject.words(): List<Pair<ClaimId, String>> =
    (get("claim") as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { claim ->
        val id = claim.word("id") ?: return@mapNotNull null
        val quote = claim.word("from") ?: return@mapNotNull null
        ClaimId(id) to quote.substringAfter('"').substringBeforeLast('"')
    }

private const val TOOL = "compare"
private const val FIT = "fit"
private const val ONE_PLACE = 1
