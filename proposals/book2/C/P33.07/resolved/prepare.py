"""Build a JVM-only event slice of the pinned compiler. No upstream writes."""
import hashlib
from pathlib import Path
import subprocess
import sys

here = Path(__file__).resolve().parent
root, out = map(Path, sys.argv[1:])
src = {}
for row in (here / "sources.sha256").read_text().splitlines():
    digest, path = row.split("  ")
    data = (root / path).read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit(f"technical source mismatch {path}")
    src[Path(path).stem] = data.decode()

subprocess.run([sys.executable, here.parent / "prepare_stream_host.py", root, out], check=True)
for name in ("EpisodeClock", "Ast", "RawLine", "HeaderParser", "OptionParser", "TimeResolver"):
    (out / f"{name}.kt").write_text(src[name])

# Keep Context, the source map, and the compiler's context conversion.
context = src["ContextResolver"].split("public sealed interface Context {", 1)[1].split("public object ContextResolver")[0]
(out / "Context.kt").write_text("""package studio.script.compiler.resolve
import studio.kernel.*
public sealed interface Context {""" + context)

# Keep at(), resolve(), find() and occurrence() intact. Only the AST and times are supplied in this slice.
a = src["Anchors"].replace("import studio.script.compiler.resolve.SeasonEpisode", "import studio.kernel.StoryInstant")
a = a.replace("import studio.script.compiler.resolve.SeasonTree", "")
(out / "Anchors.kt").write_text(a[:a.index("public class Anchors")] + """
internal data class SliceResolved(
    val times: Map<SourceRef, StoryInstant>,
    val contexts: Map<SourceRef, Context>,
)
internal data class SliceTree(val resolved: SliceResolved)
internal class Anchors(
    internal val items: List<Item>,
    times: Map<SourceRef, StoryInstant>,
    contexts: Map<SourceRef, Context> = emptyMap(),
) {
    internal val tree = SliceTree(SliceResolved(times, contexts))
""" + a[a.index("    public fun resolve("):a.index("    internal fun choice(")] +
    a[a.index("    internal fun at("):] + "\n" + src["BindingFile"][src["BindingFile"].index("internal fun invalid("):])

# Isolate event lowering and original Enter + payload emission. No choices, forwarded counts or opening clock.
m = src["LoweredEpisode"]
l = src["Lowering"]
event = l[l.index("    private fun lowerEvent("):l.index("    private fun message(")]
event = event.replace("season.resolved.times", "times")
event = event[:event.index("        val count =")] + "        val count: Int? = null\n" + event[event.index("        return when"):]
emit = l[l.index("    private fun emit("):]
emit = emit[:emit.index("        if (firstAuthoredTime")] + emit[emit.index("        if (entered != next)"):]
(out / "EventSlice.kt").write_text("""package studio.script.compiler.lower
import studio.kernel.*
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.*
import studio.script.model.ir.*

""" + m[m.index("public data class OpSourceMap"):m.index("public data class LoweredEpisode")] +
    m[m.index("internal fun Context.toIr"):m.index("internal fun Present.toIr")] + """
internal fun emitEvents(
    items: List<Item.Event>,
    times: Map<SourceRef, StoryInstant>,
    contexts: Map<SourceRef, Context>,
    grammar: EventGrammar,
): Pair<List<Op>, OpSourceMap> = EventSlice(times, contexts, grammar).run(items)

private class EventSlice(
    private val times: Map<SourceRef, StoryInstant>,
    private val contexts: Map<SourceRef, Context>,
    private val grammar: EventGrammar,
) {
    private val choiceContexts = contexts
    private var entered: OpContext? = null
    private val narration = Narration()
    private val ops = mutableListOf<Op>()
    private val refs = mutableListOf<SourceRef>()
    fun run(items: List<Item.Event>): Pair<List<Op>, OpSourceMap> {
        for (item in items) emit(item, lowerEvent(item))
        return ops.toList() to OpSourceMap(refs.toList())
    }

""" + event + emit)
print(f"{len(src)} verified extra compiler inputs, AST anchors, resolved clocks and event emission slice")
