package studio.script.compiler

import studio.script.compiler.sem.Present
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PresentTest {
    @Test
    fun matchesAllGoldenPresentationsAndToolKinds() {
        val data = ChoiceExamples()
        data.compare("present") {
            when (val present = it.present) {
                Present.Proof -> {
                    "proof"
                }

                Present.Card -> {
                    "card"
                }

                Present.Reply -> {
                    "reply"
                }

                is Present.Tool -> {
                    "tool:" +
                        data.title.vocab.tools.entries
                            .single { tool -> tool.value == present.kind }
                            .key
                }
            }
        }
        val counts = data.choices.groupingBy { it.present }.eachCount()
        assertEquals(REPLIES, counts[Present.Reply])
        assertEquals(CARDS, counts[Present.Card])
        assertEquals(PROOFS, counts[Present.Proof])
        assertEquals(TOOLS, data.choices.count { it.present is Present.Tool })
    }

    private companion object {
        const val REPLIES = 29
        const val CARDS = 26
        const val PROOFS = 14
        const val TOOLS = 21
    }
}
