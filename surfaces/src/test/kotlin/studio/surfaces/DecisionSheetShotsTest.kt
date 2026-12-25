package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.script.model.LexKeys
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DecisionSheetShotsTest {
    @Test
    fun conversationOnTallAndLargeTypeSmallPhones() {
        val compact = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        for (dark in listOf(false, true)) {
            for (config in listOf(ShotConfig.PhoneTall, compact)) {
                renderDecisionShot("choices-conversation", dark, config = config, background = { Conversation() })
            }
        }
    }

    @Test
    fun chipCountsLongPromptAndSceneInBothThemes() {
        for (dark in listOf(false, true)) {
            for (count in MIN_ROWS..MAX_ROWS) {
                renderDecisionShot("choices-$count", dark, count)
            }
            renderDecisionShot("choices-long", dark, prompt = LONG_PROMPT)
            renderDecisionShot("choices-retry", dark, tried = DECISION_SHOT_FIRST)
            renderDecisionShot("choices-scene", dark, scene = true)
        }
    }

    /** The part of a small phone that a question over a scene has, with large text. */
    @Test
    fun aLongQuestionLeavesTheFirstAnswerInSight() {
        val card = decision("Search · " + "Which of these places was it? ".repeat(LONG_LINES))
        spokenScreen({
            val large = Density(LocalDensity.current.density, ShotConfig.LARGE_FONT)
            CompositionLocalProvider(LocalDensity provides large) {
                // The outermost box always fills the screen. The one inside keeps its size.
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.size(SHEET_WIDTH.dp, SHEET_HEIGHT.dp)) {
                        OverlayHost(BottomSheet("Options", required = true, content = card), {}) {}
                    }
                }
            }
        }) {
            // What is scrolled out of sight has no height here.
            val heights =
                nodes().associate { node ->
                    val words = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    words.joinToString { it.text } to node.boundsInRoot.height
                }
            assertTrue(heights.getValue(choices.first()) >= LINE, "$heights")
        }
    }
}

private val choices = listOf("Station entrance", "Museum steps", "Clock tower", "River crossing")
private const val MIN_ROWS = 2
private const val LONG_LINES = 12
private const val SHEET_WIDTH = 360
private const val SHEET_HEIGHT = 384
private const val LINE = 24f
private const val MAX_ROWS = 4
private const val DECISION_SHOT_FIRST = 1
private const val DEFAULT_ROWS = 3
private const val LONG_PROMPT =
    "Search · Which location would let you see the station entrance and the river crossing without " +
        "leaving the public footpath on the east side of the building?"

private object NoSelection : SurfaceHost<Target> {
    override fun choose(optionIndex: Int): Nothing = error("No automatic choice")

    override fun submit(target: Target): Nothing = error("No target on a card")

    override fun dismiss(): Nothing = error("The host dismisses after acceptance")
}

@Suppress("LongParameterList")
internal fun renderDecisionShot(
    name: String,
    dark: Boolean,
    count: Int = DEFAULT_ROWS,
    tried: Int = 0,
    prompt: String = "Search · Where was the photograph taken?",
    scene: Boolean = false,
    config: ShotConfig = ShotConfig.PhoneTall,
    background: @Composable () -> Unit = {},
) {
    val render = decision(prompt, count, tried, scene)
    Shot.capture(name, config.copy(dark = dark)) {
        StudioTheme(dark = dark, reduceMotion = true) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                if (scene) {
                    render()
                } else {
                    OverlayHost(
                        BottomSheet(Studio.lexicon.text(LexKeys.DECISION_TITLE), required = true, content = render),
                        {},
                        content = background,
                    )
                }
            }
        }
    }
}

private fun decision(
    prompt: String,
    count: Int = DEFAULT_ROWS,
    tried: Int = 0,
    scene: Boolean = false,
): @Composable () -> Unit {
    val options = choices.take(count).mapIndexed { index, label -> OptionView(index, label, index < tried) }
    val view =
        InteractionView(
            index = DECISION_SHOT_FIRST,
            present = Presentation.CARD,
            tool = null,
            prompt = prompt,
            options = options.toPersistentList(),
            anchor = null,
            patienceLeft = null,
            dismissible = false,
            hints = NO_HINTS,
            actTargets = persistentSetOf(),
        )
    val plugin = cardSurface(setOf("Search"), hint = { error("No automatic hint") })
    val request = SurfaceRequest(plugin.kind, view, if (scene) SurfaceStyle.Full else SurfaceStyle.Sheet)
    return { plugin.Surface(request, NoSelection) }
}

@Composable
private fun Conversation() {
    val margin = Studio.dimens.space16
    Column {
        Text(
            SAMPLE_NAME,
            Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(margin),
            style = Studio.type.header,
        )
        Text(
            SAMPLE_MESSAGE,
            Modifier
                .padding(
                    margin,
                ).background(Studio.colors.bubbleIn, Studio.shapes.card)
                .padding(Studio.dimens.space12),
            color = Studio.colors.onBubbleIn,
        )
    }
}

private const val NO_HINTS = 0
private const val SAMPLE_NAME = "Station desk"
private const val SAMPLE_MESSAGE = "I was on the footpath."
