import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StudioModulesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aModuleInsideAModuleHidesNeither() {
        val root = ProjectBuilder.builder().withProjectDir(temp.root).build()
        val media = root.child("media", isModule = true)
        media.child("video", isModule = true)
        root.child("apps", isModule = false).child("calls", isModule = true)
        assertEquals(setOf(":media", ":media:video", ":apps:calls"), root.studioModules().map { it.path }.toSet())
    }

    @Test
    fun aChangedFileBelongsToTheDeepestModule() {
        val modules = listOf(":media", ":media:video", ":apps:calls")
        assertEquals(":media:video", owningModule("media/video/src/main/kotlin/Clip.kt", modules))
        assertEquals(":media", owningModule("media/src/main/kotlin/Sound.kt", modules))
        assertNull(owningModule("apps/callslog/src/main/kotlin/Log.kt", modules))
    }

    private fun Project.child(
        name: String,
        isModule: Boolean,
    ): Project {
        val child = ProjectBuilder.builder().withParent(this).withName(name).build()
        child.projectDir.mkdirs()
        if (isModule) child.buildFile.writeText("")
        return child
    }
}
