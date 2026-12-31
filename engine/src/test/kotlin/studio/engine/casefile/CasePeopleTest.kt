package studio.engine.casefile

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.RevealedWorld
import studio.engine.query.CaseFile
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Whom he has met and who gave him his papers, on a first day of a few lines that ends with a paper. */
internal class CasePeopleTest {
    private val plain = FourDays().title
    private val day = FourDays.packs.first()

    private fun enter(chat: String) = Op.Enter(OpContext.InThread(ThreadId(chat)))

    private fun line(words: String) = day.ops[FourDays.op(FourDays.FIRST, words).op] as Op.Say

    /** The pill of the script that says who sent a document. */
    private fun document(who: String): Op {
        val sent = day.ops.filterIsInstance<Op.Sys>().first { it.event.fields["who"] == "Olm" }
        return sent.copy(event = SysEvent(sent.event.kind, sent.event.fields + ("who" to who)))
    }

    private fun file(
        vararg lines: Op,
        source: String? = null,
        cast: Cast = plain.cast,
    ): CaseFile {
        val ops = lines.toList() + Op.Grant(PinId("P04")) + day.ops.last()
        val direction = source?.let { mapOf("pin.${lines.size}" to JsonObject(mapOf("source" to JsonPrimitive(it)))) }
        val pack = EpisodePack(day.header, ops, pins = day.pins, direction = direction.orEmpty())
        val title = plain.copy(cast = cast)
        val world = Vm.run(pack, World.start(title, pack)).world
        return Book(title, listOf(Chapter(title, RevealedWorld(world, world.seq, pack))), emptyList(), null).caseFile()
    }

    /** The script writes him down under a nickname, and the phone shows no name for him. */
    @Test
    fun aPaperFromANumberComesFromNoName() =
        assertEquals(MASKED, file(enter("unknown"), document("+44 072")).exhibits.single().from)

    /** In between he sends something himself. That is not who gave him the paper. */
    @Test
    fun whatHeSendsHimselfGivesHimNothing() {
        val list = line("I will send you the list")
        val his = list.copy(from = ContactId("ash"), meta = list.meta.copy(sendsItself = true))
        for (own in listOf(his, document("ME"))) {
            assertEquals("Tarn", file(enter("tarn"), list, own).exhibits.single().from, "$own")
        }
    }

    /** The writer named the message that holds it, and somebody wrote more after that. */
    @Test
    fun aPaperLeadsToTheMessageThatHoldsIt() {
        val lines = arrayOf(enter("tarn"), line("I will send you the list"), line("The bus was late"))
        val holds = "message(tarn, 08:50, \"I will send\")"
        val rows = listOf(null, holds).map { file(*lines, source = it).exhibits.single().row }
        assertEquals(listOf(SECOND, FIRST), rows)
    }

    /** Somebody speaks in the room where he picks it up. */
    @Test
    fun whatHeFindsInARoomComesFromNobody() {
        val found = file(Op.Enter(OpContext.InScene), line("You were here first.")).exhibits.single()
        assertNull(found.from)
        assertNull(found.row)
    }

    @Test
    fun theSystemIsNobodyHeHasMet() {
        val group = arrayOf(enter("floor"), line("The blue folder is gone."), line("Not me."))
        val contacts = plain.cast.contacts.map { if (it.id == ContactId("olm")) it.system() else it }
        assertEquals(listOf("Olm", "Tarn"), file(*group).people.map { it.name })
        assertEquals(listOf("Tarn"), file(*group, cast = Cast(contacts, plain.cast.threads)).people.map { it.name })
    }

    /** Nobody answers, and he still knows whom he wrote to. */
    @Test
    fun whomHeWritesToAloneHeHasMet() {
        val first = line("You were here first.")
        val his = first.copy(from = ContactId("ash"), meta = first.meta.copy(sendsItself = true))
        val file = file(enter("olm"), his)
        assertEquals(listOf("Olm" to first.at), file.people.map { it.name to it.met })
        assertEquals(
            listOf(ContactId("olm")),
            file.days
                .single()
                .people
                .toList(),
        )
    }

    private fun Contact.system() = Contact(id, name, aliases, ContactKind.SYSTEM)

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
