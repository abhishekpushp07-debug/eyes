package studio.script.compiler

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item.Choice
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DeliverBinding.Step
import studio.script.compiler.bind.ReadingBinding
import studio.script.compiler.bind.deliveryRoutes
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.Script
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree

class DeliveryRoutesTest {
    private val peer = ContactId("peer")
    private val inbox = ThreadId("inbox")
    private fun question(line: Int, word: String) = Choice("Select", listOf("Blue", "Green").mapIndexed { i, label ->
        val reply = """Peer: "  $word · $label  " · Local"""
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, reply, emptyList(), SourceRef("test", line + i + 1))
    }, SourceRef("test", line))

    private val first = question(10, "first")
    private val second = question(20, "second")
    private fun table(n: Int, label: String) = """
        [[choice]]
        at = "Select"
        nth = $n
        [[choice.option]]
        at = "$label"
        targets = ["nothing()"]
        deliver = [{ beat = 1, thread = "inbox" }]
    """.trimIndent()

    private val rows = table(2, "Bl") + "\n" + table(1, "Gr")

    private fun read(
        raw: String = rows,
        last: Choice = second,
        absent: Choice? = null,
    ): Outcome<Map<SourceRef, List<Step>>> {
        val path = Files.createTempFile("routes", ".toml")
        val file = try {
            Files.writeString(path, raw)
            BindingFile.read(path)
        } finally {
            Files.deleteIfExists(path)
        }
        val anchors = Anchors(SeasonTree(emptyMap(), null), SeasonEpisode(Script(listOf(first, last))))
        return file.flatMap { source ->
            ReadingBinding.readEpisode(source, anchors, emptyList(), emptySet()) { emptyList() }
        }.flatMap { choices ->
            deliveryRoutes(choices, ContactId("me"), mapOf("Peer" to peer)::get) { choice ->
                mapOf(inbox to if (choice === absent) emptySet() else setOf(peer))
            }
        }
    }

    @Test fun onlyTheMatchedSourceRoutesAcrossReorderedTables() {
        fun steps(text: String) = listOf(Step.Incoming(1, inbox, peer, text), Step.Here(2, "Local"))
        val expected = mapOf(
            first.options[1].ref to steps("  first · Green  "),
            second.options[0].ref to steps("  second · Blue  "),
        )
        assertEquals(expected, read().getOrNull())
    }

    @Test fun laterMemberFailureOrInvalidTypeRejectsTheBatch() {
        val issue = read(absent = first).problemsOrEmpty().single()
        assertTrue(issue.message.startsWith("BIND_DELIVER_NOT_MEMBER"))
        assertTrue(read(rows.replace("beat = 1", "beat = '1'")) is Outcome.Err)
    }

    @Test fun collidingSourcesCannotLeakARouteToAnUnlistedOption() {
        val collision = second.copy(options = listOf(second.options.first(), first.options.last()))
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, read(last = collision).problemsOrEmpty().single().code)
    }
}
