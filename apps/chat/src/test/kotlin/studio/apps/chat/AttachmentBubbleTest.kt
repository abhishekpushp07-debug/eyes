package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.timeline.readTick
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whatever is sent is a whole message: its minute, the ticks and colour of its sender, and the menu under a finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class AttachmentBubbleTest {
    private val fixture = MediaSessionFixture(voice = true)
    private val stamp = StoryInstant(fixture.pack.header.date, StoryClock(MORNING))
    private val menu = fixture.words.text(LexKeys.LIVE_MENU_INFO)
    private val pack = passage()

    @Test
    fun everyKindShowsItsMinuteAndOwnOnesTheirColourAndTicks() {
        for (dark in listOf(false, true)) {
            show(dark) { view ->
                repeat(KINDS) { view.timelineText((stamp + it.toLong()).clock.format()) }
                val colors = if (dark) ColorTokens.Dark else ColorTokens.Light
                val bubble = view.timelineText(NAME)
                assertTrue((stamp + KINDS.dec().toLong()).clock.format() in bubble.words())
                val right = bubble.boundsInRoot.right.toInt()
                val bottom = bubble.boundsInRoot.bottom.toInt()
                val frame = view.captureChat()
                assertEquals(colors.bubbleOut.toArgb(), frame.getPixel(right - CORNER, bottom - CORNER))
                val blue = colors.readTick(colors.bubbleOut)
                val found =
                    (bottom - CORNER until bottom).any { y ->
                        (right - CORNER until right).any { x -> Color(frame.getPixel(x, y)).near(blue) }
                    }
                assertTrue(found, "No ticks, dark $dark")
                frame.recycle()
            }
        }
    }

    @Test
    fun aRestingFingerOpensTheMenuAlsoOnAControl() {
        show { view ->
            for (control in listOf("Play", "Seek", "PLACEHOLDER", "Back gate", NAME)) {
                val target = view.chatNodes().first { control in it.words() && !it.boundsInRoot.isEmpty }
                val finger = TimelineFinger(view, target.boundsInRoot.center)
                assertFalse(menu in view.chatTexts(), control)
                view.settleChat(HOLD)
                assertTrue(menu in view.chatTexts(), "Nothing opened over $control")
                finger.lift()
                view.settleChat(HOLD)
                assertTrue(menu in view.chatTexts(), "Letting go of $control closed the menu")
                assertFalse(view.chatNodes().any { it.chatLabel() == "Pause" })
                val leave = view.chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
                assertTrue(leave())
                view.settleChat(HOLD)
            }
        }
    }

    private fun show(
        dark: Boolean = false,
        inspect: (ComposeView) -> Unit,
    ) = fixture.playing(pack).use { time ->
        val owner = time.director
        owner.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(NOW)
        val notice =
            owner.state.value.director.notices
                .last()
        owner.intent(Intent.Unlock(notice))
        owner.intent(Intent.Focus(fixture.context))
        time.advanceUntilIdle()
        owner.intent(Intent.Play(Input.Send))
        time.advanceUntilIdle()
        TimelinePassage(fixture, time, pack).mount(ChatViewport(WIDTH, HEIGHT), dark, reduced = true) { view, _ ->
            view.settleChat(HOLD)
            inspect(view)
        }
    }

    private fun SemanticsNode.words() =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + chatLabel()

    /** A tick is thinner than two pixels, so its edge mixes with the bubble. */
    private fun Color.near(other: Color): Boolean =
        listOf(red - other.red, green - other.green, blue - other.blue).all { abs(it) < MIXED }

    private fun passage(): EpisodePack {
        val contacts = fixture.cast.contacts
        val sender = contacts.single { it.kind == ContactKind.PERSON }.id
        val player = contacts.single { it.kind == ContactKind.ME }.id
        val sent =
            listOf(
                sender to Body.Media("voice", seconds = SECONDS, transcript = "Spoken words"),
                sender to Body.Media("photo", count = PAIR),
                sender to Body.Media("location.pin", caption = "Back gate"),
                player to Body.Forward("$NAME, 3 messages"),
                sender to Body.Text("Seen."),
                player to Body.Text("Thank you."),
            )
        val says = sent.mapIndexed { index, (from, body) -> Op.Say(from, body, stamp + index.toLong()) }
        val images = List(PAIR) { AssetRef("page$it", "image", true, "4:3", op = PAIR) }
        val clip = AssetRef("clip", "voice", false, hash = fixture.title.assets["clip"], op = VOICE)
        val ops = listOf(Op.Enter(fixture.context)) + says + Op.Lock("Done", true)
        return EpisodePack(fixture.pack.header, ops).withAssets(false, listOf(clip) + images).withHashes()
    }

    private companion object {
        const val NAME = "Kit"
        const val MORNING = 540
        const val KINDS = 4
        const val SECONDS = 60
        const val NOW = 0L
        const val WIDTH = 412
        const val HEIGHT = 1400
        const val VOICE = 1
        const val PAIR = 2
        const val HOLD = 48
        const val CORNER = 36
        const val MIXED = 0.2f
    }
}
