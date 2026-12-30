import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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

    /** Whoever adds a module has to say on which side it stands, or the build without Android breaks for somebody else. */
    @Test
    fun theBuildWithoutAndroidHoldsEveryPureModuleAndNoOther() {
        val settings = File("../../settings.gradle.kts").readText()
        val (always, android) = settings.split("if (!providers.environmentVariable(\"STUDIO_PURE\").isPresent)")
        val module = Regex("\"((?::[a-z0-9]+)+)\"")
        fun String.modules() = module.findAll(this).map { it.groupValues[1] }.toList()
        assertEquals(pureModules.sorted(), always.modules().sorted())
        assertEquals(emptySet<String>(), android.modules() intersect pureModules)
        assertEquals(android.modules().distinct(), android.modules())
        assertEquals(setOf(":media", ":media:video"), android.modules().filter { it.startsWith(":media") }.toSet())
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
