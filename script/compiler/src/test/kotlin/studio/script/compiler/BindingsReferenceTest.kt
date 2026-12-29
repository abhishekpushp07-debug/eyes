package studio.script.compiler

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.shows
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BindingsReferenceTest {
    @Test
    fun writerGuideCoversEveryAcceptedBindingKeyAndDiagnostic() {
        val text = Fixtures.read("docs/bindings.md")
        assertEquals(BindingFile.keys, guide(text))
        for (code in ProblemCode.entries.filter { it.name.startsWith("BIND_") }) assertContains(text, "`${code.name}`")
    }

    @Test
    fun everyStoryTableHasAPageThatExplainsEachKey() {
        for (table in StoryTables.all.run { episode + title }.map { it.table }) {
            assertEquals(blocks(table), guide(Fixtures.read("docs/bindings/${table.name}.md")), table.name)
        }
    }

    @Test
    fun aPageIsHeldAgainstTheBlocksInsideARowToo() {
        val lamp = blocks(StoryTable("lamps", Lamps.serializer()))
        assertEquals(setOf("lamp", "lamp.stops", "lamps"), lamp.keys)
        assertEquals(setOf("wires"), lamp["lamps"])
        assertEquals(setOf("id", "at", "moods", "stops", "names", "truth"), lamp["lamp"])
        assertEquals(setOf("at", "seconds"), lamp["lamp.stops"])
        assertEquals(mapOf("lamp.stops" to setOf("at")), guide("| `lamp.stops` | `at` | Where it stands. |"))
    }

    @Test
    fun everyFileATableNamesSaysWhatItIs() {
        for (table in StoryTables.all.run { episode + title }.map { it.table }) {
            assertEquals(
                emptyList(),
                nameless(table.name, table.format.descriptor),
                "Say @Shows(kind), or a missing file is never noticed",
            )
        }
        assertEquals(listOf("scenes.scene.wall"), nameless("scenes", Careless.serializer().descriptor))
    }

    /** Fields that hold an asset id and do not say of what. */
    private fun nameless(
        path: String,
        type: SerialDescriptor,
        shown: Boolean = false,
    ): List<String> =
        when {
            type.serialName.removeSuffix("?") == "studio.kernel.AssetId" -> {
                if (shown) emptyList() else listOf(path)
            }

            type.kind == StructureKind.LIST || type.kind == StructureKind.MAP -> {
                nameless(path, type.elementDescriptors.last(), shown)
            }

            type.kind == StructureKind.CLASS -> {
                type.elementNames.withIndex().flatMap { (index, key) ->
                    nameless("$path.$key", type.getElementDescriptor(index), type.shows(index) != null)
                }
            }

            else -> {
                emptyList()
            }
        }

    private fun guide(text: String): Map<String, Set<String>> {
        val row = Regex("""\| `([A-Za-z.]+)` \| `([A-Za-z]+)` \|.+""")
        return text
            .lineSequence()
            .mapNotNull { row.matchEntire(it)?.destructured }
            .groupBy({ (block, _) -> block }, { (_, key) -> key })
            .mapValues { (_, keys) -> keys.toSet() }
    }

    /** Every field of the type that holds rows is a block of its own. The rest stands under the name of the table. */
    private fun blocks(table: StoryTable<*>): Map<String, Set<String>> {
        val type = table.format.descriptor
        if (type.kind == StructureKind.MAP) return blocks(table.name, type)
        val (rows, single) =
            type.elementNames.zip(type.elementDescriptors).partition { (key, child) -> blocks(key, child).isNotEmpty() }
        val own = single.mapTo(mutableSetOf()) { it.first }
        return rows.fold(if (own.isEmpty()) emptyMap() else mapOf(table.name to own)) { all, (key, child) ->
            all + blocks(key, child)
        }
    }

    private fun blocks(
        name: String,
        type: SerialDescriptor,
    ): Map<String, Set<String>> =
        when (type.kind) {
            StructureKind.LIST, StructureKind.MAP -> {
                blocks(name, type.elementDescriptors.last())
            }

            StructureKind.CLASS -> {
                val inner =
                    type.elementNames.zip(type.elementDescriptors).map { (key, child) ->
                        blocks("$name.$key", child)
                    }
                inner.fold(mapOf(name to type.elementNames.toSet())) { all, next -> all + next }
            }

            else -> {
                emptyMap()
            }
        }
}
