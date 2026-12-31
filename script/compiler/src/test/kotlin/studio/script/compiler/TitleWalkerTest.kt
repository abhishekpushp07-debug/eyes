package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.read.TitleWalker
import java.nio.file.FileSystems
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.test.Test
import kotlin.test.assertEquals

class TitleWalkerTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun selectsOnlyManifestScriptBindingAndAssetPaths() {
        val allowed =
            listOf(
                "title.toml",
                "cast.toml",
                "rules.toml",
                "clues.toml",
                "lexicon.toml",
                "seasons/s1/e1.txt",
                "seasons/s1/e1.bind.toml",
                "seasons/s1/e2.story",
                "assets/img/e1/door.webp",
                "assets/img/e1/door.depth.webp",
                "assets/audio/voice/e1/call.ogg",
                "assets/audio/cue/bell.ogg",
                "assets/model/key.glb",
                "assets/doc/card.toml",
            )
        val excluded =
            listOf(
                "builders/secret.md",
                "builders/seasons/s1/e1.txt",
                "seasons/builders/secret.txt",
                ".DS_Store",
                "_draft.txt",
                "notes.docx",
                "seasons/s1/_draft.txt",
                "seasons/s1/.preview.story",
                "seasons/s1/notes.docx",
                "seasons/s1/e1.toml",
                "seasons/.hidden/e1.txt",
                "seasons/_draft/e1.txt",
                "assets/doc/.notes.toml",
                "assets/model/file.webp",
                "assets/LICENSES.md",
                "extra.toml",
                "extras/video.webm",
            )
        assertEquals((allowed + roads).sorted(), inventory(allowed + excluded + roads + strays))
    }

    /** Windows, a Mac and Word leave these in a folder. Nobody has put them there, and nobody knows them. */
    @Test
    fun whatAComputerLeavesInAFolderIsNoFileOfTheTitle() {
        val folder = temporary.newFolder().toPath()
        val left = listOf("Thumbs.db", "ehthumbs.db", "desktop.ini", "Desktop.ini", ".DS_Store", "~\$plan.docx")
        val places = listOf("assets/img/e1", "assets", "book", "seasons/s1")
        for (place in places) {
            val home = Files.createDirectories(folder.resolve(place))
            for (name in left + "door.xyz") Files.createFile(home.resolve(name))
        }
        val told = TitleWalker.strays(folder).mapTo(mutableSetOf()) { it.fileName.toString() }
        assertEquals(setOf("door.xyz"), told)
    }

    @Test
    fun ignoresLinksToFilesAndDirectoriesOutsideTheTitle() {
        val title = temporary.newFolder().toPath()
        val external = temporary.newFolder().toPath()
        val document = Files.createFile(external.resolve("title.toml"))
        Files.createSymbolicLink(title.resolve("title.toml"), document)
        Files.createSymbolicLink(title.resolve("seasons"), external)
        Files.createSymbolicLink(Files.createDirectory(title.resolve("book")).resolve("desk.toml"), document)
        assertEquals(emptyList(), TitleWalker.files(title))
    }

    @Test
    fun returnsAnEmptyInventoryForAMissingTitleRoot() {
        val title = temporary.newFolder().toPath().resolve("missing")
        assertEquals(emptyList(), TitleWalker.files(title))
    }

    private fun inventory(entries: List<String>): List<String> {
        // Synthetic ZIP entries exercise the path rules with empty files.
        val archive = temporary.newFile("fixture.zip").toPath()
        ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
            for (name in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.closeEntry()
            }
        }
        return FileSystems.newFileSystem(archive).use { fs ->
            val root = fs.getPath("/")
            TitleWalker.files(root).map { root.relativize(it).invariantSeparatorsPathString }
        }
    }

    private companion object {
        val roads =
            listOf(
                "sounds.toml",
                "book/desk.toml",
                "book/two-words.toml",
                "assets/clip/e1/gate.mp4",
                "assets/clip/e1/gate.large.mp4",
                "assets/place/room.glb",
                "assets/place/room.json",
                "assets/place/room-door.webp",
                "assets/audio/bench/e1/street.ogg",
                "assets/audio/bench/e1/street.bench.json",
            )
        val strays =
            listOf(
                "book/.desk.toml",
                "book/_desk.toml",
                "book/Desk.toml",
                "book/two words.toml",
                "book/desk.json",
                "book/more/desk.toml",
                "books/desk.toml",
                "assets/clip/gate.mp4",
                "assets/clip/e1/.gate.mp4",
                "assets/clip/e1/Gate.mp4",
                "assets/clip/e1/gate.big.mp4",
                "assets/clip/e1/gate.mov",
                "assets/clip/two/gate.mp4",
                "assets/place/_room.glb",
                "assets/place/e1/room.glb",
                "assets/place/room.gltf",
                "assets/place/Room.json",
                "assets/audio/bench/street.ogg",
                "assets/audio/bench/e1/Street.ogg",
                "assets/audio/bench/e1/street.json",
                "assets/audio/bench/e1/street.peaks.json",
            )
    }
}
