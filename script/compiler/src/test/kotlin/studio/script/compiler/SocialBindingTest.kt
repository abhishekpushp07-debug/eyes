package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.SocialBinding
import studio.script.compiler.bind.socialKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.Tally
import studio.script.model.story.Watcher
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class SocialBindingTest {
    private val feed = FeedFixture(EVENING, "@ Noticeboard · Ines\n07:30 Bruno: Good morning.\n07:31 Ines: Hello.")
    private val lines = feed.first

    private fun read(toml: String): Outcome<SocialTable> =
        SocialBinding(lines).read(FeedFixture.blocks(toml, socialKeys))

    private fun line(text: String): Int = lines.pack.ops.indexOfFirst { it !is Op.Enter && text in it.toString() }

    private fun at(
        clock: String,
        day: Int = 7,
    ) = StoryInstant(StoryDate(2031, 3, day), assertNotNull(StoryClock.parse(clock).getOrNull()))

    /** The one refusal of [toml], which must speak about the block on [line] of the binding file. */
    private fun refused(
        toml: String,
        line: Int,
        result: Outcome<*> = read(toml),
    ): Problem {
        val problem = result.problemsOrEmpty().single()
        assertEquals("e1.bind.toml" to line, assertNotNull(problem.ref).let { it.file to it.line })
        return problem
    }

    /** The guide is what a writer copies from, so its example is bound here word for word. */
    private fun guide(): String =
        Fixtures
            .read("docs/bindings.md")
            .substringAfter("## Feed")
            .substringAfter("```toml\n")
            .substringBefore("```")

    @Test
    fun theExampleOfTheGuideBecomesOneRowOfEachKind() {
        val result = read(guide())
        val table = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        val ines = ContactId("ines")
        val bruno = ContactId("bruno")
        val expected =
            SocialTable(
                listOf(Post("platform", line("Last train"), listOf(Tally(at("21:40"), 3), Tally(at("22:30"), 12)))),
                listOf(
                    Story(
                        "night-bus",
                        line("On the night bus"),
                        600,
                        listOf(Watcher(bruno, at("22:06")), Watcher(ContactId("orla"), at("07:10", 8))),
                    ),
                ),
                listOf(
                    Reel(
                        "arrival",
                        line("Look who is here"),
                        AssetId("bus-stop"),
                        AssetId("bus-stop-still"),
                        "A bus pulls in. The clock over the door says ten past eleven.",
                    ),
                ),
                listOf(Comment("platform/e1-7", line("Nice coat"), "platform")),
                listOf(
                    Account(ines, "Late trains, early lunches", AssetId("ines-face"), listOf(Tally(at("00:00"), 1204))),
                ),
            )
        assertEquals(expected, table)
        assertTrue(table.problems(lines.pack.ops).isEmpty())
    }

    @Test
    fun anEpisodeWithoutBlocksKeepsItsBytes() {
        fun packed(toml: String) =
            lines.pack.withTables(mapOf("social" to SocialTable.TABLE.encode(assertNotNull(read(toml).getOrNull()))))
        assertContentEquals(lines.pack.withHashes().encode(), packed("").withHashes().encode())
        val stored = assertNotNull(EpisodePack.decode(packed(guide()).encode()).getOrNull())
        assertEquals(read(guide()).getOrNull(), SocialTable.TABLE.of(stored))
    }

    @Test
    fun aRowMustStandOnAMessageOfAFeed() {
        val chat = "\n[[post]]\nid = \"a\"\nat = 'message(bruno, \"Did you\")'"
        assertContains(refused(chat, 2).message, "Line 12 stands in Bruno, which is not a page of Noticeboard")
        val event = "[[post]]\nid = \"a\"\nat = 'event(\"21:58 · Ines changed\")'"
        assertContains(refused(event, 1).message, "Line 8 is not a message")
        val two = "[[post]]\nid = \"a\"\nat = 'message(page, \"[photo] [location\")'"
        assertContains(refused(two, 1).message, "Line 9 becomes 2 messages")
        val missing = refused("[[post]]\nid = \"a\"\nat = 'message(page, \"Never said\")'", 1)
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, missing.code)
        assertContains(refused("[[post]]\nid = \"a\"", 1).message, "names no line")
    }

    @Test
    fun aHeadingThatIsOnlyTheAppIsExplained() {
        val bare = FeedFixture("@ Noticeboard\n21:40 Ines: Lost.").first
        val toml = "[[post]]\nid = \"a\"\nat = 'message(noticeboard, \"Lost\")'"
        val result = SocialBinding(bare).read(FeedFixture.blocks(toml, socialKeys))
        assertContains(refused(toml, 1, result).message, "Write @ Noticeboard · Name instead")
    }

    @Test
    fun aCommentStandsUnderSomethingThatIsAlreadyThere() {
        val post = "[[post]]\nid = \"late\"\nat = 'message(page, \"On the night bus\")'\n"
        val early = "[[comment]]\nat = 'message(page, \"Nice coat\")'\non = \"late\""
        assertContains(refused(post + early, 4).message, "comment on line 7 comes before 'late' on line 10")
        val typo = "[[comment]]\nat = 'message(page, \"See you\")'\non = \"lite\""
        assertContains(refused(post + typo, 4).message, "called 'lite'. Did you mean 'late'?")
        val broken = post.replace("On the night bus", "Never said") + early
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, refused(broken, 1).code, "One mistake is one refusal")
    }

    @Test
    fun aCommentMayStandUnderYesterdaysPost() {
        val toml = "[[comment]]\nat = 'message(page, \"Good morning\")'\non = \"night-bus\""
        val blocks = FeedFixture.blocks(toml, socialKeys)
        val table = SocialBinding(feed.episodes.last(), setOf("night-bus")).read(blocks).getOrNull()
        assertEquals("night-bus/e2-3" to "night-bus", assertNotNull(table).comments.single().let { it.id to it.on })
        assertTrue(SocialBinding(feed.episodes.last()).read(blocks) is Outcome.Err)
    }

    @Test
    fun nobodyWatchesBeforeAStoryIsUpOrAfterItIsGone() {
        fun story(watcher: String) =
            "[[story]]\nid = \"a\"\nat = 'message(page, \"On the night bus\")'\nlasts = \"90m\"\nwatchers = [$watcher]"
        assertNotNull(read(story("{ time = \"23:34\", who = \"Bruno\" }")).getOrNull())
        val early = refused(story("{ time = \"22:04\", who = \"bruno\" }"), 1).message
        assertContains(early, "bruno cannot watch at 7 Mar 2031 · 22:04")
        assertContains(early, "until 7 Mar 2031 · 23:35")
        assertContains(
            refused(story("{ time = \"23:35\", who = \"bruno\" }"), 1).message,
            "cannot watch at 7 Mar 2031 · 23:35",
        )
        assertContains(refused(story("{ time = \"23:00\", who = \"brun\" }"), 1).message, "Did you mean 'Bruno'?")
        assertContains(refused(story("{ who = \"bruno\" }"), 1).message, "'' is not a time")
    }

    @Test
    fun numbersRunForwardInTime() {
        fun post(likes: String) = "[[post]]\nid = \"a\"\nat = 'message(page, \"Last train\")'\nlikes = [$likes]"
        val back = refused(post("{ time = \"22:30\", count = 12 }, { time = \"22:10\", count = 9 }"), 1).message
        assertContains(back, "7 Mar 2031 · 22:10 does not come after 7 Mar 2031 · 22:30")
        assertContains(back, "after midnight write the date too, as in \"8 Mar 2031 · 01:00\"")
        assertContains(refused(post("{ time = \"21:39\", count = 1 }"), 1).message, "is before 7 Mar 2031 · 21:40")
        assertContains(refused(post("{ count = -1 }"), 1).message, "a whole number")
    }

    @Test
    fun aStoryStaysUpForHalfAnHourAtLeast() {
        fun story(lasts: String) =
            "[[story]]\nid = \"a\"\nat = 'message(page, \"On the night bus\")'\nlasts = \"$lasts\""
        assertEquals(30, assertNotNull(read(story("30m")).getOrNull()).stories.single().minutes)
        assertContains(refused(story("29m"), 1).message, "at least 30 minutes")
        assertContains(refused(story("a day"), 1).message, "Write \"24h\" or \"90m\"")
        val dated = FeedFixture("@ Noticeboard · Ines\n2 Mar 2031 Ines: On the night bus.").first
        val result = SocialBinding(dated).read(FeedFixture.blocks(story("24h"), socialKeys))
        assertContains(refused("", 1, result).message, "Line 3 has a date but no clock")
    }

    @Test
    fun namesAndLinesBelongToOneBlock() {
        val post = "[[post]]\nid = \"a\"\nat = 'message(page, \"Last train\")'\n"
        val sameLine = refused(post + post.replace("\"a\"", "\"b\""), 4)
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, sameLine.code)
        assertContains(sameLine.message, "Line 3 already belongs to the block on line 1")
        assertContains(refused(post + post.replace("Last train", "On the night"), 4).message, "are called 'a'")
        assertContains(refused(post.replace("\"a\"", "\"Night Bus\""), 1).message, "Write id = \"night-bus\", not")
        val page = "[[account]]\nwho = \"Ines\"\n"
        assertContains(refused(page + page.replace("Ines", "ines"), 3).message, "ines already has a page")
    }

    private companion object {
        const val EVENING = """
            @ Noticeboard · Ines
            21:40 Ines: Last train and nobody on the platform.
            @ Bruno
            21:41 Bruno: Hello?
            @ Noticeboard · Ines
            21:55 Bruno: Nice coat, by the way.
            * 21:58 · Ines changed it to "Last train. Almost nobody on the platform."
            22:00 Ines: [photo] [location pin] Two at once.
            22:05 Ines: On the night bus.
            @ Bruno
            22:06 Bruno: Did you see that?
            * This message was deleted
            * Bruno changed it to ""
            * The lamp flickers.
            @ Noticeboard · Ines
            22:20 Ines: Look who is here.
            22:21 Bruno: See you.
        """
    }
}
