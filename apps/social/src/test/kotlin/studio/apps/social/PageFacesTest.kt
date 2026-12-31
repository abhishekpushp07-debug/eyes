package studio.apps.social

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.comments.Take
import studio.apps.social.comments.spoken
import studio.apps.social.feed.Change
import studio.apps.social.feed.Faces
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.find.Found
import studio.engine.social.Social
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.story.Reel
import studio.script.model.story.StoryLine
import studio.script.model.story.Watcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the player kept is the only memory of words that were changed. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal class PageFacesTest {
    private val faces = Faces(sampleTitle.cast, Words.of(ENGLISH), { null }) { false }
    private val edit = Social.Change(at(1_432), gone = false)
    private val removal = Social.Change(at(1_434), gone = true)

    @Test
    fun theWordsBeforeOpenOnlyWhereThePlayerHasThem() {
        val now = post(line(1, "Home the whole evening.", edit, keep = 3))
        val alone = pages(now).post("home")
        assertEquals(Change("23:52"), alone?.post?.print?.edited)
        assertEquals(Take.KEEP, alone?.take)
        val old = now.copy(line = line(1, "Home."))
        val page = pages(now, kept = listOf(old)).post("home")
        assertEquals(Change("23:52", before = "Home."), page?.post?.print?.edited)
        assertEquals(false, page?.post?.print?.kept, "the pin stands under the words he has")
        assertEquals(Take.KEEP, page?.take)
        val both = pages(now, kept = listOf(old, now)).post("home")
        assertEquals(Take.GIVE_BACK, both?.take)
        assertEquals(true, both?.post?.print?.kept)
    }

    @Test
    fun whatWasTakenDownIsOnlyThereForWhomeverKeptIt() {
        val gone = Social.CommentView("c", line(2, null, removal, keep = 4))
        val host = post(line(1, "Home."), gone)
        val lost = assertNotNull(pages(host).post("home")).comments.single()
        assertEquals("" to null, lost.words to lost.take)
        assertEquals(SmallPrint(gone = Change("23:54")), lost.print)
        val held = Social.CommentView("c", line(2, "Alone?"))
        val pages = pages(host, kept = listOf(held))
        val saved = assertNotNull(pages.post("home")).comments.single()
        assertEquals("Alone?" to Take.GIVE_BACK, saved.words to saved.take)
        assertEquals(PlayerPin(pond, 2, 1), pages.line("c")?.keep, "to give it back is to give back these words")
    }

    @Test
    fun aPageCountsWhatStandsNowAndItsShelfSaysWhatHappenedSince() {
        val fresh = post(line(1, "Home the whole evening.", edit, keep = 3))
        val gone = post(line(5, null, removal, keep = 6)).copy(id = "gone")
        val of = post(line(7, "Boat").copy(from = ben.id)).copy(id = "other")
        val kept =
            listOf(fresh, fresh.copy(line = line(1, "Home.", edit)), gone.copy(line = line(5, "Curtains.", removal)))
        val page = pages(fresh, gone, of, kept = kept).person(ann.id, Social.AccountView("Teaches.", null, 7))
        assertEquals(1, page.about.posts)
        assertEquals(listOf("home", "gone"), page.posts.map { it.post.id })
        assertEquals(
            listOf(Said("Home the whole evening."), Said("Home."), Said("Curtains.")),
            page.kept.map { it.said },
        )
        val since = page.kept.map { it.print.edited ?: it.print.gone }
        assertEquals(listOf(null, Change("23:52"), Change("23:54")), since)
        assertEquals(3, page.kept.distinctBy { it.id }.size)
        assertEquals("" to null, pages(fresh).person(ann.id, null).about.let { it.words to it.followers })
    }

    @Test
    fun theShelfLeadsToWhereAThingStandsAndNowhereWhenItStandsNowhere() {
        val comment = Social.CommentView("c", line(2, "Alone?"))
        val host = post(line(1, "Home."), comment)

        fun place(pages: PageFaces) =
            pages.leads(
                pages
                    .person(ann.id, null)
                    .kept
                    .single()
                    .id,
            )
        assertEquals(Place(Kind.POST, "home"), place(pages(host, kept = listOf(comment))))
        val lost = pages(kept = listOf(comment))
        assertNull(place(lost))
        assertEquals(
            false,
            lost
                .person(ann.id, null)
                .kept
                .single()
                .leads,
        )
        assertNull(lost.post("home"))
        assertEquals("home", pages(kept = listOf(host)).post("home")?.post?.id, "a post that only he still has")
    }

    @Test
    fun whatASearchFoundSaysWhatItIsAndLeadsThere() {
        val asks = Social.CommentView("c", line(2, "Alone?"))
        val host = post(line(1, "Home.", edit, keep = 3), asks)
        val old = host.copy(line = line(1, "Home!"))
        val pages = pages(host, kept = listOf(old))
        assertEquals(Found.COMMENT to "Ann", pages.found(asks).let { it.what to it.to })
        assertEquals(listOf(false, true), listOf(host, old).map { pages.found(it).kept }, "only the words he has")
        assertEquals(2, listOf(host, old).map { pages.found(it).id }.distinct().size)
        for (thing in listOf(host, old, asks)) {
            assertEquals(Place(Kind.POST, "home"), pages.leads(pages.found(thing).id))
        }
        val lost = pages(kept = listOf(asks)).found(asks)
        assertEquals("" to false, lost.to to lost.leads)
    }

    @Test
    fun aCommentUnderAStoryThatOnlyHeStillHasLeadsToIt() {
        val asks = Social.CommentView("c", line(2, "Alone?"))
        val story =
            Social.StoryView("night", line(1, "Never."), null, 0, 60, persistentListOf(), persistentListOf(asks))
        val pages = pages(kept = listOf(story))
        assertEquals(Found.STORY, pages.found(story).what)
        assertEquals("Ann" to true, pages.found(asks).let { it.to to it.leads })
        assertEquals(Place(Kind.STORY, "night"), pages.leads(pages.found(asks).id))
    }

    /** Last night at ten past eight and this morning at ten past eight are two different things. */
    @Test
    fun aStoryNamesTheDayOfWhateverHappenedToIt() {
        val morning = at(490) + 1_440
        val asks = line(2, "Alone?").copy(from = ben.id, at = morning + -5)
        val thanks = line(3, "Good night").copy(at = at(1_300))
        val story =
            Social.StoryView(
                "night",
                line(1, "Never.").copy(at = at(490)),
                morning,
                0,
                1_440,
                persistentListOf(Watcher(ann.id, at(1_430)), Watcher(ben.id, morning + -1)),
                persistentListOf(Social.CommentView("c", asks), Social.CommentView("d", thanks)),
            )
        val feed = Social.Feed(morning, persistentListOf(), persistentListOf(story), persistentListOf())
        val face = PageFaces(faces, feed) { true }.story(story)
        assertEquals("yesterday, 08:10" to "this morning, 08:10", face.by.minute to face.life.until)
        assertEquals(listOf("23:50" to "", "08:09" to "Today"), face.watched.map { it.minute to it.day })
        assertEquals(listOf("08:05" to "Today", "21:40" to ""), face.comments.map { it.by.minute to it.by.day })
        val words = SocialWords(Words.of(ENGLISH))
        assertEquals("Ben, 08:05 · Today. Alone?", words.spoken(face.comments.first()))
    }

    /** Under a post of last night the minute alone would be read as one of that night. */
    @Test
    fun aCommentOfTheNextMorningNamesItsDay() {
        val morning = at(490) + 1_440
        val late = Social.CommentView("c", line(2, "Alone?").copy(at = morning + -5))
        val host = post(line(1, "Home."), late, Social.CommentView("d", line(3, "Good night")))
        val feed = Social.Feed(morning, persistentListOf(host), persistentListOf(), persistentListOf())
        val comments = assertNotNull(PageFaces(faces, feed) { true }.post("home")).comments
        assertEquals(listOf("08:05" to "Today", "23:47" to ""), comments.map { it.by.minute to it.by.day })
    }

    @Test
    fun aReelThatWasTakenDownOpensWhatPeopleWroteAndNoEmptyStage() {
        val clip = Reel("home", StoryLine(SeasonId("s"), 1, 1), AssetId("room"), AssetId("poster"), "A room")
        val standing = post(line(1, "Home.")).copy(reel = clip)
        assertEquals(Place(Kind.REEL, "home"), pages(standing).open("home"))
        assertEquals(Place(Kind.POST, "home"), pages(standing.copy(line = line(1, null, removal))).open("home"))
    }

    @Test
    fun theWayHasNoCirclesAndIsFoundAgain() {
        val way = Way()
        val (post, ann) = Place(Kind.POST, "a:1") to Place(Kind.PERSON, "ann")
        listOf(post, ann, post).forEach(way::go)
        assertEquals(post, way.here)
        way.back()
        assertNull(way.here)
        assertEquals(post, Place.of(post.key))
    }

    private fun pages(
        vararg posts: Social.PostView,
        kept: List<Social.Thing> = emptyList(),
    ) = PageFaces(
        faces,
        Social.Feed(at(1_439), posts.toList().toPersistentList(), persistentListOf(), kept.toPersistentList()),
    ) { true }

    private fun at(minute: Int) = StoryInstant(StoryDate(2030, 3, 14), StoryClock(minute))

    private fun line(
        seq: Int,
        words: String?,
        change: Social.Change? = null,
        keep: Int = seq,
    ) = Social.Line(
        PlayerPin(pond, seq, 1),
        ann.id,
        at(1_427),
        words?.let { Body.Text(it) },
        change = change,
        keep = PlayerPin(pond, keep, 1),
    )

    private fun post(
        line: Social.Line,
        vararg comments: Social.CommentView,
    ) = Social.PostView("home", line, null, null, comments.toList().toPersistentList())
}
