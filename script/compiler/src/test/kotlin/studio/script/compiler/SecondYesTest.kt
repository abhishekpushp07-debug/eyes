package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.script.compiler.bind.Said
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.ask
import studio.script.compiler.bind.storyMark
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.tables
import studio.script.model.story.withTables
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
    ): EpisodePack = old.first(first, second, ops)

    private fun EpisodePack.first(
        first: Target,
        second: Target,
        ops: List<Op> = this.ops,
    ): EpisodePack {
        val question = interactions.first()
        val options =
            question.options.zip(
                listOf(first, second),
            ) { option, target -> OptionDef(option.label, targets = listOf(target)) }
        val bound = with(question) { InteractionDef(present, tool, resolve, prompt, anchor, options) }
        return EpisodePack(header, ops, listOf(bound) + interactions.drop(1), direction = direction)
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

    private fun answered(answer: String): SecondYes = assertIs<Outcome.Ok<SecondYes>>(words("s1.e3.q1" to answer)).value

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
    fun aPinThatWasTheAnswerDoesNotHideASecondBinding() {
        val proof = old.first(Target.Pin(PinId("P01")), Target.Pin(PinId("P02")))
        val word = proof.ask("s1.e3.q1")
        val moved = again(crate, lamp)
        for (said in listOf(Said.OPEN, Said.NO, Said.LATER)) {
            val refused = SecondYes(listOf(word.copy(said = said))).apply(moved).problemsOrEmpty()
            assertContains(refused.single().message, "without a yes")
        }
        val bound = SecondYes(listOf(word.copy(said = Said.YES))).apply(moved).getOrNull()
        assertEquals(
            listOf(crate, Target.Pin(PinId("P01"))),
            bound
                ?.interactions
                ?.first()
                ?.options
                ?.first()
                ?.targets,
        )
    }

    @Test
    fun aRoomOrAFilmMoreDoesNotMakeAnotherStoryAndAnotherSeasonIsNotMeant() {
        val filmedAsWell = again(filmed, lamp).withTables(old.tables)
        assertEquals(old.storyMark(), filmedAsWell.storyMark())
        val next = with(old) { EpisodePack(header.copy(season = SeasonId("s2")), ops + Op.Hold(1), interactions) }
        assertEquals(next, answered("yes").apply(next).getOrNull())
    }

    @Test
    fun whatIsNoQuestionIsSaidAndABeatNeedsTheSameStoryToo() {
        val nowhere = old.ask("s1.e3.q99")
        assertEquals(emptyList(), nowhere.earlier)
        val refused = SecondYes(listOf(nowhere.copy(said = Said.YES))).apply(old).problemsOrEmpty()
        assertContains(refused.single().message, "is no question of this story")
        val beat = SecondYes(listOf(old.ask("s1.e3.b1").copy(said = Said.YES)))
        assertEquals(old, beat.apply(old).getOrNull())
        val longer = again(crate, lamp, old.ops + Op.Hold(1))
        assertContains(
            beat
                .apply(longer)
                .problemsOrEmpty()
                .single()
                .message,
            "a story that has changed",
        )
    }

    @Test
    fun withoutAYesNothingIsBoundASecondTime() {
        for (answer in listOf("", "no", "later")) {
            val refused = answered(answer).apply(again(filmed, lamp)).problemsOrEmpty()
            assertContains(refused.single().message, "s1.e3.q1 was bound a second time without a yes")
            assertEquals(old, answered(answer).apply(old).getOrNull())
        }
    }

    @Test
    fun aNoIsNotProposedAgainAndALaterIs() {
        assertFalse(answered("no").isOpen(old, "s1.e3.q1") || answered("yes").isOpen(old, "s1.e3.q1"))
        assertTrue(answered("later").isOpen(old, "s1.e3.q1") && answered("").isOpen(old, "s1.e3.q1"))
        assertTrue(answered("no").isOpen(old, "s1.e3.q2"))
        val longer = again(crate, lamp, old.ops + Op.Hold(1))
        assertTrue(answered("no").isOpen(longer, "s1.e3.q1"))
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
        val twice = assertIs<Outcome.Ok<SecondYes>>(words("s1.e3.q1" to "no", "s1.e3.q1" to "yes")).value
        assertTrue(twice.apply(again(filmed, lamp)).getOrNull() != null)
        assertEquals(1, words("s1.e3.q1" to "perhaps").problemsOrEmpty().size)
        val none = assertIs<Outcome.Ok<SecondYes>>(SecondYes.read(Files.createTempDirectory("none"))).value
        assertEquals(old, none.apply(old).getOrNull())
    }
}
