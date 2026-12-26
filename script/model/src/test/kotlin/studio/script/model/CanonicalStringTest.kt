package studio.script.model

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContentEquals

internal class CanonicalStringTest {
    @Test
    fun stringBytesMatchJsonForEveryAsciiCharacterAndUnicodeBoundaries() {
        val ascii = ('\u0000'..'\u007F').map { "a$it!" }
        val extra = listOf("", " ", " \t\r\n ", "\"", "\\", "a\\\"b", "null", "true", "-1.20e+6", """{"x":[]}""")
        val unicode = listOf("नमस्ते", "🚀", "\u2028\u2029", "\uD800", "\uDC00")
        for (value in ascii + extra + unicode) {
            val expected = JsonPrimitive(value).toString().encodeToByteArray()
            assertContentEquals(expected, CanonicalJson.encode(String.serializer(), value))
        }
    }

    @Test
    fun repeatedKeysAndValuesKeepTheirEscapingInNestedRows() {
        val row = mapOf("a\"" to "plain", "b\\" to "line\nbreak")
        val rows = listOf(row, row)
        val codec = ListSerializer(MapSerializer(String.serializer(), String.serializer()))
        val expected = Json.encodeToString(codec, rows).encodeToByteArray()
        assertContentEquals(expected, CanonicalJson.encode(codec, rows))
    }

    @Test
    fun equalWidthsAndHashCollisionsCannotReuseDifferentKeys() {
        val rows =
            listOf(
                mapOf("z" to "first", "Aa" to "a"),
                mapOf("BB" to "b", "z" to "second"),
                mapOf("z" to "third", "BB" to "c"),
                emptyMap(),
            )
        val codec = ListSerializer(MapSerializer(String.serializer(), String.serializer()))
        val expected = Json.encodeToString(codec, rows.map { it.toSortedMap() }).encodeToByteArray()
        assertContentEquals(expected, CanonicalJson.encode(codec, rows))
    }
}
