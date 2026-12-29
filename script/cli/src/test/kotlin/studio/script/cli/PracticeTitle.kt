package studio.script.cli

import studio.testkit.Fixtures
import java.nio.file.Path

/** The title every studio learns with: six whole chapters that are bound and known to compile. */
internal val practiceTitle: Path by lazy {
    val first = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    Fixtures.repoRoot().resolve("titles").resolve(first)
}
