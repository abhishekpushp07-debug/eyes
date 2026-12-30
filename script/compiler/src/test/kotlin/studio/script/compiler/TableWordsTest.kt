package studio.script.compiler

import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.serializer
import org.junit.Test
import studio.script.compiler.bind.StoryTables
import studio.script.model.story.Words
import studio.script.model.story.WriterOnly
import kotlin.test.assertEquals

/** A text that nobody marked is a text that stays in one language when the story gets a second one (decision 71). */
internal class TableWordsTest {
    @Test
    fun everyTextInATableSaysWhetherThePlayerReadsIt() {
        val tables = StoryTables.all.run { episode + title }.map { it.table }
        assertEquals(emptyList(), tables.flatMap { unmarked(it.name, it.format.descriptor) }, HINT)
    }

    @Test
    fun aTextIsFoundInARowInAListAndInAMap() {
        val found = listOf("drawer.label", "drawer.notes", "drawer.byName", "drawer.inside.label")
        assertEquals(found, unmarked("drawer", serializer<Drawer>().descriptor))
    }

    private fun unmarked(
        path: String,
        type: SerialDescriptor,
        marked: Boolean = false,
    ): List<String> =
        when {
            type.serialName.removeSuffix("?") == "kotlin.String" -> {
                if (marked) emptyList() else listOf(path)
            }

            type.kind == StructureKind.LIST || type.kind == StructureKind.MAP -> {
                unmarked(path, type.elementDescriptors.last(), marked)
            }

            // The title's own types are Book 1's, and whoever collects its texts knows them.
            type.serialName.startsWith("studio.script.model.Phone") -> {
                emptyList()
            }

            type.kind == StructureKind.CLASS -> {
                type.elementNames.withIndex().flatMap { (index, key) ->
                    val mark = type.getElementAnnotations(index).any { it is Words || it is WriterOnly }
                    unmarked("$path.$key", type.getElementDescriptor(index), mark)
                }
            }

            else -> {
                emptyList()
            }
        }

    @Serializable
    private data class Drawer(
        val label: String,
        val notes: List<String?>,
        val byName: Map<String, String>,
        val inside: List<Paper>,
        @property:Words(false) val key: String,
    )

    @Serializable
    private data class Paper(
        val label: String? = null,
        @property:Words val text: String,
    )

    private companion object {
        const val HINT = "Write @Words before it if the player reads it, else @Words(false)"
    }
}
