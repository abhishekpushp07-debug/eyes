// Ten agreed reveal prefixes and one exchange boundary, before the first proof.
@file:Suppress("MagicNumber")

package studio.apps.chat

import studio.apps.chat.composer.BottomKind
import studio.apps.chat.timeline.RowKind
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures

internal class ExchangePlan {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val path = "build/titles/$id"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e01.pack")).getOrNull())
    val words = Lexicons.layered(title.lexicon).value
    val inputs = mutableListOf<Input>()
    val samples = setOf(5, 9, 17, 25, 40, 42, 44, 49, 61, 62)
    private val worlds = mutableListOf<World>()
    val hash: String

    init {
        var step = Vm.run(pack, World.start(title, pack))
        while (true) {
            check(inputs.size < 40)
            worlds.add(step.world)
            val block = step.block
            val next =
                if (block == Block.NeedsSend) {
                    Input.Send
                } else {
                    check(block is Block.NeedsChoice)
                    val decision = pack.interactions[block.interaction]
                    if (decision.present == Presentation.PROOF) break
                    val option = decision.options.indexOfFirst { it.result == ChoiceResult.RIGHT }
                    check(option >= 0)
                    if (decision.present == Presentation.TOOL) {
                        check(decision.tool == "clock")
                        clockAnswer(block.interaction, option, decision.options[option].targets.single())
                    } else {
                        Input.Choose(block.interaction, option)
                    }
                }
            step = checkNotNull(Vm.apply(pack, step.world, next).getOrNull())
            inputs.add(next)
        }
        check(step.world.seq == samples.max())
        hash = WorldHash.of(step.world)
    }

    /** Deduction clocks show the player options. A time window still uses the mounted keypad. */
    private fun clockAnswer(
        index: Int,
        option: Int,
        target: Target,
    ): Input =
        when (target) {
            is Target.Pick -> Input.Choose(index, option)
            is Target.Time -> Input.Submit(index, Target.Time(target.from, target.from))
            else -> error("Unexpected clock target")
        }

    fun checkpoint(state: SessionState): UiCheckpoint {
        val screen = state.director
        val focus = screen.focus as OpContext.InThread
        val expected = RevealedWorld(worlds[state.committedInputs], screen.revealed, pack)
        val pending = expected.interaction.takeIf { screen.mode == DirectorMode.IDLE }
        val owner = pending?.anchor?.thread ?: focus.id
        val bottom =
            when {
                pending?.present == Presentation.REPLY -> BottomKind.OPTIONS
                pending?.present == Presentation.PROOF && owner == focus.id -> BottomKind.PROOF
                else -> BottomKind.COMPOSER
            }
        val typing = screen.typing[focus]?.contact
        val sender = title.cast.contacts.firstOrNull { it.id == typing && it.typing.indicator }
        val tail =
            expected
                .items(focus)
                .takeLast(if (sender != null) 2 else 3)
                .map {
                    check(it is Item.Bubble)
                    val kind = if (it.body is Body.Text) RowKind.BUBBLE else RowKind.MEDIA
                    VisibleMessage(kind, it.from)
                }.toMutableList()
        if (sender != null) tail.add(VisibleMessage(RowKind.TYPING, sender.id))
        return UiCheckpoint(focus.id, tail, bottom, checkNotNull(expected.storyClock).clock, badges(expected, state))
    }

    private fun Item.incoming(player: ContactId): Boolean =
        when (this) {
            is Item.Bubble -> from != player
            is Item.Deleted -> from != player
            else -> false
        }

    private fun badges(
        expected: RevealedWorld,
        state: SessionState,
    ): Map<AppId, Int> {
        val apps = title.manifest.apps.filter { it.kind == "chat" || it.kind == "messages" }
        val totals = apps.associate { it.id to 0 }.toMutableMap()
        val player = worlds.first().player
        for (thread in title.cast.threads) {
            if (thread.kind == ThreadKind.ARCHIVE || thread.host !in totals) continue
            val seen = state.readThrough[thread.id] ?: Int.MIN_VALUE
            val messages = expected.items(OpContext.InThread(thread.id))
            val unread =
                messages.count {
                    it.seq >= 0 && it.seq > seen && it.incoming(player)
                }
            totals[thread.host] = totals.getValue(thread.host) + unread
        }
        val others = exchangeApps.map { it.kind }
        for (app in title.manifest.apps.filter { it.kind in others }) {
            totals[app.id] = state.director.notices.count { it.context == OpContext.InApp(app.id) }
        }
        return totals
    }
}
