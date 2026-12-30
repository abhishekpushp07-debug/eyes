package studio.apps.files

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.list.FileCatalog
import studio.apps.files.list.FileListingState
import studio.apps.files.list.FileQueries
import studio.apps.files.list.catalogScreen
import studio.apps.files.list.fileListing
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val EPISODE = 1
private const val PAGES = 1

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FilesListShotsTest {
    private val queries = FileQueries(EmptyCoroutineContext) { emptyList() }
    private val origin = FileOrigin(SeasonId("s1"), EPISODE)
    private val folder = listOf(FileFolder("work", "Work"), FileFolder("old", "Archive"), FileFolder("media", "Photos"))
    private val files =
        listOf(
            entry("notes", "Dispatch notes", "work", FileContent.Document("notes", origin, PAGES)),
            entry("desk", "Desk register", "work", FileContent.Log("desk", origin)),
            entry("calls", "Calls register", "old", FileContent.Log("calls", origin)),
            entry("chat", "Shift handover", "old", FileContent.OldChat(ThreadId("chat"))),
            entry("photo", "Delivery room", "media", FileContent.Image(AssetId("photo"))),
        )
    private val directory = FileDirectory(folder, files)

    @Test
    fun groupedSearchAndNarration() {
        fileFrames("files-folders") { fileListing(FileCatalog(directory), queries, { true }) }
        val results = FileListingState(directory, queries, "register")
        runBlocking { results.refresh() }
        check(results.ready && !results.empty)
        fileFrames("files-query") { catalogScreen(FileCatalog(directory), results, { true }) }
        fileFrames("files-narration") {
            fileListing(FileCatalog(directory, persistentListOf("Five files are ready.")), queries, { true })
        }
    }

    /** A folder whose lock is still shut holds nothing here. It has its name and a lock, and no search finds it. */
    @Test
    fun aLockedFolderHasANameAndALock() {
        val locked = FileDirectory(folder, files.filterNot { it.details.folder == "old" })
        fileFrames("files-locked") { fileListing(FileCatalog(locked), queries, { true }) }
        val state = FileListingState(locked, queries, "register")
        assertEquals(emptyList(), FileListingState(locked, queries)["old"])
        assertNull(state["old"])
    }

    private fun entry(
        id: String,
        name: String,
        folder: String,
        source: FileContent,
    ) = FileDef(AssetId(id), FileDetails(folder, name, exampleDate), source, FileVisibility.Always)
}
