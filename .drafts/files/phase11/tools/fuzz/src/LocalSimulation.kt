package studio.sim

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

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

