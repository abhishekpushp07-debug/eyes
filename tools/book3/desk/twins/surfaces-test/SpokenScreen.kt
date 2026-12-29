@file:OptIn(ExperimentalTestApi::class)

package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Awake
import studio.ui.testkit.ShotConfig

/** The helper of the same name in :surfaces, on a screen that needs no activity. One dp is one pixel here as there. */
internal fun spokenScreen(
    content: @Composable () -> Unit,
    play: SpokenScreen.() -> Unit,
) {
    val device = ShotConfig.PhoneTall
    runSkikoComposeUiTest(Size(device.widthDp.toFloat(), device.heightDp.toFloat()), Density(1f)) {
        mainClock.autoAdvance = false
        val awake = Awake()
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides awake) {
                StudioTheme(dark = false, reduceMotion = true, content = content)
            }
        }
        SpokenScreen(this).play()
    }
}

internal class SpokenScreen(private val screen: ComposeUiTest) {
    fun advance(duration: Long) {
        Snapshot.sendApplyNotifications()
        screen.mainClock.advanceTimeBy(duration)
        screen.waitForIdle()
    }

    fun nodes(): List<SemanticsNode> {
        advance(SETTLE * 2)
        return initialNodes()
    }

    fun initialNodes(): List<SemanticsNode> {
        val root = screen.onRoot().fetchSemanticsNode().root as RootForTest
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    /** Only here: real fingers, for the tests in play/. */
    fun fingers(move: TouchInjectionScope.() -> Unit) {
        screen.onRoot().performTouchInput(move)
        advance(SETTLE)
    }

    /** Only here: what the player sees at this moment, for films. */
    fun picture(name: String) {
        val file = java.io.File("../build/desk/shots/films/$name.png").apply { parentFile.mkdirs() }
        javax.imageio.ImageIO.write(screen.onRoot().captureToImage().toAwtImage(), "png", file)
    }

    fun pick(label: String) {
        val options = nodes().filter { it.clickable }
        checkNotNull(options.singleOrNull { it.label == label }) {
            "Expected a single button '$label', found ${options.map { it.label }}"
        }.activate()
    }

    fun custom(label: String) {
        val actions = nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        check(actions.single { it.label == label }.action())
    }

    fun sign() {
        check(nodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick)?.action }.single()())
        advance(SIGN)
    }

    private companion object {
        const val SETTLE = 48L
        const val SIGN = 700L
    }
}

internal val SemanticsNode.description: String
    get() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

internal val SemanticsNode.label: String
    get() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

internal val SemanticsNode.clickable: Boolean
    get() = config.getOrNull(SemanticsActions.OnClick)?.action != null

internal fun SemanticsNode.activate() {
    check(config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
}
