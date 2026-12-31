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
import studio.kernel.Rng
import studio.kernel.StoryDate
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Details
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
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.StoryLine
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Files behind a line, behind a paper and behind a lock, pictures in a chat and in a gallery, and words that came with an
 * answer: the roads of the desk are held against a search of every state, with the same hand.
 */
@Suppress("MagicNumber")
internal class RoadHandTest {
    private var roads = 0
    private var shut = 0

    @Test
    fun aRoadIsFoundExactlyWhereSomebodyWithThisHandCanGo() {
        for (seed in 0 until 120) Drawn(seed).compare()
        System.out.appendLine("Roads by hand: $roads answers have one, $shut only for whoever has everything")
        assertTrue(roads > 400 && shut > 80, "$roads $shut")
    }

    private inner class Drawn(
        private val seed: Int,
    ) {
        private val drawn = HandDraft(Rng(seed.toLong())).draw()
        private val pack = drawn.second
        private val start = World.start(drawn.first, pack)
        private val step = Vm.run(pack, start)
        private val hand = Vm.hand(drawn.first, pack, start).after(step)
        private val all = AllRoads(pack, null, step, hand)
        private val files = checkNotNull(drawn.first.files).files

        fun compare() {
            for ((question, def) in pack.interactions.withIndex()) {
                val ask = pack.ops.indexOf(Op.Ask(question))
                for (option in def.options.indices) answer(ask, OptionKey(question, option))
            }
            for (pc in pack.ops.indices) {
                val found = RoadSearch(pack, null, RoadGoal(setOf(pc)), files = files).from(step, hand)
                assertEquals(all.ops[pc], found.road?.size, "Pack $seed, instruction $pc, ${found.end}")
            }
        }

        private fun answer(
            ask: Int,
            answer: OptionKey,
        ) {
            val search = RoadSearch(pack, null, RoadGoal(setOf(ask), answer), files = files)
            val found = search.from(step, hand)
            assertEquals(all.answers[answer], found.road?.size, "Pack $seed, answer $answer, ${found.end}")
            assertTrue(found.refused.isEmpty(), "Pack $seed, answer $answer: ${found.refused}")
            if (found.road != null) {
                roads++
            } else if (search.from(step).road != null) {
                shut++
            }
        }
    }
}

/** A made-up evening in which most things come to him on some roads only. */
@Suppress("MagicNumber")
private class HandDraft(
    private var rng: Rng,
) {
    private val mini = LocalSimulation.mini
    private val base = mini.episodes.first()
    private val people =
        mini.title.cast.contacts
            .groupBy({ it.kind == ContactKind.ME }, { it.id })
    private val enter = base.ops.first { it is Op.Enter && it.context is OpContext.InThread } as Op.Enter
    private val thread = (enter.context as OpContext.InThread).id
    private val pins = List(2) { PinDef(PinId("K0$it"), "Key $it", "A key") }
    private val papers = listOf("line", "paper", "lock", "print").map(::AssetId)
    private val shots = listOf("sent", "lying").map(::AssetId)
    private val ops = mutableListOf<Op>(enter)
    private val questions = mutableListOf<InteractionDef>()

    fun draw(): Pair<TitlePack, EpisodePack> {
        val lock = roll(3)
        say(false)
        repeat(4 + roll(3)) {
            if (it == lock) lock() else one()
        }
        show()
        ops += Op.Lock("End", true)
        val header = base.header
        val lines = ops.indices.filter { ops[it] is Op.Say }
        val origin = FileOrigin(header.season, header.episode)
        val gates =
            listOf(
                FileVisibility.AtAnchor(origin, lines[roll(lines.size)]),
                FileVisibility.Granted(pins.first().id, header.season),
                FileVisibility.AtAnchor(origin, lines[roll(lines.size)]),
                FileVisibility.AtAnchor(origin, lines[roll(lines.size)]),
            )
        val files =
            papers.zip(gates).mapIndexed { index, (id, gate) ->
                val folder = if (index == 2) "locked" else "open"
                val source = FileContent.Image(if (index == 3) AssetId("scan") else id)
                FileDef(id, FileDetails(folder, id.value, StoryDate(2031, 3, 3)), source, gate)
            }
        val folders = listOf("locked", "open").map { FileFolder(it, it) }

        fun line(pc: Int) = StoryLine(header.season, header.episode, pc)
        val door = LockDef.Door.Folder("locked")
        val asked = ops.indexOf(Op.Ask(questions.indexOfFirst { it.tool == "lock" }))
        val shut = LockDef("shut", LockPad(LockPad.Kind.DIGITS, 4, emptySet()), 1, door, line(asked))
        val photo = Photo(shots.last(), PhoneId("own"), at = line(lines[roll(lines.size)]))
        val tables =
            mapOf(
                LockTable.TABLE.name to LockTable.TABLE.encode(LockTable(listOf(shut))),
                PhotoTable.TABLE.name to PhotoTable.TABLE.encode(PhotoTable(emptyList(), listOf(photo))),
            )
        val title = mini.title.copy(files = FileDirectory(folders, files))
        return title to EpisodePack(header, ops, questions, pins = pins, tables = tables)
    }

    private fun one() {
        when (roll(5)) {
            0 -> choice()
            1 -> show()
            else -> guard { thing() }
        }
    }

    private fun thing() {
        when (roll(5)) {
            0 -> ops += Op.Grant(pins[roll(2)].id)
            1 -> ops += Op.Say(people.getValue(false).first(), Body.Media("photo", assets = listOf(shots.first())))
            2 -> show()
            else -> say(false)
        }
    }

    private fun choice() {
        val options =
            List(2) { OptionDef("Answer $it", flags = flags(), outcome = listOf(said(false, "told ${ops.size} $it."))) }
        ask(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Ask", null, options))
    }

    private fun lock() {
        val options =
            listOf(
                OptionDef("Code", targets = listOf(Target.Text("1234"))),
                OptionDef("Other", result = ChoiceResult.WRONG, targets = listOf(Target.Text("4321")), flags = flags()),
            )
        ask(InteractionDef(Presentation.TOOL, "lock", Resolution.COMMIT, "Code?", null, options))
    }

    private fun show() {
        val options =
            listOf(
                OptionDef("This", targets = listOf(target()), flags = flags()),
                OptionDef("That", targets = listOf(target()), flags = flags()),
                OptionDef("Nothing", targets = listOf(Target.Text("nothing"))),
            )
        val resolve = if (roll(3) == 0) Resolution.OPTIONAL else Resolution.COMMIT
        ask(InteractionDef(Presentation.TOOL, "cross", resolve, "Show", null, options))
    }

    private fun target(): Target =
        when (roll(8)) {
            0 -> Target.Pin(pins[roll(2)].id)
            1 -> Target.Hotspot(shots[roll(2)], "spot")
            2 -> Target.Message(thread, Fold.normalize("told ${roll(ops.size)} ${roll(2)}."))
            3 -> Target.Hotspot(AssetId("scan"), "spot")
            4 -> SetOf(setOf(Target.Line(papers[roll(3)], 1), Target.Line(papers[roll(3)], 2)))
            5 -> Details(Target.File(papers[roll(3)]))
            else -> Target.Line(papers[roll(3)], 1)
        }

    private fun flags() = if (roll(3) == 0) emptyList() else listOf(FlagId("F${roll(3)}"))

    private fun ask(question: InteractionDef) {
        questions += question
        ops += Op.Ask(questions.lastIndex)
    }

    private fun say(mine: Boolean) {
        ops += said(mine, "line ${ops.size}.")
    }

    private fun said(
        mine: Boolean,
        words: String,
    ) = Op.Say(people.getValue(mine).first(), Body.Text(words))

    private fun guard(body: () -> Unit) {
        val at = ops.size
        val flag = FlagExpr(listOf(FlagExpr.Term(FlagId("F${roll(3)}"), roll(2) == 0)))
        ops += Op.JumpUnless(flag, at)
        body()
        ops[at] = Op.JumpUnless(flag, ops.size)
        if (roll(3) == 0) say(true)
    }

    private fun roll(bound: Int): Int = rng.nextInt(bound).also { rng = it.second }.first
}
