package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryNames
import studio.script.compiler.bind.actionGlyph
import studio.script.compiler.bind.forwardedCount
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.withoutClockPrefix
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.Effects
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Narration
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.ProofAnchor
import studio.script.compiler.sem.ResolveMode
import studio.script.compiler.sem.SayMode
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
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
    ): Outcome<LoweredEpisode> {
        val ast = episode.ast ?: return Outcome.Err(episode.problems)
        return LoweringRun(source, season, episode, ast, history).run()
    }
}

private class LoweringRun(
    private val source: TitleSource,
    private val season: SeasonTree,
    private val episode: SeasonEpisode,
    private val ast: EpisodeAst,
    private val history: SeedHistory?,
) {
    private val overrides = episode.bindings.overrides
    private val ops = mutableListOf<Op>()
    private val refs = mutableListOf<SourceRef>()
    private val interactions = mutableListOf<InteractionDef>()
    private val pages = mutableListOf<PageDef>()
    private val problems = mutableListOf<Problem>()
    private val grammar = EventGrammar(source.manifest)
    private val narration = Narration()
    private val ledger by lazy { LedgerPages(source, ast, season, grammar) }
    private val outcomes = Outcomes()
    private val player =
        source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val contexts = season.resolved.contexts
    private val choiceContexts = ChoiceContext.resolve(ast, contexts) + overrides.routes(season)
    private val beats = Beats(source.manifest, source.cast, grammar, episodes = season.episodes.mapNotNull { it.ast })
    private var entered: OpContext? = null
    private val branches = Branches()
    private var beforeBranch: OpContext? = null
    private var firstAuthoredTime: StoryClock? = null

    fun run(): Outcome<LoweredEpisode> {
        problems.addAll(Endings.check(ast, season, grammar, episode.entry.file))
        val seeds = history?.let { ProofAnchor.Seeds(it, player) }
        val result = ProofAnchor.resolve(ast, contexts, beats, choiceContexts, seeds)
        problems.addAll(result.problemsOrEmpty())
        val anchors = result.getOrNull().orEmpty()
        var index = ast.items.indices.first
        while (index < ast.items.size) {
            val item = ast.items[index]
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
        if (problems.any { it.severity == Severity.ERROR }) return Outcome.Err(problems)
        val timeline =
            PackTimeline(
                branches.resolve(ops),
                interactions.toList(),
                pages.toList(),
                firstAuthoredTime = firstAuthoredTime,
            ).direct(overrides, refs, player)
        return storyRows(timeline.ops).flatMap { rows ->
            val full = timeline.copy(direction = timeline.direction + rows.pictures)
            val pack = makePack(source.manifest, season.season.id, ast, full, season.pins, narration.places.toMap())
            Outcome.Ok(LoweredEpisode(pack, OpSourceMap(refs.toList()), rows), problems)
        }
    }

    private fun storyRows(played: List<Op>): Outcome<StoryRows> {
        val toml = overrides.file?.story ?: return Outcome.Ok(StoryRows())
        val lines = ScriptLines(Anchors(season, episode), played, refs)
        return StoryRowReader(toml, StoryNames(source, listOf(season)), lines).read()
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
                interactions.add(interaction(item, anchor))
                listOf(Op.Ask(index))
            }

            is Item.Notif -> {
                listOf(Op.Lock(item.withoutClockPrefix(), item == ast.items.lastOrNull(), at))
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

    private fun interaction(
        item: Item.Choice,
        anchor: SemanticAnchor?,
    ): InteractionDef {
        val context = choiceContexts.getValue(item.ref)
        val present = Present.infer(item, context, source.manifest.vocab)
        val binding = overrides.choices[item.ref]
        val resolution = binding?.effectMode ?: ResolveMode.infer(item, present, source.manifest.meters)
        val options = item.options.mapIndexed { index, option -> option(option, index, present, resolution, context) }
        val target =
            when (anchor) {
                is SemanticAnchor.ByText -> Anchor.ByText(anchor.thread, anchor.fragment)
                is SemanticAnchor.LastFromContact -> Anchor.LastFromContact(anchor.thread)
                null -> null
            }
        val interaction =
            InteractionDef(
                binding?.present ?: present.toIr(),
                binding?.block?.get("tool") ?: (present as? Present.Tool)?.kind,
                binding?.resolve ?: Resolution.valueOf(resolution.name),
                item.prompt,
                target,
                options,
            )
        IrVerifier.retryProblem(interaction, item.ref)?.let(problems::add)
        return interaction
    }

    private fun option(
        option: Option,
        index: Int,
        present: Present,
        resolution: ResolveMode,
        context: Context,
    ): OptionDef {
        val extracted = Effects.extract(option, season.flags, resolution)
        problems.addAll(extracted.problemsOrEmpty())
        val effects = extracted.getOrNull()
        val inferred =
            when (val mode = SayMode.infer(option.label, present, context, source.manifest.vocab)) {
                SayMode.Label -> option.label
                SayMode.None -> null
                is SayMode.Quoted -> mode.text
            }
        val settings = overrides.options[option.ref]
        val say = if (settings?.overridesSay == true) settings.say else inferred
        return OptionDef(
            option.label,
            say,
            ChoiceResult.valueOf(option.result.name),
            effects?.pins.orEmpty(),
            overrides.targets[option.ref]
                ?: if (option.pins.isEmpty()) listOf(Target.Pick(index)) else option.pins.map { Target.Pin(it) },
            effects?.flags.orEmpty(),
            effects?.meters.orEmpty().map { MeterChange(it.meterId, it.delta) },
            outcome = outcomes.lower(beats.split(option.outcome, context), player, say),
            glyph = settings?.actionGlyph(say, option.ref, problems),
        )
    }

    private fun emit(
        item: Item,
        emitted: List<Op>,
    ) {
        if (emitted.isEmpty()) return
        val context = if (item is Item.Choice) choiceContexts.getValue(item.ref) else contexts.getValue(item.ref)
        val next = if (emitted.first() is Op.Scene) OpContext.InScene else context.toIr()
        if (firstAuthoredTime == null && !branches.active) {
            firstAuthoredTime = season.openingClock(item, next, source.cast, grammar)
        }
        if (entered != next) {
            append(Op.Enter(next), item.ref)
            entered = next
        }
        emitted.forEach { append(it, item.ref) }
    }

    private fun append(
        op: Op,
        ref: SourceRef,
    ) {
        ops.add(op)
        refs.add(ref)
    }
}
