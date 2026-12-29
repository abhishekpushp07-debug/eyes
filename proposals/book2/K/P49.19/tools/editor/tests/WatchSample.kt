import studio.script.cli.WatchDraft
import studio.script.compiler.diag.Catalog

fun main() {
    val code = "BIND_CLIP"
    val entry = Catalog.entries.getValue(code)
    val sample = WatchDraft.Diagnostic(
        "seasons/demo/e01.txt", 12, 3, "\t# mock", "$code ${entry.problem}", entry.action,
    )
    print(sample.render())
}
