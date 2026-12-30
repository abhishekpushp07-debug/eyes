package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import studio.engine.CheckedVm
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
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
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One picture of a clip is a thing of its own: it is kept, let go and found again without touching the post it came with. */
@Suppress("MagicNumber")
internal class SocialFrameTest {
    private val room = AssetId("room")
    private val watch = Moment(room, 42)
    private val reel = Reel("visit", pc(1), room, AssetId("poster"), "A watch on his wrist")
    private val films =
        FilmTable(
            listOf(
                FilmDef(
                    room,
                    FilmSize(100, 25, 720, 1280),
                    FilmStills(AssetId("poster"), FilmStrip(AssetId("sheet"), 5, 4)),
                ),
            ),
        )
    private val evening = night(1, say("Look who is here", day(1, 22, 20)), SocialTable(reel = listOf(reel)))
    private val morning = night(2, say("Good morning", day(2, 8)), SocialTable())

    private fun night(
        episode: Int,
        said: Op,
        table: SocialTable,
    ) = pack(episode, listOf(Op.Enter(OpContext.InThread(pond)), said, Op.Lock("Night", true)), table)
        .let { pack ->
            val film = FilmTable.TABLE.name to FilmTable.TABLE.encode(films)
            if (episode == 1) pack.withTables(pack.tables, mapOf(film)) else pack
        }

    private fun played(
        pack: EpisodePack,
        vararg kept: PlayerPin,
    ): RevealedWorld {
        val step = CheckedVm.run(pack, World.start(villageTitle, pack))
        val world = step.world.copy(inventory = Inventory(playerPins = persistentSetOf(*kept)))
        return RevealedWorld(world, world.seq, pack, StoryRows.Builder().record(step).build())
    }

    private fun frame(view: RevealedWorld) =
        SessionState(view, DirectorState(revealed = view.revealed, locked = false), SessionStatus.PLAYING)

    private fun SessionState.visit(past: Social.Past = Social.Past.None) =
        Social
            .feed(this, square, past)
            .entries
            .filterIsInstance<Social.PostView>()
            .single { it.id == "visit" }

    @Test
    fun oneTouchKeepsThePictureAndOneGivesItBack() {
        val before = frame(played(evening))
        assertEquals(Input.SavePin(pond, 1, watch), Social.keep(before, before.visit(), 42))
        assertEquals(emptySet(), Social.frames(before, before.visit().line))
        val after = frame(played(evening, PlayerPin(pond, 1, 1, watch)))
        assertEquals(setOf(42), Social.frames(after, after.visit().line))
        assertEquals(Input.DropPin(pond, 1, watch), Social.keep(after, after.visit(), 42))
        assertEquals(
            Input.SavePin(pond, 1, watch.copy(frame = 43)),
            Social.keep(after, after.visit(), 43),
        )
    }

    @Test
    fun aKeptPictureIsNotTheKeptPost() {
        val after = frame(played(evening, PlayerPin(pond, 1, 1, watch)))
        assertFalse(after.visit().line.kept)
        assertEquals(Input.SavePin(pond, 1), Social.keep(after, after.visit().line))
        val both = frame(played(evening, PlayerPin(pond, 1, 1, watch), PlayerPin(pond, 1, 1)))
        assertEquals(setOf(42), Social.frames(both, both.visit().line))
        assertEquals(Input.DropPin(pond, 1), Social.keep(both, both.visit().line))
    }

    /** Two posts of one page show the same clip. What he took from one is not in his hand on the other. */
    @Test
    fun aPictureKeptFromOneReelIsNotKeptOnTheNext() {
        val twice =
            pack(
                1,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say("Look who is here", day(1, 22, 20)),
                    say("Once more", day(1, 22, 30)),
                    Op.Lock("Night", true),
                ),
                SocialTable(reel = listOf(reel, reel.copy(id = "again", at = pc(2)))),
            )
        val now = frame(played(twice, PlayerPin(pond, 1, 1, watch)))
        val reels =
            Social
                .feed(now, square)
                .entries
                .filterIsInstance<Social.PostView>()
                .filter { it.reel != null }
        assertEquals(
            mapOf("visit" to setOf(42), "again" to emptySet<Int>()),
            reels.associate { it.id to Social.frames(now, it.line).toSet() },
        )
    }

    @Test
    fun theClipOfLastNightStillRunsThisMorning() {
        val now = frame(played(morning))
        val past = Social.Past(listOf(played(evening)))
        assertEquals(films.films.single(), Social.film(now, past, room))
        assertNull(Social.film(now, Social.Past.None, room))
        assertNull(Social.film(now, past, AssetId("other")))
        assertEquals(Input.SavePin(pond, 1, watch, episode = 1), Social.keep(now, now.visit(past), 42))
    }

    /** The session takes nothing from him then, so no button may promise it. */
    @Test
    fun whenTheEveningIsOverNothingCanBeKeptOrGivenBack() {
        for (view in listOf(played(evening), played(evening, PlayerPin(pond, 1, 1)))) {
            val open = frame(view)
            val over = open.copy(director = open.director.copy(mode = DirectorMode.ENDED))
            assertNotNull(Social.keep(open, open.visit().line))
            assertNull(Social.keep(over, over.visit().line))
        }
    }

    @Test
    fun everyEveningHasItsOwnPlaces() {
        val full = Array(PLAYER_PIN_LIMIT) { PlayerPin(pond, 1, 1, watch.copy(frame = it)) }
        val now = frame(played(morning, *full))
        val past = Social.Past(listOf(played(evening)))
        val today =
            Social.feed(now, square, past).entries.filterIsInstance<Social.PostView>().single {
                it.reel == null &&
                    it.line.place.seq == 1
            }
        assertNull(Social.keep(now, now.visit(past).line), "last night is full")
        assertEquals(Input.SavePin(pond, 1), Social.keep(now, today.line))
        assertNull(Social.keep(now, today, 3), "a post that does not move has no pictures")
    }
}
