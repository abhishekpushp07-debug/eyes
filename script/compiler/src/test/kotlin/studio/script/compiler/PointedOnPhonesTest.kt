package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Outcome
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Pointed
import studio.script.compiler.bind.PointedAt
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** A hand points at lines that stand on one of several phones, and at words that another sign makes another word. */
@Suppress("MagicNumber")
internal class PointedOnPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    private val source by lazy { rig.source(SCRIPT) }
    private val season by lazy { bindSeason(source, source.manifest.seasons.single(), false) }
    private val hand by lazy { PointedAt(source, season, 1) }
    private val items by lazy { assertNotNull(season.episodes.single().ast).items }

    private fun message(line: String) =
        items.filterIsInstance<Item.Message>().single { "${it.time} ${it.text}" == line }

    private fun answer(pointed: Pointed): Outcome<String> {
        val option =
            items
                .filterIsInstance<Item.Choice>()
                .single()
                .options
                .first()
        return hand.answer("", option.ref, pointed).map { it.new }
    }

    private fun written(pointed: Pointed): String =
        assertNotNull(answer(pointed).getOrNull())
            .substringAfter("targets = [")
            .substringBeforeLast(']')
            .trim('\'')

    @Test
    fun aConversationHasThePlainNameUnlessTwoPhonesCouldBeMeant() {
        assertEquals("message(kit, \"Where\")", written(Pointed.Line(message("09:01 Where to?").ref)))
        assertEquals("message(crew, \"Rain.\")", written(Pointed.Line(message("09:15 Rain.").ref)))
        assertEquals("message(crew, 09:15, \"Good.\")", written(Pointed.Line(message("09:15 Good.").ref)))
        val both = items.filterIsInstance<Item.Message>().filter { it.text == "Same here." }
        assertEquals(
            listOf("message(ash-crew, \"Same\")", "message(kit-crew, \"Same\")"),
            both.map { written(Pointed.Line(it.ref)) },
        )
    }

    @Test
    fun aVowelSignMakesAnotherWord() {
        val line = message("09:07 मेरे पिता घर पर हैं").ref
        val words = written(Pointed.Line(line, " पिता "))
        assertEquals("phrase(message(kit, \"मेरे\"), \"पिता\")", words)
        assertContains(
            assertIs<Outcome.Err>(answer(Pointed.Line(line, "पति"))).problems.first().message,
            "does not hold",
        )
    }

    private companion object {
        val SCRIPT =
            """
            # PHONE: Ash, from 09:00
            @ Kit
            09:01 Kit: Where to?
            09:07 Kit: मेरे पिता घर पर हैं
            @ GROUP · Crew
            09:15 Nana: Rain.
            09:15 Nana: Good.
            09:16 Kit: Same here.
            # PHONE: Kit, from 09:20
            @ GROUP · Crew
            09:16 ME: Same here.
            09:22 Nana: Good.
            ? What do you show?
            - [ok] The line => Nana: "That one."
            - [x] The door => Nana: "No."
            """
    }
}
