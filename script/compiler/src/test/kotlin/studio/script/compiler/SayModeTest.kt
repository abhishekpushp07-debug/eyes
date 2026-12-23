package studio.script.compiler

import studio.kernel.ThreadId
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.SayMode
import studio.script.model.Vocab
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SayModeTest {
    @Test
    fun matchesEachGoldenOptionInOrder() {
        val data = ChoiceExamples()
        val modes = mutableListOf<String>()
        data.compare("say") { sample ->
            sample.choice.options.joinToString("/") { option ->
                val mode = SayMode.infer(option.label, sample.present, sample.context, data.title.vocab)
                val value =
                    when (mode) {
                        is SayMode.Quoted -> "quoted"
                        SayMode.Label -> "label"
                        SayMode.None -> "none"
                    }
                modes.add(value)
                value
            }
        }
        assertEquals(
            mapOf("quoted" to QUOTES, "label" to LABELS, "none" to ACTIONS),
            modes.groupingBy { it }.eachCount(),
        )
    }

    @Test
    fun quotedPartWinsAndTiedScoresAreActions() {
        val thread = Context.InThread(ThreadId("desk"))
        val words = Vocab(saidWords = setOf("hello"), actionWords = setOf("open"))
        assertEquals(SayMode.Quoted("Hi"), SayMode.infer("Ask: \"Hi\"", Present.Reply, thread, words))
        assertEquals(SayMode.None, SayMode.infer("Open hello", Present.Card, thread, words))
        assertEquals(SayMode.Label, SayMode.infer("Héllo.", Present.Card, thread, words))
        assertEquals(SayMode.None, SayMode.infer("Hello", Present.Card, Context.InScene, words))
    }

    private companion object {
        const val QUOTES = 3
        const val LABELS = 83
        const val ACTIONS = 168
    }
}
