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
        assertEquals(allowed.sorted(), inventory(allowed + excluded))
    }

    @Test
    fun ignoresLinksToFilesAndDirectoriesOutsideTheTitle() {
        val title = temporary.newFolder().toPath()
        val external = temporary.newFolder().toPath()
        val document = Files.createFile(external.resolve("title.toml"))
        Files.createSymbolicLink(title.resolve("title.toml"), document)
        Files.createSymbolicLink(title.resolve("seasons"), external)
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
}
