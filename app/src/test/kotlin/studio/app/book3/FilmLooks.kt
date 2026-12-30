@file:Suppress("MagicNumber") // Memory of a phone, and what a colour is made of.

package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.core.view.allViews
import studio.app.ActivityFrames
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.labels
import studio.app.select
import studio.testkit.Fixtures
import kotlin.math.abs

/** Whatever goes wrong is told together with what the phone showed. */
internal fun ActivityFrames.filmEvening(
    bytes: Long = 4_000_000_000,
    play: SlicePlayer.() -> Unit,
) {
    phoneWithDecoder(bytes)
    SlicePlayer(this).use { player ->
        runCatching {
            player.open("Four Cameras")
            player.play()
        }.onFailure { throw AssertionError("${it.message}. ${player.shown()}", it) }
    }
}

private fun SlicePlayer.shown(): String {
    val now = (host.state.value as? RootState.InTitle)?.session?.state?.value
    val page = nodes().flatMap { it.labels() }.distinct()
    return "Route ${now?.viewState?.route}, question ${now?.interaction?.prompt}, on the page: $page"
}

private fun SlicePlayer.open(name: String) {
    wait("the library") { host.startup.value != null && nodes().any { SemanticsActions.OnClick in it.config } }
    select("library", name)
    tap("play", "Play")
    wait("the title") { host.state.value is RootState.InTitle && host.title.value != null }
}

/** Every wait of this test has an end that is counted in frames. */
internal fun SlicePlayer.wait(
    what: String,
    done: () -> Boolean,
) {
    repeat(FRAMES) {
        if (done()) return
        settle(1)
        Thread.sleep(1)
    }
    error("$what never came")
}

internal fun SlicePlayer.all(words: String): List<SemanticsNode> =
    nodes().filter { node -> node.labels().any { it.startsWith(words) } }

internal fun SlicePlayer.shows(words: String) = all(words).isNotEmpty()

internal fun SlicePlayer.named(words: String): SemanticsNode {
    wait(words) { shows(words) }
    return all(words).first()
}

/** Robolectric draws no film, so the window that a phone would make is handed over by hand. */
internal fun SlicePlayer.window() {
    val view = root.allViews.filterIsInstance<TextureView>().single()
    checkNotNull(view.surfaceTextureListener).onSurfaceTextureAvailable(SurfaceTexture(0), view.width, view.height)
}

/** This file stands there. A drawn screen weighs megabytes: a few looks are enough, and all of it is given back. */
internal fun SlicePlayer.picture(
    file: String,
    place: () -> Rect,
) {
    val path = Fixtures.repoRoot().resolve("titles/_fixtures/p54/assets/img/e1/$file.webp")
    val wanted = BitmapFactory.decodeFile("$path").stamp()
    val away =
        (0 until LOOKS).map {
            settle(FEW)
            val seen = draw(place()).stamp()
            seen.awayFrom(wanted).also { seen.recycle() }.also { if (it < NEAR) return wanted.recycle() }
        }
    error("$file is not what stands there, but this far away: $away")
}

internal fun SlicePlayer.draw(place: Rect): Bitmap {
    val screen =
        object : Picture() {
            override fun getWidth() = root.width

            override fun getHeight() = root.height

            override fun requiresHardwareAcceleration() = true

            override fun draw(canvas: Canvas) = root.draw(canvas)
        }
    val drawn = Bitmap.createBitmap(screen, root.width, root.height, Bitmap.Config.ARGB_8888)
    val (left, top, wide, high) = listOf(place.left, place.top, place.width, place.height).map(Float::toInt)
    return Bitmap.createBitmap(drawn, left, top, wide, high).also { drawn.recycle() }
}

/** As small as a stamp a word on it does not count. Other pictures of this title are 19 away. */
private fun Bitmap.stamp() = Bitmap.createScaledBitmap(this, STAMP, STAMP, true).also { recycle() }

/** How far a colour is off, on average. */
internal fun Bitmap.awayFrom(other: Bitmap): Double =
    (0 until width * height)
        .map { getPixel(it % width, it / width) to other.getPixel(it % width, it / width) }
        .flatMap { (here, there) -> COLOURS.map { abs((here shr it and BYTE) - (there shr it and BYTE)) } }
        .average()

internal const val STILLS: String = "This phone shows pictures in place of the film"
private const val STAMP = 12
private const val NEAR = 8.0
private const val LOOKS = 12
private const val FEW = 10
private const val FRAMES = 1_500
private const val BYTE = 255
private val COLOURS = listOf(16, 8, 0)
