package studio.app.book3

import org.junit.Test
import studio.testkit.Fixtures
import kotlin.test.assertEquals

/** The next page that somebody lays over the phone has to know of the glass too, or a call is lost behind it. */
internal class GlassRuleTest {
    private val window = Regex("""androidx\.compose\.ui\.window\.(Dialog\b|\*)|\bandroid\.app\..*Dialog\b""")

    @Test
    fun onlyTheGlassOpensAWindowOfItsOwn() {
        val windows =
            listOf("apps", "surfaces", "ui").flatMap { module ->
                Fixtures.repoRoot().resolve(module).toFile().walk().filter {
                    it.extension == "kt" && "/src/main/" in it.invariantSeparatorsPath && window in it.readText()
                }
            }
        assertEquals(listOf("Glass.kt"), windows.map { it.name })
    }
}
