import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val MODULE_DEPTH = 3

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
    fun aChangedCompilerRunsTheTestsThatReadItsProducts() {
        val products = mapOf(":engine" to setOf(":script:compiler"), ":media" to setOf(":script:cli"))
        val change = listOf("script/compiler/src/main/kotlin/A.kt")
        val readers = setOf(":script:compiler", ":script:cli", ":sim", ":engine", ":media")
        for (join in listOf(true, false)) {
            assertEquals(readers, gateScope(change, modules, join, products).modules)
        }
        assertEquals(setOf(":app"), gateScope(listOf("app/A.kt"), modules, join = true, products).modules)
    }

    /** The build files of this tree, so that a new way of naming a foreign task is noticed. */
    @Test
    fun everyBuildFileThatReadsCompiledTitlesIsFound() {
        val root = File("../..")
        val signs =
            listOf("""dir("titles")""", "build/titles", "script/compiler/build", "testPackAssets", "studio.loadedTitle")
        val readers =
            root.walk().maxDepth(MODULE_DEPTH).onEnter { it.name != "build-logic" }
                .filter { file -> file.name == "build.gradle.kts" && signs.any { it in file.readText() } }
                .associate { it.parentFile.relativeTo(root).invariantSeparatorsPath to productsRead(it.readText()) }
        val shell = setOf("ui/phone", "apps/chat", "apps/files", "apps/ledger", "platform")
        assertEquals(emptySet<String>(), shell + setOf("engine", "script/model", "surfaces") - readers.keys)
        assertEquals(emptySet<String>(), readers.filterValues { it.isEmpty() }.keys)
        assertEquals(setOf(":script:compiler"), readers["engine"])
        assertEquals(setOf(":script:cli"), readers["platform"])
    }

    @Test
    fun aFixtureRunsTheTestsThatReadIt() {
        val all = modules + listOf(":script:model", ":apps:chat", ":surfaces").associateWith { emptySet() }
        val title = setOf(":script:compiler", ":script:cli", ":sim")
        val golden = setOf(":kernel", ":script:model", ":engine", ":surfaces", ":app")
        val expected =
            mapOf(
                "titles/_fixtures/exprs.txt" to title + ":kernel",
                "titles/_fixtures/split-cases.jsonl" to title + ":kernel",
                "titles/_fixtures/valid-thread-id" to title + ":kernel",
                "titles/_fixtures/branches.tsv" to title + ":engine",
                "titles/_fixtures/golden/a/a.tsv" to title + golden,
                "docs/book1/pacing-tune.md" to setOf(":engine"),
                "docs/chat-motion.md" to setOf(":apps:chat"),
                "docs/bindings.md" to setOf(":script:compiler"),
                "docs/bindings/field.md" to setOf(":script:compiler"),
            )
        for ((file, readers) in expected) {
            assertEquals(file, readers, gateScope(listOf(file), all, join = true).modules)
        }
    }

    @Test
    fun theRobotPlaysAgainWhenAnythingItIsMadeOfChanged() {
        for (file in listOf("engine/A.kt", "sim/A.kt", "script/compiler/A.kt", "kernel/A.kt", "titles/a/title.toml")) {
            val left = gateScope(listOf(file), modules, join = true).leftToTheWholeGate()
            assertEquals(file, emptySet<String>(), left intersect setOf("compileTitles", "simTitles"))
        }
        assertTrue("simTitles" in gateScope(listOf("media/A.kt"), modules, join = true).leftToTheWholeGate())
    }

    /** A red PluginWiringTest once slipped through a join: `:app` reads every compiled title. */
    @Test
    fun aNewTitleRunsEveryTestThatReadsCompiledTitles() {
        val products = mapOf(":app" to setOf(":script:compiler"), ":media" to setOf(":script:cli"))
        val own = setOf(":script:compiler", ":script:cli", ":sim")
        for (title in listOf("titles/_fixtures/p52/title.toml", "titles/mini/seasons/s1/e1.story")) {
            val scope = gateScope(listOf(title), modules, join = true, products)
            assertTrue(scope.titles)
            assertEquals(own + ":app", scope.modules)
            assertEquals(emptySet<String>(), gateScope(listOf(title), modules, join = false, products).modules)
        }
        val video = mapOf(":media:video" to setOf(":script:compiler"))
        for (loose in listOf("titles/_fixtures/exprs.txt", "titles/_fixtures/golden/a/a.tsv")) {
            assertFalse(loose, ":media:video" in gateScope(listOf(loose), modules, join = true, video).modules)
        }
        assertFalse(gateScope(listOf("docs/gate.md"), modules, join = true).titles)
    }

    /** What a join may leave out, to the letter: one name too many here turns its gate off without a word. */
    @Test
    fun aJoinLeavesOutOnlyWhatIsWrittenHere() {
        val always = setOf("composeReportCheck", "clockTest", "koverVerify")
        val robot = setOf("compileTitles", "simTitles")
        val left =
            mapOf(
                "media/A.kt" to always + robot + "checkBuildLogic",
                "sim/A.kt" to always + "checkBuildLogic",
                "titles/mini/title.toml" to always + "checkBuildLogic",
                "build-logic/convention/src/main/kotlin/A.kt" to always + robot,
            )
        for ((file, names) in left) {
            assertEquals(file, names, gateScope(listOf(file), modules, join = true).leftToTheWholeGate())
        }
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
