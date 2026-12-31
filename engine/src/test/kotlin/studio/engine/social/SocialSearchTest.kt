package studio.engine.social

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.search.MessageMatch
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the feed still says is found, and what the player kept. What is gone is found nowhere and counted nowhere. */
@Suppress("MagicNumber")
internal class SocialSearchTest {
    private val table =
        SocialTable(
            post = listOf(Post("home", pc(0))),
            story = listOf(Story("sleeve", pc(2), minutes = 60)),
            reel =
                listOf(
                    Reel("rain", pc(4), AssetId("rain"), AssetId("poster"), "No sound, water runs down a window"),
                ),
            comment = listOf(Comment(pc(1), "home"), Comment(pc(3), "sleeve")),
        )
    private val lines =
        listOf(
            line(1, day(1, 20), "Home by nine #lantern"),
            line(2, day(1, 20, 5), "Take the gate", bo),
            line(3, day(1, 20, 10), "Look at the gate"),
            line(4, day(1, 20, 15), "Which gate?", bo),
            line(5, day(1, 20, 20), "No comment"),
            change(6, day(1, 20, 30), Edit.EDITED, Edit.WORDS to "Home by ten"),
            change(7, day(1, 20, 40), Edit.DELETED),
        )
    private val edits = listOf(Edit(pc(5), pc(0)), Edit(pc(6), pc(1)))
    private val cast = villageTitle.cast

    private fun change(
        seq: Int,
        at: StoryInstant,
        kind: String,
        vararg fields: Pair<String, String>,
    ) = FeedLine(PlayerPin(pond, seq, 1), pc(seq - 1), Item.Pill(seq, at, SysEvent(kind, mapOf(*fields))))

    private fun search(
        upTo: Int,
        minute: StoryInstant = day(1, 20, 45),
        vararg kept: Int,
    ): Social.Search {
        val pins = kept.mapTo(mutableSetOf()) { PlayerPin(pond, it, 1) }
        val seen = lines.take(upTo).worded(edits, cast)
        return SocialSearch(FeedSource(seen, listOf(table), minute, pins).feed(), cast)
    }

    private fun Social.Search.said(text: String) = find(text).map { it.words }

    @Test
    fun theSameWordBeforeAndAfterAnEditADeletionAndAnEnd() {
        assertEquals(listOf("Home by nine #lantern"), search(5).said("nine"))
        assertEquals(emptyList(), search(6).said("nine"))
        assertEquals(listOf("Home by ten"), search(6).said("ten"))
        val gate = listOf("Which gate?", "Look at the gate")
        assertEquals(gate + "Take the gate", search(6).said("gate"))
        assertEquals(gate, search(7).said("gate"))
        assertEquals(gate, search(7, day(1, 21, 9)).said("gate"))
        assertEquals(emptyList(), search(7, day(1, 21, 10)).said("gate"), "its ring is still there, its words are not")
        assertEquals(listOf("No comment", "Home by ten"), search(7, day(1, 21, 10)).said("ann"), "nor by who wrote it")
        assertEquals(listOf("Which gate?"), search(7).said("bo"), "a comment that came down has no writer to find")
    }

    @Test
    fun whatHeKeptIsFoundByTheWordsHeTookAndAStoryWithAllUnderIt() {
        val late = day(3, 9)
        val kept = search(7, late, 1, 2, 3)
        assertEquals(listOf("Home by nine #lantern"), kept.said("nine"))
        assertEquals(listOf("Home by ten"), kept.said("ten"))
        assertEquals(setOf("Take the gate", "Look at the gate", "Which gate?"), kept.said("gate").toSet())
        assertEquals(listOf("Which gate?"), search(7, late, 4).said("gate"), "only what was written under it")
        assertEquals(listOf("Home by ten"), search(7, late, 6).said("home"), "kept as it stands is one thing")
    }

    /** What he kept and what stands now lie in one list, and a line without a clock is where it was said. */
    @Test
    fun whatIsFoundStandsInTheOrderOfTheFeed() {
        val said = listOf(day(1, 20), null, day(1, 21), day(1, 22), null)
        val lines = said.mapIndexed { n, clock -> line(n.inc(), clock, "gate $n") }
        val table =
            SocialTable(story = listOf(Story("up", pc(2), minutes = 600)), comment = listOf(Comment(pc(3), "up")))
        val feed = source(lines, day(1, 23), table, kept = setOf(PlayerPin(pond, 2, 1))).feed()
        assertEquals((4 downTo 0).map { "gate $it" }, SocialSearch(feed, cast).said("gate"))
    }

    @Test
    fun aWriterATagAndTheWordsOfAReelAreWaysToo() {
        val all = search(5)
        assertEquals(listOf("home"), all.find("#Lantern").map { it.id })
        assertEquals(listOf("home"), all.find("LANT").map { it.id })
        assertEquals(listOf("rain"), all.find("wind").map { it.id })
        assertEquals(listOf("Which gate?", "Take the gate"), all.said("bo"))
        assertEquals(listOf("No comment"), all.said("no"), "found by two of its texts, shown once")
        assertEquals(listOf("Take the gate"), all.said("bo take"), "a name and a word of one line")
        assertEquals(emptyList(), all.find(" "))
        val own = source(listOf(line(1, day(1, 20), "On my way", me.id)), null).feed()
        assertEquals(listOf("On my way"), SocialSearch(own, cast).said("me"), "his own name is one like the others")
    }

    @Test
    fun theDigitsOfAMaskedNumberLeadNowhere() {
        val number = Contact(ContactId("someone"), "555 0100", kind = ContactKind.UNKNOWN_NUMBER)
        val feed = source(listOf(line(1, day(1, 20), "I was there", number.id)), null).feed()
        for (known in listOf(Cast(listOf(number)), Cast(emptyList()))) {
            val search = SocialSearch(feed, known)
            for (typed in listOf("555 0100", "555", "0100", "someone")) assertEquals(emptyList(), search.find(typed))
            assertEquals(listOf("I was there"), search.said("there"))
        }
    }

    /** Two evenings each: edits, deletions, stories that end, comments and keeping, also over the night. */
    @Test
    fun thePhoneAndTheFeedFindTheSameInFortySeasons() {
        val met = IntArray(4)
        for (seed in 1L..40L) {
            val winter = Winter(seed)
            play(winter) { session, phone, past ->
                val feed = Social.feed(session.state.value, square, past)
                val social = Social.search(session.state.value, feed)
                for (word in Winter.WORDS) {
                    val now = winter.standing.filter { word in it.now.second.orEmpty() }
                    val held =
                        winter.said.flatMap { it.wordings }.filter {
                            it.first in winter.kept &&
                                word in it.second.orEmpty()
                        }
                    assertEquals(
                        now.map { it.pin }.toSet(),
                        phone.query(word).map(::place).toSet(),
                        "phone, $word, $seed",
                    )
                    val found = social.find(word).map { it.line.keep }
                    assertEquals(
                        (now.map { it.now } + held).map { it.first }.toSet(),
                        found.toSet(),
                        "feed, $word, $seed",
                    )
                    assertEquals(found.distinct(), found)
                    met[0] += now.size
                    met[1] += held.size
                }
            }
            met[2] += winter.said.count { it.now.second == null }
            met[3] += winter.said.count { it.now.second != null } - winter.standing.size
        }
        assertTrue(met.all { it > 40 }, met.toList().toString())
    }

    private fun place(match: MessageMatch): PlayerPin {
        val before = match.earlier ?: return PlayerPin(match.thread, match.seq, 2)
        return PlayerPin(match.thread, before.item.seq, before.episode)
    }

    private fun play(
        winter: Winter,
        check: (TitleSession, PhoneSearch, Social.Past) -> Unit,
    ) {
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(winter.save()).getOrNull())
        val packs = SamplePacks { _, number -> villageTitle to winter.packs[number - 1] }
        SaveRig(store, villageTitle.manifest.id, packs).use { rig ->
            val session = rig.open()

            fun tell(intent: Intent) {
                session.intent(intent)
                rig.time.advance(0)
            }
            tell(Intent.StartEpisode(2))
            tell(Intent.SetPace(Pace.FAST))
            tell(Intent.Unlock())
            read(rig, session)
            PhoneSearch(session, villageTitle).use { phone ->
                rig.look(session, phone, winter, check)
                for (pin in winter.taken) {
                    rig.time.advance(1_000)
                    tell(Intent.Play(Input.SavePin(pin.thread, pin.seq, null, pin.episode.takeIf { it < 2 })))
                }
                winter.kept = winter.taken
                rig.look(session, phone, winter, check)
                rig.time.scope.launch { phone.days() }
                rig.time.advance(0)
                assertEquals(winter.standing.size, phone.countBetween(day(1, 10), winter.now), "the strip of days")
            }
            rig.close(session)
        }
    }

    /** The same open search looks again after the player has taken something. */
    @Suppress("LongParameterList")
    private fun SaveRig.look(
        session: TitleSession,
        phone: PhoneSearch,
        winter: Winter,
        check: (TitleSession, PhoneSearch, Social.Past) -> Unit,
    ) {
        val pins = session.state.value.view.raw.inventory.playerPins
        assertEquals(winter.kept, pins.toSet())
        var past = Social.Past.None
        time.scope.launch { past = Social.past(session) }
        time.scope.launch { phone.prepareHistory() }
        time.advance(0)
        assertEquals(winter.standing.size, phone.countBetween(day(1, 10), winter.now))
        check(session, phone, past)
    }

    /** With the feed open, as the screen does it: one answer for each new thing it is told. */
    private fun read(
        rig: SaveRig,
        session: TitleSession,
    ) {
        session.intent(Intent.Focus(OpContext.InApp(square)))
        rig.time.advance(0)
        var left = 500
        var last: Intent? = null
        while (session.state.value.view.revealed < Winter.LINES && left-- > 0) {
            val next = Social.attend(session.state.value, square)
            if (next != last) next?.let(session::intent)
            last = next
            rig.time.advance(1_000)
        }
        assertEquals(Winter.LINES, session.state.value.view.revealed)
        rig.time.advance(1_000)
    }
}
