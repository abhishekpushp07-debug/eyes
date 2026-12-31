package studio.script.compiler.report

import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Need

/** One page to look at while the last files are being made: first how far each kind is, then what is open, in the order of the story. */
public object MissingPage {
    public fun of(needs: List<Need>): String {
        val open = needs.filter { it.lacks.isNotEmpty() }
        val head = if (open.isEmpty()) "All ${needs.size} are ready" else "${open.size} of ${needs.size} are not ready"
        return "$HEAD<h1>$head</h1>" + files(open) + kinds(needs) + episodes(open.groupBy { it.episode }) + "\n"
    }

    private fun episodes(all: Map<Int, List<Need>>): String {
        val ways = all.entries.joinToString(" · ", "<p>") { (at, own) -> "<a href=#e$at>${name(at)}</a> ${own.size}" }
        val lists =
            all.entries.joinToString("") { (at, own) ->
                own.joinToString("", "<h2 id=e$at>${name(at)}</h2><ol>", "</ol>", transform = ::item)
            }
        return if (all.keys.singleOrNull() == null) ways + lists else lists
    }

    /** Files come first: nothing else about a thing can be looked at before it is there. */
    private fun files(open: List<Need>): String {
        val missing = open.filter { Lack.FILE in it.lacks }
        val first = missing.firstOrNull() ?: return "<p>Every file is there."
        val last =
            missing
                .last()
                .takeIf { it != first }
                ?.let { ", the last is ${link(it)}" }
                .orEmpty()
        return "<p><b>${missing.size} without a file.</b> The first is ${link(first)}$last."
    }

    private fun kinds(needs: List<Need>): String {
        val lacks = Lack.entries.filter { lack -> needs.any { lack in it.lacks } }
        val rows =
            needs.groupBy { it.kind }.map { (kind, all) ->
                val counts = lacks.map { lack -> "${all.count { lack in it.lacks }}".takeIf { it != "0" }.orEmpty() }
                listOf(kind.safe(), "${all.count { it.lacks.isEmpty() }} of ${all.size}") + counts
            }
        val head = (listOf("", "ready") + lacks.map(short::getValue)).joinToString("<th>", "<table><tr><th>")
        return rows.joinToString("", head, "</table>" + if (Lack.WORDS in lacks) WORDS else "") {
            it.joinToString("<td>", "<tr><td>")
        }
    }

    private fun item(need: Need): String {
        val says = need.lacks.joinToString(", ", transform = short::getValue).replace(GONE, "<mark>$GONE</mark>")
        val home = homes[need.kind]?.takeIf { Lack.FILE in need.lacks }?.format(need.episode, need.id.safe())
        return "<li id=${need.anchor()}><b>${need.id.safe()}</b> $says<br><small>" +
            home?.let { "goes to $it<br>" }.orEmpty() +
            "asked for in ${need.place.file.safe()}, line ${need.place.line}</small>"
    }

    private fun link(need: Need) = "<a href=#${need.anchor()}>${need.id.safe()}</a>"

    private fun Need.anchor() = "\"${kind.safe()}-${id.safe()}\""

    private fun name(episode: Int) = if (episode == TITLE) "The phone itself" else "Episode $episode"

    private fun String.safe() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    internal val short =
        mapOf(
            Lack.FILE to GONE,
            Lack.ROW to "no [[film]]",
            Lack.MOTION to "does not move",
            Lack.STAND_IN to "stand-in",
            Lack.LIMIT to "too big",
            Lack.RECORD to "no record",
            Lack.LICENCE to "no licence",
            Lack.SPEAKER to "no speaker",
            Lack.VOICE to "wrong voice",
            Lack.WORDS to "no words",
        )

    /** Where TitleWalker looks for a file of each kind. */
    private val homes =
        mapOf(
            "image" to "assets/img/e%d/%s.webp",
            "voice" to "assets/audio/voice/e%d/%s.ogg",
            "clip" to "assets/clip/e%d/%s.mp4",
        )

    private const val TITLE = 0
    private const val GONE = "no file"
    private const val WORDS = "<p><small>No words: nothing to read for somebody who cannot see or hear it.</small>"
    private const val HEAD =
        "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>" +
            "<title>What is missing</title><style>body{font:16px/1.5 system-ui;margin:24px auto;max-width:720px;" +
            "padding:0 16px;color-scheme:light dark}table{border-collapse:collapse;display:block;overflow-x:auto}" +
            "td,th{text-align:left;padding:6px 10px 6px 0;border-bottom:1px solid #8885}" +
            "ol{padding-left:28px}li{margin:12px 0;overflow-wrap:anywhere}" +
            "li:target{outline:2px solid;outline-offset:6px}" +
            "small{opacity:.75}</style>"
}
