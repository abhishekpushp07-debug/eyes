package studio.apps.chat

import studio.apps.chat.thread.ReadTracking
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import kotlin.test.Test

/** Reproduces current behavior. A correct episode-aware VM should instead reject the stale input. */
internal class CarriedPinAliasProbeTest {
    private val root = "build/titles/mini"
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    private fun episode(name: String) = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/$name.pack")).getOrNull())
    private val seed: studio.script.model.ir.SeedEntry = checkNotNull(title.seeds).entries.first()
    private val thread = seed.thread
    private val enter = Op.Enter(OpContext.InThread(thread))
    private val player = World.start(title, episode("e01")).player
    private val livePin = PlayerPin(thread, 1)
    private val seedPin = PlayerPin(thread, seed.seq.toInt())

    private val firstPack = EpisodePack(
        episode("e01").header,
        listOf(
            enter,
            Op.Say(seed.sender, Body.Text("previous")),
            Op.Say(player, Body.Text("continue")),
            Op.Lock("end", true),
        ),
    )
    private val second = EpisodePack(
        episode("e02").header,
        listOf(enter, Op.Say(seed.sender, Body.Text("current")), Op.Ask(0), Op.Lock("end", true)),
        listOf(
            InteractionDef(
                Presentation.TOOL, "search", Resolution.COMMIT, "select", null,
                listOf(
                    OptionDef("current", targets = listOf(Target.Message(thread, "current"))),
                    OptionDef("archive", targets = listOf(Target.Message(thread, seed.text))),
                ),
            ),
        ),
    )

    private fun World.row(pin: PlayerPin) = threads.getValue(pin.thread).items.single { it.seq == pin.seq } as Item.Bubble

    private fun resolve(pack: EpisodePack, state: Step, input: Input): Step {
        val step = checkNotNull(Vm.apply(pack, state.world, input).getOrNull())
        check(step.block != Block.Faulted && Invariants.check(pack, step.world).isEmpty())
        return step
    }

    private val ended = run {
        val opened = Vm.run(firstPack, World.start(title, firstPack))
        check(opened.block == Block.NeedsSend && opened.world.seq == livePin.seq)
        val saved = listOf(livePin, seedPin).fold(opened) { step, pin ->
            resolve(firstPack, step, Input.SavePin(pin.thread, pin.seq))
        }
        resolve(firstPack, saved, Input.Send).also { check(it.block == Block.Ended) }
    }

    private val opened = run {
        val carry = checkNotNull(ended.world.result).carry
        val start = World.start(title, second, carry)
        check(start.seq == 0 && start.episode != ended.world.episode)
        check(start.inventory.playerPins == setOf(livePin, seedPin))
        Vm.run(second, start).also { check(it.block == Block.NeedsChoice(0)) }
    }

    @Test
    fun theOldBookmarkCanIncorrectlySubmitAnUnrelatedNewLineAndPreventsSavingIt() {
        check(ended.world.row(livePin).body != opened.world.row(livePin).body)
        check(Vm.apply(second, opened.world, Input.SavePin(thread, livePin.seq)).getOrNull() == null)
        val chosen = resolve(second, opened, Input.Submit(0, livePin))
        check(chosen.block == Block.Ended && chosen.emits.any { it is Emit.Closed })
        check(chosen.world.pending.attempt(0).settled == 0)
    }

    @Test
    fun theSeedBookmarkStillResolvesToTheSameMessageAcrossEpisodes() {
        check(ended.world.row(seedPin) == opened.world.row(seedPin))
        val chosen = resolve(second, opened, Input.Submit(0, seedPin))
        check(chosen.block == Block.Ended && chosen.world.pending.attempt(0).settled == 1)
    }

    @Test
    fun anUnscopedRouteCanHighlightTheWrongLine() {
        val owners = title.cast.threads.associate { it.id to it.host }
        val rows = opened.world.threads.getValue(thread).items.map { it.seq.toLong() }
        val links = ChatLinks(owners) { rows }
        val route = checkNotNull(links.route(thread, livePin.seq.toLong())).route
        val tracking = ReadTracking(thread, rows, rows.toSet(), route.at, false)
        check(tracking.takeHighlight() == livePin.seq.toLong())
        check(ended.world.row(livePin) != opened.world.row(livePin))
    }
}
