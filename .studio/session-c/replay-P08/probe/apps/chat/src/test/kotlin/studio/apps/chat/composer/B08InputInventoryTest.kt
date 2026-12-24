package studio.apps.chat.composer

import studio.apps.chat.ReplayReference
import studio.engine.FirstRight
import studio.engine.forTitle
import studio.engine.query.interactionView
import studio.engine.referenceId
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.vm.Step
import studio.script.model.ir.EpisodePack
import studio.testkit.EngineDriver
import java.io.File
import kotlin.test.Test

/** Only public presentation kinds and option availability are included in the inventory. */
class B08InputInventoryTest {
    @Test
    fun classifyEveryAcceptedInputByItsCurrentVisiblePresentation() {
        val driver = EngineDriver.forTitle(referenceId)
        val reference = ReplayReference.load()
        driver.start(FIRST)
        val presentations = mutableListOf<String>()
        while (true) {
            val decision = FirstRight(driver.fixture, driver.step) ?: break
            val before = driver.step
            val step = driver.apply(decision)
            val kind = classify(driver.fixture.second, before, decision, step)
            reference.verifyWorld(step.world)
            presentations.add(kind)
        }
        check(driver.block == Block.Ended && presentations.size == reference.size)
        val output = File("build/reports/live07/presentations.txt")
        checkNotNull(output.parentFile).mkdirs()
        val counts = presentations.groupingBy { it }.eachCount().toSortedMap()
        output.writeText(counts.entries.joinToString("\n", postfix = "\n") { "${it.key}=${it.value}" })
    }

    private fun classify(
        pack: EpisodePack,
        step: Step,
        input: Input,
        after: Step,
    ): String {
        if (input == Input.Send) {
            val echo = after.emits.filterIsInstance<Emit.ItemAdded>().first().item as Item.Bubble
            check(echo.from == step.world.player)
            return "Send_" + step.world.context.javaClass.simpleName + "_" + echo.body.javaClass.simpleName
        }
        if (input !is Input.Choose) return input.javaClass.simpleName
        val view = checkNotNull(step.world.interactionView(pack, input.interaction))
        val listed = view.options.any { !it.tried && it.index == input.option }
        return view.present.name + if (listed) "_offered" else "_unlisted"
    }

    private companion object {
        const val FIRST = 1
    }
}
