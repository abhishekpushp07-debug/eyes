package studio.apps.chat

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatMotionTest {
    private val namedTime = Regex("""\bconst\s+val\s+([A-Z_]+_(?:MS|SPEED))\s*=\s*([0-9_]+)[Lf]?\b""")
    private val row = Regex("""^\| \x60([^|\x60]+)\x60 \| ([^|]+) \|""")

    @Test
    fun everyLocalTimingIsDocumentedWithItsCurrentValue() {
        val source = File("src/main/kotlin/studio/apps/chat")
        val table = File("../../docs/chat-motion.md").readLines().mapNotNull { row.find(it)?.destructured }
        val listed = table.associate { (name, value) -> name to value.trim() }
        assertEquals(table.size, listed.size, "Duplicate motion tokens")
        val tokens =
            source
                .walkTopDown()
                .filter { it.extension == "kt" }
                .flatMap { it.timings() }
                .toList()
        assertTrue(tokens.isNotEmpty(), "No chat source tokens found")
        for ((name, value) in tokens) {
            assertEquals(value, listed[name], "Motion sheet must document $name")
        }
    }

    private fun File.timings() =
        namedTime.findAll(readText()).mapNotNull { match ->
            val (token, digits) = match.destructured
            val duration = digits.replace("_", "").toLong()
            if (token in clockUnits) return@mapNotNull null
            val unit = if (token.endsWith("_SPEED")) "x" else " ms"
            "$nameWithoutExtension.$token" to "$duration$unit"
        }

    private val clockUnits = setOf("ZERO_MS", "SECOND_MS")
}
