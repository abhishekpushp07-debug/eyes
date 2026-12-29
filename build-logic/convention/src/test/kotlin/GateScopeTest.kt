import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GateScopeTest {
    private val modules =
        mapOf(
            ":kernel" to emptySet(),
            ":script:compiler" to setOf(":kernel"),
            ":script:cli" to setOf(":script:compiler", ":sim"),
            ":engine" to setOf(":kernel"),
            ":sim" to setOf(":engine", ":script:compiler"),
            ":media" to setOf(":kernel"),
            ":media:video" to setOf(":media"),
            ":apps:files" to setOf(":engine"),
            ":app" to setOf(":apps:files", ":media:video"),
        )

    @Test
    fun aModuleBringsEverybodyWhoStandsOnIt() {
        val users = setOf(":engine", ":sim", ":script:cli", ":apps:files", ":app")
        assertEquals(users, join("engine/src/main/kotlin/A.kt"))
        assertEquals(setOf(":app"), join("app/build.gradle.kts"))
    }

    @Test
    fun aModuleInsideAnotherOwnsItsFiles() {
        assertEquals(setOf(":media:video", ":app"), join("media/video/src/main/kotlin/A.kt"))
        assertEquals(setOf(":media", ":media:video", ":app"), join("media/src/main/kotlin/A.kt"))
    }

    @Test
    fun sharedFilesOfAJoinDoNotNeedTheWorld() {
        val shared =
            listOf(
                "settings.gradle.kts",
                "config/unmounted-allow.txt",
                "config/genericity/allow.txt",
                "docs/architecture/modules.toml",
                "tools/book3/board.py",
                "build-logic/convention/src/main/kotlin/A.kt",
                "AGENTS.md",
            )
        val scope = gateScope(shared, modules, join = true)
        assertEquals(GateScope(emptySet(), buildLogic = true), scope)
        for (file in shared.filterNot { it.startsWith("docs/") }) {
            assertEquals(file, gateScope(listOf(file), modules, join = false).wide)
        }
    }

    @Test
    fun aFileThatReachesEveryCompilerRunsTheWorldAndIsNamed() {
        val wide = listOf("gradle/libs.versions.toml", "gradle.properties", "build.gradle.kts", "gone/src/A.kt")
        for (file in wide + "config/compose_stability.conf") {
            val scope = gateScope(listOf("engine/A.kt", file), modules, join = true)
            assertEquals(GateScope(modules.keys, wide = file), scope)
        }
    }

    @Test
    fun aNewTitleIsReadByTheCompilerAndPlayedByTheRobotOnly() {
        val file = listOf("titles/_fixtures/p52/title.toml")
        val scope = gateScope(file, modules, join = true)
        assertTrue(scope.titles)
        assertEquals(setOf(":script:compiler", ":script:cli", ":sim"), scope.modules)
        assertEquals(emptySet<String>(), gateScope(file, modules, join = false).modules)
        assertFalse(gateScope(listOf("docs/gate.md"), modules, join = true).titles)
    }

    @Test
    fun changedRulesHoldInEveryModule() {
        val own = "build-logic/convention/src/main/kotlin/StudioRules.kt"
        for (file in listOf(".editorconfig", "config/detekt/detekt.yml", own)) {
            assertTrue(file, gateScope(listOf(file), modules, join = true).rules)
        }
        assertFalse(gateScope(listOf("build-logic/src/main/kotlin/A.kt"), modules, join = true).rules)
    }

    private fun join(vararg files: String): Set<String> = gateScope(files.toList(), modules, join = true).modules
}
