package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Laters
import studio.script.compiler.bind.SealPill
import studio.script.compiler.bind.SealPills
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.forwardedCount
import studio.script.compiler.bind.setForLater
import studio.script.compiler.check.NightAsk
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.withCalls
import studio.script.compiler.resolve.withoutClock
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Narration
import studio.script.compiler.sem.ProofAnchor
import studio.script.model.ThreadKind
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PageDef
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.compiler.sem.Anchor as SemanticAnchor

public object Lowering {
    public fun lower(
        source: TitleSource,
        season: SeasonTree,
        episode: SeasonEpisode,
    ): Outcome<LoweredEpisode> =
        SeedBinding.compileTitle(source, listOf(season)).flatMap {
            lower(source, season, episode, it)
        }

    internal fun lower(
        source: TitleSource,
        season: SeasonTree,
        episode: SeasonEpisode,
        history: SeedHistory?,
        nights: List<NightAsk> = emptyList(),
    ): Outcome<LoweredEpisode> {
        val ast = episode.ast ?: return Outcome.Err(episode.problems)
        return LoweringRun(source, season, episode, ast, history).run(nights)
    }
}

private class LoweringRun(
    private val source: TitleSource,
    private val season: SeasonTree,
    private val episode: SeasonEpisode,
    private val ast: EpisodeAst,
    private val history: SeedHistory?,
) {
    private val overrides = SameMessages(episode, season.resolved.contexts).widen(episode.bindings.overrides)
    private val ops = mutableListOf<Op>()
    private val refs = mutableListOf<SourceRef>()
    private val interactions = mutableListOf<InteractionDef>()
    private val pages = mutableListOf<PageDef>()
    private val problems = mutableListOf<Problem>()
    private val grammar = EventGrammar(source.manifest)
    private val narration = Narration()
    private val phones = PhoneRows(source.phones, episode, season.resolved.times)
    private val ledger by lazy { LedgerPages(source, ast, season, grammar) }
    private val player = source.player
    private val contexts = season.resolved.contexts
    private val choiceContexts = ChoiceContext.resolve(ast, contexts) + overrides.routes(season)
    private val cast = source.cast.withCalls(season)
    private val beats = Beats(source.manifest, cast, grammar, episodes = season.episodes.mapNotNull { it.ast })
    private val choices = LoweringChoice(source, season.flags, overrides, beats, problems)
    private val seals = SealPills.of(source, season, episode)
    private var entered: OpContext? = null
    private val branches = Branches()
    private var beforeBranch: OpContext? = null
    private var firstAuthoredTime: StoryClock? = null

    /** The [nights] are asked where he is before the last line of the evening. */
    fun run(nights: List<NightAsk>): Outcome<LoweredEpisode> {
        problems.addAll(Endings.check(ast, season, grammar, episode.entry.file))
        val seeds = history?.let { ProofAnchor.Seeds(it, player) }
        val result = ProofAnchor.resolve(ast, contexts, beats, choiceContexts, seeds)
        problems.addAll(result.problemsOrEmpty())
        val anchors = result.getOrNull().orEmpty()
        var index = ast.items.indices.first
        while (index < ast.items.size) {
            val item = ast.items[index]
            before(item, index, nights)
            if (item is Item.BranchOpen) {
                beforeBranch = entered
                branches.open(ops.size)
                append(Op.JumpUnless(item.expr, ops.size), item.ref)
                index++
            } else if (item is Item.BranchClose) {
                branches.close(ops.size)
                if (entered != beforeBranch) entered = null
                index++
            } else if (item is Item.LedgerLine) {
                index += emitPage(item, index)
            } else {
                emit(item, lower(item, anchors[item.ref]))
                index++
            }
        }
        return if (problems.any { it.severity == Severity.ERROR }) Outcome.Err(problems) else finish()
    }

    private fun finish(): Outcome<LoweredEpisode> {
        val resolved = branches.resolve(ops)
        val written =
            PackTimeline(resolved, interactions.toList(), pages.toList(), firstAuthoredTime = firstAuthoredTime)
        val timeline = written.direct(overrides, refs, player)
        val timed = timeline.withClocks(overrides, refs, season.pacing, problems) ?: return Outcome.Err(problems)
        return tables(timed.ops).flatMap { tables -> timed.pack(tables) }
    }

    /** What the tables say of a line itself goes into the line: here the minute at which a message was set. */
    private fun PackTimeline.pack(tables: StoryData): Outcome<LoweredEpisode> =
        ops.setForLater(tables.of(Laters), refs, overrides.stage).flatMap { said ->
            val answers = ast.items.filterIsInstance<Item.Choice>().map { choice -> choice.options.map { it.ref } }
            val full = copy(ops = said, direction = direction + tables.pictures)
            val pack = makePack(source.manifest, season.season.id, ast, full, season.pins, narration.places.toMap())
            Outcome.Ok(LoweredEpisode(pack, OpSourceMap(refs.toList(), answers), tables), problems)
        }

    private fun tables(played: List<Op>): Outcome<StoryData> {
        val file = overrides.file ?: return Outcome.Ok(StoryData())
        val lines = ScriptLines(Anchors(season, episode, source.fileDeclarations().getOrNull()), file, played, refs)
        return StoryDataReader(StoryNames(source, listOf(season)), lines).also { file.story?.let(it::episode) }.result()
    }

    private fun emitPage(
        item: Item.LedgerLine,
        index: Int,
    ): Int {
        val remaining = ast.items.subList(index, ast.items.size)
        val lines = remaining.takeWhile { it is Item.LedgerLine }.filterIsInstance<Item.LedgerLine>()
        ledger.hostProblem(item.ref)?.let {
            problems.add(it)
            return lines.size
        }
        emit(item, listOf(Op.Page(pages.size)))
        val page = ledger.page(pages.size, lines)
        val bank = overrides.banks[pages.size]
        pages.add(if (bank == null) page else PageDef(page.lines, bank))
        return lines.size
    }

    private fun lower(
        item: Item,
        anchor: SemanticAnchor?,
    ): List<Op> {
        val at = season.resolved.times[item.ref]
        return when (item) {
            is Item.Message -> {
                message(item)
            }

            is Item.Event -> {
                lowerEvent(item)
            }

            is Item.Pin -> {
                listOf(Op.Grant(item.id, overrides.pins[item.ref]?.mode ?: studio.script.model.ir.GrantMode.AUTO))
            }

            is Item.Choice -> {
                val index = interactions.size
                interactions.add(choices.lower(item, choiceContexts.getValue(item.ref), anchor))
                listOf(Op.Ask(index))
            }

            is Item.Notif -> {
                listOf(Op.Lock(item.text.withoutClock(), item == ast.items.lastOrNull(), at))
            }

            is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose, is Item.LedgerLine -> {
                emptyList()
            }
        }
    }

    private fun lowerEvent(item: Item.Event): List<Op> {
        val at = season.resolved.times[item.ref]
        val event = grammar.classify(item.text)
        val count = overrides.forwardedCount(item.ref, event.kind, contexts[item.ref]?.toIr(), problems)
        return when (event.kind) {
            EventKinds.NARRATION -> {
                listOf(Op.Narrate(narration.read(event).beats, at, count))
            }

            EventKinds.LOCATION -> {
                narration.read(event).let { scene ->
                    listOfNotNull(scene.place?.let { Op.Scene(it, scene.beats, at) })
                }
            }

            else -> {
                listOf(Op.Sys(SysEvent(event.kind, event.fields), at))
            }
        }
    }

    private fun message(item: Item.Message): List<Op> {
        val id = (contexts[item.ref] as? Context.InThread)?.id
        val thread = season.resolved.threads.threads[id]
        if (thread?.kind == ThreadKind.ARCHIVE) return emptyList()
        val resolved = season.resolved.speakers[item.ref] ?: player
        val from = if (source.cast.contacts.any { it.id == resolved }) resolved else player
        return lowerMessage(item, from, episode.media[item.ref], season.resolved.times[item.ref])
    }

    private fun emit(
        item: Item,
        emitted: List<Op>,
    ) {
        if (emitted.isEmpty()) return
        val context = if (item is Item.Choice) choiceContexts.getValue(item.ref) else contexts.getValue(item.ref)
        val next = if (emitted.first() is Op.Scene) OpContext.InScene else context.toIr()
        if (firstAuthoredTime == null && !branches.active && !phones.cameAway(item)) {
            firstAuthoredTime = phones.opening(item, season.openingClock(item, next, source.cast, grammar))
        }
        if (entered != next) {
            append(Op.Enter(next), item.ref)
            entered = next
        }
        append(seals.before(item.ref))
        emitted.forEach { append(it, item.ref) }
        append(seals.behind(item.ref))
    }

    private fun before(
        item: Item,
        index: Int,
        nights: List<NightAsk>,
    ) {
        if (index == ast.items.lastIndex) nights.forEach(::ask)
        phones.before(item)?.let { emit(item, listOf(it)) }
    }

    private fun ask(night: NightAsk) {
        if (night.road != null) {
            branches.open(ops.size)
            append(Op.JumpUnless(night.road, ops.size), night.ref)
        }
        append(Op.Ask(interactions.size), night.ref)
        interactions.add(night.asks)
        if (night.road != null) branches.close(ops.size)
    }

    private fun append(pills: List<SealPill>) =
        pills.forEach { pill ->
            pill.asks?.let {
                append(Op.Ask(interactions.size), pill.ref)
                interactions.add(it)
            }
            append(pill.op, pill.ref)
        }

    private fun append(
        op: Op,
        ref: SourceRef,
    ) {
        ops.add(op)
        refs.add(ref)
    }
}
