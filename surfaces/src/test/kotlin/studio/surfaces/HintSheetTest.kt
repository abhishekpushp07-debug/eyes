package studio.surfaces

import androidx.compose.runtime.collectAsState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.surfaces.card.HintSheet
import studio.ui.phone.plugin.SurfaceRequest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HintSheetTest {
    private val ask = Lexicons.defaults.text(LexKeys.HINT_LINK)

    @Test
    fun twoTapsRevealOnlyOneHintEachOnTheInstalledSheet() {
        afterRetries(listOf(FIRST, SECOND)) { phone ->
            check(nodes().none { it.label == FIRST || it.label == SECOND })
            val link = nodes().single { it.label == ask && it.clickable }
            phone.play(Input.Hint(QUESTION)) {
                link.activate()
                link.activate()
            }
            check(nodes().any { it.label == FIRST } && nodes().none { it.label == SECOND })
            phone.play(Input.Hint(QUESTION)) { pick(ask) }
            check(nodes().any { it.label == SECOND })
            check(nodes().none { it.label == ask || it.label == FIRST })
            check(phone.state.interaction?.hints == TWO)
        }
    }

    @Test
    fun noLinkWhenTheAuthorProvidedNoHints() {
        afterRetries(emptyList()) { phone ->
            check(nodes().any { it.label == PROMPT })
            check(nodes().none { it.label == ask })
            check(phone.state.interaction?.hints == QUESTION)
        }
    }

    @Test
    fun rejectionUnlocksTheSameHintWithoutDisclosingAnything() {
        val sheet = HintSheet(TWO)
        sheet.request {}
        sheet.request { error("Duplicate request") }
        check(!sheet.canRequest)
        sheet.rejected()
        check(sheet.canRequest && sheet.text == null && sheet.remaining == TWO)
    }

    private fun afterRetries(
        hints: List<String>,
        verify: SpokenScreen.(ToolSession) -> Unit,
    ) {
        ToolSession { fixture(it, hints) }.use { phone ->
            repeat(TWO) { phone.play(Input.Choose(QUESTION, it)) }
            val plugin = sessionCard(phone.session, emptySet())
            val host = SpokenTarget()
            spokenScreen({
                val visible =
                    phone.session.state
                        .collectAsState()
                        .value.interaction
                if (visible != null) plugin.Surface(SurfaceRequest(plugin.kind, visible), host)
            }) { verify(phone) }
            phone.verify()
        }
    }

    private fun fixture(
        pack: EpisodePack,
        hints: List<String>,
    ): EpisodePack {
        val rows =
            listOf(
                OptionDef("Left", result = ChoiceResult.WRONG),
                OptionDef("Middle", result = ChoiceResult.WRONG),
                OptionDef("Right"),
            )
        val ask = InteractionDef(Presentation.CARD, null, Resolution.RETRY, PROMPT, null, rows)
        val fields = JsonObject(mapOf("hints" to JsonArray(hints.map { JsonPrimitive(it) })))
        return EpisodePack(
            pack.header,
            listOf(Op.Ask(QUESTION), Op.Lock("End", true)),
            listOf(ask),
            direction = mapOf("choice.$QUESTION" to fields),
        )
    }

    private companion object {
        const val FIRST = "Look at the label"
        const val SECOND = "Check the date"
        const val QUESTION = 0
        const val TWO = 2
        const val PROMPT = "Which door?"
    }
}
