package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.TargetBinding
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class TargetBindingTest {
    @Test
    fun threeDifferentTargets() {
        val vendor = "group-mirchandani-sangeet-vendors"
        val text =
            """[[choice]]
            |at="TALAASH"
            |[[choice.option]]
            |at="Vendor"
            |targets=['message($vendor,16.21,"thanks")']
            |[[choice.option]]
            |at="Her voice"
            |targets=['message(rhea-dmello,11.41,"[voice note")']
            |[[choice.option]]
            |at="Datta"
            |targets=['message($vendor,16.20,"madam")']
            """.trimMargin()

        fun read(raw: String): studio.kernel.Outcome<Map<Int, List<Target>>> {
            val file = bindingFile(raw)
            val choice = InteractionBinding.read(firstAnchors, file.blocks("choice").single())
            return TargetBinding(firstAnchors, file).resolve(assertNotNull(choice.getOrNull()))
        }
        val messages = assertNotNull(read(text).getOrNull()).values.flatten().filterIsInstance<Target.Message>()
        assertEquals(listOf(vendor, "rhea-dmello", vendor), messages.map { it.thread.value })
        val shared = text.replace("16.20", "16.21").replace("madam", "thanks")
        assertEquals(ProblemCode.BIND_TARGET_SHARED, read(shared).problemsOrEmpty().single().code)
    }
}
