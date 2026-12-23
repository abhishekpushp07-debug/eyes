package studio.testkit

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class FixturesTest {
    @Test
    fun readsRootSettings() {
        assertContains(Fixtures.read("settings.gradle.kts"), "rootProject.name = \"studio\"")
    }

    @Test
    fun namesMissingFile() {
        val name = "missing-fixture-for-test"
        val failure = assertFailsWith<IOException> { Fixtures.read(name) }
        assertContains(failure.message.orEmpty(), Fixtures.repoRoot().resolve(name).toString())
    }

    @Test
    fun rejectsPathsOutsideRepository() {
        assertFailsWith<IllegalArgumentException> { Fixtures.read("../settings.gradle.kts") }
    }
}
