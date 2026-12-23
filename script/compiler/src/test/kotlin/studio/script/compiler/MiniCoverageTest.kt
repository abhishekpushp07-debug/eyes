package studio.script.compiler

import studio.kernel.EmojiTable
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.model.ContactKind
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MiniCoverageTest {
    @Test
    fun everyListedConstructOccursAtItsRecordedLine() {
        val fixture = AstFixture.load("titles/_fixtures/mini")
        val snapshot = MiniCoverageSnapshot(fixture)
        val document = Fixtures.read("titles/_fixtures/mini/COVERAGE.md")
        val rows =
            document
                .lineSequence()
                .filter { it.startsWith("| ") }
                .drop(TABLE_HEADING_ROWS)
                .toList()
        assertTrue(rows.isNotEmpty())
        val link = Regex("""\[([^]]+)]\(([^#]+)#L([0-9]+)\)""")
        val mismatches =
            rows.mapNotNull { row ->
                val (construct, episode, line) = row.trim('|').split('|').map { it.trim() }
                val match = link.matchEntire(episode) ?: return@mapNotNull "Invalid coverage link in $row"
                val (label, file, anchor) = match.destructured
                if (label != file.substringAfterLast('/') ||
                    line != anchor
                ) {
                    return@mapNotNull "Inconsistent coverage link in $row"
                }
                val actual = snapshot.observations[file to anchor.toInt()].orEmpty()
                if (construct in actual) null else "$file:$line expected $construct and found $actual"
            }
        assertTrue(mismatches.isEmpty(), mismatches.joinToString("\n"))
    }

    private companion object {
        const val TABLE_HEADING_ROWS = 2
    }
}

private class MiniCoverageSnapshot(
    private val fixture: AstFixture,
) {
    private val manifest = fixture.source.manifest
    private val resolved = ResolveEpisodes.resolve(fixture.episodes, manifest, fixture.source.cast)
    private val flags = FlagRegistry.build(fixture.episodes, manifest.meters)
    private val shapes = MiniCoverageShapes(fixture.source.manifest, fixture.source.cast, resolved.threads)
    private val player =
        fixture.source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id

    val observations: Map<Pair<String, Int>, Set<String>> =
        buildMap {
            for (episode in fixture.episodes) {
                val file =
                    episode.items
                        .first()
                        .ref.file
                val raw = Files.readString(fixture.source.titleDir.resolve(file))
                val first = assertIs<RawLine.Header>(Lexer.lines(raw).first())
                put(file to first.line, setOf("line.header"))
                for (item in episode.items) {
                    put(file to item.ref.line, itemFacts(episode, item))
                    if (item is Item.Choice) {
                        val context = resolved.contexts.getValue(item.ref)
                        val choice = shapes.choice(item, context)
                        for (option in item.options) {
                            put(
                                file to option.ref.line,
                                optionFacts(episode, choice, option, context),
                            )
                        }
                    }
                }
            }
        }

    // Keep the dispatch exhaustive so a new AST item also requires a coverage decision.
    @Suppress("CyclomaticComplexMethod")
    private fun itemFacts(
        episode: EpisodeAst,
        item: Item,
    ): Set<String> {
        val context = resolved.contexts.getValue(item.ref)
        return when (item) {
            is Item.Message -> {
                messageFacts(episode, item)
            }

            is Item.Event -> {
                eventFacts(item, context)
            }

            is Item.Note -> {
                setOf("line.note")
            }

            is Item.Pin -> {
                setOf("line.pin")
            }

            is Item.Choice -> {
                shapes.choice(item, context).facts + "line.choice"
            }

            is Item.LedgerLine -> {
                setOf("line.khata").filterTo(mutableSetOf()) { item.answers.isNotEmpty() }
            }

            is Item.Notif -> {
                setOf("line.notif")
            }

            is Item.ThreadSwitch -> {
                val kind =
                    resolved.threads.threads.values
                        .single { it.written == item.name }
                        .kind
                setOf("line.thread", "thread.${kind.name}")
            }

            is Item.BranchOpen -> {
                branchFacts(episode, item)
            }

            is Item.BranchClose -> {
                setOf("line.branch_end")
            }
        }
    }

    private fun messageFacts(
        episode: EpisodeAst,
        item: Item.Message,
    ): Set<String> =
        buildSet {
            add("line.msg")
            val instant = resolved.times.getValue(item.ref)
            val date = StoryDate.parse(item.time).getOrNull()
            if (date == instant.date) add("message.full-date")
            if (item.me && resolved.speakers[item.ref] == player) add("message.player")
            if (date == null && instant.date != episode.date) add("clock.midnight")
            item.text.codePoints().forEach { codePoint ->
                EmojiTable.unicodeVersion(codePoint)?.let { add("emoji.$it") }
            }
        }

    private fun eventFacts(
        item: Item.Event,
        context: Context,
    ): Set<String> =
        buildSet {
            add("line.event")
            val kind = shapes.eventKind(item.text)
            val ledger = manifest.apps.firstOrNull { it.kind == "ledger" }
            if (kind != "ledger.open" || context == ledger?.let { Context.InApp(it.id) }) add("event.$kind")
            if (context == Context.InScene) add("scene.no-thread")
        }

    private fun branchFacts(
        episode: EpisodeAst,
        item: Item.BranchOpen,
    ): Set<String> =
        buildSet {
            add("line.branch")
            val shape = item.expr.toString().replace(Regex("[A-Z0-9_]+"), "FLAG")
            add("branch.$shape")
            if (item.expr.flags.any { flag ->
                    flags.flags[flag].orEmpty().any { it.episode < episode.number }
                }
            ) {
                add("branch.carry")
            }
        }

    private fun optionFacts(
        episode: EpisodeAst,
        choice: MiniChoiceShape,
        option: Option,
        context: Context,
    ): Set<String> =
        buildSet {
            add("line.option.${option.kind.name.lowercase()}")
            add("result.${option.result.name.lowercase()}")
            add("speech.${choice.speech(option)}")
            if (option.pins.isNotEmpty()) {
                add("proof.${option.result.name.lowercase()}")
            }
            if (option.pins.size > SINGLE_PIN) add("proof.alternatives")
            if (option.tokens.any { token -> manifest.meters.any { it.up == token } }) add("meter.up")
            if (usedLater(episode, option)) add("carry.set")
            addAll(shapes.outcome(option, context))
        }

    private fun usedLater(
        episode: EpisodeAst,
        option: Option,
    ): Boolean =
        fixture.episodes
            .asSequence()
            .filter { it.number > episode.number }
            .flatMap { it.items.asSequence() }
            .filterIsInstance<Item.BranchOpen>()
            .any { branch -> branch.expr.flags.any { it in option.flags } }

    private companion object {
        const val SINGLE_PIN = 1
    }
}
