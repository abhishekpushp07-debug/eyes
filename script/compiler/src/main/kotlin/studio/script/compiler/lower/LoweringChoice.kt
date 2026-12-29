package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.actionGlyph
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.Effects
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.ResolveMode
import studio.script.compiler.sem.SayMode
import studio.script.model.ContactKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.compiler.sem.Anchor as SemanticAnchor

/** One choice of the script with its binding becomes one interaction. A new form of answer is lowered here. */
internal class LoweringChoice(
    private val source: TitleSource,
    private val flags: FlagRegistry,
    private val overrides: Overrides,
    private val beats: Beats,
    private val problems: MutableList<Problem>,
) {
    private val outcomes = Outcomes()

    fun lower(
        item: Item.Choice,
        context: Context,
        anchor: SemanticAnchor?,
    ): InteractionDef {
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
        val extracted = Effects.extract(option, flags, resolution)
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
            outcome = outcomes.lower(beats.split(option.outcome, context), source.player, say),
            glyph = settings?.actionGlyph(say, option.ref, problems),
        )
    }
}

internal val TitleSource.player: ContactId get() = cast.contacts.single { it.kind == ContactKind.ME }.id
