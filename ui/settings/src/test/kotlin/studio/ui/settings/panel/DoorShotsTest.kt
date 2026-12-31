package studio.ui.settings.panel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.seal.Invitation
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class DoorShotsTest {
    private val code = Invitation.create(7, ByteArray(Invitation.RANDOM_BYTES) { it.toByte() }).shown
    private val slip = code.dropLast(1) + if (code.last() == '0') '1' else '0'

    private fun door(
        text: String = "",
        promise: Boolean = false,
        admit: suspend () -> Boolean = { false },
    ) = DoorState { _, _ -> admit() }.apply {
        write(text)
        this.promise = promise
    }

    private fun DoorState.tried() = apply { runBlocking { knock() } }

    @Composable
    private fun row(
        width: Int,
        vararg doors: Pair<String, DoorState>,
    ) = Row {
        for ((tag, door) in doors) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of(tag)) {
                Box(Modifier.width(width.dp).fillMaxHeight()) {
                    DoorScreen(
                        "Title",
                        door,
                        P57Words.DOOR_KEY.takeIf {
                            tag ==
                                "hi"
                        },
                    ) {}
                }
            }
        }
    }

    @Test
    fun aLetterInThreeLanguages() {
        Shot.matrix("door", scales = listOf(1f, 1.5f), devices = listOf(ShotConfig(1080, 1600))) {
            row(360, "hi-Latn" to door(), "hi" to door(), "en" to door())
        }
    }

    @Test
    fun everyStepToTheOpenDoor() {
        val steps =
            arrayOf(
                door(code.dropLast(3)).tried(),
                door(slip),
                door(code, promise = true).tried(),
                door(code).tried(),
                door(code, promise = true) {
                    awaitCancellation()
                }.also { CoroutineScope(Dispatchers.Unconfined).launch { it.knock() } },
                door(code, promise = true) { true }.tried(),
            )
        assertEquals(listOf(DoorStep.SHUT, DoorStep.OPENING, DoorStep.OPEN), steps.map { it.step }.distinct())
        Shot.matrix("door-steps", scales = listOf(1f), devices = listOf(ShotConfig(6 * 412, 915))) {
            row(412, *steps.map { "en" to it }.toTypedArray())
        }
    }

    @Test
    fun aScreenReaderHearsGroups() {
        val words = Words.of("en")
        val door = door(code)
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides words,
                    ) { DoorScreen("Title", door) {} }
                }
            }
            val stops = view.nodes(height = 1200) { frames.advance(32) }
            val letter = (listOf(P57Words.DOOR_HEAD) + PanelKeys.doorLetter).map(words::text)
            assertEquals(listOf("Title") + letter, stops.single { SemanticsProperties.Heading in it.config }.texts())
            val field = stops.single { SemanticsActions.SetText in it.config }
            assertEquals(listOf(words.text(P57Words.CODE_NAME)), field.config[SemanticsProperties.ContentDescription])
            val said = stops.flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertEquals("${words.text(P57Words.CODE_WHOLE)} ${code.replace("-", ", ")}", said.last())
            val yeses = stops.filter { SemanticsProperties.ToggleableState in it.config }
            assertEquals(listOf(ToggleableState.Off, ToggleableState.Off), yeses.map(::state))
            assertEquals(emptyList(), stops.filter { it.isButton && it.boundsInRoot.height < 48f })
            assertEquals(
                true,
                yeses
                    .first()
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke(),
            )
            val after =
                view.nodes(height = 1200) { frames.advance(32) }.filter {
                    SemanticsProperties.ToggleableState in
                        it.config
                }
            assertEquals(listOf(ToggleableState.On, ToggleableState.Off), after.map(::state))
        }
    }

    private fun state(node: SemanticsNode) = node.config[SemanticsProperties.ToggleableState]
}
