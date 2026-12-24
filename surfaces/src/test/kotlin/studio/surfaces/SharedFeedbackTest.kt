package studio.surfaces

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.plugin.SurfaceRequest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SharedFeedbackTest {
    @Test
    fun offRegionMissesReachTheSameQuestionBarAndResolveOneRealHotspot() {
        val miss = "Look at the other parts of the image."
        ToolSession({ comparisonFixture(it, miss) }).use { phone ->
            val frame = phone.state
            check(frame.toolMissLine == miss)
            check(frame.copy(director = frame.director.copy(locked = true)).toolMissLine == null)
            val prompt = checkNotNull(frame.interaction)
            val host = SpokenTarget()
            val controls = SearchFeedback(phone.session).choices
            val plugin =
                ComparePlugin(phone.session, host, controls) {
                    remember(it) { ImageBitmap(WIDTH, HEIGHT) }
                }
            val request = SurfaceRequest(plugin.kind, prompt)
            val lex = Lexicons.defaults
            val show = lex.text(LexKeys.DECISION_SHOW_OPTIONS)
            spokenScreen({ plugin.Surface(request, host) }) {
                repeat(DEFAULT_LIMIT) {
                    check(controls.options(frame).isEmpty())
                    check(nodes().none { it.label == show })
                    custom(lex.text(LexKeys.COMPARE_ELSEWHERE))
                    pick(lex.text(LexKeys.DECISION_CONFIRM))
                    phone.settle()
                    check(host.sent.isEmpty() && phone.state.committedInputs == frame.committedInputs)
                }
                check(nodes().single { it.label == show }.clickable)
            }
            check(controls.statistics(frame) == mapOf(prompt.index to DEFAULT_LIMIT))
            val option = controls.options(frame).first()
            val expected =
                phone.choice.options[option.index]
                    .targets
                    .single() as Target.Hotspot
            var accepted = false
            phone.play(Input.Submit(prompt.index, expected)) {
                check(controls.confirm(frame, option) { accepted = it })
            }
            check(accepted && controls.options(frame).isEmpty())
            check(controls.statistics(frame).isEmpty())
            check(controls.statistics(phone.state) == mapOf(prompt.index to DEFAULT_LIMIT))
            check(!controls.confirm(frame, option) { error("Retired prompt replayed") })
        }
    }

    private companion object {
        const val DEFAULT_LIMIT = 3
        const val WIDTH = 120
        const val HEIGHT = 90
    }
}
