package studio.sim

import studio.testkit.Fixtures
internal object LocalSimulation {
    val mini by lazy { load("mini") }
    val reference by lazy {
        load(
            Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first(),
        )
    }

    private fun load(id: String): CompiledInputs =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles").resolve(id)).getOrNull())
}
