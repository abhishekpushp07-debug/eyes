package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import kotlin.test.assertEquals

/** A line belongs to the person at its other end, in whatever letters the name is written. */
internal class CallNamesTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    /** Two names that differ in one vowel sign, and nothing in either that an id could keep. */
    @Test
    fun twoCallersWithHindiNamesHaveALineEach() {
        val compiled = fixture.compile(night(call(MEENA) + call(MEENU)), cast = CAST)
        assertEquals(emptyList(), compiled.errors)
        assertEquals(listOf("call-meena" to "meena", "call-meenu" to "meenu"), compiled.lines())
    }

    @Test
    fun theSameTwoRingOnEachOfTwoPhones() {
        val calls = call(MEENA) + call(MEENU)
        val later = calls.map { it.replace("09:01", "09:11") }
        val lines = listOf("# PHONE: Ravi, from 09:00") + calls + "# PHONE: Kavya, from 09:10" + later
        val compiled = fixture.compile(night(lines), cast = CAST)
        assertEquals(emptyList(), compiled.errors)
        val expected =
            listOf("ravi", "kavya").flatMap { phone ->
                listOf("$phone-call-meena" to "meena", "$phone-call-meenu" to "meenu")
            }
        assertEquals(expected, compiled.lines())
    }

    /** What the message about a collision advises has to help. */
    @Test
    fun aDeclaredIdWins() {
        val declared =
            listOf(MEENA to "first", MEENU to "second").joinToString("\n") { (name, id) ->
                val member = if (name == MEENA) "meena" else "meenu"
                """
                [[threads]]
                id = "$id"
                written = "CALL · $name"
                kind = "CALL"
                title = "$name"
                host = "chat"
                members = ["$member"]
                """.trimIndent()
            }
        val compiled = fixture.compile(night(call(MEENA) + call(MEENU)), cast = CAST + declared)
        assertEquals(emptyList(), compiled.errors)
        assertEquals(listOf("first" to "meena", "second" to "meenu"), compiled.lines())
    }

    /** One person, one line, by whichever of the names in the cast the script calls them. */
    @Test
    fun anAliasRingsTheSameLine() {
        for (phone in listOf(emptyList(), listOf("# PHONE: Kavya, from 09:00"))) {
            val compiled = fixture.compile(night(phone + call(MEENA) + call("Mina")), cast = CAST)
            assertEquals(emptyList(), compiled.errors)
            assertEquals(listOf(ContactId("meena"), ContactId("meena")), compiled.calls.map { it.call.with })
            assertEquals(ONE, compiled.lines().distinct().size)
        }
    }

    private fun CompiledCalls.lines(): List<Pair<String, String>> {
        val ids = calls.map { it.call.thread to it.call.with }
        assertEquals(ids.map { it.first }.toSet(), callThreads())
        return ids.map { (line, who) -> line.value to who.value }
    }

    private fun CompiledCalls.callThreads(): Set<ThreadId> =
        title.cast.threads
            .filter { it.kind == ThreadKind.CALL }
            .mapTo(mutableSetOf()) { it.id }

    private fun call(name: String): List<String> =
        listOf(
            "* Incoming voice call · $name",
            "@ CALL · $name",
            "09:01 $name: Hello?",
            "* Voice call ended · $name · 0 min 05 sec",
        )

    private fun night(lines: List<String>): String =
        (listOf("= EP 1 | One | 2 Jan 2030 | Two people ring.") + lines + "! Later.").joinToString("\n")

    private companion object {
        const val ONE = 1
        const val MEENA = "मीना"
        const val MEENU = "मीनू"
        const val CAST =
            """
[[contacts]]
id = "me"
name = "ME"
kind = "ME"

[[contacts]]
id = "ravi"
name = "Ravi"

[[contacts]]
id = "kavya"
name = "Kavya"

[[contacts]]
id = "meena"
name = "$MEENA"
aliases = ["Mina"]

[[contacts]]
id = "meenu"
name = "$MEENU"
"""
    }
}
