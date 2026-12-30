package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.bench.Bench.Mix
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import kotlin.math.abs
import kotlin.math.sin

/** Two people talk. Behind them a tone, then wheels; under all of it a hum that is broken once, at fifteen seconds. */
@Suppress("MagicNumber")
internal object BenchFixture {
    const val TONE: Long = 9_000L
    const val CUT: Long = 15_000L
    private const val LENGTH = 36_000L
    private const val HIGH = 128
    private val spoken = listOf(1_000L..5_200L, 6_100L..12_400L, 13_000L..20_000L, 22_000L..33_000L)

    val bench: SoundBench =
        SoundBench(
            AssetId("note"),
            AssetId("layers"),
            LENGTH,
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("front")),
                SoundLayer(LayerKind.ROOM, 2, 2, AssetId("room")),
                SoundLayer(LayerKind.BEHIND, 3, 3, AssetId("back")),
            ),
            spoken.mapIndexed { row, at ->
                SoundMark("said-$row", at.first, at.last, "Someone will be late", row % 2)
            } +
                listOf(
                    SoundMark("tone", 8_000L, 10_400L, "A long high tone, far away", 3),
                    SoundMark("wheels", 10_600L, 12_300L, "Iron wheels over a gap, again and again", 3),
                    SoundMark("hum", 0L, CUT, "A low even hum", 2),
                    SoundMark("break", CUT, CUT + 400L, "The hum breaks off and starts again", 2),
                    SoundMark("hum-after", CUT + 400L, LENGTH, "The same hum, a little higher", 2),
                ),
        ).also { check(it.valid()) }

    /** Drawn like the tool draws them: a wave above, the pitch below, one column for 20 ms. */
    val pictures: Map<LayerKind, ImageBitmap> by lazy {
        mapOf(
            LayerKind.VOICE to paint { ms -> if (spoken.any { ms in it }) voice(ms / 1000f) },
            LayerKind.ROOM to
                paint { ms ->
                    if (ms !in CUT..CUT + 120L) {
                        wave(0.05f)
                        line(118, 2, 0.6f)
                        line(108, 1, 0.35f)
                    }
                },
            LayerKind.BEHIND to paint { ms -> behind(ms) },
        )
    }

    /** A phone that shows the painted pictures and makes no sound. */
    fun phone(
        sounds: BenchSounds = BenchSounds { _, at -> QuietAudio(at) },
        rooms: RoomSounds = RoomSounds { _, _, _, _ -> QuietTurns() },
        wish: Boolean? = true,
        silent: Boolean = false,
        coach: PullCoach = PullCoach.Over,
    ): BenchPhone =
        BenchPhone(
            { restsUnseen(sounds) },
            { rooms },
            { picture, _, _ -> pictures[bench.layers.first { it.picture == picture }.kind] },
            { silent },
            {
                var asked by remember { mutableStateOf(wish) }
                BenchWords(asked, false, coach, coach) { asked = it }
            },
        )

    /** Like the player of the app: when its page sleeps, the recording rests. */
    @Composable
    private fun restsUnseen(sounds: BenchSounds): BenchSounds {
        val opened = remember { mutableListOf<BenchAudio>() }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { opened.forEach(BenchAudio::pause) }
        return remember(sounds) { BenchSounds { bench, at -> sounds.open(bench, at).also(opened::add) } }
    }

    private fun Column.voice(at: Float) {
        val loud = abs(sin(at * 9)) * (0.55f + 0.4f * sin(at * 2.3f)) + 0.08f
        wave(loud)
        for (tone in 1..7) line((126 - tone * (7 + 1.4f * sin(at * 3))).toInt(), 2, loud * (1 - tone * 0.1f))
    }

    private fun Column.behind(ms: Long) {
        if (ms in 8_000L..10_400L) {
            val pitch = 78 + (6 * sin(ms / 500f)).toInt()
            wave(0.34f + 0.06f * sin(ms / 90f))
            line(pitch, 3, 0.95f)
            line(pitch - 8, 1, 0.4f)
        } else if (ms in 10_600L..12_300L && ms % 340 < 90) {
            wave(0.5f)
            line(100, 28, 0.8f)
        }
    }

    private fun paint(column: Column.(Long) -> Unit): ImageBitmap {
        val columns = (LENGTH / SoundBench.FRAME_MS).toInt()
        val image = ImageBitmap(columns, HIGH)
        val pen = Column(Canvas(image))
        for (x in 0 until columns) {
            pen.x = x.toFloat()
            pen.column(x * SoundBench.FRAME_MS.toLong())
        }
        return image
    }

    private class Column(
        private val canvas: Canvas,
    ) {
        var x = 0f

        fun line(
            y: Int,
            high: Int,
            light: Float,
        ) {
            val paint = Paint().also { it.color = Color.White.copy(alpha = light.coerceIn(0f, 1f)) }
            canvas.drawRect(Rect(x, y.toFloat(), x + 1, (y + high).toFloat()), paint)
        }

        fun wave(level: Float) = line(32 - (30 * level).toInt(), 1 + (60 * level).toInt(), 0.95f)
    }
}

/** The sound of a bench without the sound: it writes down what it was told and stands where it was put. */
internal class QuietAudio(
    override var placeMs: Long,
) : BenchAudio {
    override val run = MutableStateFlow(BenchRun.RESTS)
    override var now: BenchRun by run::value
        private set
    override val mute = MutableStateFlow(false)
    val told = mutableListOf<String>()
    var mix = Mix()
        private set

    override fun play() {
        if (now != BenchRun.BROKEN) now = BenchRun.RUNS
    }

    override fun pause() {
        if (now != BenchRun.BROKEN) now = BenchRun.RESTS
    }

    override fun shadow(atMs: Long) {
        placeMs = atMs
        told += "shadow $atMs"
    }

    override fun seek(toMs: Long) {
        placeMs = toMs
    }

    override fun round(span: LongRange?) {
        told += "round ${span?.first} ${span?.last}"
    }

    override fun under(atMs: Long) {
        placeMs = atMs
        told += "under $atMs"
    }

    override fun off() {
        told += "off"
    }

    override fun hear(mix: Mix) {
        this.mix = mix
        told += "voice ${mix.voice}"
    }

    override fun close() {
        told += "closed"
    }
}

/** Two rooms in turn without a sound. The test says which of them the ear has. */
internal class QuietTurns : RoomTurns {
    override val heard = MutableStateFlow<Int?>(null)
    override val broken = MutableStateFlow(false)
    override val mute = MutableStateFlow(false)
    var places = START to START
        private set
    var open = true
        private set

    override fun play() {
        heard.value = Heard.HERE.ordinal
    }

    override fun stop() {
        heard.value = null
    }

    override fun move(
        hereMs: Long,
        otherMs: Long,
    ) {
        places = hereMs to otherMs
    }

    override fun close() {
        open = false
    }
}

@Composable
internal fun benchScene(): StripScene {
    val inks = BenchFixture.pictures.map { (kind, picture) -> LayerInk(kind, picture, layerLight(kind)) }
    val colors = Studio.colors
    return remember(colors) { StripScene(BenchFixture.bench, inks, colors.surface1, colors.outline) }
}

@Composable
internal fun benchWords(
    language: String = "en",
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides remember(language) { Words.of(language) }, content = content)
}

/** What a phone does when its reader swipes up or down on the slider [name]: one step of it, so many [times]. */
@Suppress("MagicNumber")
internal fun SpokenScreen.swipe(
    name: String,
    up: Boolean,
    times: Int = 1,
) = repeat(times) {
    val slider = nodes().single { it.description == name && SemanticsActions.SetProgress in it.config }.config
    val now = slider[SemanticsProperties.ProgressBarRangeInfo]
    val step = (now.range.endInclusive - now.range.start) / (now.steps + 1)
    // A phone offers a step only where the slider says that there is room for it.
    check(if (up) now.current < now.range.endInclusive else now.current > now.range.start) { "$name has no such step" }
    check(slider[SemanticsActions.SetProgress].action?.invoke(now.current + if (up) step else -step) == true)
}

/** The key that is called [name], or says it among other things. */
internal fun SpokenScreen.named(name: String): SemanticsNode {
    val keys = nodes().filter { it.clickable }
    return checkNotNull(keys.singleOrNull { name in it.description.ifEmpty { it.label } }) {
        "$name among ${keys.map { it.label + it.description }}"
    }
}

internal fun SpokenScreen.press(name: String) = named(name).activate()

/** "Next sound", until the words under the line have [text] in them. */
internal fun SpokenScreen.nextUntil(
    words: Lexicon,
    text: String,
) {
    // Only what is said of the sound, "Voice, right: A deep hum": the question is announced too and may have the same words in it.
    fun said() =
        nodes().any { node ->
            SemanticsProperties.LiveRegion in node.config &&
                listOf(": ", text).all { it in node.description }
        }
    repeat(BenchFixture.bench.marks.size) {
        if (said()) return
        custom(words.text(P62Words.NEXT_SOUND))
    }
    check(said()) { text }
}
