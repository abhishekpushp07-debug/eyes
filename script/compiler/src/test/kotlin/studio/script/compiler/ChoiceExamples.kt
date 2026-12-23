package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.Present
import studio.testkit.Fixtures
import kotlin.test.assertEquals

internal class ChoiceExamples {
    val fixture = AstFixture.load()
    val title = fixture.source.manifest
    private val rows =
        Fixtures
            .read("titles/_fixtures/golden/tareekh/choices.tsv")
            .lineSequence()
            .filter { it.isNotEmpty() }
            .map { it.split('\t') }
            .toList()
    val choices =
        fixture.episodes.flatMap { episode ->
            val resolved = ContextResolver.resolve(episode, title, fixture.source.cast)
            val contexts = ChoiceContext.resolve(episode, resolved.value)
            episode.items.filterIsInstance<Item.Choice>().map { choice ->
                val context = contexts.getValue(choice.ref)
                Example(episode.number, choice, context, Present.infer(choice, context, title.vocab))
            }
        }

    fun compare(
        column: String,
        actual: (Example) -> String,
    ) {
        val heading = rows.first()
        val expected = rows.drop(HEADER).map { heading.zip(it).toMap() }
        assertEquals(expected.size, choices.size)
        for ((sample, row) in choices.zip(expected)) {
            assertEquals(row.getValue("ep"), sample.number.toString())
            assertEquals(
                row.getValue("line"),
                sample.choice.ref.line
                    .toString(),
            )
            assertEquals(row.getValue(column), actual(sample), sample.choice.ref.toString())
        }
    }

    private companion object {
        const val HEADER = 1
    }
}

internal data class Example(
    val number: Int,
    val choice: Item.Choice,
    val context: Context,
    val present: Present,
)
