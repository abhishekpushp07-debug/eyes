package studio.script.compiler.bind

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult

// Test-only JSON containers for the extracted table validator.
sealed interface JsonElement
class JsonArray(vararg items: JsonElement) : JsonElement, List<JsonElement> by items.toList()
class JsonObject(vararg fields: Pair<String, JsonElement>) : JsonElement, Map<String, JsonElement> by mapOf(*fields)
data class JsonPrimitive(val raw: Any) : JsonElement {
    val content = raw.toString()
    val isString = raw is String
    val intOrNull = content.toIntOrNull()
    val doubleOrNull = content.toDoubleOrNull()
    val longOrNull = content.toLongOrNull()
    val booleanOrNull = content.toBooleanStrictOrNull()
}

internal class DeliveryTableTest {
    private val ref = SourceRef("sample", 7)
    private val peer = ContactId("peer")
    private val inbox = ThreadId("inbox")
    private val option = Option(
        OptionKind.OK, emptyList(), OptionResult.RIGHT, "Alpha", "Peer: \"  x  \" · End", emptyList(), ref,
    )
    private val choice = Item.Choice("?", listOf(option, option.copy(label = "Beta", outcome = "Peer: \"second\"")), ref)
    private fun row(beat: Any = 1, thread: String = "inbox") =
        JsonObject("beat" to JsonPrimitive(beat), "thread" to JsonPrimitive(thread))
    private fun block(data: JsonElement) = BindingBlock(JsonObject("deliver" to data), ref)
    private fun errors(block: BindingBlock) = mutableListOf<Problem>().also {
        BindingFile.validate("choice.option", block, it)
    }
    private fun compile(vararg entries: Pair<String, BindingBlock>, item: Item.Choice = choice) =
        DeliverBinding.bind(
            item,
            BindingBlock(JsonObject("option" to JsonArray(*entries.map { (prefix, option) ->
                JsonObject("at" to JsonPrimitive(prefix), "deliver" to option.data.getValue("deliver"))
            }.toTypedArray())), ref),
            ContactId("me"),
            mapOf("Peer" to peer)::get,
            mapOf(inbox to setOf(peer)),
        )

    @Test
    fun validatedOptionZeroKeepsTheNextBeatHere() {
        val bound = block(JsonArray(row()))
        assertTrue(errors(bound).isEmpty())
        val steps = listOf(DeliverBinding.Step.Incoming(1, inbox, peer, "  x  "), DeliverBinding.Step.Here(2, "End"))
        assertEquals(mapOf(0 to steps), compile("B" to block(JsonArray()), "Al" to bound).getOrNull())
    }

    @Test
    fun rejectWrongShapesBeforeChildrenCanFilterThemOut() {
        val extra = JsonObject("text" to JsonPrimitive("override"))
        val invalid = listOf(
            row(), JsonArray(row(), JsonPrimitive(1)), JsonArray(extra),
            JsonArray(row("1")), JsonArray(row(0)), JsonArray(row(1.5)), JsonArray(row(thread = " ")),
        )
        for (data in invalid) assertTrue(errors(block(data)).any { it.ref == ref })
    }

    @Test
    fun incompleteOrDuplicateOptionsCannotPublishPartialPlans() {
        val good = block(JsonArray(row()))
        for (bad in listOf(JsonObject(), JsonObject("beat" to JsonPrimitive(1)), row(thread = "A B"))) {
            val failure = compile("A" to good, "B" to block(JsonArray(bad)))
            assertEquals(ref, failure.problemsOrEmpty().single().ref)
        }
        assertEquals("BIND_DELIVER_DUPLICATE_OPTION", compile("A" to good, "Alpha" to good).problemsOrEmpty().single().message)
    }

    @Test
    fun sparseAndReorderedBindingsUseTheMatchedOutcome() {
        val route = block(JsonArray(row()))
        val expected = listOf(DeliverBinding.Step.Incoming(1, inbox, peer, "second"))
        assertEquals(mapOf(1 to expected), compile("Be" to route).getOrNull())
        assertEquals(expected, compile("Beta" to route, "A" to route).getOrNull()?.get(1))
        assertEquals(emptyMap(), compile().getOrNull())
    }

    @Test
    fun ambiguousMissingOrBlankPrefixRejectsAllRoutes() {
        val route = block(JsonArray(row()))
        val item = choice.copy(options = choice.options + option.copy(label = "Alpine"))
        for (prefix in listOf("Al", "alpha", "", " ")) {
            val failure = compile("B" to route, prefix to route, item = item).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, failure.code)
            assertEquals(ref, failure.ref)
        }
        val missing = BindingBlock(JsonObject("option" to JsonArray(route.data)), ref)
        val result = DeliverBinding.bind(choice, missing, ContactId("me"), { peer }, mapOf(inbox to setOf(peer)))
        assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, result.problemsOrEmpty().single().code)
    }
}
