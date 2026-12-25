package studio.apps.chat

import org.w3c.dom.Element
import studio.apps.chat.composer.proofFeedback
import studio.engine.director.Cue
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext
import java.io.File
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ProofFeedbackTest {
    private val thread = OpContext.InThread(ThreadId("desk"))

    @Test
    fun onlyOneReleasedConfirmationPlaysAndTheFollowingMessagesAddNothing() {
        val signals = sequence("message.incoming", "proof.confirm", "message.incoming")
        assertEquals(listOf("ui.right", "confirm"), signals)
        assertEquals(emptyList(), sequence("message.incoming", "message.incoming"))
    }

    @Test
    fun aPatienceLossIsOnlyOneRejectionEvenWhenTheQuestionCloses() {
        assertEquals(listOf("reject"), sequence("proof.reject", "message.incoming"))
        assertEquals(emptyList(), sequence("proof", "proof.closed", "proof.near"))
    }

    private val separators = Regex("""\\[nrt]|[^\p{L}\p{N}]+""")
    private val camelCase = Regex("""(?<=[a-z])(?=[A-Z])""")
    private val verdict = Regex("""\b(correct|wrong|right *answer|try *again)\b""", RegexOption.IGNORE_CASE)

    private fun givesAwayAnswer(label: String): Boolean {
        val words = label.replace(separators, " ")
        return verdict.containsMatchIn(words) || verdict.containsMatchIn(words.replace(camelCase, " "))
    }

    @Test
    fun chatKeysDefaultsAndStringResourcesNeverLabelAnAnswer() {
        val lookup = Regex("""\bLexKeys\.([A-Z][A-Z0-9_]*)\b""")
        val referenced =
            File("src/main/kotlin/studio/apps/chat")
                .walkTopDown()
                .filter { it.extension == "kt" }
                .flatMap { file -> lookup.findAll(file.readText()).map { it.groupValues.last() } }
                .toSet()
        assertTrue("PROOF_STRIP" in referenced, "Missing chat proof lookups")
        val families = setOf("CHAT", "LIVE", "MEDIA", "PROOF")
        val defaults = Lexicons.defaults.snapshot()
        val overrides = ProofPacks().title.lexicon
        for (field in LexKeys::class.java.fields) {
            if (field.name !in referenced && field.name.substringBefore('_') !in families) continue
            val key = field.get(null) as String
            for (label in listOfNotNull(field.name, key, defaults.getValue(key), overrides[key])) {
                assertFalse(givesAwayAnswer(label), "Outcome label in ${field.name}: $label")
            }
        }
        val resources = File("src/main/res").walkTopDown()
        for (file in resources.filter { it.extension == "xml" && it.parentFile?.name?.startsWith("values") == true }) {
            for (label in file.inputStream().use(::strings)) {
                assertFalse(givesAwayAnswer(label), "Outcome label in $file: $label")
            }
        }
    }

    private fun strings(input: InputStream): List<String> {
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
        factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
        val root = factory.newDocumentBuilder().parse(input).documentElement
        return root.elements().flatMap { entry ->
            val values =
                when (entry.tagName) {
                    "string" -> listOf(entry.textContent)
                    "item" -> if (entry.getAttribute("type") == "string") listOf(entry.textContent) else emptyList()
                    "plurals", "string-array" -> entry.elements().map { it.textContent }
                    else -> emptyList()
                }
            if (values.isEmpty()) values else values + entry.getAttribute("name")
        }
    }

    private fun Element.elements() = List(childNodes.length, childNodes::item).filterIsInstance<Element>()

    @Test
    fun verdictsAreWordsInTextOrKeysOnly() {
        val xml =
            """
            <resources>
                <!-- correct -->
                <color name="wrong">#fff</color>
                <string name="right_answer"><b>Try</b>—again!</string>
                <string name="isCorrect">WrOnG</string>
            </resources>
            """.trimIndent()
        val labels = xml.byteInputStream().use(::strings)
        assertEquals(listOf("Try—again!", "right_answer", "WrOnG", "isCorrect"), labels)
        assertTrue(labels.all(::givesAwayAnswer))
        assertFalse(givesAwayAnswer("Correction, wrongly, bright answer, retry again"))
    }

    private fun sequence(vararg releases: String): List<String> {
        val events = mutableListOf<String>()
        for (id in releases) Cue(id, thread).proofFeedback(thread, true, events::add)
        return events
    }
}
