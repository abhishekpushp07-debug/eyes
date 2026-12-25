package studio.engine

import studio.engine.director.RevealedWorld
import studio.engine.search.DisplayedText
import studio.engine.search.Query
import studio.engine.search.RevealedSearch
import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Fold
import studio.kernel.Rng
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Read generated packs in place. Report only the failed boundary so private terms and messages stay hidden. */
internal class RevealedSearchPrivacyTest {
    @Test
    fun randomMiniBranchesDoNotRevealFutureOrAlternateWords() {
        exercise("mini", SECOND_EPISODE)
    }

    @Test
    fun randomReferenceBranchesDoNotRevealFutureOrAlternateWords() {
        exercise(referenceId)
    }

    private fun exercise(
        titleId: String,
        episodeCount: Int = FIRST_EPISODE,
    ) {
        val fixtures = (FIRST_EPISODE..episodeCount).map { sample(titleId, it) }
        val audits = fixtures.map { RevealAudit() }
        repeat(SEEDS) { seed ->
            var carry = Carry()
            for ((position, fixture) in fixtures.withIndex()) {
                val (title, episode) = fixture
                val start = World.start(title, episode, carry, seed.toLong())
                var terminal = start
                randomPlay(episode, start, seed.toLong()) { terminal = it.world }
                assertEquals(Status.ENDED, terminal.status)
                audits[position].inspect(terminal, Rng(seed.toLong()).fork("reveal-cuts"))
                carry = checkNotNull(terminal.result).carry
            }
        }
        for (audit in audits) {
            assertEquals(SEEDS * CUTS, audit.checks)
            assertTrue(audit.futureChecks >= SEEDS, "No future-only word at enough reveal points")
            assertTrue(audit.visibleChecks > NONE, "No positive query was tested")
        }
        assertTrue(audits.any { it.alternateChecks > NONE }, "No alternate branch had a distinct searchable word")
    }
}

private class RevealAudit {
    private val otherWords = mutableSetOf<String>()
    private var search = RevealedSearch.empty()
    var checks = NONE
        private set
    var futureChecks = NONE
        private set
    var alternateChecks = NONE
        private set
    var visibleChecks = NONE
        private set

    fun inspect(
        terminal: World,
        rng: Rng,
    ) {
        val contexts = terminal.contexts()
        val full = RevealedWorld(terminal, terminal.seq)
        val all = full.words(contexts)
        val alternate = otherWords - all
        val (early, next) = rng.nextInt(terminal.seq / CUTS)
        val (late, _) = next.nextInt(terminal.seq - early)
        for (cut in listOf(early, early + late.inc())) {
            val view = RevealedWorld(terminal, cut)
            val visible = view.words(contexts)
            val open = contexts.filterTo(linkedSetOf()) { view.items(it).isNotEmpty() }
            search = search.update(view, open, view.acknowledgements(open))
            if (probe(visible, expected = true)) visibleChecks++
            if (probe(all - visible, expected = false)) futureChecks++
            if (probe(alternate, expected = false)) alternateChecks++
            checks++
        }
        otherWords.addAll(all)
    }

    private fun probe(
        words: Set<String>,
        expected: Boolean,
    ): Boolean {
        if (words.isEmpty()) return false
        val term = words.elementAt(checks % words.size)
        val found = search.query(Query("\"$term\"")).isNotEmpty()
        assertEquals(expected, found, "A query disagreed with the visible prefix at check $checks")
        return true
    }
}

/** The test oracle knows the full context set. Only nonempty revealed prefixes reach the adapter. */
private fun World.contexts(): Set<Ctx> =
    buildSet {
        addAll(timelines.keys)
        threads.keys.mapTo(this) { OpContext.InThread(it) }
    }

private fun RevealedWorld.words(contexts: Set<Ctx>): Set<String> =
    buildSet {
        for (context in contexts) {
            for (row in items(context)) {
                if (row is Item.Bubble) addAll(Fold.tokens(row.body.wordsForCheck()))
                if (row is Item.Narration) row.beats.forEach { addAll(Fold.tokens(it)) }
            }
        }
    }

private fun Body.wordsForCheck(): String =
    when (this) {
        is Body.Text -> text
        is Body.Media -> caption + " " + transcript.orEmpty()
        is Body.Doc -> name
        is Body.Forward -> what
    }

private fun RevealedWorld.acknowledgements(contexts: Set<Ctx>): List<DisplayedText> =
    contexts.flatMap { context ->
        items(context).mapNotNull { item ->
            when (item) {
                is Item.Bubble -> DisplayedText.transcript(context, item)
                is Item.Narration -> DisplayedText.narration(context, item, item.beats.size)
                else -> null
            }
        }
    }

private const val FIRST_EPISODE = 1
private const val SECOND_EPISODE = 2
private const val SEEDS = 300
private const val CUTS = 2
private const val NONE = 0
