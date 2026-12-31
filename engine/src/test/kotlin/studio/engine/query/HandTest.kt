package studio.engine.query

import studio.engine.phone.ExamSample
import studio.engine.social.ann
import studio.engine.social.bo
import studio.engine.social.chat
import studio.engine.social.day
import studio.engine.social.lake
import studio.engine.social.me
import studio.engine.social.pack
import studio.engine.social.pc
import studio.engine.social.pond
import studio.engine.social.say
import studio.engine.social.talk
import studio.engine.social.villageTitle
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Grounds
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.LockDef.Door
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * "It can be played tonight" stands on this: the robot says a thing is in his hands exactly where the phone would show it.
 * Every rule stands here with a road on which it holds and one on which it does not.
 */
@Suppress("MagicNumber")
internal class HandTest {
    private val old = ThreadId("last-year")
    private val ring = ThreadId("ring")
    private val words = Target.Message(old, "The code is on the hatch")

    /** The village with an old conversation, a call, and [papers] in one folder. */
    private fun title(vararg papers: FileDef): TitlePack {
        val more =
            listOf(ThreadKind.ARCHIVE to old, ThreadKind.CALL to ring).map { (kind, id) ->
                ThreadDef(id, id.value, kind, id.value, chat, listOf(me.id, bo))
            }
        val seeds = villageTitle.seeds?.entries.orEmpty()
        return villageTitle.copy(
            cast = villageTitle.cast.run { Cast(contacts, threads + more) },
            seeds = SeedHistory(listOf(SeedEntry(-2, old, day(1, 1), bo, words.fragment)) + seeds),
            files = FileDirectory(listOf(FileFolder("desk", "Desk")), papers.toList()),
        )
    }

    private fun file(
        id: String,
        source: FileContent,
        gate: FileVisibility,
    ) = FileDef(AssetId(id), FileDetails("desk", id, StoryDate(2030, 3, 1)), source, gate)

    private val winter = SeasonId("winter")

    private fun line(at: Int) = FileVisibility.AtAnchor(FileOrigin(winter, 1), at)

    /** What is in hand when [pack] has come as far as it comes by itself. */
    private fun TitlePack.hand(
        pack: EpisodePack,
        vararg inputs: Input,
        before: Vm.Hand? = null,
    ): Vm.Hand {
        val start = World.start(this, pack)
        var step = Vm.run(pack, start)
        var hand = Vm.hand(this, pack, start, before).after(step)
        for (input in inputs) {
            step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull())
            hand = hand.after(step)
        }
        return hand
    }

    private fun talking(vararg ops: Op) = listOf(Op.Enter(OpContext.InThread(talk)), *ops, Op.Lock("Night", true))

    @Test
    fun aLineOfAnOldConversationIsThereWithTheFileThatHoldsIt() {
        val evening = pack(1, talking(say("Good night", day(1, 20))))

        fun held(vararg papers: FileDef) = title(*papers).hand(evening).holds(words)
        val open = file("chat", FileContent.OldChat(old), FileVisibility.Always)
        val late = file("chat-2", FileContent.OldChat(old), line(9))
        assertEquals(true, held(open))
        assertEquals(true, held(late, open), "one that is open is enough")
        assertEquals(false, held(late))
        assertEquals(false, held(), "no file holds the conversation, so nothing opens it")
        assertEquals(true, held(file("chat", FileContent.OldChat(old), line(1))), "it came with this line")
        // Another conversation of a file is none of this one.
        assertEquals(false, held(file("chat", FileContent.OldChat(lake), FileVisibility.Always)))
    }

    @Test
    fun whatWasSaidInACallCountsAsHeardAndWhatWasTakenDownDoesNot() {
        val call =
            listOf(Op.Enter(OpContext.InThread(ring)), say("I was at the lake", day(1, 20), bo), Op.Lock("N", true))
        assertEquals(true, title().hand(pack(1, call)).holds(Target.Message(ring, "at the lake")))
        assertEquals(false, title().hand(pack(1, call)).holds(Target.Message(ring, "in the boat")))
        val gone =
            talking(
                say("I was at the lake", day(1, 20), bo),
                Op.Sys(SysEvent(Edit.DELETED), day(1, 20, 5)),
                say("Good night", day(1, 21), bo),
            )
        val message = Target.Message(talk, "at the lake")
        assertEquals(true, title().hand(pack(1, gone.take(2) + gone.last())).holds(message))
        val edits = EditTable(listOf(Edit(pc(2), pc(1))))
        assertEquals(false, title().hand(pack(1, gone, edits = edits)).holds(message))
    }

    @Test
    fun aRowOfThingsWantsAsManyAsItNamesAndACaseEveryGround() {
        val hand = title().hand(pack(1, talking(say("Home by nine", day(1, 20), bo))))
        val here = Target.Message(talk, "Home by nine")
        val not = Target.Message(talk, "Not a word")
        assertEquals(true, hand.holds(SetOf(setOf(here, not), 1)))
        assertEquals(false, hand.holds(SetOf(setOf(here, not), 2)))
        val both = listOf(SetOf(setOf(here), 1), SetOf(setOf(not), 1))
        assertEquals(false, hand.holds(Grounds(both)))
        assertEquals(true, hand.holds(Grounds(both.take(1))))
        assertEquals(listOf(true, false), listOf(here, not).map { hand.holds(Details(it)) }, "its panel comes with it")
    }

    /** A pin that lies there to be taken, and a file behind it, are within his reach. */
    @Test
    fun whatLiesThereToBeTakenIsWithinReach() {
        val pin = PinId("P01")
        val paper = file("list", FileContent.Image(AssetId("scan")), FileVisibility.Granted(pin, winter))
        val hand = title(paper).hand(pack(1, talking(say("Good night", day(1, 20)))))
        for (target in listOf(Target.Pin(pin), Target.File(paper.id))) {
            assertEquals(false, hand.holds(target), "$target")
            assertEquals(true, hand.holds(target, setOf(pin)), "$target")
            assertEquals(false, hand.holds(target, setOf(PinId("P02"))), "$target")
        }
        // A file that no list names belongs to a room or to the question.
        assertEquals(true, hand.holds(Target.File(AssetId("wall"))))
    }

    @Test
    fun aFileOfAnotherSeasonStaysShut() {
        val evening = pack(1, talking(say("Good night", day(1, 20))))
        val title = title(file("list", FileContent.Image(AssetId("scan")), line(1)))
        val list = Target.File(AssetId("list"))
        val first = title.hand(evening)
        assertEquals(true, first.holds(list))

        fun next(season: SeasonId) =
            title.hand(EpisodePack(evening.header.copy(season = season, episode = 2), evening.ops), before = first)
        assertEquals(true, next(winter).holds(list))
        assertEquals(false, next(SeasonId("summer")).holds(list))
    }

    private val picture = AssetId("photo-two")
    private val seal = Target.Hotspot(picture, "seal")
    private val unlock = Input.Submit(0, Target.Text(ExamSample.RIGHT))

    private fun photo(
        after: Int? = null,
        album: String? = null,
    ) = PhotoTable(
        listOfNotNull(album).map { PhotoTable.Album(it, it, ExamSample.spare) },
        listOf(Photo(picture, ExamSample.spare, album, at = after?.let { StoryLine(SeasonId("s1"), 1, it) })),
    )

    @Test
    fun aPictureOfTheGalleryIsThereFromItsLineOn() {
        fun held(table: PhotoTable) = ExamSample.title.hand(ExamSample.episode(photos = table)).holds(seal)
        assertEquals(true, held(photo()))
        assertEquals(true, held(photo(after = 4)))
        assertEquals(false, held(photo(after = 9)))
        val taken = DetailTarget(picture, "taken")
        for ((there, after) in listOf(true to 4, false to 9)) {
            val evening = ExamSample.episode(photos = photo(after))
            assertEquals(
                there,
                ExamSample.title.hand(evening).holds(taken),
                "what stands under it, from line $after on",
            )
        }
    }

    @Test
    fun aPictureBehindALockWaitsForTheRightCode() {
        for (door in listOf(Door.Phone(ExamSample.spare), Door.Album("trips"))) {
            val evening = ExamSample.episode(lock = ExamSample.lock(door), photos = photo(album = "trips"))
            assertEquals(false, ExamSample.title.hand(evening).holds(seal), "$door")
            assertEquals(true, ExamSample.title.hand(evening, unlock).holds(seal), "$door")
            val wrong = Input.Submit(0, Target.Text(ExamSample.GUESS))
            assertEquals(false, ExamSample.title.hand(evening, wrong).holds(seal), "$door")
        }
        val other = ExamSample.episode(lock = ExamSample.lock(Door.Album("bills")), photos = photo(album = "trips"))
        assertEquals(true, ExamSample.title.hand(other).holds(seal), "another album is locked")
    }

    /** One that comes with a message is there with the message, and one that nothing sends belongs to a room. */
    @Test
    fun aPictureInAChatIsThereWithItsMessage() {
        val look = say("Look", day(1, 19))
        assertEquals(true, title().hand(pack(1, talking(look))).holds(seal))
        // Either the message names its picture, or the list of the evening names the message.
        for (named in listOf(listOf(picture), emptyList())) {
            val sent = Op.Say(ann, Body.Media("photo", assets = named), day(1, 20))

            fun held(vararg ops: Op): Boolean {
                val plain = pack(1, talking(*ops))
                val art = AssetRef(picture.value, "image", placeholder = false, op = plain.ops.indexOf(sent))
                val refs = if (named.isEmpty()) listOf(art) else emptyList()
                return title().hand(EpisodePack(plain.header.copy(assetRefs = refs), plain.ops)).holds(seal)
            }
            assertEquals(true, held(look, sent))
            assertEquals(false, held(look, Op.Lock("Night", true), sent), "the evening waits one line before it")
        }
    }

    /** An evening of posts has no other table that asks which line brought a row. */
    @Test
    fun aPostAndACommentAreThereWhileTheyStandOnThePage() {
        val told =
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("Home by nine", day(1, 20)),
                say("With whom?", day(1, 21), bo),
            )
        val late = listOf(Op.Lock("Night", true), say("One more thing", day(1, 22)), say("Which?", day(1, 23), bo))
        val rows =
            SocialTable(
                listOf(Post("home", pc(1)), Post("late", pc(4))),
                comment = listOf(Comment(pc(2), "home", "asks"), Comment(pc(5), "late", "which")),
            )
        val made = pack(1, told + late, rows)
        val evening = EpisodePack(made.header, made.ops, direction = made.direction - EditTable.TABLE.name)
        val hand = title().hand(evening)
        assertEquals(listOf(true, false), listOf("home", "late").map { hand.holds(PostTarget(it)) })
        assertEquals(listOf(true, false), listOf("asks", "which").map { hand.holds(CommentTarget(it)) })
    }
}
