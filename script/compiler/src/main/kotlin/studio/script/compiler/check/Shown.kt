package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target

/** What the player has seen when he comes to an instruction: on every road through the season, or at least on one of them. */
internal class Shown(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val number = pack.header.episode
    private val files by lazy {
        input.source
            .fileDeclarations()
            .getOrNull()
            ?.byId
            .orEmpty()
    }

    /** A message of this episode brings this voice note or picture. */
    fun comes(asset: AssetId): Boolean = pack.ops.any { it.carries(asset) }

    /** On some road he has got it when he comes to [here]. */
    fun comes(
        asset: AssetId,
        here: Int,
    ): Boolean = roads(here) { _, op -> op.carries(asset) }?.run { isEmpty() || any { it } } ?: true

    fun carried(
        asset: AssetId,
        before: Int,
    ): Boolean = carried(listOf(asset), before)

    /** On every road he has one of them. */
    fun carried(
        assets: List<AssetId>,
        before: Int,
    ): Boolean = surely(before) { _, op -> assets.any { op.carries(it) } }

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
                held(source, before)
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
        shows: (Int, Op) -> Boolean,
    ): Boolean = roads(before, shows)?.all { it } ?: false

    /**
     * For each kind of road that leads to instruction [here]: whether he has passed one that [shows] it. A deleted message counts,
     * because the phone keeps what it brought. Empty when no road leads here, null when there are too many to look at.
     */
    private fun roads(
        here: Int,
        shows: (Int, Op) -> Boolean,
    ): List<Boolean>? {
        val brings =
            pack.ops.indices
                .filter { it < here && shows(it, pack.ops[it]) }
                .map { Fact.Passed(number, it) }
        val place = Fact.Passed(number, here)
        val roads = Roads.of(input.episodes.map { it.pack }, brings + place, input.source.player).getOrNull()
        return roads?.at(place)?.map { road -> brings.any(road.facts::contains) }
    }

    private fun EpisodePack.grants(
        op: Op,
        pin: Target.Pin,
    ): Boolean =
        when (op) {
            is Op.Grant -> {
                op.pin == pin.id
            }

            is Op.Ask -> {
                val right = interactions[op.interaction].options.filter { it.result == ChoiceResult.RIGHT }
                right.isNotEmpty() && right.all { pin.id in it.pins }
            }

            else -> {
                false
            }
        }

    private fun held(
        pin: Target.Pin,
        before: Int,
    ): Boolean {
        val earlier = input.episodes.map { it.pack }.filter { it.header.episode < number }
        return earlier.any { other -> other.ops.any { other.grants(it, pin) } } ||
            surely(before) { _, op -> pack.grants(op, pin) }
    }

    private fun opened(
        file: AssetId,
        before: Int,
    ): Boolean =
        when (val gate = files[file]?.gate) {
            null -> false
            FileGate.Always -> true
            is FileGate.Pin -> held(Target.Pin(gate.id), before)
            is FileGate.Point -> gate.episode < number || (gate.episode == number && played(gate.anchor, before))
        }

    private fun played(
        anchor: String,
        before: Int,
    ): Boolean {
        val refs = episode.sources.refs
        val script = input.tree.episodes.first { it.number == number }
        val line = Anchors(input.tree, script).at(anchor, refs.first()).getOrNull()?.ref
        return surely(before) { pc, _ -> refs[pc] == line }
    }

    companion object {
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
