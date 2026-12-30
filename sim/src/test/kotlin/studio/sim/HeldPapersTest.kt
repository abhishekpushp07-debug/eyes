package studio.sim

import studio.engine.query.InHand
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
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
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whatever form an answer has: the robot hands in what lies in a file only while that file is open. */
@Suppress("MagicNumber")
internal class HeldPapersTest {
    private val mini = LocalSimulation.mini
    private val header = mini.episodes.first().header
    private val pin =
        mini.episodes
            .first()
            .pins
            .first()
    private val origin = FileOrigin(header.season, header.episode)
    private val paper = AssetId("paper")
    private val print = AssetId("print")

    private val image = FileContent.Image(print)

    private fun file(gate: FileVisibility): FileDef =
        FileDef(paper, FileDetails("shed", "Paper", StoryDate(2031, 3, 3)), image, gate)

    private fun title(gate: FileVisibility) =
        mini.title.copy(files = FileDirectory(listOf(FileFolder("shed", "Shed")), listOf(file(gate))))

    private fun episode(
        target: Target,
        tool: String = "cross",
        header: PackHeader = this.header,
        vararg lines: Op,
    ): EpisodePack {
        val show = OptionDef("Show it", targets = listOf(target))
        val ask = InteractionDef(Presentation.TOOL, tool, Resolution.RETRY, "Show", null, listOf(show))
        return EpisodePack(header, lines.toList() + Op.Ask(0) + Op.Lock("End", true), listOf(ask), pins = listOf(pin))
    }

    private fun EpisodePack.offered(
        gate: FileVisibility,
        before: InHand? = null,
    ): Boolean {
        val title = title(gate)
        val start = World.start(title, this)
        val step = Vm.run(this, start)
        val hand = InHand(title, this, start, before).after(step)
        return VmMoves.valid(this, step, Rng(1), hand = hand).any { it.right == true }
    }

    private val line = Target.Line(paper, 2)
    private val forms =
        listOf(
            Target.File(paper),
            line,
            LogRowTarget(paper, 2),
            Phrase(line, "key"),
            Details(Target.File(paper)),
            SetOf(setOf(line, Target.Line(paper, 3))),
            Target.Against(ClaimId("x"), line),
            Target.Against(ClaimId("x"), SetOf(setOf(line, Target.Line(paper, 3)))),
            Target.Sequence(listOf(line)),
            Target.Hotspot(paper, "seal"),
            Target.Hotspot(print, "seal"),
            DetailTarget(print, "made"),
        )

    private val say = Op.Narrate(listOf("A word."))

    @Test
    fun everyFormWaitsForItsFile() {
        for (form in forms) {
            assertEquals(
                false,
                episode(form, lines = arrayOf(say)).offered(FileVisibility.AtAnchor(origin, 2)),
                "$form",
            )
            assertEquals(true, episode(form, lines = arrayOf(say)).offered(FileVisibility.AtAnchor(origin, 0)), "$form")
            assertEquals(true, episode(form).offered(FileVisibility.Always), "$form")
            assertEquals(false, episode(form).offered(FileVisibility.Granted(pin.id, header.season)), "$form")
        }
        val granted = episode(line, lines = arrayOf(Op.Grant(pin.id)))
        assertEquals(true, granted.offered(FileVisibility.Granted(pin.id, header.season)))
        assertEquals(false, granted.offered(FileVisibility.Granted(PinId("P99"), header.season)))
        assertEquals(false, granted.offered(FileVisibility.Granted(pin.id, SeasonId("s9"))))
    }

    @Test
    fun aPictureThatAMessageShowedNeedsNoFile() {
        val shut = FileVisibility.AtAnchor(origin, 9)
        val player = World.start(mini.title, mini.episodes.first()).player
        val thread =
            mini.title.cast.threads
                .first()
        val sent = Op.Say(thread.members.first { it != player }, Body.Media("photo", assets = listOf(print)))
        val asked = DetailTarget(print, "made")
        // A message names its files in the head of the pack, by the line that sends them.
        val named = header.copy(assetRefs = listOf(AssetRef(print.value, "image", placeholder = false, op = 1)))
        val chat = Op.Enter(OpContext.InThread(thread.id))
        assertEquals(true, episode(asked, header = named, lines = arrayOf(chat, sent)).offered(shut))
        // A comparison lays its own two pictures on the table.
        val region = Target.Hotspot(print, "seal")
        assertEquals(true, episode(region, tool = "compare").offered(shut))
        assertEquals(false, episode(region).offered(shut))
        // What lies in no file is not for this one to judge.
        assertEquals(true, episode(Target.Hotspot(AssetId("wall"), "seal")).offered(shut))
    }

    @Test
    fun aLineOfAnotherEveningOpensNothingTonightAndStaysOpenAfterwards() {
        val gate = FileVisibility.AtAnchor(origin, 0)
        val next = episode(line, header = header.copy(episode = header.episode.inc()), lines = arrayOf(say))
        assertEquals(false, next.offered(gate))
        val first = episode(line, lines = arrayOf(say))
        val title = title(gate)
        val start = World.start(title, first)
        val before = InHand(title, first, start).after(Vm.run(first, start))
        assertEquals(true, next.offered(gate, before))
    }
}
