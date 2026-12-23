package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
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
import studio.script.model.ir.Anchor
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.compiler.sem.Anchor as SemanticAnchor

public data class OpSourceMap(
    val refs: List<SourceRef>,
)

public data class LoweredEpisode(
    val pack: EpisodePack,
    val sources: OpSourceMap,
)

public object Lowering {
    public fun lower(
        source: TitleSource,
        season: SeasonTree,
        episode: SeasonEpisode,
    ): Outcome<LoweredEpisode> {
        val ast = episode.ast ?: return Outcome.Err(episode.problems)
        return LoweringRun(source, season, episode, ast).run()
    }
}

private class LoweringRun(
    private val source: TitleSource,
    private val season: SeasonTree,
    private val episode: SeasonEpisode,
    private val ast: EpisodeAst,
) {
    private val ops = mutableListOf<Op>()
    private val refs = mutableListOf<SourceRef>()
    private val interactions = mutableListOf<InteractionDef>()
    private val pages = mutableListOf<PageDef>()
    private val problems = mutableListOf<Problem>()
    private val grammar = EventGrammar(source.manifest)
    private val narration = Narration()
    private val outcomes = Outcomes()
    private val player =
        source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val contexts = season.resolved.contexts
    private val choiceContexts = ChoiceContext.resolve(ast, contexts)
    private val beats = Beats(source.manifest, source.cast, grammar, episodes = season.episodes.mapNotNull { it.ast })
    private var entered: OpContext? = null
    private val branches = Branches()
    private var beforeBranch: OpContext? = null

    fun run(): Outcome<LoweredEpisode> {
        val result = ProofAnchor.resolve(ast, contexts, beats)
        problems.addAll(result.problemsOrEmpty())
        val anchors = result.getOrNull().orEmpty()
        var index = 0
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
                val lines =
                    ast.items
                        .subList(index, ast.items.size)
                        .takeWhile {
                            it is Item.LedgerLine
                        }.filterIsInstance<Item.LedgerLine>()
                emit(item, listOf(Op.Page(pages.size)))
                pages.add(page(lines))
                index += lines.size
            } else {
                emit(item, lower(item, anchors[item.ref]))
                index++
            }
        }
        if (problems.any { it.severity == Severity.ERROR }) return Outcome.Err(problems)
        val timeline = PackTimeline(branches.resolve(ops), interactions.toList(), pages.toList())
        val pack = makePack(source.manifest, season.season.id, ast, timeline, season.pins, narration.places.toMap())
        return Outcome.Ok(LoweredEpisode(pack, OpSourceMap(refs.toList())), problems)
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
                val event = grammar.classify(item.text)
                when (event.kind) {
                    EventKinds.NARRATION -> {
                        listOf(Op.Narrate(narration.read(event).beats, at))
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

            is Item.Pin -> {
                listOf(Op.Grant(item.id))
            }

            is Item.Choice -> {
                val index = interactions.size
                interactions.add(interaction(item, anchor))
                listOf(Op.Ask(index))
            }

            is Item.Notif -> {
                listOf(Op.Lock(item.text.replaceFirst(clockPrefix, ""), item == ast.items.lastOrNull(), at))
            }

            is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose, is Item.LedgerLine -> {
                emptyList()
            }
        }
    }

    private fun message(item: Item.Message): List<Op> {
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
        val resolution = ResolveMode.infer(item, present, source.manifest.meters)
        val options = item.options.mapIndexed { index, option -> option(option, index, present, resolution, context) }
        val kind =
            when (present) {
                Present.Card -> Presentation.CARD
                Present.Reply -> Presentation.REPLY
                Present.Proof -> Presentation.PROOF
                is Present.Tool -> Presentation.TOOL
            }
        val target =
            when (anchor) {
                is SemanticAnchor.ByText -> Anchor.ByText(anchor.thread, anchor.fragment)
                is SemanticAnchor.LastFromContact -> Anchor.LastFromContact(anchor.thread)
                null -> null
            }
        return InteractionDef(
            kind,
            (present as? Present.Tool)?.kind,
            Resolution.valueOf(resolution.name),
            item.prompt,
            target,
            options,
        )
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
        val say =
            when (val mode = SayMode.infer(option.label, present, context, source.manifest.vocab)) {
                SayMode.Label -> option.label
                SayMode.None -> null
                is SayMode.Quoted -> mode.text
            }
        return OptionDef(
            option.label,
            say,
            ChoiceResult.valueOf(option.result.name),
            effects?.pins.orEmpty(),
            if (option.pins.isEmpty()) listOf(Target.Pick(index)) else option.pins.map { Target.Pin(it) },
            effects?.flags.orEmpty(),
            effects?.meters.orEmpty().map { MeterChange(it.meterId, it.delta) },
            outcome = outcomes.lower(beats.split(option.outcome, context), player, say),
        )
    }

    private fun page(lines: List<Item.LedgerLine>): PageDef {
        val bank = (lines.flatMap { it.answers } + listOfNotNull(source.manifest.vocab.unknownToken)).distinct()
        val parts =
            lines.map { line ->
                buildList {
                    var end = 0
                    for (blank in blanks.findAll(line.text)) {
                        if (blank.range.first > end) add(PagePart.Text(line.text.substring(end, blank.range.first)))
                        add(PagePart.Blank(blank.groupValues.last()))
                        end = blank.range.last.inc()
                    }
                    if (end < line.text.length) add(PagePart.Text(line.text.substring(end)))
                }
            }
        return PageDef(parts, bank)
    }

    private fun emit(
        item: Item,
        emitted: List<Op>,
    ) {
        if (emitted.isEmpty()) return
        val context = if (item is Item.Choice) choiceContexts.getValue(item.ref) else contexts.getValue(item.ref)
        val next = if (emitted.first() is Op.Scene) OpContext.InScene else context.toIr()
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

    private companion object {
        val clockPrefix = Regex("""^\d{1,2}:\d{2} · """)
        val blanks = Regex("""\[([^]]+)]""")
    }
}

private fun Context.toIr(): OpContext =
    when (this) {
        is Context.InThread -> OpContext.InThread(id)
        is Context.InApp -> OpContext.InApp(id)
        Context.InScene -> OpContext.InScene
    }
