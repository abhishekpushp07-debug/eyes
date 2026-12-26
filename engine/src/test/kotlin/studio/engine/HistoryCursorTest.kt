package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ProofRules
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SayMeta
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// Explicit instruction positions distinguish a consumed line from a generated reply.
@Suppress("MagicNumber")
internal class HistoryCursorTest {
    private val sender = Contact(ContactId("sender"), "A", brushOffs = listOf("No"), exhausted = "Done")
    private val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val chat = ThreadDef(ThreadId("one"), "A", ThreadKind.CHAT, "A", AppId("chat"))
    private val cast = Cast(listOf(player, sender), listOf(chat))
    private val manifest =
        TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), proof = ProofRules(patience = 1))
    private val entry = CatalogEntry.from(manifest)
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2026, 1, 1), "", contentHash = "hash")

    private val pin = PinId("P01")
    private val photo = Op.Say(player.id, Body.Media("photo"))
    private val proof = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Proof", null, emptyList())
    private val option = OptionDef("Reply", say = "Yes", outcome = listOf(Op.Say(player.id, Body.Text("Yes")), photo))
    private val reply = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Reply", null, listOf(option))

    @Test
    fun onlyDispatchedBubblesAdvanceAndOnlyTheMainPhotoHasAnOrigin() {
        val ops =
            listOf(
                Op.Say(sender.id, Body.Text("Scene"), StoryInstant(90L)),
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(sender.id, Body.Text("Ask")),
                Op.Ask(0),
                photo,
                Op.Ask(1),
                Op.Say(player.id, Body.Text("Old"), StoryInstant(10L), SayMeta(dated = true)),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(header, ops, listOf(proof, reply))
        val start = World.start(title, pack, Carry(inventory = Inventory().grant(pin, 0)))
        val journal = Journal().append(Input.Present(0, pin)).append(Input.Send).append(Input.Choose(1, 0))
        val visited = mutableListOf<Int>()
        val added = mutableListOf<Emit.ItemAdded>()
        val replay =
            Replayer.replay(pack, start, journal) {
                visited.addAll(it.visited)
                it.emits.filterIsInstanceTo(added)
            }
        val step = assertIs<ReplayResult.Finished>(replay).step
        assertEquals(Block.Ended, step.block)
        assertEquals(ops.indices.toList(), visited)
        assertEquals(listOf(4), added.mapNotNull { it.mediaOrigin?.operation })
        val history = assertNotNull(Replayer.history(pack, start, journal))
        assertTrue(history == step.world)
        assertEquals(StoryInstant(90L), history.clock)
        val rows =
            history.threads
                .getValue(chat.id)
                .items
                .filterIsInstance<Item.Bubble>()
        val opening = listOf("Ask", "No", "Done").map { Body.Text(it) }
        val closing = listOf(photo.body, Body.Text("Yes"), photo.body, Body.Text("Old"))
        assertEquals(opening + closing, rows.map { it.body })
    }
}
