package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The robot says "tonight" of every practice title: nobody stands still, and nobody is asked for what he could not know. */
@Suppress("MagicNumber")
internal class EveryTitleTonightTest {
    @get:Rule val out = TemporaryFolder()

    @Test
    fun everyPracticeTitleEndsAndAsksNothingBeforeItsProof() {
        val homes =
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures")
                .listDirectoryEntries()
                .filter { it.resolve("title.toml").exists() && !it.name.startsWith("bad") }
                .sorted()
        assertTrue(homes.size > 15, "$homes")
        val wrong =
            homes.flatMap { home ->
                val made = EmittedTitle(home, out.newFolder().toPath())
                val played = Playtest(made.inputs.title, made.episodes, emptyList()).run(SEASONS, 1)
                val stuck =
                    played.report.stops
                        .flatMap { it.keys }
                        .toSet() - Stop.ENDED
                val early =
                    played.proofs
                        .flatten()
                        .filter { it.without > 0 }
                        .map { it.sentence() }
                (stuck.map { "$it" } + early).map { "${home.name}: $it" }
            }
        assertEquals(emptyList(), wrong)
    }

    private companion object {
        const val SEASONS = 12
    }
}
