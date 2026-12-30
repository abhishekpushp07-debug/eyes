package studio.script.cli.round

import studio.panel.PanelLanguage
import studio.panel.round.RoundStory
import studio.script.compiler.text.Glossary
import studio.script.compiler.text.SecondReader
import studio.script.compiler.text.TwinLine
import studio.script.compiler.text.TwinRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val TRANSLATOR = "aa"
private const val SECOND = "bb"
private const val THROUGH = 2

@Suppress("MagicNumber") // Episodes and lines, counted.
class RoundLanguagesTest {
    private val door = TwinLine("e1.door", "The door is open.", "दरवाज़ा खुला है।", "e1.story:4")
    private val clock = TwinLine("e1.clock", "It stopped at 23:48.", "वह 23:48 पर रुकी।", "e1.story:9")
    private val key = TwinLine("e2.key", "Who has the key?", "चाबी किसके पास है?", "e2.story:3")
    private val later = TwinLine("e3.lamp", "The lamp is out.", "", "e3.story:1")
    private val whole = listOf(1 to door, 1 to clock, THROUGH to key, THROUGH.inc() to later)

    private fun hindi(
        lines: List<Pair<Int, TwinLine>>,
        through: Int = THROUGH,
        reader: SecondReader = SecondReader(TRANSLATOR, emptyList()),
    ) = RoundLanguage.of(
        LanguageTable(PanelLanguage.HINDI, lines, Glossary(), reader),
        RoundStory("mini", 1, through),
    )

    @Test
    fun oneMissingLineLeavesTheLanguageOutWithThatLine() {
        val hindi = hindi(whole.map { (episode, line) -> episode to if (line == key) key.copy(target = " ") else line })
        assertFalse(hindi.whole)
        assertEquals(listOf("e2.key" to TwinRule.MISSING), hindi.gaps.map { it.line.key to it.rule })
        assertTrue("e2.story:3" in "${hindi.gaps.single()}", "where it stands")
        assertEquals(listOf(3, 2), listOf(hindi.lines, hindi.withWords))
    }

    @Test
    fun aGapAfterTheLastEpisodeOfTheRoundDoesNot() {
        val hindi = hindi(whole)
        assertTrue(hindi.whole, "${hindi.gaps}")
        assertEquals(listOf(3, 3), listOf(hindi.lines, hindi.withWords))
        assertEquals(listOf(later), hindi(whole, THROUGH.inc()).gaps.map { it.line })
    }

    @Test
    fun aLineThatIsNoTranslationLeavesItOutAsWell() {
        val copied = hindi(listOf(1 to door.copy(target = door.source)))
        assertFalse(copied.whole, "he would read another language in the middle of his own")
        val otherTime = hindi(listOf(1 to clock.copy(target = "वह 23:58 पर रुकी।")))
        assertEquals(listOf(TwinRule.NUMBER), otherTime.gaps.map { it.rule })
        assertFalse(hindi(listOf(THROUGH.inc() to door)).whole, "no line at all is not a whole language")
    }

    @Test
    fun whatASecondPersonHasReadIsCounted() {
        val yes = listOf(door to SECOND, clock to TRANSLATOR, key to SECOND)
        val reader =
            SecondReader(TRANSLATOR, yes.map { (line, mark) -> assertNotNull(SecondReader.read(line, mark)) })
        assertEquals(2, hindi(whole, reader = reader).read, "whoever translated a line is no second reader of it")
        val changed =
            whole.map { (episode, line) ->
                episode to
                    if (line == key) key.copy(target = "चाबी कहाँ है?") else line
            }
        assertEquals(1, hindi(changed, reader = reader).read)
    }

    @Test
    fun whereNothingIsSaidThereIsNothingToTranslate() {
        val silent = TwinLine("e1.pause", " ", "", "e1.story:5")
        assertEquals(listOf(3, 3), hindi(whole + (1 to silent)).let { listOf(it.lines, it.withWords) })
    }

    @Test
    fun aYesToNoWordsIsNone() {
        val open = key.copy(target = "")
        val reader = SecondReader(TRANSLATOR, listOf(assertNotNull(SecondReader.read(open, SECOND))))
        assertEquals(0, hindi(listOf(THROUGH to open), reader = reader).read)
    }

    @Test
    fun theLanguageOfTheStoryIsKnownByItsTag() {
        val tags = listOf("hi-Latn", "hi-Latn-IN", "hi", "hi-IN", "en", "en-GB", "fr")
        val spoken = tags.map(::languageOf)
        val (hinglish, hindi, english) = PanelLanguage.entries
        assertEquals(listOf(hinglish, hinglish, hindi, hindi, english, english, english), spoken)
    }
}
