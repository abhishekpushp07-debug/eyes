package studio.script.compiler.report

import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Need

/** One page to look at while the last files are being made: first how far each kind is, then what is open, in the order of the story. */
public object MissingPage {
    public fun of(needs: List<Need>): String {
        val open = needs.filter { it.lacks.isNotEmpty() }
        return buildString {
            append(HEAD)
            append("<h1>${open.size} of ${needs.size} are not ready</h1>")
            if (open.isNotEmpty()) append("<p>The player meets <b>${open.first().id.safe()}</b> first.</p>")
            append(kinds(needs))
            for ((episode, own) in open.groupBy { it.episode }) {
                append(if (episode == TITLE) "<h2>The phone itself</h2>" else "<h2>Episode $episode</h2>")
                own.joinTo(
                    this,
                    "",
                    "<ol>",
                    "</ol>",
                ) { "<li><b>${it.id.safe()}</b> ${it.kind.safe()} ${says(it)}</li>" }
            }
            appendLine()
        }
    }

    private fun kinds(needs: List<Need>): String =
        needs
            .groupBy {
                it.kind
            }.entries
            .joinToString("", "<table><tr><th>kind<th>ready<th>of" + heads(), "</table>") { (kind, all) ->
                val lacks = Lack.entries.joinToString("") { lack -> "<td>${all.count { lack in it.lacks }}" }
                "<tr><td>${kind.safe()}<td>${all.count { it.lacks.isEmpty() }}<td>${all.size}$lacks"
            }

    private fun heads() = Lack.entries.joinToString("") { "<th>" + it.name.lowercase().replace('_', ' ') }

    private fun says(need: Need) =
        need.lacks.joinToString(", ") { it.says } +
            "<br><small>${need.place.file.safe()}, line ${need.place.line}</small>"

    private fun String.safe() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private const val TITLE = 0
    private const val HEAD =
        "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>" +
            "<title>What is missing</title><style>body{font:16px/1.5 system-ui;margin:24px auto;max-width:720px;" +
            "padding:0 16px;color-scheme:light dark}table{border-collapse:collapse;display:block;overflow-x:auto}" +
            "td,th{text-align:left;padding:6px 10px;border-bottom:1px solid #8885;font-variant-numeric:tabular-nums}" +
            "li{margin:10px 0}small{opacity:.7}</style>"
}
