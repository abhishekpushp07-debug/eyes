package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target

/** What the player has surely seen when he comes to an instruction, whichever road he took through the episode. */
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

    /** On some road through the episode a message brings this voice note or picture. */
    fun comes(
        asset: AssetId,
        before: Int = pack.ops.size,
    ): Boolean = pack.ops.take(before).any { it.carries(asset) }

    /** It comes, but only from here on. What no message brings is reported where it stands. */
    fun late(
        asset: AssetId,
        here: Int,
    ): Boolean = comes(asset) && !comes(asset, here)

    fun carried(
        asset: AssetId,
        before: Int,
    ): Boolean = surely(before) { _, op -> op.carries(asset) }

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
    ): Boolean = pack.ops.withIndex().any { (pc, op) -> pc < before && shows(pc, op) && !skipped(pc, before) }

    /**
     * A block with a condition can be passed by. Not for somebody who stands in a block with the same condition, when no
     * answer in between has made it true.
     */
    private fun skipped(
        pc: Int,
        before: Int,
    ): Boolean {
        val within = pack.ops.withIndex().filter { (at, op) -> op is Op.JumpUnless && at < before && op.to > before }
        return pack.ops.withIndex().any { (at, op) ->
            when (op) {
                is Op.Jump -> at < pc && op.to in pc.inc()..before
                is Op.JumpUnless -> at < pc && op.to in pc.inc()..before && within.none { op.stillHolds(at, it) }
                else -> false
            }
        }
    }

    private fun Op.JumpUnless.stillHolds(
        since: Int,
        within: IndexedValue<Op>,
    ): Boolean =
        expr == (within.value as Op.JumpUnless).expr &&
            pack.ops.subList(since, maxOf(since, within.index)).none { op ->
                op is Op.Ask && pack.interactions[op.interaction].options.any { it.flags.any(expr.flags::contains) }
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
