package studio.script.compiler.report

import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

private const val WHOLE = 100
private const val ONE_EPISODE = 1
private const val QUOTE = 90

/** One page for the writer's phone: what every episode carries, what is too much, and what could be better seen. */
internal class MediaPage(
    private val weights: MediaWeights,
) {
    fun html(
        episodes: List<MediaEpisode>,
        faults: List<String>,
        near: List<String> = emptyList(),
    ): String {
        val head = (if (faults.isEmpty()) GOOD else list(faults)) + soon(near)
        val loads = episodes.map { it.pack }.loads()
        val films = loads.values.flatMap { it.films }.sumOf(weights::small)
        val average = (weights.installed() - films) / episodes.size.coerceAtLeast(ONE_EPISODE)
        val season =
            bar("Without films, with the room tones of the title, an episode on average", average, MediaLimit.SEASON)
        return PAGE_HEAD + "<h1>Films and rooms</h1>" + head + season +
            episodes.joinToString("") { episode(it, loads.getValue(it.pack)) } +
            "</main></html>\n"
    }

    private fun list(faults: List<String>) =
        faults.joinToString(
            "",
            "<h2 class=bad>${faults.size} to mend</h2><ul class=bad>",
            "</ul>",
        ) { "<li>${it.safe()}</li>" }

    private fun soon(near: List<String>) =
        if (near.isEmpty()) "" else "<h2>Nearly full</h2>" + near.joinToString("") { "<p>${it.safe()}</p>" }

    private fun episode(
        episode: MediaEpisode,
        load: MediaLoad,
    ): String {
        val rows = episode.pack.mediaRows().filter(load::concerns)
        val title =
            episode.pack.run {
                "<h2>Episode ${header.episode} · ${header.name.safe()} <small>$address</small></h2>"
            }
        if (rows.isEmpty() && episode.open.isEmpty()) return "$title<p>Words and pictures only.</p>"
        return title + shares(load) + rows.joinToString("") { row(it, episode.pack) } + proposals(episode)
    }

    private fun shares(load: MediaLoad): String {
        val bars =
            listOf(
                Triple("Films, small phone", load.films.sumOf(weights::small), MediaLimit.SMALL_FILMS),
                Triple("Films, large phone", load.films.sumOf(weights::large), MediaLimit.LARGE_FILMS),
                Triple("Everything else", load.others.sumOf(weights::small), MediaLimit.EPISODE),
            )
        return bars.joinToString("") { (label, bytes, limit) -> bar(label, bytes, limit) }
    }

    private fun bar(
        label: String,
        bytes: Long,
        limit: MediaLimit,
    ): String =
        "<p class=bar>$label <b>${kilobytes(bytes)}</b> of ${kilobytes(limit.bytes)}" +
            "<i style=\"width:${(bytes * WHOLE / limit.bytes).coerceAtMost(WHOLE.toLong())}%\"></i></p>"

    private fun row(
        row: MediaRow,
        pack: EpisodePack,
    ): String {
        val asked = row.questions.joinToString { "question ${it.inc()}" }.ifEmpty { "no question" }
        val alone = if (row.unanswerable(pack).isEmpty()) "yes" else "no"
        return "<section><h3>${row.toString().safe()}</h3><dl>" +
            pair("Weighs", kilobytes(row.files.sumOf(weights::large))) +
            pair(
                "Without it",
                "${kilobytes(row.plain.files.sumOf(weights::small))} in ${row.plain.files.size} pictures",
            ) +
            pair("Asked in", asked) +
            (if (row.questions.isEmpty()) "" else pair("Pictures alone can answer", alone)) + "</dl></section>"
    }

    private fun pair(
        name: String,
        value: String,
    ) = "<dt>$name<dd>${value.safe()}"

    private fun proposals(episode: MediaEpisode): String {
        if (episode.open.isEmpty()) return ""
        val cards =
            episode.open.joinToString("") { open ->
                val line =
                    episode.lines
                        .getOrNull(open.beat)
                        ?.line
                        ?.let { "line $it" }
                        .orEmpty()
                val quote = (episode.pack.ops.getOrNull(open.beat) as? Op.Say)?.words().orEmpty()
                "<section class=ask><h3>${open.item} <small>$line</small></h3><p>Now: ${open.why.label}. " +
                    "It could be a ${open.why.form.label}.</p>" +
                    (if (quote.isEmpty()) "" else "<blockquote>${quote.take(QUOTE).safe()}</blockquote>") +
                    "<p>Questions on it: ${open.questions.size}</p></section>"
            }
        return "<h3>Better seen?</h3><p>Write yes, no or later in <code>book/second-look.toml</code>.</p>$cards"
    }
}

private const val GOOD = "<p class=good>Everything fits, and the weakest phone can finish every question.</p>"

private fun String.safe(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private const val PAGE_HEAD =
    """<!doctype html><html lang=en><meta charset=utf-8><meta name=viewport content="width=device-width">
<title>Films and rooms</title><style>
:root{color-scheme:light dark}body{font:17px/1.5 system-ui;margin:0}main{max-width:40rem;margin:auto;padding:1rem}
h2{margin-top:2.5rem}section{border:1px solid #8884;border-radius:12px;padding:.25rem 1rem;margin:.75rem 0}
dl{display:grid;grid-template-columns:auto 1fr;gap:.25rem 1rem}dd{margin:0;text-align:right}
.bar i{display:block;height:6px;border-radius:3px;background:#3a7bd5}.bad{color:#c62828}.good{color:#2e7d32}
.ask{border-color:#c9971c}blockquote{margin:0;padding-left:.75rem;border-left:3px solid #8886}
@media(prefers-color-scheme:dark){.bad{color:#ff8a80}.good{color:#a5d6a7}}
</style><main>"""
