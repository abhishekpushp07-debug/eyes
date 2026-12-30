package studio.app.book3

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.bench.Bench
import studio.media.audio.ClipPhase
import studio.media.bench.BenchPair
import studio.media.bench.BenchPlayer
import studio.media.bench.BenchSide
import studio.media.bench.BenchSound
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.surfaces.bench.BenchAudio
import studio.surfaces.bench.BenchRun
import studio.surfaces.bench.RoomTurns

/** The player of the bench as the page speaks to it. */
internal class BenchVoice(
    private val player: BenchPlayer,
    private val bench: SoundBench,
    atMs: Long,
) : BenchAudio {
    override val run: Flow<BenchRun> = player.state.map { it.phase.run() }.distinctUntilChanged()
    override val now: BenchRun get() =
        player.state.value.phase
            .run()
    override val mute: Flow<Boolean> = player.state.map { it.mute }.distinctUntilChanged()
    override val placeMs: Long get() = player.positionMs

    init {
        player.open(bench.sound(), atMs)
    }

    override fun play() = player.play()

    override fun pause() = player.pause()

    override fun shadow(atMs: Long) = player.shadow(atMs)

    override fun seek(toMs: Long) = player.seek(toMs)

    override fun round(span: LongRange?) = player.round(span)

    override fun under(atMs: Long) = player.drag(atMs)

    override fun off() = player.drop()

    override fun hear(mix: Bench.Mix) = player.mix(bench.levels(mix), mix.turn)

    override fun close() = player.close()

    private fun ClipPhase.run(): BenchRun =
        when (this) {
            ClipPhase.PLAYING -> BenchRun.RUNS
            ClipPhase.ERROR -> BenchRun.BROKEN
            else -> BenchRun.RESTS
        }
}

/** The two rooms as the page speaks to them. */
internal class BenchTurns(
    private val pair: BenchPair,
    here: Pair<SoundBench, Long>,
    other: Pair<SoundBench, Long>,
) : RoomTurns {
    override val heard: Flow<Int?> = pair.heard
    override val broken: Flow<Boolean> = pair.broken
    override val mute: Flow<Boolean> = pair.mute

    init {
        pair.open(here.first.sound(), here.second, other.first.sound(), other.second)
    }

    override fun play() = pair.play()

    override fun stop() = pair.stop()

    override fun move(
        hereMs: Long,
        otherMs: Long,
    ) = pair.move(hereMs, otherMs)

    override fun close() = pair.close()
}

/** Where each channel of the file is heard. A channel that no layer uses is null. */
internal fun SoundBench.sound(): BenchSound =
    BenchSound(
        file,
        lengthMs,
        channels { layer, channel ->
            when {
                layer == null -> null
                layer.left == layer.right -> BenchSide.MIDDLE
                channel == layer.left -> BenchSide.LEFT
                else -> BenchSide.RIGHT
            }
        },
    )

/** The faders, one level for each channel of the file. */
internal fun SoundBench.levels(mix: Bench.Mix): IntArray =
    channels { layer, _ -> if (layer == null) UNUSED else mix.level(layer.kind) }.toIntArray()

private fun <T> SoundBench.channels(each: (SoundLayer?, Int) -> T): List<T> =
    List(SoundBench.CHANNELS) { channel -> each(layers.firstOrNull { channel in it.channels }, channel) }

private const val UNUSED = 0
