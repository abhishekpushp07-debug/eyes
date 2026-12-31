package studio.surfaces.compare

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.script.model.story.PaperTable
import studio.surfaces.ToolSession
import studio.surfaces.comparisonFixture
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CompareFormsTest {
    @Test
    fun theTableDrawsEveryFormOfTheScriptAndNoOther() =
        assertEquals(setOf("overlay", "pick") + PaperTable.FORMS, compareForms.keys)

    @Test
    fun aFormThatNobodyDrawsIsAnsweredOnTheCard() =
        assertTrue(CARD in asked("unheard of") { session, card -> ComparePlugin(session, card) })

    /** The question asks about a paper that the player does not have, or one that lacks what this form shows. */
    @Test
    fun aPaperFormWithoutItsPapersIsAnsweredOnTheCard() =
        PaperTable.FORMS.forEach { form ->
            assertTrue(form, CARD in asked(form) { session, card -> ComparePlugin(session, card) })
        }
}

/** What the screen says when a comparison is asked in this [form]. */
internal fun asked(
    form: String,
    plugin: (TitleSession, SurfacePlugin) -> SurfacePlugin,
): List<String> =
    ToolSession { comparisonFixture(it, null, form) }.use { phone ->
        val drawn = plugin(phone.session, Card)
        val request = SurfaceRequest(drawn.kind, checkNotNull(phone.state.interaction))
        lateinit var said: List<String>
        spokenScreen({ drawn.Surface(request, Nobody) }) { said = nodes().map { it.label } }
        said
    }

/** Says that it has been called. One that throws only stops the screen, and the test would look at the last good one. */
internal object Card : SurfacePlugin {
    override val kind = "compare"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) = BasicText(CARD)
}

private object Nobody : SurfaceHost<Target> {
    override fun submit(target: Target): Unit = error("Nobody answered")

    override fun choose(optionIndex: Int): Unit = error("Nobody chose")

    override fun dismiss(): Unit = error("Nobody left")
}

private const val CARD = "The card"
