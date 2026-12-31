package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.story.lockRows
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.EndingTable
import studio.script.model.story.LockDef.Door

/** What the player has seen when he comes to an instruction: on every road through the season, or at least on one of them. */
internal class Shown(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val number = pack.header.episode
    private val files by lazy { input.source.fileDeclarations().getOrNull() }
    private val sources by lazy { PaperSources(input.tree, input.episodes, files) }
    private val uncounted = mutableSetOf<Int>()

    /** False: more roads lead to [here] than could be looked at. Then nothing is sure there, and the story has no fault. */
    fun counts(here: Int): Boolean = here !in uncounted

    /** A message of this episode brings this voice note or picture. */
    fun comes(asset: AssetId): Boolean = pack.ops.any { it.carries(asset) }

    /** On some road he has got it when he comes to [here]. */
    fun comes(
        asset: AssetId,
        here: Int,
    ): Boolean = roads(here, lines(here) { _, op -> op.carries(asset) })?.run { isEmpty() || any { it } } ?: true

    fun carried(
        asset: AssetId,
        before: Int,
    ): Boolean = carried(listOf(asset), before)

    /** On every road he has one of them. */
    fun carried(
        assets: List<AssetId>,
        before: Int,
    ): Boolean = surely(before, lines(before) { _, op -> assets.any { op.carries(it) } })

    private fun Op.carries(asset: AssetId) = this is Op.Say && asset in (body as? Body.Media)?.assets.orEmpty()

    /** [words] are what the writer typed for [source]. */
    fun seen(
        source: Target,
        words: String,
        before: Int,
    ): Boolean =
        when (source) {
            is Target.Message -> {
                played(words, before)
            }

            is Target.Hotspot -> {
                carried(source.asset, before)
            }

            is Target.Pin -> {
                reaches(source, before)
            }

            is Target.File -> {
                opened(source.id, before)
            }

            is Target.Line -> {
                opened(source.file, before)
            }

            is LogRowTarget -> {
                opened(source.file, before)
            }

            else -> {
                false
            }
        }

    private fun surely(
        before: Int,
        ways: List<Fact>,
    ): Boolean = roads(before, ways)?.all { it } ?: false

    /**
     * For each kind of road that leads to instruction [here]: whether one of the [ways] has come true on it. Empty when no road
     * leads here, null when there are too many to look at.
     */
    private fun roads(
        here: Int,
        ways: List<Fact>,
    ): List<Boolean>? {
        val place = Fact.Passed(number, here)
        val roads = Roads.of(input.episodes.map { it.pack }, ways + place, input.source.player).getOrNull()
        if (roads == null) uncounted += here
        return roads?.at(place)?.map { road -> ways.any(road.facts::contains) }
    }

    /** The lines of this episode that show it. A deleted message counts, because the phone keeps what it brought. */
    private fun lines(
        before: Int,
        shows: (Int, Op) -> Boolean,
    ): List<Fact> =
        pack.ops.indices
            .filter { it < before && shows(it, pack.ops[it]) }
            .map { Fact.Passed(number, it) }

    /** On every road he has this paper, or can still take it while the question waits. */
    private fun reaches(
        paper: Target,
        before: Int,
    ): Boolean = surely(before, sources.of(paper, Fact.Passed(number, before)).orEmpty().map { it.fact })

    private fun opened(
        file: AssetId,
        before: Int,
    ): Boolean = came(file, before) && locks(file).all { surely(before, it) }

    /** For every lock of tonight before the folder of [file]: the answers that open it. The phone knows no lock of yesterday. */
    private fun locks(file: AssetId): List<List<Fact>> {
        val folder =
            files
                ?.byId
                ?.get(file)
                ?.details
                ?.folder ?: return emptyList()
        val shut =
            episode.tables
                .of(lockRows)
                ?.value
                ?.locks
                .orEmpty()
        return shut.filter { (it.before as? Door.Folder)?.id == folder }.map { opening(it.ask) }
    }

    private fun opening(ask: Int): List<Fact> {
        val question = (pack.ops[ask] as? Op.Ask)?.interaction ?: return emptyList()
        val options = pack.interactions[question].options
        val right = options.indices.filter { options[it].result == ChoiceResult.RIGHT }
        return right.map { Fact.Chose(EndingTable.Settled(number, question, it)) }
    }

    private fun came(
        file: AssetId,
        before: Int,
    ): Boolean =
        when (val gate = files?.byId?.get(file)?.gate) {
            null -> false
            FileGate.Always -> true
            is FileGate.Pin -> reaches(Target.Pin(gate.id), before)
            is FileGate.Point -> reaches(Target.File(file), before)
        }

    private fun played(
        anchor: String,
        before: Int,
    ): Boolean {
        val refs = episode.sources.refs
        val script = input.tree.episodes.first { it.number == number }
        val line = Anchors(input.tree, script).at(anchor, refs.first()).getOrNull()?.ref
        return surely(before, lines(before) { pc, _ -> refs[pc] == line })
    }

    companion object {
        const val TOO_MANY =
            "Not proven, too many roads lead to this question to go them all. It is no fault of the story: " +
                "let the question, and what shows its answer, hang on fewer answers"

        /** The phone looks for these kinds only, see `RevealedSound.kt` in the engine. An hour with any other never appears. */
        fun looksFor(source: Target): Boolean = source::class in kinds

        private val kinds =
            setOf(
                Target.Message::class,
                Target.Hotspot::class,
                Target.Pin::class,
                Target.File::class,
                Target.Line::class,
                LogRowTarget::class,
            )
    }
}
