package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.LostWhy
import studio.panel.PanelLine
import studio.script.model.Words
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class LostMeShotsTest {
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)
    private val words = Words.of("en")

    /** What lies below: a chat that waits for a tap, and then a chat, a call, a photograph and a lock screen after it. */
    private val grounds =
        listOf(
            null,
            null,
            listOf(Color(0xFF24665A), Color(0xFF0E1518)),
            listOf(Color(0xFFEADFC8), Color(0xFF7A8CA0), Color(0xFF332211), Color(0xFFF4F4F0)),
            listOf(Color(0xFF1A2340), Color(0xFF05070C)),
        )

    private fun state(tapped: Boolean) = LostMeState({ at }, { _, _ -> }) { _, _ -> }.apply { if (tapped) tap() }

    @Test
    fun overEveryKindOfScreen() {
        Shot.matrix("lost-me", scales = listOf(1f, 1.5f), devices = listOf(ShotConfig(1800, 640))) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                Row {
                    grounds.forEachIndexed { index, colors ->
                        Box(Modifier.width(360.dp).fillMaxHeight()) {
                            val ink = if (colors == null) Studio.colors.onSurfaceHigh else Color.White
                            phone(colors, ink)
                            LostMe(state(tapped = index % 2 == 1))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun phone(
        ground: List<Color>?,
        ink: Color,
    ) {
        val d = Studio.dimens
        Column(Modifier.fillMaxSize()) {
            for (band in ground ?: listOf(
                Studio.colors.surface0,
            )) {
                Box(Modifier.fillMaxWidth().weight(1f).background(band))
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = d.space8, vertical = d.space4)) {
                Text("21:14", Modifier.weight(1f), Studio.type.meta, ink)
                Text("72%", style = Studio.type.meta, color = ink)
            }
            if (ground != null) return@Column
            Column(Modifier.weight(1f).padding(d.space8), Arrangement.spacedBy(d.space8, Alignment.Bottom)) {
                for (line in listOf("The last message but one", "The last message")) {
                    val bubble = Modifier.background(Studio.colors.bubbleIn, Studio.shapes.bubble)
                    Text(line, bubble.padding(d.space12), color = Studio.colors.onBubbleIn)
                }
            }
        }
    }

    @Test
    fun oneButtonWithItsStateAndNothingBelowComposesAgain() {
        val state = state(tapped = false)
        var composed = 0
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalStudioLexicon provides words) {
                        Box(Modifier.fillMaxSize()) {
                            below { composed++ }
                            LostMe(state)
                        }
                    }
                }
            }
            val before = view.nodes { frames.advance(FRAME) }.filter(SemanticsNode::isButton).single()
            assertEquals(listOf(P57Words.LOST_NAME, P57Words.LOST_READY).map(words::text), before.says())
            assertEquals(48f to 48f, before.boundsInRoot.width to before.boundsInRoot.height)
            val settled = composed
            assertEquals(true, before.config[SemanticsActions.OnClick].action?.invoke())

            val after = view.nodes { repeat(20) { frames.advance(FRAME) } }.filter(SemanticsNode::isButton)
            val ring = after.single { SemanticsProperties.StateDescription in it.config }
            assertEquals(listOf(P57Words.LOST_NAME, P57Words.LOST_NOTED).map(words::text), ring.says())
            val reasons = LostWhy.entries.map { words.text(PanelKeys.of(it)) }
            assertEquals(reasons, ring.config[SemanticsActions.CustomActions].map { it.label })
            assertEquals(reasons.size + 2, after.size, "the ring, four reasons and the way back")
            assertEquals(emptyList(), after.filter { it.boundsInRoot.height < 48f || it.boundsInRoot.width < 48f })
            assertEquals(settled, composed, "the phone below has composed again")
        }
    }

    /** "Noted" is a promise. On a full disk he is told what is true and what he can do. */
    @Test
    fun onAFullDiskNothingSaysNoted() {
        val state = state(tapped = true)
        var kept by mutableStateOf(false)
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides words,
                    ) { LostMe(state, lost = true, kept = kept) }
                }
            }

            fun heads(): Pair<List<Boolean>, String> {
                val nodes = view.nodes { repeat(20) { frames.advance(FRAME) } }
                val said = nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
                val ring = nodes.single { SemanticsProperties.StateDescription in it.config }
                val heads = listOf(P57Words.LOST_FULL, P57Words.LOST_ASK).map { words.text(it) in said }
                return heads to ring.config[SemanticsProperties.StateDescription]
            }
            assertEquals(listOf(true, false) to words.text(P57Words.LOST_READY), heads())
            kept = true
            assertEquals(listOf(false, true) to words.text(P57Words.LOST_NOTED), heads())
        }
    }

    /** The phone is turned or closed within the six seconds: the tap was the whole report. */
    @Test
    fun aRingThatGoesAwayStillWritesWhatWasSaid() {
        val written = mutableListOf<PanelLine>()
        val state = LostMeState({ at }, { _, _ -> }) { line, _ -> written.add(line) }
        var there by mutableStateOf(true)
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent { StudioTheme { if (there) LostMe(state) } }
            view.nodes { frames.advance(FRAME) }
            state.tap()
            view.nodes { frames.advance(FRAME) }
            assertEquals(emptyList(), written)
            there = false
            view.nodes { repeat(2) { frames.advance(FRAME) } }
            assertEquals(listOf(at), written)
        }
    }

    @Composable
    private fun below(composed: () -> Unit) {
        SideEffect(composed)
        phone(null, Color.White)
    }

    private fun SemanticsNode.says() =
        config[SemanticsProperties.ContentDescription] + config[SemanticsProperties.StateDescription]

    private companion object {
        const val FRAME = 16L
    }
}
