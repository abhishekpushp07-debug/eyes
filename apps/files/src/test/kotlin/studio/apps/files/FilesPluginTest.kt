package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.files.list.FilesList

class FilesPluginTest {
    @Test
    fun searchAndOpenExcludeLockedFilesEvenIfAnOldResultReturns() {
        val files = listOf("always" to null, "later" to "event")

        fun project(reveals: Set<String>) =
            FilesList.project(files, { it.first }) { it.second == null || it.second in reveals }
        val before = project(emptySet())
        assertNull(before.find("later"))
        val results =
            before.search("term") { _, ids ->
                assertEquals(setOf("always"), ids)
                listOf("later", "always", "always")
            }
        assertEquals(files.take(FIRST), results)
        val after = project(setOf("event"))
        assertEquals(files, after.entries)
        assertEquals(files.last(), after.find("later"))
        assertNull(before.find("later"))
    }

    @Test
    fun emptyArchiveAndBlankInputNeverIssueAnUnscopedQuery() {
        val files = listOf("private")
        val locked = FilesList.project(files, { it }) { false }
        val visible = FilesList.project(files, { it }) { true }
        assertEquals(emptyList<String>(), locked.search("query") { _, _ -> error("unscoped query") })
        assertEquals(files, visible.search(" ") { _, _ -> error("blank query") })
    }

    private companion object {
        const val FIRST = 1
    }
}
