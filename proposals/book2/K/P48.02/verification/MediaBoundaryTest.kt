import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.jetbrains.kotlin.cli.create
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtPsiFactory

// Compiler is already on the verification classpath. Never parse imports with string matching.
@OptIn(org.jetbrains.kotlin.CoreEnvironmentDeprecation::class)
private fun imports(source: String): List<MediaImport> {
    val lifetime = Disposer.newDisposable()
    try {
        val env = KotlinCoreEnvironment.createForProduction(
            lifetime, CompilerConfiguration.create(), EnvironmentConfigFiles.JVM_CONFIG_FILES,
        )
        val text = source.replace("\r\n", "\n").replace('\r', '\n')
        val file = KtPsiFactory(env.project, false).createFile("Probe.kt", text)
        require(PsiTreeUtil.findChildOfType(file, PsiErrorElement::class.java) == null)
        return file.importDirectives.map {
            val line = text.take(it.textOffset).count { c -> c == '\n' } + 1
            MediaImport(file.name, line, requireNotNull(it.importedFqName).asString())
        }
    } finally {
        Disposer.dispose(lifetime)
    }
}

class MediaBoundaryTest {
    private val player = "androidx.media3:media3-exoplayer"
    private val plain = MediaInventory(":apps:chat", emptyList(), emptySet(), setOf(player))
    private val media = plain.copy(module = ":media", direct = setOf(player))
    private val motion = media.copy(
        module = ":media:video", direct = setOf(player, ":media", ":platform", ":kernel", ":script:model"),
    )

    private val expected = setOf(":media", ":media:video", ":apps:chat", ":platform", ":kernel", ":script:model")
    private val support = listOf(":platform", ":kernel", ":script:model").map {
        MediaInventory(it, emptyList(), emptySet(), emptySet())
    }
    private val all = support + listOf(media, motion, plain)
    private fun chat(input: MediaInventory) = checkMediaBoundary(expected, all - plain + input)

    @Test fun allowedProjectsAndPlayerHomes() {
        val source = imports("import androidx.media3.exoplayer.ExoPlayer")
        val allowed = support + listOf(
            media.copy(imports = source), motion.copy(imports = source), plain,
            plain.copy(module = ":app", direct = setOf(":media:video")),
            plain.copy(module = ":apps:evidence", direct = setOf(":media:video")),
        )
        assertTrue(checkMediaBoundary(expected + setOf(":app", ":apps:evidence"), allowed).isEmpty())
    }

    @Test fun reportRealImportsOnlyWithSourceLocations() {
        val code = """
            package synthetic
            // import androidx.media3.ui.PlayerView
            /* nested /* import androidx.media3.ui.PlayerView */ comment */
            import androidx /* note */ . `media3`.exoplayer.ExoPlayer as Host
            import androidx.media3.common.*
            import androidx.media30.ui.Sibling
            val note = "import androidx.media3.common.Player"
        """.trimIndent().replace("\n", "\r\n")
        val failures = chat(plain.copy(imports = imports(code)))
        assertEquals(listOf(
            "Probe.kt:4 :apps:chat cannot import androidx.media3.exoplayer.ExoPlayer",
            "Probe.kt:5 :apps:chat cannot import androidx.media3.common",
        ), failures)
        assertFailsWith<IllegalArgumentException> { imports("import androidx.media3.") }
    }

    @Test fun forbidPrebuiltUiEverywhere() {
        val source = imports("import androidx.media3.ui.*\nimport androidx.media3.ui.compose.PlayerSurface")
        for (owner in listOf(media, motion, plain)) {
            val context = all - owner
            assertEquals(2, checkMediaBoundary(expected, context + owner.copy(imports = source)).size)
            for (suffix in listOf("", "-compose", "-compose-material3")) {
                val ui = "androidx.media3:media3-ui$suffix"
                val hidden = owner.copy(resolved = setOf(player, ui))
                val failures = checkMediaBoundary(expected, context + hidden)
                assertEquals(listOf("${owner.module} -> $ui includes player UI"), failures)
                val direct = owner.copy(direct = setOf(ui))
                assertTrue(checkMediaBoundary(expected, context + direct).any { it.endsWith("includes player UI") })
            }
        }
    }

    @Test fun directAndTransitivePlayerAreDifferent() {
        assertTrue(chat(plain).isEmpty())
        assertEquals(listOf(":apps:chat -> $player is not allowed"), chat(plain.copy(direct = setOf(player))))
        assertFailsWith<IllegalArgumentException> { chat(plain.copy(resolved = setOf("$player:1.0"))) }
    }

    @Test fun videoEdges() {
        for (from in listOf(":apps:chat", ":apps:files", ":kernel")) {
            val bad = plain.copy(module = from, direct = setOf(":media:video"))
            val failures = checkMediaBoundary(expected + from, all.filterNot { it.module == from } + bad)
            assertEquals(listOf("$from -> :media:video is not allowed"), failures)
        }
        val bad = motion.copy(direct = motion.direct + ":apps:evidence")
        val viewer = plain.copy(module = ":apps:evidence")
        val failures = checkMediaBoundary(expected + viewer.module, all - motion + bad + viewer)
        assertEquals(listOf(":media:video -> :apps:evidence is not allowed"), failures)
    }

    @Test fun directProjectsRequireIndependentEnrollmentEvenWithAnInventory() {
        for (input in support) {
            val target = input.module
            val roster = expected - target
            val missing = ":media:video -> $target missing from enrollment"
            assertEquals(listOf(missing), checkMediaBoundary(roster, all - input))
            assertEquals(
                listOf(missing, "$target unexpected media inventory").sorted(),
                checkMediaBoundary(roster, all),
            )
        }
        val external = plain.copy(direct = setOf("org.example:platform"))
        assertTrue(chat(external).isEmpty())
        assertEquals(
            listOf(":apps:chat -> :unlisted missing from enrollment"),
            chat(external.copy(direct = external.direct + ":unlisted")),
        )
    }

    @Test fun requireExactEnrollmentIncludingNonLeafMedia() {
        for (missing in all) {
            val failures = checkMediaBoundary(expected, all - missing)
            assertEquals(listOf("${missing.module} missing media inventory"), failures)
        }
        val extra = plain.copy(module = ":other")
        assertEquals(listOf(":other unexpected media inventory"), checkMediaBoundary(expected, all + extra))
        assertEquals(listOf("Repeated module inventory"), checkMediaBoundary(expected, all + plain))
        val absent = checkMediaBoundary(expected - ":media", all - media)
        assertEquals(listOf(":media missing from enrollment", ":media:video -> :media missing from enrollment"), absent)
    }

    @Test fun projectedLeavesAndDocumentedModulesHaveEqualCountsButDifferentNames() {
        val settings = setOf(
            ":kernel", ":script:model", ":script:compiler", ":script:cli", ":engine", ":sim", ":testkit",
            ":platform", ":media", ":render:fx", ":render:scene3d", ":ui:kit", ":ui:testkit", ":ui:phone",
            ":ui:hub", ":ui:settings", ":apps:chat", ":apps:evidence", ":apps:files", ":apps:ledger",
            ":surfaces", ":app", ":benchmark",
        )
        val additions = setOf(
            ":apps:recorder", ":apps:calls", ":apps:stream", ":services:core", ":services:net", ":services:play",
        )
        val scaffold = settings + additions
        val enrolled = scaffold + ":media:video"
        val documented = enrolled - ":ui:settings"
        val leaves = enrolled.filter { parent -> enrolled.none { it.startsWith("$parent:") } }
        fun scan(expected: Set<String>, observed: Collection<String>) = checkMediaBoundary(
            expected, observed.map { MediaInventory(it, emptyList(), emptySet(), emptySet()) },
        )
        assertEquals(23, settings.size)
        assertEquals(29, scaffold.size)
        assertEquals(30, enrolled.size)
        assertTrue(scan(enrolled, enrolled).isEmpty())
        for (missing in enrolled) {
            val incomplete = enrolled - missing
            val problem = "$missing missing media inventory"
            assertEquals(listOf(problem), scan(enrolled, incomplete))
            assertEquals(
                listOf(problem, ":services unexpected media inventory").sorted(),
                scan(enrolled, incomplete + ":services"),
            )
        }
        assertEquals(29, leaves.size)
        assertEquals(documented.size, leaves.size)
        assertEquals(listOf(":media missing media inventory"), scan(enrolled, leaves))
        assertEquals(
            listOf(":media missing media inventory", ":ui:settings unexpected media inventory"),
            scan(documented, leaves),
        )
    }
}
