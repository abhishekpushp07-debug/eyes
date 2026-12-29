package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.InteractionBinding
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class InteractionBindingTest {
    @Test
    fun optionalActionAndSilentOptions() {
        val scroll =
            block(
                "choice",
                """at="Scroll to his chat?"
            |present="action"
            |resolve="optional"
            |route="thread(yash-bhatia)"
                """.trimMargin(),
            )
        val action = assertNotNull(InteractionBinding.read(firstAnchors, scroll).getOrNull())
        assertEquals(Presentation.ACTION, action.present)
        assertEquals(Resolution.OPTIONAL, action.resolve)
        assertEquals("thread(yash-bhatia)", action.route)
        val rows =
            listOf("You are holding" to "Seedha dikha do.", "Scroll" to "Leave the dead", "TALAASH" to "Her voice")
        for ((prompt, label) in rows) {
            val option = assertNotNull(bind(prompt, label).getOrNull()).options.values.single()
            assertTrue(option.overridesSay)
            assertNull(option.say)
        }
        assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, bind("Scroll", "Absent").problemsOrEmpty().single().code)
    }

    @Test
    fun forwardedCountsMustBePositiveIntegers() {
        for (bad in listOf("0", "-1", "1.5", "'2'", "false")) {
            assertNull(readBinding("[[stage]]\nforwardedCount=$bad").getOrNull())
        }
    }

    @Test
    fun onlyPositiveMissLimitsAreAllowed() {
        assertEquals("3", block("choice", "missLimit=3")["missLimit"])
        for (bad in listOf("0", "-1", "0.5")) {
            assertTrue(readBinding("[[choice]]\nmissLimit=$bad").getOrNull() == null)
        }
    }

    @Test
    fun optionAccessAcceptsOneRuleAndIndependentFeedback() {
        val approved = block("choice", "optionDelayMs=1\nmissLine='Look again'\nmissCost=0")
        assertEquals("0", approved["missCost"])
        assertEquals("1", approved["optionDelayMs"])
        assertEquals("Look again", approved["missLine"])
        for (mode in listOf("always", "never")) {
            assertEquals(mode, block("choice", "optionPolicy='$mode'")["optionPolicy"])
        }
        val invalid =
            listOf(
                "missLimit=2\noptionDelayMs=3",
                "optionPolicy='never'\nmissLimit=1",
                "optionDelayMs=1\noptionPolicy='always'",
                "optionPolicy='sometimes'",
                "optionDelayMs=0",
                "optionDelayMs='2'",
                "missCost=-1",
                "missCost=1.5",
                "missCost='1'",
                "missLine=' '",
            )
        for (setting in invalid) {
            val error = readBinding("[[choice]]\n$setting").problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_INVALID, error.code, setting)
        }
    }

    @Test
    fun timeoutMustIdentifyOneOption() {
        val start = "at=\"Scroll\"\n"
        val option = "[[choice.option]]\nat=\"Leave the dead\"\nonTimeout=true\n"
        val timed = start + "deadline=10\n" + option

        fun read(raw: String) = InteractionBinding.read(firstAnchors, block("choice", raw))
        val def = assertNotNull(read(timed).getOrNull())
        assertEquals(def.item.options.lastIndex, def.onTimeout)
        assertEquals(
            def.onTimeout,
            read(start + option).getOrNull()?.onTimeout,
            "ExamCheck knows whether it can ever come",
        )
        val repeated = timed + option.replace("Leave the dead", "Open")
        assertEquals(ProblemCode.BIND_INVALID, read(repeated).problemsOrEmpty().single().code)
    }

    private fun readBinding(text: String) =
        Files.createTempFile("choice", ".toml").let { path ->
            try {
                BindingFile.read(Files.writeString(path, text))
            } finally {
                Files.deleteIfExists(path)
            }
        }

    private fun bind(
        prompt: String,
        label: String,
    ) = InteractionBinding.read(
        firstAnchors,
        block(
            "choice",
            """at="$prompt"
            |[[choice.option]]
            |at="$label"
            |say=false
            """.trimMargin(),
        ),
    )
}
