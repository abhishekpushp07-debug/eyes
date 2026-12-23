package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.Severity
import studio.script.compiler.read.TextInspection

internal data class ScriptBytes(
    val file: String,
    val bytes: ByteArray,
)

internal data class ScriptLines(
    val file: String,
    val lines: List<String>,
)

internal fun readLines(input: ScriptBytes): Outcome<ScriptLines> {
    val lines = mutableListOf<String>()
    val problems = TextInspection(input.file) { _, text -> lines.add(text) }.inspect(input.bytes)
    return if (problems.any { it.severity == Severity.ERROR }) {
        Outcome.Err(problems)
    } else {
        Outcome.Ok(ScriptLines(input.file, lines), problems)
    }
}

/** Each stage can return several diagnostics. An error only stops this episode. */
internal interface Stages<L, P, R, I, C> {
    fun lex(lines: ScriptLines): Outcome<L>

    fun parse(tokens: L): Outcome<P>

    fun resolve(episode: P): Outcome<R>

    fun lower(tree: R): Outcome<I>

    fun check(instructions: I): Outcome<C>

    fun emit(checked: C): Outcome<List<ByteArray>>

    fun run(input: ScriptBytes): Outcome<List<ByteArray>> =
        readLines(input)
            .flatMap(::lex)
            .flatMap(::parse)
            .flatMap(::resolve)
            .flatMap(::lower)
            .flatMap(::check)
            .flatMap(::emit)
}

// A stage without an implementation can never publish script bytes as a playable pack.
internal object EmptyStages : Stages<ScriptLines, ScriptLines, ScriptLines, Unit, Unit> {
    override fun lex(lines: ScriptLines) = Outcome.Ok(lines)

    override fun parse(tokens: ScriptLines) = Outcome.Ok(tokens)

    override fun resolve(episode: ScriptLines) = Outcome.Ok(episode)

    override fun lower(tree: ScriptLines) = Outcome.Ok(Unit)

    override fun check(instructions: Unit) = Outcome.Ok(Unit)

    override fun emit(checked: Unit) = Outcome.Ok(emptyList<ByteArray>())
}
