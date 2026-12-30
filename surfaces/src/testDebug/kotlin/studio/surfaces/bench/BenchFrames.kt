package studio.surfaces.bench

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.engine.bench.Bench
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundTable
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.questionFrame

/** Every picture of the bench by its name, so that the reference and a quick look on a desk draw the same thing. */
@Suppress("MagicNumber")
internal val benchFrames: Map<String, @Composable () -> Unit> =
    mapOf(
        "strip" to { stripFrame(BenchFixture.TONE, Hands()) },
        "strip-voice-half" to { stripFrame(BenchFixture.TONE, Hands(voice = 50f)) },
        "strip-voice-gone" to { stripFrame(BenchFixture.TONE, Hands(voice = 0f)) },
        "strip-first-instant" to { stripFrame(0L, Hands()) },
        "strip-last-instant" to { stripFrame(BenchFixture.bench.lengthMs, Hands()) },
        "faders-voice-up" to { fadersFrame(Hands()) },
        "faders-voice-down" to { fadersFrame(Hands(voice = 0f, room = 60f)) },
        "words-smudge" to { fadersFrame(Hands(), words = true) },
        "words-clear" to { fadersFrame(Hands(voice = 0f), words = true) },
        "words-pause" to { fadersFrame(Hands(), words = true, placeMs = 21_000L) },
        "words-two-sides" to { twoSidesFrame() },
        "bench" to { deskFrame() },
        "bench-pin" to { deskFrame { pinned() } },
        "bench-slips" to { deskFrame(known = true) },
        "bench-miss" to { deskFrame { pinned().missed(Bench.moment(BenchFixture.bench.note, BenchFixture.CUT)) } },
        "bench-hours" to { deskFrame(Bench.Form.CLOCK) },
        "bench-began" to { deskFrame(Bench.Form.CLOCK) { lay(knownHours.first()) } },
        "bench-turned-left" to { deskFrame(Bench.Form.SIDE) { set(Hands().turned(-100f)) } },
        "bench-ahead" to { deskFrame(Bench.Form.SIDE) },
        "bench-turned-right" to { deskFrame(Bench.Form.SIDE) { set(Hands().turned(100f)) } },
        "bench-first" to { firstFrame() },
        "bench-first-hinglish" to { benchWords("hi-Latn") { firstFrame() } },
        "words-go-on" to { wordsThatGoOnFrame() },
        "bench-half" to { deskFrame { half() } },
        "bench-no-sound" to { deskFrame(noSound = true) },
        "mark-round" to { roundFrame() },
        "words-switch" to {
            Row(Modifier.padding(Studio.dimens.space16), Arrangement.spacedBy(Studio.dimens.space16)) {
                wordsSwitch(WordReasons(), {})
                wordsSwitch(WordReasons(asked = true), {})
            }
        },
    )

@Composable
@Suppress("MagicNumber")
private fun stripFrame(
    placeMs: Long,
    hands: Hands,
) {
    val scene = benchScene()
    val reel = remember { Reel(placeMs) }
    Column {
        strip(scene, reel, { hands }, Modifier.fillMaxWidth().height(200.dp))
        stripMap(scene, reel, { hands })
    }
}

@Composable
@Suppress("MagicNumber")
private fun fadersFrame(
    set: Hands,
    words: Boolean = false,
    placeMs: Long = BenchFixture.TONE,
) {
    val scene = benchScene()
    val reel = remember { Reel(placeMs) }
    var hands by remember { mutableStateOf(set) }
    Column(Modifier.fillMaxSize()) {
        strip(scene, reel, { hands }, Modifier.fillMaxWidth().weight(1f))
        if (words) {
            val page = BenchFixture.bench.page(reel.placeMs, hands.mix())
            writtenSound(BenchFixture.bench, page, true, Modifier.padding(Studio.dimens.space16, Studio.dimens.space8))
        }
        stripMap(scene, reel, { hands })
        faders(LayerKind.entries.toPersistentList(), { hands }, { hands = it }, Modifier.padding(Studio.dimens.space16))
    }
}

@Composable
private fun twoSidesFrame() {
    val bench = BenchFixture.bench
    val (one, two) = bench.marks
    writtenSound(bench, Page(listOf(one, two), something = true), true, Modifier.padding(Studio.dimens.space16))
}

/** More words than their place holds: the edge fades and an arrow points on. */
@Composable
@Suppress("MagicNumber")
private fun wordsThatGoOnFrame() {
    val bench = BenchFixture.bench
    Box(Modifier.padding(Studio.dimens.space16).height(48.dp)) {
        writtenSound(bench, Page(bench.marks.takeLast(4)), true)
    }
}

/** Somebody speaks, the wheels behind are plain, and the hum lies hidden: the most that can stand in words at once. */
@Suppress("MagicNumber")
internal fun BenchDesk.half(): BenchDesk {
    set(hands.copy(voice = 50f, room = 50f))
    reel.follow(10_700L)
    return this
}

/** Voice down, and a pin where the hum breaks. */
@Suppress("MagicNumber")
private fun BenchDesk.pinned(): BenchDesk {
    set(Hands(voice = 30f))
    reel.follow(BenchFixture.CUT)
    pin()
    return this
}

private val questions =
    mapOf(
        Bench.Form.MOMENT to "Where was a piece cut out?",
        Bench.Form.CLOCK to "When did the recording begin?",
        Bench.Form.SIDE to "From which side does the caller speak?",
    )

/** With the bar of the phone above it, which takes its part of a small screen. */
@Composable
private fun deskFrame(
    form: Bench.Form = Bench.Form.MOMENT,
    noSound: Boolean = false,
    known: Boolean = form == Bench.Form.CLOCK,
    play: BenchDesk.() -> Unit = {},
) {
    val sounds = BenchSounds { _, at -> QuietAudio(at).also { it.mute.value = noSound } }
    val phone = remember { BenchFixture.phone(sounds, wish = !noSound) }
    val desk = remember { BenchDesk(BenchFixture.bench, BenchFixture.TONE).apply(play) }
    val hours = if (known) knownHours else emptyList()
    questionFrame(
        questions.getValue(form),
        "bench",
    ) { askedBench(desk, phone, form, SoundTable(emptyList(), hours)) {} }
}

/** Nobody has moved anything yet, and nothing moves by itself: the voice and the head say that they can be moved. */
@Composable
private fun firstFrame() {
    val desk = remember { BenchDesk(BenchFixture.bench, BenchFixture.TONE) }
    val phone = remember { BenchFixture.phone(coach = PullCoach(true) {}) }
    StudioTheme(dark = Studio.dark, reduceMotion = true) {
        questionFrame(questions.getValue(Bench.Form.SIDE), "bench") {
            askedBench(desk, phone, Bench.Form.SIDE, SoundTable(emptyList(), emptyList())) {}
        }
    }
}

/** The key that goes round is lit while it does. */
@Composable
private fun roundFrame() {
    val desk =
        remember {
            BenchDesk(BenchFixture.bench).apply {
                open { _, at -> QuietAudio(at) }
                pinned().goRound()
            }
        }
    Box(Modifier.padding(Studio.dimens.space16)) { markBar(desk, {}) }
}
