@file:Suppress("MagicNumber") // Moments of one evening.

package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import studio.app.ActivityFrames
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.labels
import studio.engine.session.PackSource
import studio.engine.sitting.SittingReader
import studio.engine.vm.Input
import studio.kernel.TitleId
import java.io.File
import kotlin.test.assertNotNull

internal const val TABLE = "All papers"
internal const val ROOM = "Parcel 4471, the depot against T. Rusk"
internal const val AS_WRITTEN = "As in the story"
internal const val STILL = 60
internal const val WHOLE = 40
private const val BEST = 100

internal class HearingApp : InterruptionApp() {
    override fun source(): PackSource = TestPacks(listOf(TitleId("p70")))
}

/** What the player has done, as the record has it. */
internal fun SlicePlayer.done() =
    SittingReader(session)
        .view(state)
        ?.record
        ?.lines
        .orEmpty()
        .filter { it.mark != null }
        .map { it.text }

/** From the shelf into the room, by touch. */
internal fun inTheHearing(
    frames: ActivityFrames,
    walk: SlicePlayer.() -> Unit,
) = fromTheShelf(frames, "The Last Word", walk)

internal fun fromTheShelf(
    frames: ActivityFrames,
    title: String,
    walk: SlicePlayer.() -> Unit,
) = SlicePlayer(frames).use { player ->
    with(player) {
        advanceUntil("catalog") { host.startup.value != null }
        tap("shelf", title)
        tap("play", "Play")
        advanceUntil("player") { host.state.value is RootState.InTitle && host.title.value != null }
        rest()
        walk()
    }
}

internal fun SlicePlayer.offers(words: String) =
    nodes().firstOrNull { node -> node.labels().any { words in it } && node.action() != null }

internal fun SlicePlayer.seen(): Set<String> = nodes().flatMapTo(mutableSetOf()) { it.labels() }

internal fun SlicePlayer.rest() {
    reachDecision()
    settle(STILL)
}

/** What the engine is told is what the finger does: the words are pressed where they stand. */
internal fun SlicePlayer.touch(words: String) {
    val before = state.committedInputs
    press(words, nodes().first { node -> node.labels().any { words in it } && node.action() != null })
    advanceUntil(words) { state.committedInputs > before }
    rest()
}

internal fun SlicePlayer.answerWithWords(option: String?) {
    offers(AS_WRITTEN)?.let { press(AS_WRITTEN, it) }
    if (option != null && option in seen()) return touch(option)
    val now = state
    val index =
        now.interaction
            ?.options
            ?.lastOrNull { !it.tried }
            ?.index
    val input = if (index == null) Input.Send else Input.Choose(assertNotNull(now.interaction).index, index)
    session.playFrom(now, input) { _, _ -> }
    settle(STILL)
    rest()
}

internal fun SlicePlayer.until(prompt: String) {
    repeat(WHOLE) {
        if (state.interaction?.prompt == prompt) return
        answerWithWords(
            state.interaction
                ?.options
                ?.first()
                ?.label,
        )
    }
    error("Never asked: $prompt")
}

internal fun SlicePlayer.lay(paper: String) {
    val before = state.committedInputs
    press(
        "the paper on the table",
        nodes().last { node ->
            node.labels().any { paper in it } &&
                node.action() != null
        },
    )
    photo("in-hand")
    press("lay it down", nodes().single { "Lay it down" in it.labels() && it.action() != null })
    advanceUntil("the quiet is over") { state.committedInputs > before }
    rest()
}

/** For the eye of whoever walks through the phase. No test stands on it. */
internal fun SlicePlayer.photo(
    name: String,
    phase: String = "hearing",
) {
    val view = root
    val picture =
        object : Picture() {
            override fun getWidth() = view.width

            override fun getHeight() = view.height

            override fun requiresHardwareAcceleration() = true

            override fun draw(canvas: Canvas) = view.draw(canvas)
        }
    val frame = Bitmap.createBitmap(picture, view.width, view.height, Bitmap.Config.ARGB_8888)
    val file = File("build/reports/$phase/$name.png").apply { parentFile?.mkdirs() }
    file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, BEST, it) }
    frame.recycle()
}
