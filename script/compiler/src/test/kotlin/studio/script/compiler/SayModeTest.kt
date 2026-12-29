package studio.script.compiler

import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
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

    /** A title that writes speech in quotes: the word lists say the opposite of every line here and are not asked. */
    @Test
    fun wholeQuotesAreSpeechAndEverythingElseIsAnAct() {
        val thread = Context.InThread(ThreadId("desk"))
        val words = Vocab(saidWords = setOf("open"), actionWords = setOf("hello"), quotedSpeech = true)
        for (present in listOf(Present.Reply, Present.Card)) {
            for (place in listOf(thread, Context.InScene)) {
                assertEquals(SayMode.Quoted("Hello."), SayMode.infer("\"Hello.\"", present, place, words))
                for (act in listOf("Open", "Ask: \"Hello\"", "\"Hello\" and go", "\"Hello\" or \"Open\"", "\"\"")) {
                    assertEquals(SayMode.None, SayMode.infer(act, present, place, words), act)
                }
            }
        }
        for (present in listOf(Present.Proof, Present.Tool("search"))) {
            assertEquals(SayMode.None, SayMode.infer("\"Hello.\"", present, thread, words))
        }
    }

    @Test
    fun aChatQuestionIsAReplyOnlyWhenEveryAnswerIsSpeech() {
        val thread = Context.InThread(ThreadId("desk"))
        val words = Vocab(saidWords = setOf("open"), quotedSpeech = true)
        val question = { second: String ->
            val text = "= EP 1 | Practice | 1 Jan 2030 | Short\n? Now?\n- [ok] \"Hello.\"\n- [ok] $second"
            checkNotNull(AstFixture.parse(text).getOrNull()).items.filterIsInstance<Item.Choice>().single()
        }
        assertEquals(Present.Reply, Present.infer(question("\"Later.\""), thread, words))
        assertEquals(Present.Card, Present.infer(question("Open"), thread, words))
        assertEquals(Present.Card, Present.infer(question("\"Later.\""), Context.InScene, words))
    }

    private companion object {
        const val QUOTES = 3
        const val LABELS = 83
        const val ACTIONS = 168
    }
}
