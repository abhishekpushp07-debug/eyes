package studio.media.bench

import android.content.Context
import studio.kernel.AssetId
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer

/**
 * The bench of a page, opened for one recording after another. The page lets it rest while it is not seen and closes it. [read]
 * gives the verified file and is called off the main thread. [lease] is `TitleSound.lease`. The folder for what is decoded is asked
 * for on the thread that decodes: Android looks at the disk then.
 */
public fun benchPlayer(
    context: Context,
    read: (AssetId) -> InputStream?,
    lease: (silence: () -> Unit, volume: (Float) -> Unit) -> AutoCloseable?,
): BenchPlayer {
    return BenchPlayer(lease) { TrackTransport(it, context.applicationContext::getCacheDir, read) }
}

/** Two rooms to compare, with the same duties as [benchPlayer]. Whichever of the two begins to sound silences the other. */
public fun benchPair(
    context: Context,
    read: (AssetId) -> InputStream?,
    lease: (silence: () -> Unit, volume: (Float) -> Unit) -> AutoCloseable?,
): BenchPair {
    return BenchPair(lease) { here, other ->
        TrackPair(listOf(here, other), context.applicationContext::getCacheDir, read)
    }
}

/** One recording through [BenchTape]. */
internal class TrackTransport(
    sound: BenchSound,
    cache: () -> File,
    read: (AssetId) -> InputStream?,
) : BenchTransport {
    private val source = LayerSource(sound.file, sound.lengthMs, sound.used)
    private val mix = LayerMix(sound.sides.filterNotNull(), LayerPcm.RATE)
    private val tape = BenchTape(source.pcm, mix)
    private val threads = BenchThreads(cache, read, listOf(source))

    override val positionMs: Long
        get() = tape.placeMs(threads.heard)

    override fun start(
        onEnd: (BenchOrder) -> Unit,
        onFail: () -> Unit,
    ) = threads.start(Work(onEnd), onFail)

    private inner class Work(
        private val onEnd: (BenchOrder) -> Unit,
    ) : TapeWork {
        private var order = tape.order

        override fun fill(out: ByteBuffer): TapeStep {
            order = tape.order
            return tape.fill(out)
        }

        override fun after(step: TapeStep) {
            val ended = order
            if (step == TapeStep.END) threads.tell { onEnd(ended) }
        }
    }

    override fun order(next: BenchOrder) {
        tape.order = next
        threads.wake()
    }

    override fun mix(
        levels: IntArray,
        turn: Int,
    ) = mix.aim(levels.sliceArray(source.channels), turn)

    override fun volume(gain: Float) = threads.volume(gain)

    override fun close() = threads.close()
}

/** The rooms of two recordings through [PairTape]. Nothing else is decoded of them. */
internal class TrackPair(
    sounds: List<BenchSound>,
    cache: () -> File,
    read: (AssetId) -> InputStream?,
) : PairTransport {
    private val sources = sounds.map { LayerSource(it.file, it.lengthMs, listOf(BenchPair.ROOM)) }
    private val tape = PairTape(sources.map { it.pcm })
    private val threads = BenchThreads(cache, read, sources)

    override fun start(
        onHeard: (Int?) -> Unit,
        onFail: () -> Unit,
    ) = threads.start(Work(onHeard), onFail)

    private inner class Work(
        private val onHeard: (Int?) -> Unit,
    ) : TapeWork {
        private var told: Pair<PairOrder, Int?>? = null

        override fun fill(out: ByteBuffer): TapeStep = tape.fill(out)

        /** Told again after each order: a stop has cleared what was told before. */
        override fun after(step: TapeStep) {
            val news = tape.order to tape.heard(threads.heard)
            if (news == told) return
            told = news
            threads.tell { onHeard(news.second) }
        }
    }

    override fun order(next: PairOrder) {
        tape.order = next
        threads.wake()
    }

    override fun volume(gain: Float) = threads.volume(gain)

    override fun close() = threads.close()
}
