package studio.engine

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

internal class JournalTest {
    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }

    private val pin = checkNotNull(PinId.of("P01").getOrNull())
    private val thread = checkNotNull(ThreadId.of("desk").getOrNull())

    @Test fun appendPreservesSnapshotsAndAllCommandsAreCanonical() {
        val values = mutableListOf(SECOND, FIRST)
        val fill = Input.Fill(FIRST, values)
        values.clear()
        assertEquals(listOf(SECOND, FIRST), fill.values)
        val commands =
            listOf(
                Input.Send,
                Input.Choose(FIRST, SECOND),
                Input.Present(FIRST, pin),
                Input.Submit(SECOND, FIRST),
                fill,
                Input.PinIt(pin),
                Input.SavePin(thread, SECOND),
                Input.DropPin(thread, SECOND),
                Input.Act(SECOND),
                Input.Dismiss(SECOND),
                Input.Hint(SECOND),
                Input.Timeout(FIRST),
            )
        val empty = Journal()
        val journal = commands.fold(empty, Journal::append)
        val reconstructed = commands.map(::roundTrip).fold(Journal(), Journal::append)
        assertNotSame(empty, journal)
        assertTrue(empty.inputs.isEmpty())
        assertEquals(commands, journal.inputs)
        assertEquals(journal, reconstructed)
        assertEquals(journal.hashCode(), reconstructed.hashCode())
    }

    @Test fun bothOldAndNewTargetReferencesReplay() {
        val submit = """{"type":"submit","interaction":1,"target":0}"""
        val act = """{"type":"act","target":0}"""
        assertEquals(Input.Submit(SECOND, FIRST), Json.decodeFromString(Input.serializer(), submit))
        assertEquals(Input.Act(FIRST), Json.decodeFromString(Input.serializer(), act))
        roundTrip(Input.Submit(SECOND, thread, FIRST))
        roundTrip(Input.Act(Target.Thread(thread)))
    }

    @Test fun damagedReferencesAreRejected() {
        for (command in listOf(Input.PinIt(pin), Input.DropPin(thread, SECOND))) {
            val encoded = CanonicalJson.encode(Input.serializer(), command).decodeToString()
            val bad = encoded.replace("P01", " ").replace("desk", " ")
            assertFailsWith<SerializationException> { Json.decodeFromString(Input.serializer(), bad) }
        }
    }

    private fun roundTrip(command: Input): Input {
        val bytes = CanonicalJson.encode(Input.serializer(), command)
        val decoded = Json.decodeFromString(Input.serializer(), bytes.decodeToString())
        assertEquals(command, decoded)
        assertContentEquals(bytes, CanonicalJson.encode(Input.serializer(), decoded))
        return decoded
    }
}
