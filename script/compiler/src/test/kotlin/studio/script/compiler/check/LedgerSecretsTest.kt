package studio.script.compiler.check

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.kernel.ProblemCode
import studio.script.compiler.BookTitle
import studio.script.compiler.CompileOptions
import studio.script.compiler.SmallTitle
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.SpoilerScan
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The packs of `p61` as they are written, taken apart. */
internal class LedgerSecretsTest {
    private val title = BookTitle("p61")
    private val files = Emitter.prepare(title.source, CompileOptions()).files

    private fun trees(): List<JsonElement> =
        (files - TITLE).values.map {
            Json.parseToJsonElement(assertNotNull(PackCodec.V1.decode(it).getOrNull()).encode().decodeToString())
        }

    private fun keys(node: JsonElement): Set<String> =
        when (node) {
            is JsonObject -> node.keys + node.values.flatMap(::keys)
            is JsonArray -> node.flatMap(::keys).toSet()
            else -> emptySet()
        }

    @Test
    fun noPackHoldsAWordFromTheWritersDesk() {
        assertEquals(EPISODES, trees().size)
        val secrets = LedgerSecrets.of(listOf(title.checked))
        assertEquals(setOf(MEETING, COAT, WINDOW), secrets.keys)
        for (tree in trees()) {
            for (words in secrets.keys) assertTrue(words !in tree.toString(), words)
            assertEquals(emptySet(), keys(tree) intersect setOf("forged", "covers", "against", "acts", "held", "false"))
        }
    }

    @Test
    fun aPackThatHoldsTheWordsOfAFactIsRefusedByItsLineAndWithoutThem() {
        val pack = assertNotNull(TitlePack.decode(files.getValue(TITLE)).getOrNull())
        val leaky = pack.copy(lexicon = pack.lexicon + ("greeting" to "So: when Joss comes to the weighbridge, wait."))
        val problem = scan(leaky).single()
        assertEquals(ProblemCode.PACK_PRIVATE_TEXT, problem.code)
        assertEquals("book/ledger.toml" to LINE, problem.ref?.let { it.file to it.line })
        assertTrue("weighbridge" !in problem.message)
        assertEquals(
            emptyList(),
            scan(
                pack.copy(
                    lexicon =
                        pack.lexicon + ("greeting" to "Joss sleeps in the brick kiln"),
                ),
            ),
        )
    }

    @Test
    fun whatAnAnswerBringsOrAnotherSeasonSaysIsNoSecret() {
        val boot = "The key is in the old blue boot by the door"
        val book = "[[fact]]\nid = \"key\"\nis = \"$boot\"\n"

        fun season(outcome: String) =
            SmallTitle("@ Tove\n09:00 Tove: Well?\n? Ask?\n- [ok] Ask => Tove: \"$outcome\"").with("ledger" to book)
        val silent = season("Look for it yourself.")
        val said = season("$boot.")
        assertEquals(setOf(boot), LedgerSecrets.of(listOf(silent)).keys)
        assertEquals(emptySet(), LedgerSecrets.of(listOf(said)).keys)
        assertEquals(emptySet(), LedgerSecrets.of(listOf(silent, said)).keys)
    }

    private fun scan(pack: TitlePack) =
        SpoilerScan.check(title.source, listOf(title.checked), mapOf(TITLE to pack.encode()), release = true)

    private companion object {
        const val TITLE = "title.pack"
        const val EPISODES = 3
        const val MEETING = "When Joss comes to the weighbridge"
        const val WINDOW = "Odell reads along on the phone that brought the eighty"
        const val COAT = "The coat with the gloves in its pockets hangs in Odell's window"
        const val LINE = 4
    }
}
