package studio.ui.testkit.sheet

internal const val EPISODE_FOLDER = "app/build/reports/episode-one"

internal enum class Chapter(
    val label: String,
) {
    OPEN("Cold open"),
    CONVERSATION("Conversation"),
    PROOF("Evidence and proof"),
    FILES("Files"),
    TOOLS("Tools"),
    DAY("Day page and ending"),
    LIBRARY("Library and settings"),
}

internal data class Placement(
    val chapter: Chapter = Chapter.OPEN,
    val night: Boolean = false,
    val episode: Boolean = false,
    val captureHash: String? = null,
)

internal fun StringBuilder.introduction(frames: List<JourneyFrame>) {
    append("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\">")
    append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
    append("<title>Book 1 · Screen review</title><style>")
    append(STYLE)
    append("</style><body><header id=top><small>Studio / Book 1</small><h1>Screen review</h1>")
    val live = frames.count { it.placement.episode }
    val pairs = frames.count { it.dark != null }
    append("<p>${frames.size} screens · $pairs theme pairs</p>")
    if (frames.none { it.placement.episode }) {
        append("<p>Reference preview. The Episode 1 run is pending.</p>")
    } else {
        append("<p>$live captures from Episode 1 appear alongside the component references.</p>")
    }
    append("</header><nav aria-label=\"Chapters\">")
    for (chapter in frames.map { it.placement.chapter }.distinct()) {
        append("<a href=\"#${chapter.name}\">${chapter.label}</a>")
    }
    append("<a href=\"#census\">Image counts</a></nav><main>")
}

internal fun StringBuilder.totals(census: Map<String, Int>) {
    append("</main><footer><h2 id=\"census\">Reference images</h2><table>")
    append("<thead><tr><th>Module</th><th>Goldens</th></tr></thead><tbody>")
    for ((module, count) in census.toSortedMap()) {
        append("<tr><td>$module</td><td>$count</td></tr>")
    }
    append("</tbody><tfoot><tr><th>Total</th><th>${census.values.sum()}</th></tr></tfoot></table>")
    append("<a href=\"#top\">Back to top</a></footer></body></html>")
}

private const val STYLE = """
*{box-sizing:border-box}
body{margin:0;background:#f4f3ee;color:#1e3230;font:16px/1.5 system-ui,sans-serif}
header,nav,main,footer{padding-inline:max(5vw,(100vw - 83rem)/2)}
header{padding-block:2.8rem 1.8rem;background:#143d39;color:white}
h1,h2{font:normal clamp(2.4rem,5vw,4.6rem)/1.1 Georgia,serif;margin:.4rem 0}
small,span{display:block;font:600 .76rem/1.5 system-ui;letter-spacing:.08em}
small{color:#236656;text-transform:uppercase}
header small{color:#b8eee1}
header p{margin:.5rem 0}
:target{scroll-margin-top:1rem}
nav{display:flex;flex-wrap:wrap;gap:.6rem 1.4rem;padding-block:1.1rem;background:white}
a{color:#14574b;text-underline-offset:4px}
main{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:1.7rem 1rem}
h2{grid-column:1/-1;font-size:2rem;padding-top:2rem}
figure{margin:0;border-top:1px solid #b6c7c3;padding-top:.75rem;break-inside:avoid;align-self:start}
.pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 1rem;grid-column:span 2}
figcaption{grid-column:1/-1;min-height:5rem;font-weight:600}
.phone{display:grid;gap:.35rem;color:#405c55;text-align:center}
img{width:100%;border-radius:12px;outline:1px solid #14262323;box-shadow:0 5px 16px #1426230f}
footer{margin-top:3rem;padding-bottom:4rem;background:white}
table{width:min(32rem,100%);border-collapse:collapse;margin:1.2rem 0}
td,th{text-align:left;padding:.35rem 0;border-top:1px solid #d2dfda}
td:last-child,th:last-child{text-align:right;font-variant-numeric:tabular-nums}
@media(max-width:63rem){main{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:35rem){.single{grid-column:1/-1}figcaption{min-height:auto;margin-bottom:.8rem}}
@media print{header{color:#143d39;background:white}nav{display:none}img{box-shadow:none}h2{break-after:avoid}}
"""
