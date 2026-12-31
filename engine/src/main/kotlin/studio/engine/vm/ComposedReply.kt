package studio.engine.vm

import studio.engine.paper.Composition
import studio.engine.paper.statement
import studio.script.model.ir.Body
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.Statement

/** A composed reply opens its outcome with his own words, where the option has the writer's example. */
internal fun Execution.composed(op: Op.Say): Op.Say {
    val frame = world.cursor.frame?.takeIf { it.index == FIRST && op.from == world.player } ?: return op
    val page = world.pending.attempt(frame.interaction).answer as? ClauseTarget ?: return op
    val statement = pack.statement(frame.interaction)?.takeIf { it.kind == Statement.Kind.REPLY } ?: return op
    val example = op.body as? Body.Text ?: return op
    val words = Composition.of(statement, page.picked).lines.joinToString(" ") { it.text }
    return op.copy(body = example.copy(text = words + example.text.takeLastWhile { it in CLOSING }))
}

/** A page pushed back twice for one fault meets the writer's next answer to it, and the last one again when there is no more. */
internal fun InteractionDef.answering(
    given: Target,
    tried: Set<Int>,
    early: Boolean,
): Int? {
    if (given !is ClauseTarget) return matchingOption(given, early)
    val fitting = options.indices.filter { index -> options[index].targets.any { it.matches(given) } }
    return fitting.firstOrNull { it !in tried } ?: fitting.lastOrNull()
}

private const val FIRST = 0
private const val CLOSING = ".!?\u2026\u0964"
