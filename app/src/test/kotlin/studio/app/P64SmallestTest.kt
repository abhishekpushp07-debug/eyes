package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.call
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The smallest phone with the largest letters. In a call everything he can press stands whole on the glass. */
@Suppress("MagicNumber") // Counts from nothing on.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = InterruptionApp::class, qualifiers = "w360dp-h568dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class P64SmallestTest {
    @get:Rule val frames = ActivityFrames()
    private var letters = 0f
    private val cut = mutableSetOf<String>()
    private var seen = 0

    @Before
    fun largestLetters() {
        letters = RuntimeEnvironment.getFontScale()
        RuntimeEnvironment.setFontScale(LARGEST)
    }

    @After
    fun lettersAsBefore() = RuntimeEnvironment.setFontScale(letters)

    @Test
    fun withTheFinger() = whole(P64Road(P64Road.LATE, P64Road.LIN, P64Road.PICK_UP, wrongFirst = true), finger = true)

    @Test
    fun withAMessage() = whole(P64Road(P64Road.NEVER, P64Road.PLEASE, P64Road.I_HAVE_IT), finger = true)

    @Test
    fun withoutAClock() =
        whole(P64Road(P64Road.LATE, P64Road.PLEASE, P64Road.LET_IT_RING), TimePolicy.Untimed, finger = true)

    /** No sound, no touch, no motion: whoever plays like that misses nothing that he needs. */
    @Test
    fun withoutSoundTouchAndMotionByNamesAlone() =
        whole(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.PICK_UP, wrongFirst = true)) {
            boot(TitleId("p64"))
            val settings = host.graph.settings
            host.scope.launch {
                settings.update { it.copy(soundEnabled = false, haptics = false, reduceMotion = true) }
            }
            advanceUntil("silence") { settings.state.value.reduceMotion && host.preferences.value.reduceMotion }
        }

    private fun whole(
        road: P64Road,
        policy: TimePolicy = TimePolicy.Standard,
        finger: Boolean = false,
        before: SlicePlayer.() -> Unit = {},
    ) {
        lateinit var phone: SlicePlayer
        SlicePlayer(frames, finger) { _, _ -> phone.looks() }.use { player ->
            phone = player
            player.before()
            P64Walk(player, road, policy, inCall = {
                settle(A_MOMENT)
                looks()
            }).walk()
        }
        assertTrue(seen > MANY, "Nobody looked: $seen")
        assertEquals(emptySet(), cut)
    }

    private fun SlicePlayer.looks() {
        if (host.state.value !is RootState.InTitle || state.call is CallState.Idle) return
        for (node in nodes().filter { it.config.getOrNull(SemanticsActions.OnClick) != null }) {
            seen++
            val glass = node.boundsInWindow
            val there =
                node.rolls() ||
                    (glass.width >= node.size.width.dec() && glass.height >= node.size.height.dec())
            if (!there || node.shortened()) cut += "${node.labels().first()} in ${state.call.javaClass.simpleName}"
        }
    }

    /** What lies in a list can be moved into sight. */
    private fun SemanticsNode.rolls() =
        generateSequence(parent) { it.parent }.any {
            SemanticsProperties.VerticalScrollAxisRange in it.config ||
                SemanticsProperties.HorizontalScrollAxisRange in it.config
        }

    private fun SemanticsNode.shortened(): Boolean {
        val laid = mutableListOf<TextLayoutResult>()
        val asked = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(laid)
        return asked == true &&
            laid.any { text ->
                val low = text.size.height < text.multiParagraph.height.toInt()
                low || (0 until text.lineCount).any(text::isLineEllipsized)
            }
    }

    private companion object {
        const val LARGEST = 2f
        const val A_MOMENT = 60
        const val MANY = 30
    }
}
