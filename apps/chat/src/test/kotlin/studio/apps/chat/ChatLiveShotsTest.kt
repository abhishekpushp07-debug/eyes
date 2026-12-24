package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.DraftGhost
import studio.apps.chat.composer.DraftPhase
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.SendFlight
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.draftKeyboard
import studio.apps.chat.composer.replyChips
import studio.apps.chat.composer.sendFly
import studio.apps.chat.composer.studioComposerStyle
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Text
import studio.ui.phone.shell.GhostKeys
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/** Static director frames with the real installed palette, type, header, rows, controls and keyboard. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ChatLiveShotsTest {
    @Test
    fun compareBothTallPalettesAndSmallLargeTypeStates() {
        val tall = ShotConfig.PhoneTall
        val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        val states = LiveScene.entries
        val count = render(tall, states) + render(tall.copy(dark = true), states) + render(small, states.take(4))
        assertEquals(24, count)
    }

    private fun render(
        viewport: ShotConfig,
        states: List<LiveScene>,
    ): Int {
        val screens = LiveScenes(viewport.dark, viewport.widthDp)
        for (scene in states) {
            Shot.capture("live-${scene.name.lowercase()}", viewport) {
                StudioTheme(dark = viewport.dark, reduceMotion = true) { screens.show(scene) }
            }
        }
        return states.size
    }

    @Test
    fun composerStates() {
        val text = "I think we can still make it if we leave early in the morning."
        val cases =
            listOf(
                ComposerState.Idle,
                ComposerState.Composing(text, 10),
                ComposerState.Composing(text, 60),
                ComposerState.Ready("See you at noon."),
                ComposerState.Ready("I have the map.\nBring water.\nPack a lunch.\nWear boots.\nSee you at noon."),
            )
        for (dark in listOf(false, true)) {
            val viewport = ShotConfig.PhoneTall.copy(dark = dark)
            cases.forEachIndexed { index, field ->
                controlShot("field-$index", viewport) {
                    composer(rememberUpdatedState(field), sampleWords, studioComposerStyle(), ComposerActions({}, true))
                }
            }
        }
    }

    @Test
    fun replyCountsWithDisabledAndLongChoices() {
        val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        val long =
            "I can call as soon as I arrive at the station. If you are still at work, I will wait " +
                "at the small bookshop next to the stairs. We can walk to the café from there and plan the rest of the afternoon over lunch."
        val choices = listOf("Yes, I can.", "Let me call you.", "Tomorrow instead?", long)
        for (size in 2..4) {
            val options = choices.take(size).mapIndexed { index, label -> ReplyOption(label, label, index != 0) }
            val title = "Choose a reply, $size options"
            val disabled = "Already said"
            controlShot("choices-$size", small) {
                replyChips(options.toPersistentList(), studioComposerStyle(), title, disabled) {}
            }
        }
    }

    @Test
    fun draftReversesAndEmpties() {
        val draft = DraftGhost("Are you sure", 90, 180) { it }
        val clear = "Message deleted"
        for (time in listOf(360L, 1080L, 1440L, 1620L)) {
            val frame = draft.sample(time)
            controlShot("draft-$time", ShotConfig.PhoneTall) {
                val style = studioComposerStyle()
                val keys =
                    GhostKeys(
                        "Space",
                        style.input,
                        GhostKeys.Highlight(style.accent, style.onAccent),
                        style.text.color,
                        true,
                    )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (frame.phase == DraftPhase.EMPTY) Pill(clear)
                    composer(rememberUpdatedState(frame.composer), sampleWords, style, ComposerActions({}, true))
                    draftKeyboard(keys, rememberUpdatedState(frame))
                }
            }
        }
    }

    @Test
    fun flightAnchors() {
        val small = ShotConfig.PhoneSmall
        val screens = LiveScenes(false, small.widthDp)
        val source = Rect(6f, 586f, 300f, 634f)
        val target = Rect(204f, 528f, 348f, 574f)
        val flight = SendFlight(1, "See you at noon.", 0, 220)
        for (time in listOf(0L, 70L, 140L, 220L)) {
            Shot.capture("live-flight-$time", small) {
                StudioTheme(dark = false, reduceMotion = true) {
                    Box {
                        val progress = flight.fraction(time)
                        screens.show(
                            LiveScene.COMPOSING,
                            control = {
                                val field = rememberUpdatedState<ComposerState>(ComposerState.Idle)
                                val actions = ComposerActions({}, true, travelling = { progress < 1f })
                                composer(field, sampleWords, studioComposerStyle(), actions)
                            },
                            passage = { screens.history(LiveScene.COMPOSING, 56.dp * progress) },
                        )
                        Box(
                            Modifier
                                .offset(204.dp, 528.dp)
                                .size(144.dp, 46.dp)
                                .sendFly(flight, source, target) { time }
                                .background(Studio.colors.bubbleOut, Studio.shapes.bubble)
                                .padding(Studio.dimens.space8),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(flight.text, style = Studio.type.body, color = Studio.colors.onBubbleOut)
                        }
                    }
                }
            }
        }
    }

    private fun controlShot(
        name: String,
        viewport: ShotConfig,
        content: @Composable () -> Unit,
    ) {
        val screens = LiveScenes(viewport.dark, viewport.widthDp)
        Shot.capture("live-$name", viewport) {
            StudioTheme(dark = viewport.dark, reduceMotion = true) { screens.show(LiveScene.READY, content) }
        }
    }
}
