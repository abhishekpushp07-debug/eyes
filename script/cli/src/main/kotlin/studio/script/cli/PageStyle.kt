package studio.script.cli

import studio.panel.PanelLine
import studio.panel.PanelReply
import java.security.MessageDigest
import java.util.Base64

/** The whole episode at a glance: a bar for each line at which somebody was lost, in the place where it stands. */
internal object PageStrip {
    private const val HIGH = 100
    private const val FINEST = 120
    private const val ONE = 1

    /** [shares] of a hundred who were lost, by place. */
    fun of(
        sheet: ScriptSheet,
        shares: Map<PanelLine, Int>,
    ): String {
        val bars = shares.filterValues { it >= ONE }.ifEmpty { return "" }
        val wide = maxOf(ONE, sheet.rows.size / FINEST)
        val drawn =
            bars.entries.joinToString("") { (at, share) ->
                "<rect x=${sheet.rows.indexOf(sheet.row(at))} y=${HIGH - share} width=$wide height=$share />"
            }
        val clocks = sheet.rows.map { it.clock.safe() }.filter(String::isNotEmpty)
        val ends = "<span>${clocks.firstOrNull().orEmpty()}</span><span>${clocks.lastOrNull().orEmpty()}</span>"
        val size = "viewBox=\"0 0 ${sheet.rows.size} $HIGH\" preserveAspectRatio=none"
        val label = "aria-label=\"Where players were lost, from the first line to the last\""
        return "<figure><svg $size role=img $label>$drawn</svg><figcaption>$ends</figcaption></figure>"
    }
}

/** The frame round the page: nothing is loaded, and only the one script below may run, whatever a remark contains. */
internal object PageStyle {
    const val NAME = "Where the story lost them"

    /** The first lines of every page that any build has written, also as a browser saves it. `leave` knows them by it. */
    fun isPage(text: String): Boolean {
        val head = text.substringBefore("<body")
        return head.startsWith("<!doctype html", ignoreCase = true) &&
            "<title>$NAME</title>" in head && "Content-Security-Policy" in head
    }

    fun page(body: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(SCRIPT.encodeToByteArray())
        val only = "'sha256-${Base64.getEncoder().encodeToString(digest)}'"
        val rule = "default-src 'none'; style-src 'unsafe-inline'; script-src $only"
        return "<!doctype html><html lang=en><head><meta charset=utf-8><title>$NAME</title>" +
            "<meta name=viewport content=\"width=device-width,initial-scale=1\">" +
            "<meta http-equiv=Content-Security-Policy content=\"$rule\"><style>$STYLE</style></head>" +
            "<body><main>$body</main>$SAVE<script>$SCRIPT</script></body></html>\n"
    }

    private const val SAVE =
        "<div id=save hidden><button></button><small>Then put ${PanelReply.FILE} into this folder and seal with it: " +
            "studioc seal ... --replies ${PanelReply.FILE}</small></div>"

    private const val STYLE = """
:root{color-scheme:light dark;--paper:#fbfaf7;--ink:#1d1b18;--soft:#6a655d;--rule:#ddd8ce;--lost:#b4472d}
@media(prefers-color-scheme:dark){:root{--paper:#161513;--ink:#ece8e1;--soft:#a8a298;--rule:#3a3631;--lost:#e5795c}}
*{box-sizing:border-box}
body{margin:0;background:var(--paper);color:var(--ink);font:16px/1.5 system-ui,sans-serif;overflow-wrap:anywhere}
main{max-width:42rem;margin:auto;padding:1.5rem 1rem 8rem}
h1{font-size:1.1rem;font-weight:600;margin:0}h2{font-size:1.1rem;margin:3rem 0 .5rem}p{margin:.25rem 0}
.lead{font:1.6rem/1.3 Georgia,"Noto Serif","Noto Serif Devanagari",serif;margin:.5rem 0 0;text-wrap:balance}
.soft,small,.quiet{color:var(--soft)}.soft,small,ul{font-size:.875rem}small{display:block}
q{font-family:Georgia,"Noto Serif","Noto Serif Devanagari",serif;quotes:none}
ol,ul{list-style:none;margin:0;padding:0}a{color:inherit;text-decoration:none}a:hover q,a:focus-visible q{text-decoration:underline}
.worst>li,.road>li{padding:.75rem 0;border-top:1px solid var(--rule)}
.bar{display:flex;align-items:center;gap:.75rem;font-size:.875rem;font-weight:600}.bar span{flex:0 0 9.5rem}
.bar i{flex:1;height:.5rem;background:var(--rule);border-radius:4px}
.bar b{display:block;height:100%;min-width:4px;background:var(--lost);border-radius:4px}
figure{margin:1rem 0}svg{display:block;width:100%;height:4rem;border-bottom:1px solid var(--soft)}rect{fill:var(--lost)}
figcaption{display:flex;justify-content:space-between;font-size:.875rem;color:var(--soft)}
.script li{padding:.2rem 0 .2rem 1rem}.script>li,.fold ol>li{border-left:3px solid transparent}.script ul li{padding:0}
.script .hit{border-left-color:var(--lost);margin:.25rem 0;padding:.75rem 0 .75rem 1rem;scroll-margin-top:3rem}.hit>q{font-size:1.125rem}
.hit:target{background:color-mix(in srgb,var(--lost) 9%,transparent)}
.script .fold{padding-left:0}.fold ol{padding:0}
summary{cursor:pointer;color:var(--soft);font-size:.875rem;padding:.6rem 0 .6rem 1rem}.answer summary{padding-left:0}
blockquote{margin:.5rem 0;padding:.5rem .75rem;border-radius:.5rem;border:1px solid var(--rule);max-height:14rem;overflow:auto}
textarea{width:100%;min-height:4.5rem;font:inherit;color:inherit;background:transparent;border:1px solid var(--soft);border-radius:.5rem;padding:.5rem}
#save{position:fixed;inset:auto 0 0;padding:.75rem 1rem;background:var(--paper);border-top:1px solid var(--rule);text-align:center}
button{font:inherit;font-weight:600;padding:.6rem 1.25rem;border:0;border-radius:.5rem;background:var(--ink);color:var(--paper);cursor:pointer}
"""

    private const val SCRIPT = """
const bar=document.querySelector('#save'),button=bar.firstChild;let open=false;
const filled=()=>[...document.querySelectorAll('textarea')].filter(box=>box.value.trim());
addEventListener('input',()=>{open=true;bar.hidden=false;button.textContent='Save answers ('+filled().length+')'});
addEventListener('beforeunload',event=>{if(open)event.preventDefault()});
button.onclick=()=>{
  const all=filled().map(box=>({...JSON.parse(box.dataset.reply)[0],text:box.value.trim()}));
  const link=document.createElement('a');
  link.href=URL.createObjectURL(new Blob([JSON.stringify(all)],{type:'application/json'}));
  link.download='panel.json';link.click();open=false;
};
"""
}
