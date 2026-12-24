package studio.surfaces

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.kernel.Registry
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class MountedCardTest : SurfaceHost<String> {
    private val sent = mutableListOf<Int>()

    override fun choose(optionIndex: Int) {
        sent.add(optionIndex)
    }

    override fun dismiss(): Unit = error("Only the host may dismiss after a receipt")

    override fun submit(target: String): Unit = error("A sheet cannot submit a target")

    private val prompt =
        InteractionView(
            index = QUESTION,
            present = Presentation.CARD,
            tool = null,
            prompt = "Find · Which route?",
            options =
                persistentListOf(
                    OptionView(ORIGINAL, "First", true),
                    OptionView(OTHER, "Second", false),
                ),
            anchor = null,
            patienceLeft = null,
            dismissible = false,
            hints = NONE,
            actTargets = persistentSetOf(),
        )

    @Test
    fun registeredCardSendsOnlyEnabledPositionsAndRetainsTheKeywordSnapshot() {
        val keywords = mutableSetOf("Find")
        val registry = assertNotNull(Registry.build<String, CardRenderer> { installCard(keywords) }.getOrNull())
        keywords.clear()
        val renderer = assertNotNull(registry["card"])
        val card = assertNotNull(renderer.mount(prompt, this))
        assertEquals("Find", card.prompt.label)
        assertEquals("Which route?", card.prompt.text)
        assertEquals(listOf("First", "Second"), card.rows.map { it.text })
        assertEquals(listOf(false, true), card.rows.map { it.enabled })
        card.choose(NONE)
        card.choose(OTHER)
        card.choose(SECOND)
        assertEquals(listOf(SECOND), sent)
    }

    @Test
    fun hiddenProofOptionsCannotBeRecoveredFromASurface() {
        val hidden = prompt.copy(present = Presentation.PROOF, options = persistentListOf())
        assertNull(MountedCard.bind(hidden, this, emptySet()))
        assertEquals(emptyList(), sent)
    }

    private companion object {
        const val QUESTION = 3
        const val ORIGINAL = 6
        const val OTHER = 9
        const val NONE = 0
        const val SECOND = 1
    }
}
