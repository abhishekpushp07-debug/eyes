package studio.engine.query

import studio.engine.HandOverStory
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.query.Ledgers.Knows
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.LedgerTable
import studio.script.model.story.Told
import kotlin.test.Test
import kotlin.test.assertEquals

// The numbers are items and ops of the small stories written beside them.
@Suppress("MagicNumber")
internal class LedgersTest {
    private val hour = FactId("hour")

    @Suppress("LongParameterList")
    private fun told(
        to: ContactId,
        at: Int,
        wording: String = "nine",
        option: Int? = null,
        given: String? = null,
        watch: String? = null,
    ) = Told(hour, to, wording, at, option, given?.let(::flags), PLAYER, ONA_CHAT, watch)

    private fun WatchStory.knows(
        table: LedgerTable,
        who: ContactId,
    ): List<List<Int>> = (0..world.seq).map { through -> ledger(table, through).known(who).map { it.seq } }

    @Test
    fun nobodyKnowsBeforeTheMessageIsOnTheScreen() {
        val lines = listOf(inThread(ONA_CHAT), say(ONA, "One"), say(ONA, "Two"), say(ONA, "Three"))
        val table = LedgerTable(listOf(told(ONA, at = 2), told(TOVE, at = BEFORE_EPISODE)))
        val story = WatchStory(emptyList(), lines)
        assertEquals(listOf(emptyList(), emptyList(), listOf(2), listOf(2)), story.knows(table, ONA))
        assertEquals(List(4) { listOf(0) }, story.knows(table, TOVE), "from an earlier episode")
        assertEquals(List(4) { emptyList() }, story.knows(table, RASK))
        assertEquals(Knows(hour, "nine", 2, PLAYER, ONA_CHAT, null), story.ledger(table).known(ONA).single())
    }

    @Test
    fun onlyTheWordingThatWasChosenIsKnownAndOnlyFromThenOn() {
        val ask = question("EARLY" to listOf(say(PLAYER, "At nine")), "LATE" to listOf(say(PLAYER, "At ten")))
        val ops = listOf(inThread(ONA_CHAT), say(ONA, "When?"), Op.Ask(0), say(ONA, "Good"))
        val table = LedgerTable(listOf(told(ONA, 2, "nine", option = 0), told(ONA, 2, "ten", option = 1)))
        val open = WatchStory(emptyList(), ops, listOf(ask))
        assertEquals(emptyList(), open.ledger(table).known(ONA))
        val late = open.play(Input.Choose(0, 1))
        assertEquals(listOf("ten" to 2), late.ledger(table).known(ONA).map { it.wording to it.seq })
        assertEquals(emptyList(), late.ledger(table, through = 1).known(ONA))
        assertEquals(late.ledger(table).known(ONA), late.replayed().ledger(table).known(ONA), "after a restore")
        assertEquals(listOf("At ten"), late.ledger(table).versions(hour).map { it.words })
        assertEquals(emptyList(), late.ledger(table, through = 1).versions(hour))
    }

    /** First the wrong one, and then the one that told it: it counts from the second answer on, not from the first. */
    @Test
    fun twoAnswersToOneQuestionHaveTwoMinutes() {
        val nine = OptionDef("Nine", "At nine", ChoiceResult.WRONG, outcome = listOf(say(PLAYER, "At nine")))
        val ten = OptionDef("Ten", "At ten", ChoiceResult.RIGHT, outcome = listOf(say(PLAYER, "At ten")))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "When?", null, listOf(nine, ten))
        val table = LedgerTable(listOf(told(ONA, 2, "nine", option = 0), told(ONA, 2, "ten", option = 1)))
        val ops = listOf(inThread(ONA_CHAT), say(ONA, "When?"), Op.Ask(0), say(ONA, "Good"))
        val story = WatchStory(emptyList(), ops, listOf(ask)).play(Input.Choose(0, 0), Input.Choose(0, 1))
        assertEquals(listOf("nine" to 2, "ten" to 3), story.ledger(table).known(ONA).map { it.wording to it.seq })
        assertEquals(listOf("nine"), story.ledger(table, through = 2).known(ONA).map { it.wording })
    }

    /** Which way he sends it leaves no row behind. It counts from the next one on. */
    @Test
    fun anAnswerWithoutARowCountsFromTheNextOneOn() {
        val ask = question("HERE" to emptyList(), "THERE" to emptyList(), present = Presentation.TOOL, tool = "channel")
        val ops = listOf(inThread(ONA_CHAT), say(ONA, "When?"), Op.Ask(0), say(ONA, "Good"), say(ONA, "Bye"))
        val table = LedgerTable(listOf(told(ONA, 2, "nine", option = 0), told(ONA, 2, "ten", option = 1)))
        val story = WatchStory(emptyList(), ops, listOf(ask)).play(Input.Choose(0, 0))
        assertEquals(listOf("nine" to 2), story.ledger(table).known(ONA).map { it.wording to it.seq })
        assertEquals(emptyList(), story.ledger(table, through = 1).known(ONA))
    }

    @Test
    fun whatWasReadThroughAWindowStaysKnownWhenTheWindowIsShut() {
        val cut = question("CUT" to emptyList(), "KEEP" to emptyList())
        val ops =
            listOf(inThread(ONA_CHAT), say(PLAYER, "Before"), Op.Ask(0), say(PLAYER, "After"), say(ONA, "Yes"))
        val table =
            LedgerTable(
                listOf(told(RASK, 1, "a", given = "-CUT", watch = "lamp"), told(RASK, 3, "b", given = "-CUT")),
            )
        val shut =
            WatchStory(emptyList(), ops, listOf(cut)).play(Input.Send, Input.Choose(0, 0), Input.Send)
        assertEquals(listOf("a" to "lamp"), shut.ledger(table).known(RASK).map { it.wording to it.watch })
        val open =
            WatchStory(emptyList(), ops, listOf(cut)).play(Input.Send, Input.Choose(0, 1), Input.Send)
        assertEquals(listOf("a", "b"), open.ledger(table).known(RASK).map { it.wording })
    }

    @Test
    fun myOwnVersionsComeOnceEachInTheOrderInWhichISentThem() {
        val ops =
            listOf(
                inThread(TOVE_CHAT),
                say(PLAYER, "Ten"),
                inThread(ONA_CHAT),
                say(PLAYER, "Nine"),
                say(ONA, "Nine it is"),
            )
        val rows =
            listOf(told(ONA, 3, "nine"), told(RASK, 3, "nine", watch = "lamp"), told(RASK, 4, "nine").copy(by = ONA)) +
                told(TOVE, 1, "ten").copy(on = TOVE_CHAT)
        val story = WatchStory(emptyList(), ops).play(Input.Send, Input.Send)
        val versions = story.ledger(LedgerTable(rows)).versions(hour)
        assertEquals(listOf(TOVE_CHAT to "Ten", ONA_CHAT to "Nine"), versions.map { it.on to it.words })
        assertEquals(emptyList(), story.ledger(LedgerTable(rows)).versions(FactId("other")))
    }

    /** The hour went to two people and the place to a third. The message to Ona carried both. */
    @Test
    fun besideAMessageStandsWhatElseIWroteAboutTheSameThing() {
        val ops =
            listOf(inThread(TOVE_CHAT), say(PLAYER, "Ten"), inThread(ONA_CHAT), say(PLAYER, "Nine, by the pump")) +
                listOf(say(ONA, "Nine it is"), inThread(CLUB), say(PLAYER, "By the pump"))
        val place = FactId("place")
        val rows =
            listOf(
                told(TOVE, 1, "ten").copy(on = TOVE_CHAT),
                told(ONA, 3, "nine"),
                told(RASK, 4, "nine").copy(by = ONA),
            ) +
                listOf(told(ONA, 3, "pump").copy(fact = place), told(RASK, 6, "pump").copy(fact = place, on = CLUB))
        val story = WatchStory(emptyList(), ops).play(Input.Send)

        fun beside(message: Int) = story.ledger(LedgerTable(rows)).others(message).map { it.words }
        assertEquals(emptyList(), beside(1), "the second is not sent yet")
        story.play(Input.Send, Input.Send)
        assertEquals(listOf("Nine, by the pump"), beside(1))
        assertEquals(listOf("Ten", "By the pump"), beside(2))
        assertEquals(emptyList(), beside(3), "hers, though it is about the same hour")
        assertEquals(listOf("Nine, by the pump"), beside(4))
    }

    /** He told Tove as Ash. On the second phone he is somebody else, and nothing there is about his own words. */
    @Test
    fun whatHeSentFromAnotherPhoneIsNotBesideThisMessage() {
        val turn = HandOverStory().run { listOf(handOver(KIT, null), handOver(ASH, null)) }
        val ops =
            listOf(inThread(TOVE_CHAT), say(PLAYER, "Ten"), turn.first()) +
                listOf(inThread(ONA_CHAT), say(PLAYER, "Nine"), turn.last())
        val rows = listOf(told(TOVE, 1, "ten").copy(on = TOVE_CHAT), told(ONA, 4, "nine"))
        val story = WatchStory(emptyList(), ops, elsewhere = listOf(ONA_CHAT)).play(Input.Send, Input.Send)

        fun mine(through: Int) = story.ledger(LedgerTable(rows), through).versions(hour).map { it.words }
        assertEquals(listOf(listOf("Ten"), emptyList(), listOf("Nine"), listOf("Ten")), (1..4).map(::mine))
        assertEquals(emptyList(), story.ledger(LedgerTable(rows)).others(1))
    }

    /** The hour and the place went to both of them. The other message is still one message. */
    @Test
    fun whoeverHeardTwoThingsFromMeStandsThereOnce() {
        val ops =
            listOf(
                inThread(TOVE_CHAT),
                say(PLAYER, "Ten, at home"),
                inThread(ONA_CHAT),
                say(PLAYER, "Nine, by the pump"),
            )
        val hour = listOf(told(TOVE, 1, "ten").copy(on = TOVE_CHAT), told(ONA, 3, "nine"))
        val place = hour.map { it.copy(fact = FactId("place")) }
        val story = WatchStory(emptyList(), ops).play(Input.Send, Input.Send)
        val beside = story.ledger(LedgerTable(hour + place)).others(1)
        assertEquals(listOf("Nine, by the pump"), beside.map { it.words })
    }
}
