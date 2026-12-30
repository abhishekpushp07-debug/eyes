package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.tomlj.Toml
import studio.script.compiler.bind.BindingEdit
import studio.script.compiler.bind.BindingWriter
import studio.script.compiler.bind.Stroke
import studio.script.compiler.read.TomlSource
import java.nio.file.Files
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Many edits nobody chose, on every binding file as it is and as a careless hand could have left it. */
class BindingWriterRandomTest {
    /** One edit and what the file has to say after it, worked out without the pen. */
    private class Case(
        val edit: BindingEdit,
        val wanted: JsonObject,
        val fresh: Boolean,
    )

    @Test
    fun twoThousandEditsChangeWhatTheyNameAndNoOtherByte() {
        // A file of notes alone has nothing to edit.
        val texts =
            bindingFiles().map(Files::readString).map { it to dataOf(it) }.filter { rowsOf(it.second).size > ONE }
        val random = Random(SEED.toLong())
        val changed = List(EDITS) { number -> edited(texts[number % texts.size], random, number) }
        val refused = changed.count { it == null }
        assertTrue(changed.count { it == true } > EDITS - EDITS / WORN, "$refused refused of $changed")
        assertTrue(refused < EDITS / VALUES / VALUES, "$refused edits refused")
    }

    /** Whether the edit changed the file, or null when it was refused for the sake of a note. */
    private fun edited(
        plain: Pair<String, JsonObject>,
        random: Random,
        number: Int,
    ): Boolean? {
        // A note between the lines of a long text would be more text, so such a file stays as it is.
        val text = if (random.rarely() || LONG_TEXT in plain.first) plain.first else worn(plain.first, random)
        assertTrue(dataOf(text) == plain.second, "edit $number begins with a file that says something else")
        val case = case(plain, random)
        val outcome = BindingWriter.put(text, case.edit)
        val written = outcome.getOrNull()
        if (written == null) {
            val list =
                !case.fresh &&
                    case.edit.cells.values
                        .single() is JsonArray
            assertTrue(
                list && NOTE in text,
                "edit $number of ${case.edit.row} ${outcome.problemsOrEmpty().first().message}",
            )
            return null
        }
        assertTrue(dataOf(written) == case.wanted, "edit $number says something else, ${case.edit.row}")
        outside(text, written, case, number)
        val stroke = Stroke.between(text, written)
        assertTrue(stroke.undo(written).getOrNull() == text, "edit $number does not come back")
        assertTrue(stroke.on(text).getOrNull() == written, "edit $number")
        return written != text
    }

    /** New words may only be added. A changed cell may only change between its equals sign and the end of its value. */
    private fun outside(
        old: String,
        new: String,
        case: Case,
        number: Int,
    ) {
        for ((before, after) in notes(old).zip(notes(new))) {
            val (words, note) = before
            val (now, same) = after
            assertEquals(note, same, "edit $number lost or moved a note")
            if (now.grewFrom(words)) continue
            assertTrue(!case.fresh, "edit $number took something from the words before a note")
            val (key, value) =
                case.edit.cells.entries
                    .single()
            assertTrue(keeps(items(words), items(now), key, value), "edit $number parted a note from its words")
        }
        assertEquals(notes(old).size, notes(new).size, "edit $number")
        val head = old.commonPrefixWith(new).length
        val tail = old.drop(head).commonSuffixWith(new.drop(head)).length
        if (case.fresh) return assertEquals(old.length, head + tail, "edit $number took something away")
        if (old == new) return
        val key =
            case.edit.cells.keys
                .single()
        val place = checkNotNull(Toml.parse(old).inputPositionOf("${case.edit.row}.$key".removePrefix("."), old))
        val value = old.indexOf('=', place)
        assertTrue(head > value, "edit $number changed something before its value")
        val last = old.length - tail
        val next = NEXT.find(old, value)?.range?.first ?: old.length
        assertTrue(
            last <= next,
            "edit $number of ${case.edit} changed something behind its value: ${old.substring(place, last)}",
        )
    }

    /** One new piece in front, behind or inside, as in a row that stands in braces, and nothing taken away. */
    private fun String.grewFrom(words: String): Boolean {
        val start = commonPrefixWith(words)
        return drop(start.length).endsWith(words.drop(start.length))
    }

    /** Before a note stand rows in braces that differ in the changed cell alone, or items of the list that was changed. */
    private fun keeps(
        before: List<JsonElement>,
        after: List<JsonElement>,
        key: String,
        value: JsonElement,
    ): Boolean {
        val rows = before.filterIsInstance<JsonObject>()
        if (rows.isNotEmpty()) return rows.map { it - key } == after.map { (it as? JsonObject)?.minus(key) }
        return value is JsonArray && after.containsAll(before.filter(value::contains))
    }

    /** The items of a list that stand on one line. */
    private fun items(line: String): List<JsonElement> {
        val list =
            TomlSource
                .parse("bind.toml", "x = [$line]")
                .getOrNull()
                ?.data
                ?.get("x")
        return (list as? JsonArray).orEmpty()
    }

    /** Every note after the item or the key it stands behind. An item that got a sister may have a comma more. */
    private fun notes(text: String): List<Pair<String, String>> =
        text.lines().filter { NOTE in it }.map { line ->
            val before = line.substringBefore(NOTE).trim().removeSuffix(",")
            val key = KEY.find(before)?.value
            (key ?: before) to line.substringAfter(NOTE)
        }

    private fun case(
        plain: Pair<String, JsonObject>,
        random: Random,
    ): Case {
        val (text, data) = plain
        val (path, row) = random.one(rowsOf(data).drop(ONE))
        val value = value(random)
        return when (random.nextInt(KINDS)) {
            CELL -> {
                // What stands in braces, or is a row, has cells of its own.
                val lists =
                    row.filterValues { value ->
                        value !is JsonObject && (value as? JsonArray)?.any { it is JsonObject } != true
                    }
                // A cell that stands as a table of its own, `[field.watch]`, is changed cell by cell. The pen says so.
                val table = path.replace(Regex("""\[\d+]"""), "")
                val keys = lists.keys.filter { "[$table.$it]" !in text }
                // A row that holds rows alone has no cell of its own to change.
                if (keys.isEmpty()) return case(plain, random)
                val key = random.one(keys)
                val new = near(row.getValue(key), random)
                Case(BindingEdit(path, mapOf(key to new)), data.set(path, JsonObject(row + (key to new))), false)
            }

            NEW_CELL -> {
                val cells = mapOf("new" to value, "other key" to value(random))
                Case(BindingEdit(path, cells), data.set(path, JsonObject(row + cells)), true)
            }

            NEW_ROW -> {
                val table = path.substringBeforeLast('[')
                val index =
                    rowsOf(data).count { (name) ->
                        name.substringBeforeLast('[') == table && name.endsWith(']')
                    }
                fresh(data, "$table[$index]", value)
            }

            else -> {
                fresh(data, "$path.unheard[0]", value)
            }
        }
    }

    private fun fresh(
        data: JsonObject,
        path: String,
        value: JsonElement,
    ): Case {
        val row = JsonObject(mapOf("id" to value, "within" to JsonArray(listOf(JsonObject(mapOf("a" to value))))))
        return Case(BindingEdit(path, row), data.set(path, row), true)
    }

    /** The document with [row] at [path], by hand. */
    private fun JsonElement?.set(
        path: String,
        row: JsonObject,
    ): JsonObject {
        val table = this as? JsonObject ?: JsonObject(emptyMap())
        val key = path.substringBefore('[')
        val index = path.substringAfter('[').substringBefore(']').toInt()
        val rest = path.substringAfter(']').removePrefix(".")
        val rows = (table[key] as? JsonArray).orEmpty().toMutableList()
        val new = if (rest.isEmpty()) row else rows[index].set(rest, row)
        if (index == rows.size) rows.add(new) else rows[index] = new
        return JsonObject(table + (key to JsonArray(rows)))
    }

    private fun value(random: Random): JsonElement =
        random.one(
            listOf(
                JsonPrimitive(random.nextInt()),
                JsonPrimitive(random.nextDouble()),
                JsonPrimitive(random.nextBoolean()),
                JsonArray(List(random.nextInt(VALUES)) { JsonPrimitive(words(random)) }),
                JsonPrimitive(words(random)),
            ),
        )

    /** A list keeps some of its items, so that the pen has to find out which. */
    private fun near(
        old: JsonElement,
        random: Random,
    ): JsonElement {
        if (old !is JsonArray) return value(random)
        val kept = old.filter { random.nextInt(VALUES) > ONE }.toMutableList()
        repeat(random.nextInt(WORN)) { kept.add(random.nextInt(kept.size + ONE), JsonPrimitive(words(random))) }
        return JsonArray(kept)
    }

    private fun Random.rarely() = nextInt(WORN) < ONE

    private fun <T> Random.one(from: List<T>): T = from[nextInt(from.size)]

    private fun words(random: Random): String =
        List(random.nextInt(LETTERS.length)) { LETTERS[random.nextInt(LETTERS.length)] }.joinToString("")

    /** The same file with notes, indents, open lists, empty lines and foreign line ends. */
    private fun worn(
        text: String,
        random: Random,
    ): String {
        val note = { "$NOTE ${random.nextInt()}, 'quoted\" = [x]" }
        val lines =
            text.lines().flatMap { line ->
                val list = LIST.matchEntire(line)?.takeIf { random.rarely() }
                val shown = if (list == null) listOf(line) else open(list, random, note)
                val noted = if (line.isNotEmpty() && !line.startsWith('#') && random.rarely()) note() else ""
                val above = listOf("", "  ${note()}", note()).filter { random.nextInt(RARE) < ONE }
                above + shown.dropLast(ONE) + (shown.last() + noted)
            }
        val body = lines.joinToString(if (random.nextBoolean()) "\r\n" else "\n")
        return if (random.nextBoolean()) body.trimEnd() else body
    }

    private fun open(
        list: MatchResult,
        random: Random,
        note: () -> String,
    ): List<String> {
        val (key, items) = list.destructured
        val close = if (random.nextBoolean()) "  ]" else "]"
        val lines = ITEM.findAll(items).map { "    ${it.value}," }.toList()
        return listOf("$key = [") + lines.dropLast(ONE) + (lines.last().removeSuffix(",") + note()) + close
    }

    private fun org.tomlj.TomlTable.inputPositionOf(
        path: String,
        text: String,
    ): Int? {
        var table = this
        val steps = path.split('.')
        for (step in steps.dropLast(ONE)) {
            val rows = table.getArray(step.substringBefore('[')) ?: return null
            table = rows.getTable(step.substringAfter('[').removeSuffix("]").toInt())
        }
        val at = table.inputPositionOf(listOf(steps.last())) ?: return null
        val line = text.split('\n').take(at.line() - ONE).sumOf { it.length + ONE }
        return line + at.column() - ONE
    }

    private companion object {
        const val SEED = 20261229
        const val LONG_TEXT = "\"\"\""
        const val EDITS = 2000
        const val ONE = 1
        const val WORN = 4
        const val RARE = 12
        const val KINDS = 5
        const val VALUES = 6
        const val CELL = 0
        const val NEW_CELL = 1
        const val NEW_ROW = 2
        const val NOTE = " #~"
        const val LETTERS = "aB1 '\"\\#=[]{},.\n\té٤"
        val LIST = Regex("""(targets|coords|assets|pages) = \[(.+)]""")
        val ITEM = Regex("""'[^']*'|"(?:[^"\\]|\\.)*"|[^,\s'"]+""")
        val KEY = Regex("""^(\[.*|]|\w+ =)""")
        val NEXT = Regex("""\n[ \t]*([\w"'-]+[ \t]*=|\[\[)|[,{]\s*[\w-]+[ \t]*=""")
    }
}
