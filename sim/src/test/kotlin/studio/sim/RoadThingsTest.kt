package studio.sim

import org.junit.Test
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Fold
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockDef.Door
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import kotlin.test.assertEquals

/**
 * One evening for each way in which a thing comes to the player, and only the second answer brings it. The flag is forgotten once
 * it is read, so the search has to know the thing itself. One that forgot it stops at the shorter road and finds no answer.
 */
@Suppress("MagicNumber")
internal class RoadThingsTest {
    private val title = LocalSimulation.mini.title
    private val base = LocalSimulation.mini.episodes.first()
    private val people = title.cast.contacts.groupBy({ it.kind == ContactKind.ME }, { it.id })
    private val nell = people.getValue(false).first()
    private val chat = base.ops.first { it is Op.Enter && it.context is OpContext.InThread } as Op.Enter
    private val thread = (chat.context as OpContext.InThread).id
    private val page = ThreadId("page")
    private val old = ThreadId("last-year")
    private val key = PinDef(PinId("K01"), "Key", "A key")
    private val list = AssetId("list")
    private val shot = AssetId("shot")
    private val clip = Target.Hotspot(shot, "spot")
    private val found = PhoneId("found")
    private val said = Op.Say(nell, Body.Text("Here you are."))
    private val here = FileVisibility.AtAnchor(FileOrigin(base.header.season, base.header.episode), THING)

    /** [thing] stands behind the flag that the second answer sets, or [told] comes with that answer. Then only [target] will do. */
    @Suppress("LongParameterList") // One for each way a thing can come.
    private class Way(
        val target: Target,
        val thing: List<Op> = emptyList(),
        val told: List<Op.Say> = emptyList(),
        val after: List<Op> = emptyList(),
        val file: FileDef? = null,
        val tables: List<Table<*>> = emptyList(),
    )

    private class Table<T : Any>(
        private val table: StoryTable<T>,
        private val value: T,
    ) {
        val picture get() = table.picture
        val named get() = table.name to table.encode(value)
    }

    private val words =
        mapOf(
            "a line" to Way(message("Here you are"), listOf(said)),
            "words of an answer" to Way(message("Here you are"), told = listOf(said)),
            "new words for an old message" to
                Way(
                    message("At the lake"),
                    listOf(Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "At the lake")))),
                    tables = listOf(Table(EditTable.TABLE, EditTable(listOf(Edit(line(THING), line(FIRST)))))),
                ),
            "a post" to Way(PostTarget("home"), post("Home"), tables = listOf(social())),
            "a post with a comment under it" to
                Way(CommentTarget("asks"), post("Home"), after = post("Whose?"), tables = listOf(social())),
        )

    private val files =
        mapOf(
            "a paper" to Way(Target.Pin(key.id), listOf(Op.Grant(key.id))),
            "a file behind a paper" to
                Way(
                    Target.File(list),
                    listOf(Op.Grant(key.id)),
                    file = file(FileContent.Image(list), FileVisibility.Granted(key.id, base.header.season)),
                ),
            "a file behind a line" to Way(Target.File(list), listOf(said), file = file(FileContent.Image(list))),
            "a file in a row of things" to
                Way(
                    SetOf(setOf(Target.File(list), Target.Line(list, 2))),
                    listOf(said),
                    file = file(FileContent.Image(list)),
                ),
            "a picture in a file" to Way(clip, listOf(said), file = file(FileContent.Image(shot))),
            "an old chat in a file" to
                Way(Target.Message(old, Fold.normalize(BEFORE)), listOf(said), file = file(FileContent.OldChat(old))),
            "a file behind a lock" to
                Way(
                    Target.File(list),
                    listOf(Op.Ask(LOCK)),
                    file = file(FileContent.Image(list), FileVisibility.Always),
                    tables = listOf(lock(Door.Folder("desk"))),
                ),
        )

    private val pictures =
        mapOf(
            "a picture in a chat" to Way(clip, listOf(sent())),
            "what stands under a picture" to Way(DetailTarget(shot, "taken"), listOf(sent())),
            "a picture in a gallery" to Way(clip, listOf(said), tables = listOf(photo(line(THING)))),
            "a picture on a locked phone" to
                Way(clip, listOf(Op.Ask(LOCK)), tables = listOf(photo(null), lock(Door.Phone(found)))),
            "a picture in a locked album" to
                Way(clip, listOf(Op.Ask(LOCK)), tables = listOf(photo(null, "trips"), lock(Door.Album("trips")))),
        )

    @Test
    fun aThingThatComesOnOneRoadOnlyIsLookedForOnThatRoad() {
        val all = words + files + pictures
        val wrong = all.mapNotNull { (name, way) -> Evening(way).fault()?.let { "$name: $it" } }
        assertEquals("", wrong.joinToString("\n"))
        assertEquals(17, all.size)
    }

    private inner class Evening(
        private val way: Way,
    ) {
        private val pack = pack()

        fun fault(): String? {
            val whole = title()
            val start = World.start(whole, pack)
            val step = Vm.run(pack, start)
            val hand = Vm.hand(whole, pack, start).after(step)
            val answer = OptionKey(LAST, 0)
            val search =
                RoadSearch(pack, null, RoadGoal(setOf(pack.ops.indexOf(Op.Ask(LAST))), answer), files = files())
            val found = search.from(step, hand)
            val road = found.road ?: return "no road, ${found.end}"
            val shortest = AllRoads(pack, null, step, hand).answers[answer]
            return when {
                road.first().key != OptionKey(BRING, 1) -> "he has it on the other road too"
                road.size != shortest -> "${road.size} moves, and $shortest are enough"
                else -> null
            }
        }

        private fun files() = listOfNotNull(way.file)

        private fun title(): TitlePack {
            val more =
                listOf(page to ThreadKind.APP, old to ThreadKind.ARCHIVE).map { (id, kind) ->
                    ThreadDef(
                        id,
                        id.value,
                        kind,
                        id.value,
                        title.cast.threads
                            .first()
                            .host,
                        title.cast.contacts.map { it.id },
                    )
                }
            val seed = SeedEntry(-1, old, checkNotNull(base.ops.firstNotNullOf { (it as? Op.Say)?.at }), nell, BEFORE)
            return title.copy(
                cast = Cast(title.cast.contacts, title.cast.threads + more),
                seeds = SeedHistory(listOf(seed)),
                files = FileDirectory(listOf(FileFolder("desk", "Desk")), files()),
            )
        }

        private fun pack(): EpisodePack {
            val flag = FlagId("F")
            val bring = listOf(OptionDef("No"), OptionDef("Yes", flags = listOf(flag), outcome = way.told))
            val code =
                listOf(
                    OptionDef("Other", result = ChoiceResult.WRONG, targets = listOf(Target.Text("4321"))),
                    OptionDef("Code", targets = listOf(Target.Text("1234"))),
                )
            // Both answers point at something. With one that points at nothing the engine opens the list for all of them.
            val show =
                listOf(
                    OptionDef("This", targets = listOf(way.target)),
                    OptionDef("That", targets = listOf(Target.Text("no"))),
                )
            val questions = listOf(card(bring), tool("lock", code), tool("cross", show))
            val send = Op.Say(people.getValue(true).first(), Body.Text("Look."))
            val guard = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(flag, false))), THING + way.thing.size)
            val first = listOf(chat, Op.Say(nell, Body.Text("At home.")), Op.Ask(BRING), send, guard)
            check(first.size == THING)
            val ops = first + way.thing + way.after + listOf(send, Op.Ask(LAST), Op.Lock("End", true))
            val (pictures, tables) = way.tables.partition { it.picture }
            return EpisodePack(base.header, ops, questions, pins = listOf(key))
                .withTables(tables.associate { it.named }, pictures.associate { it.named })
        }
    }

    private fun card(options: List<OptionDef>) =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Bring it?", null, options)

    private fun tool(
        name: String,
        options: List<OptionDef>,
    ) = InteractionDef(Presentation.TOOL, name, Resolution.COMMIT, "Show", null, options)

    private fun message(words: String) = Target.Message(thread, Fold.normalize(words))

    private fun line(pc: Int) = StoryLine(base.header.season, base.header.episode, pc)

    private fun post(words: String) = listOf(Op.Enter(OpContext.InThread(page)), Op.Say(nell, Body.Text(words)), chat)

    /** The post is the second instruction behind the flag, the comment the second one after it. */
    private fun social() =
        Table(
            SocialTable.TABLE,
            SocialTable(
                listOf(Post("home", line(THING + 1))),
                comment = listOf(Comment(line(THING + 4), "home", "asks")),
            ),
        )

    private fun file(
        content: FileContent,
        gate: FileVisibility = here,
    ) = FileDef(list, FileDetails("desk", "List", StoryDate(2031, 3, 3)), content, gate)

    private fun sent() = Op.Say(nell, Body.Media("photo", assets = listOf(shot)))

    private fun photo(
        at: StoryLine?,
        album: String? = null,
    ) = Table(
        PhotoTable.TABLE,
        PhotoTable(
            listOfNotNull(album).map { PhotoTable.Album(it, it, found) },
            listOf(Photo(shot, found, album, at = at)),
        ),
    )

    private fun lock(before: Door) =
        Table(
            LockTable.TABLE,
            LockTable(listOf(LockDef("shut", LockPad(LockPad.Kind.DIGITS, 4, emptySet()), 1, before, line(THING)))),
        )

    private companion object {
        const val FIRST = 1
        const val THING = 5
        const val BRING = 0
        const val LOCK = 1
        const val LAST = 2
        const val BEFORE = "The code is on the hatch"
    }
}
