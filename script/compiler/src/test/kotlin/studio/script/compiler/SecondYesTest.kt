package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.ask
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Hold of the changed story, places of the sample.
internal class SecondYesTest {
    private val old = MediaSample.pack()
    private val crate = Target.Hotspot(AssetId("room"), "crate")
    private val lamp = Target.Hotspot(AssetId("room"), "lamp")
    private val filmed = Target.Hotspot(AssetId("call"), "crate")

    /** The first question bound again: each option has the one answer given here. */
    private fun again(
        first: Target,
        second: Target,
        ops: List<Op> = old.ops,
    ): EpisodePack {
        val question = old.interactions.first()
        val options =
            question.options.zip(
                listOf(first, second),
            ) { option, target -> OptionDef(option.label, targets = listOf(target)) }
        val bound = with(question) { InteractionDef(present, tool, resolve, prompt, anchor, options) }
        return with(old) { EpisodePack(header, ops, listOf(bound) + interactions.drop(1), direction = direction) }
    }

    /** What the tool wrote, with the writer's hand in it, read back from the file. */
    private fun words(vararg said: Pair<String, String>): Outcome<SecondYes> {
        val title = Files.createTempDirectory("second")
        try {
            val file = Files.createDirectories(title.resolve("book")).resolve("second-look.toml")
            Files.writeString(
                file,
                said.joinToString("\n") { (item, answer) ->
                    old
                        .ask(
                            item,
                        ).toToml()
                        .replace(
                            "answer = \"\"",
                            "answer = \"$answer\"",
                        ).replace("why = \"\"", "why = \"It is \\\"seen\\\"\"")
                },
            )
            return SecondYes.read(title)
        } finally {
            title.toFile().deleteRecursively()
        }
    }

    private fun answered(answer: String): SecondYes = assertIs<Outcome.Ok<SecondYes>>(words("e3.q1" to answer)).value

    @Test
    fun aYesBindsAndKeepsTheEarlierAnswerBesideTheNewOne() {
        val bound = answered("yes").apply(again(filmed, lamp)).getOrNull()
        assertEquals(
            listOf(listOf(filmed, crate), listOf(lamp)),
            bound
                ?.interactions
                ?.first()
                ?.options
                ?.map { it.targets },
        )
        assertEquals(old.interactions.drop(1), bound?.interactions?.drop(1))
    }

    @Test
    fun withoutAYesNothingIsBoundASecondTime() {
        for (answer in listOf("", "no", "later")) {
            val refused = answered(answer).apply(again(filmed, lamp)).problemsOrEmpty()
            assertContains(refused.single().message, "e3.q1 was bound a second time without a yes")
            assertEquals(old, answered(answer).apply(old).getOrNull())
        }
    }

    @Test
    fun aNoIsNotProposedAgainAndALaterIs() {
        assertFalse(answered("no").isOpen(old, "e3.q1") || answered("yes").isOpen(old, "e3.q1"))
        assertTrue(answered("later").isOpen(old, "e3.q1") && answered("").isOpen(old, "e3.q1"))
        assertTrue(answered("no").isOpen(old, "e3.q2"))
        val longer = again(crate, lamp, old.ops + Op.Hold(1))
        assertTrue(answered("no").isOpen(longer, "e3.q1"))
    }

    @Test
    fun aYesDoesNotReachAStoryThatChangedOrAnAnswerThatSwappedSides() {
        val longer = again(filmed, lamp, old.ops + Op.Hold(1))
        assertContains(
            answered("yes")
                .apply(longer)
                .problemsOrEmpty()
                .single()
                .message,
            "a story that has changed",
        )
        val swapped = answered("yes").apply(again(lamp, crate)).problemsOrEmpty().single()
        assertContains(swapped.message, "right where an earlier answer was wrong")
    }

    @Test
    fun theLastWordCountsAndAnUnreadableOneIsNamedWithItsLine() {
        val twice = assertIs<Outcome.Ok<SecondYes>>(words("e3.q1" to "no", "e3.q1" to "yes")).value
        assertTrue(twice.apply(again(filmed, lamp)).getOrNull() != null)
        assertEquals(1, words("e3.q1" to "perhaps").problemsOrEmpty().size)
        val none = assertIs<Outcome.Ok<SecondYes>>(SecondYes.read(Files.createTempDirectory("none"))).value
        assertEquals(old, none.apply(old).getOrNull())
    }
}
