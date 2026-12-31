package studio.engine.edit

import kotlinx.collections.immutable.persistentListOf
import studio.engine.CheckedVm
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Edit
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class WordingTest {
    private val night = StoryInstant(30_002_380)
    private val ann = Contact(ContactId("ann"), "Ann", listOf("Annie"))
    private val ben = Contact(ContactId("ben"), "Ben", kind = ContactKind.ME)
    private val wall =
        ThreadDef(ThreadId("wall"), "Wall", ThreadKind.APP, "Wall", AppId("wall"), listOf(ann.id, ben.id))
    private val cast = Cast(listOf(ann, ben), listOf(wall))

    private fun at(pc: Int) = StoryLine(SeasonId("s"), 1, pc)

    /** Line, minute after 23.40 and what stands there. The operation has the number of the line. */
    private fun said(
        seq: Int,
        text: String,
        from: Contact = ann,
    ) = Line(at(seq), Item.Bubble(seq, night + seq.toLong(), from.id, Body.Text(text)))

    private fun system(
        seq: Int,
        kind: String,
        vararg fields: Pair<String, String>,
    ) = Line(at(seq), Item.Pill(seq, night + seq.toLong(), SysEvent(kind, mapOf(*fields))))

    private val evening =
        listOf(
            said(1, "Home by nine"),
            said(2, "Which door?", ben),
            system(3, "msg.edited", "text" to "Home by ten"),
            system(4, "msg.edited", "text" to "Home all night"),
            system(5, "msg.deleted"),
        )
    private val rows = listOf(Edit(at(3), at(1)), Edit(at(4), at(1)), Edit(at(5), at(1)))

    private fun wordings(
        lines: List<Line>,
        edits: List<Edit> = emptyList(),
    ) = Wordings(lines, edits, cast)

    @Test
    fun atEveryMomentAMessageSaysWhatWasRevealedByThen() {
        val first = Wording("Home by nine", null, persistentListOf())
        val second = Wording("Home by ten", night + 3, persistentListOf("Home by nine"))
        val third = Wording("Home all night", night + 4, persistentListOf("Home by nine", "Home by ten"))
        val gone = Wording(null, night + 5, persistentListOf("Home by nine", "Home by ten", "Home all night"))
        val expected = listOf(first, first, second, third, gone)
        val all = wordings(evening, rows)
        for ((index, wording) in expected.withIndex()) {
            val moment = index + 1
            val then = wordings(evening.take(moment), rows)
            assertEquals(wording, then.now(1), "now, after line $moment")
            assertEquals(wording, all.asOf(1, moment), "later, asked for line $moment")
            assertEquals((3..moment).toSet(), then.spent, "lines inside the message after line $moment")
        }
        assertEquals(listOf(night + 3, night + 4, night + 5), all.minutes(1))
        assertEquals(Wording("Which door?", null, persistentListOf()), all.now(2))
        assertNull(all.asOf(2, 1), "nobody had asked yet")
        assertNull(all.now(3), "a system line is not a message")
    }

    @Test
    fun aKeptMessageHoldsTheWordsOfTheMomentItWasKept() {
        val after = wordings(evening, rows)
        assertEquals("Home by ten", after.asOf(1, 3)?.text)
        assertNull(after.now(1)?.text)
    }

    @Test
    fun aMessageIsKeptByALineThatGaveItItsWordsAndNeverByItsDeletion() {
        assertEquals(listOf(1, 3, 4), wordings(evening, rows).sources(1))
        assertEquals(listOf(2), wordings(evening, rows).sources(2))
    }

    @Test
    fun whatWasTakenDownStaysDownAndItsLateWordsAreNotShownAnywhere() {
        val late = evening + system(6, "msg.edited", "text" to "Forget it")
        val after = wordings(late, rows + Edit(at(6), at(1)))
        assertEquals(wordings(evening, rows).now(1), after.now(1))
        assertTrue(6 in after.spent)
    }

    @Test
    fun anUnboundEditChangesTheLastStandingMessageOfThePersonItNames() {
        val lines =
            listOf(
                said(1, "One"),
                said(2, "Two"),
                said(3, "Mine", ben),
                system(4, "msg.edited", "who" to " Annie ", "text" to "Two and a half"),
                system(5, "msg.deleted"),
                system(6, "msg.edited", "who" to "ann", "text" to "One and a half"),
                said(7, "Three"),
            )
        val after = wordings(lines, listOf(Edit(at(5), at(2))))
        assertEquals(listOf("One and a half", null, "Mine", "Three"), listOf(1, 2, 3, 7).map { after.now(it)?.text })
        assertEquals(setOf(4, 5, 6), after.spent)
    }

    @Test
    fun theLastMessageIsMeantEmptyWordsChangeNothingAndADeletionMayHaveWords() {
        val lines =
            listOf(
                said(1, "One"),
                said(2, "Two"),
                system(3, "msg.edited", "who" to "Ann", "text" to "Three"),
                system(4, "msg.edited", "text" to " "),
                system(5, "msg.deleted", "text" to "This message was deleted"),
            )
        val after = wordings(lines, listOf(Edit(at(4), at(1)), Edit(at(5), at(2))))
        assertEquals(listOf("One", "Three"), listOf(1, 2).map { after.asOf(it, 4)?.text })
        assertEquals(listOf("One", null), listOf(1, 2).map { after.now(it)?.text })
        assertEquals(setOf(3, 5), after.spent)
    }

    @Test
    fun newWordsWithoutARowPassAPictureBy() {
        val photo = Line(at(2), Item.Bubble(2, night + 2, ann.id, Body.Media("photo")))
        val after = wordings(listOf(said(1, "One"), photo, system(3, "msg.edited", "who" to "Ann", "text" to "Two")))
        assertEquals("Two", after.now(1)?.text)
        assertEquals(setOf(3), after.spent)
        val meant = wordings(listOf(photo, system(3, "msg.edited", "text" to "Two")), listOf(Edit(at(3), at(2))))
        assertEquals(persistentListOf(), meant.now(2)?.before, "words cannot take the place of a picture")
    }

    /** The phone says that it was changed and not when. The minute of an earlier change would be a lie. */
    @Test
    fun aChangeWithoutAMinuteHasNone() {
        val later = Line(at(4), Item.Pill(4, null, SysEvent("msg.edited", mapOf("text" to "Home all night"))))
        val after = wordings(evening.take(3) + later, rows)
        assertEquals("Home all night" to null, after.now(1)?.run { text to changedAt })
        assertEquals(listOf(night + 3), after.minutes(1))
    }

    @Test
    fun aChangeThatFindsNoMessageStaysAnOrdinaryLine() {
        val lines =
            listOf(
                system(1, "msg.edited", "who" to "Ann", "text" to "Too early"),
                said(2, "One"),
                system(3, "msg.edited", "who" to "Ben", "text" to "He wrote nothing"),
                system(4, "msg.edited", "who" to "Somebody", "text" to "Unknown"),
                system(5, "msg.edited", "who" to "Ann"),
                system(6, "msg.deleted", "who" to "Ann"),
                system(7, "msg.edited", "who" to "Ann", "text" to "From a road he did not take"),
            )
        val after = wordings(lines, listOf(Edit(at(7), at(40))))
        assertTrue(after.spent.isEmpty())
        assertEquals(Wording("One", null, persistentListOf()), after.now(2))
    }

    @Test
    fun aLineFromBeforeTheEpisodeAndThePlayersOwnReplyCanBeChanged() {
        val reply = said(1, "On my way", ben).copy(op = null)
        val lines =
            listOf(
                said(-2, "Old plan"),
                reply,
                system(2, "msg.edited", "text" to "New plan"),
                system(3, "msg.edited", "who" to "Ben", "text" to "Staying in"),
            )
        val after = wordings(lines, listOf(Edit(at(2), at(-2))))
        assertEquals(listOf("New plan", "Staying in"), listOf(-2, 1).map { after.now(it)?.text })
    }

    @Test
    fun anEpisodeThatIsPlayedGivesTheMinuteOfTheChange() {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(wall.id)),
                Op.Say(ann.id, Body.Text("Home by nine"), night),
                Op.Sys(SysEvent("msg.edited", mapOf("text" to "Home by ten")), night + 12),
                Op.Lock("Night", true),
            )
        val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
        val title =
            TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        val pack = EpisodePack(PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2027, 1, 16), ""), ops)
        val emits = CheckedVm.run(pack, World.start(title, pack)).emits
        val lines = emits.filterIsInstance<Emit.ItemAdded>().map { Line(it.pc?.let(::at), it.item) }
        val post = wordings(lines, listOf(Edit(at(2), at(1)))).now(lines.first().item.seq)
        assertEquals(Wording("Home by ten", night + 12, persistentListOf("Home by nine")), post)
    }
}
