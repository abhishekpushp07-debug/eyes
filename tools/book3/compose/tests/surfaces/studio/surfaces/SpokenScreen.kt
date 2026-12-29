package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Desk
import studio.ui.testkit.ShotConfig

/** The calls of the Android helper of the same name, on a [Desk]. */
internal fun spokenScreen(content: @Composable () -> Unit, play: SpokenScreen.() -> Unit) {
    Desk(ShotConfig.PhoneTall, density = 1f).use { desk ->
        desk.show { StudioTheme(dark = false, reduceMotion = true, content = content) }
        SpokenScreen(desk).play()
    }
}

internal class SpokenScreen(private val desk: Desk) {
    fun advance(duration: Long) = desk.advance(duration)

    fun nodes(): List<SemanticsNode> {
        desk.advance(SETTLE)
        return desk.nodes()
    }

    fun initialNodes(): List<SemanticsNode> = desk.nodes()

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
        check(nodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick)?.action }.single().invoke())
        advance(SIGN)
    }

    private companion object {
        const val SETTLE = 96L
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
