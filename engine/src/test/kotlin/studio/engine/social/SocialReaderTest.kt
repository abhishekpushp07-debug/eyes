package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PhoneId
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
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Device
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two played episodes read through the public door, with the packs' own tables. */
@Suppress("MagicNumber")
internal class SocialReaderTest {
    private val evening =
        pack(
            1,
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("Home by nine", day(1, 20)),
                say("Sleeve", day(1, 22, 10)),
                Op.Enter(OpContext.InThread(talk)),
                say("Did you see it?", day(1, 22, 11), bo),
                Op.Enter(OpContext.InThread(pond)),
                Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "Home by ten")), day(1, 22, 20)),
                Op.Lock("Night", true),
            ),
            SocialTable(post = listOf(Post("home", pc(1))), story = listOf(Story("sleeve", pc(2), minutes = 600))),
            EditTable(listOf(Edit(pc(6), pc(1)))),
        )
    private val morning =
        pack(
            2,
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("You were not", day(2, 8, 9), bo),
                say("Good morning", day(2, 8, 10)),
                Op.Lock("Day", true),
            ),
            SocialTable(comment = listOf(Comment(pc(1, 2), on = "home"))),
        )

    private fun played(
        pack: EpisodePack,
        revealed: Int? = null,
        vararg kept: PlayerPin,
        title: TitlePack = villageTitle,
    ): RevealedWorld {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val world = step.world.copy(inventory = Inventory(playerPins = persistentSetOf(*kept)))
        val rows = StoryRows.Builder().record(step).build()
        return RevealedWorld(world, revealed ?: world.seq, pack, rows)
    }

    private fun frame(view: RevealedWorld) =
        SessionState(view, DirectorState(revealed = view.revealed), SessionStatus.PLAYING)

    private fun Social.Feed.said() = entries.map { (it as? Social.PostView)?.words }

    private val yesterday = Social.Past(listOf(played(evening)))

    @Test
    fun thePageOfYesterdayGoesOnThisMorning() {
        val feed = Social.feed(frame(played(morning)), square, yesterday)
        assertEquals(listOf("Good morning", "Home by ten", "Last winter"), feed.said())
        val home = feed.entries[1] as Social.PostView
        assertEquals("home", home.id)
        assertEquals(listOf("You were not"), home.comments.map { it.words })
        assertFalse("Did you see it?" in feed.toString(), "a chat is no page of this app")
    }

    @Test
    fun aStoryOfLastNightDiesInTheNextEpisode() {
        fun story(revealed: Int) = Social.feed(frame(played(morning, revealed)), square, yesterday).stories.single()
        assertEquals(1, story(1).left)
        assertEquals("Sleeve", story(1).words)
        assertFalse(story(2).up)
        assertEquals(day(2, 8, 10), story(2).endsAt)
    }

    @Test
    fun atEveryLineTheFeedHoldsOnlyWhatIsRevealed() {
        val said = listOf("Home by nine", "Sleeve", "Did you see it?", "Home by ten")
        for (revealed in 0..said.size) {
            val feed = Social.feed(frame(played(evening, revealed)), square).toString()
            for ((index, words) in said.withIndex()) {
                val expected = index < revealed && index != 2 && !(index == 0 && revealed == said.size)
                assertEquals(expected, words in feed, "'$words' after line $revealed")
            }
        }
    }

    @Test
    fun whatWasKeptLastNightHasTheWordsOfLastNight() {
        val pins = arrayOf(PlayerPin(pond, 1, 1), PlayerPin(pond, 2, 1))
        val feed = Social.feed(frame(played(morning, null, *pins)), square, yesterday)
        assertEquals(listOf("Sleeve", "Home by nine"), feed.kept.map { it.words })
        assertTrue(
            feed.stories
                .single()
                .line.kept,
        )
    }

    /** Two phones with one page each. Neither shows what was posted to the other, tonight or in the episode before. */
    @Test
    fun aFeedHasThePagesOfThePhoneInHand() {
        val (ann, bo) = listOf(PhoneId("ann") to pond, PhoneId("bo") to lake)
        val devices = listOf(ann, bo).map { (phone, page) -> Device(phone, ContactId(phone.value), listOf(page)) }
        val title =
            villageTitle.copy(
                tables =
                    mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(ann.first, me.id))
        val change = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "bo", "holder" to "bo"))
        val (early, late) =
            listOf(1, 2).map { episode ->
                val ops =
                    listOf(
                        Op.Enter(OpContext.InThread(pond)),
                        say("Ann $episode", day(episode, 20)),
                        Op.Sys(change, day(episode, 21)),
                        Op.Enter(OpContext.InThread(lake)),
                        say("Bo $episode", day(episode, 22), studio.engine.social.bo),
                        Op.Lock("End", true),
                    )
                pack(episode, ops).withTables(mapOf(PhoneTurns.TABLE.name to turns))
            }
        val past = Social.Past(listOf(played(early, title = title)))
        val said =
            listOf(
                listOf("Ann 1", "Last winter"),
                listOf("Ann 2", "Ann 1", "Last winter"),
                listOf("Bo 1"),
                listOf("Bo 2", "Bo 1"),
            )
        for ((revealed, words) in said.withIndex()) {
            assertEquals(words, Social.feed(frame(played(late, revealed, title = title)), square, past).said())
        }
    }

    /** A mended letter or another number may not begin the evening of a player again. */
    @Test
    fun whatOnlyStandsOnTheScreenIsNoPartOfTheShapeOfAnEpisode() {
        fun shape(about: String) =
            StructureHash.of(pack(1, evening.ops, SocialTable(account = listOf(Account(ann, about)))))
        assertEquals(shape("Late trians"), shape("Late trains"))
    }

    /** What stands in the feed is the post of last night with the words of this morning, and no line about a change. */
    @Test
    fun whatThisMorningChangesIsThePostOfLastNight() {
        fun change(kind: String) =
            pack(
                2,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say("Good morning", day(2, 8)),
                    Op.Sys(SysEvent(kind, mapOf(Edit.WORDS to "Home by eleven")), day(2, 8, 10)),
                    Op.Lock("Day", true),
                ),
                edits = EditTable(listOf(Edit(pc(2, 2), pc(1)))),
            )
        val (first, second, third) = listOf(PlayerPin(pond, 1, 1), PlayerPin(pond, 4, 1), PlayerPin(pond, 2, 2))
        val edited = Social.feed(frame(played(change(Edit.EDITED), null, second, third)), square, yesterday)
        assertEquals(listOf("Good morning", "Home by eleven", "Last winter"), edited.said())
        val home = edited.entries[1] as Social.PostView
        assertEquals(Social.Change(day(2, 8, 10), gone = false), home.line.change)
        assertEquals(third, home.line.keep, "to keep it now is to keep the line of this morning")
        assertEquals(
            listOf(second to "Home by ten", third to "Home by eleven"),
            edited.kept.map {
                it.line.keep to
                    it.words
            },
        )
        for (line in listOf(first, second, third)) assertEquals(home, edited.at(line))
        val deleted = Social.feed(frame(played(change(Edit.DELETED), null, first)), square, yesterday)
        assertEquals(listOf("Good morning", null, "Last winter"), deleted.said())
        assertEquals("Home by nine", deleted.kept.single().words)
    }

    /** What lay there before the story is older than last night, though every episode brings it again. */
    @Test
    fun anEditWithoutARowChangesTheLastPostOfLastNight() {
        val edit = SysEvent(Edit.EDITED, mapOf("who" to "Ann", Edit.WORDS to "Cuff"))
        val ops = listOf(Op.Enter(OpContext.InThread(pond)), Op.Sys(edit, day(2, 8, 5)), Op.Lock("Day", true))
        val feed = Social.feed(frame(played(pack(2, ops))), square, yesterday)
        assertEquals("Cuff", feed.stories.single().words)
        assertEquals(listOf("Home by ten", "Last winter"), feed.said())
    }

    @Test
    fun withoutTheEpisodesBeforeItBeginsHere() {
        val feed = Social.feed(frame(played(morning)), square)
        assertEquals(listOf("Good morning", "Last winter"), feed.said())
        assertTrue(Social.feed(frame(played(morning)), chat, yesterday).entries.isEmpty())
    }

    /** Ann writes on two pages of one evening. What is said under a post on the other one finds it, and a change stays on its page. */
    @Test
    fun twoPagesAreOneEveningAndAChangeStaysOnItsOwn() {
        val change = SysEvent(Edit.EDITED, mapOf("who" to "Ann", Edit.WORDS to "The boat is back"))
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(lake)),
                say("The boat is gone", day(1, 20)),
                Op.Enter(OpContext.InThread(pond)),
                say("Since when?", day(1, 20, 5), bo),
                say("Home by nine", day(1, 20, 10)),
                Op.Enter(OpContext.InThread(lake)),
                Op.Sys(change, day(1, 20, 20)),
                Op.Lock("Night", true),
            )
        val table = SocialTable(post = listOf(Post("boat", pc(1))), comment = listOf(Comment(pc(3), on = "boat")))
        val feed = Social.feed(frame(played(pack(1, ops, table))), square)
        assertEquals(listOf("Home by nine", "The boat is back", "Last winter"), feed.said())
        assertEquals(listOf("Since when?"), (feed.entries[1] as Social.PostView).comments.map { it.words })
    }

    @Test
    fun whoWroteOnlyLastNightStillHasHisPageThisMorning() {
        val ops = listOf(Op.Enter(OpContext.InThread(pond)), say("Good night", day(1, 20), bo), Op.Lock("Night", true))
        val night = played(pack(1, ops, SocialTable(account = listOf(Account(bo, "Boats and weather")))))
        val page = Social.account(frame(played(morning, revealed = 0)), square, Social.Past(listOf(night)), bo)
        assertEquals("Boats and weather", page?.about)
    }
}
