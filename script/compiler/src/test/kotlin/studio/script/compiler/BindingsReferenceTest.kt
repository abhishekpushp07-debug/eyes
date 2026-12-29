package studio.script.compiler

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.StoryTables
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
        val types = StoryTables.all.run { episode.map { it.name to it.row } + title.map { it.name to it.book } }
        for ((name, type) in types) {
            assertEquals(blocks(name, type.descriptor), guide(Fixtures.read("docs/bindings/$name.md")), name)
        }
    }

    @Test
    fun aPageIsHeldAgainstTheBlocksInsideARowToo() {
        val lamp = blocks("lamp", Lamp.serializer().descriptor)
        assertEquals(setOf("id", "at", "moods", "stops", "names", "truth"), lamp["lamp"])
        assertEquals(setOf("at", "seconds"), lamp["lamp.stops"])
        assertEquals(mapOf("lamp.stops" to setOf("at")), guide("| `lamp.stops` | `at` | Where it stands. |"))
    }

    private fun guide(text: String): Map<String, Set<String>> {
        val row = Regex("""\| `([A-Za-z.]+)` \| `([A-Za-z]+)` \|.+""")
        return text
            .lineSequence()
            .mapNotNull { row.matchEntire(it)?.destructured }
            .groupBy({ (block, _) -> block }, { (_, key) -> key })
            .mapValues { (_, keys) -> keys.toSet() }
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
