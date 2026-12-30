package studio.script.compiler

import studio.script.compiler.bind.*
import studio.script.compiler.bind.StreamItem.*
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.AppDef
import studio.script.model.AppId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.StreamEffect
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect.*

fun main() {
    val app = AppId("a")
    val words = StreamWords("viewers", "chat")
    val symbols = "👩🏽‍💻 ♥️"
    val beats = listOf("A.", "chat: \"$symbols\"", "B.")
    val items = listOf(
        Notice(app, "123 · 61,204 viewers."),
        Other(listOf("7 viewers")),
        Narration(beats),
        Narration(listOf("C.")),
        Other(emptyList()),
        Narration(listOf("D."))
    )
    fun bind(
        source: List<StreamItem> = items,
        kind: String = "stream",
        open: Int = 0,
        captions: Set<Int> = setOf(5, 3, 2),
        end: Int? = 4
    ) = bindStream("s", app, kind, source, words, open, captions, mapOf(2 to listOf(LightsDown, WhiteOut, Cut)), end)

    val stream = bind().getOrThrow()
    check(stream.verify(items.size) == null)
    check(stream.cues == listOf(
        StreamCue(0, Open), StreamCue(0, Count),
        StreamCue(2, Caption), StreamCue(2, Reaction),
        StreamCue(2, Effect, LightsDown), StreamCue(2, Effect, WhiteOut), StreamCue(2, Effect, Cut),
        StreamCue(3, Caption), StreamCue(4, End), StreamCue(5, Caption)
    ))
    check(words.count(items[0]) == Stated(0, 61_204L))
    check(words.reaction(items[2]) == Stated(1, symbols))
    check(items[stream.cues.first { it.kind == Caption }.item].beats == beats)
    val carrier = AppDef(app, "stream", "Frame.+")
    val other = AppDef(AppId("b"), "external", "Other")
    val notice = mapOf("app" to carrier.label, "text" to items[0].beats.single())
    fun event(fields: Map<String, String>, kind: String = EventKinds.APP_NOTICE) = Op.Sys(SysEvent(kind, fields))
    val ops = listOf(
        event(notice), Op.Say(ContactId("c"), Body.Text("7 viewers")), Op.Narrate(beats),
        Op.Narrate(listOf("C.")), Op.Scene(PlaceId("p"), emptyList()), Op.Narrate(listOf("D."))
    )
    fun typed(
        apps: List<AppDef> = listOf(carrier, other),
        opening: Op = ops.first(),
        captions: Set<Int> = setOf(2, 3, 5),
        effects: Map<Int, List<StreamEffect>> = mapOf(2 to listOf(LightsDown, WhiteOut, Cut))
    ) = bindStream("s", app, apps, listOf(opening) + ops.drop(1), words, 0, captions, effects, 4)
    val apps = listOf(carrier)
    val grammar = EventGrammar(apps)
    fun opening(text: String, count: Long? = null, terms: StreamWords = words): Result<List<StreamCue>> {
        val parsed = grammar.classify("${carrier.label} · $text")
        check(parsed.kind == EventKinds.APP_NOTICE && parsed.fields["text"] == text)
        val op = Op.Sys(SysEvent(parsed.kind, parsed.fields))
        val source = listOf(ops[1], op)
        return bindStream("s", app, apps, source, terms, 1, emptySet(), emptyMap()).map { stream ->
            if (count != null && stream.cues.any { it.kind == Count }) {
                check(terms.count(op.streamItem(apps)) == Stated(0, count))
            }
            stream.cues
        }
    }
    val stated = listOf(StreamCue(1, Open), StreamCue(1, Count))
    val ready = opening("Ready, 48 viewers", 48L).getOrThrow()
    check(ready == stated) { "Expected $stated at notice, received $ready" }
    check(opening("Ready. 61,204 viewers", 61_204L).getOrThrow() == stated)
    check(words.count(Narration(listOf("First", "Ready, 48 viewers"))) == Stated(1, 48L))
    for (bad in listOf("1, 234", "12 , 34", "1. 2", "− 2", "+ 2", "1/ 2")) {
        check(opening("Ready, $bad viewers").getOrThrow() == listOf(StreamCue(1, Open)))
    }
    check(opening("Ready, 9223372036854775808 viewers").isFailure)
    check(opening("1 viewers, 48 viewers").isFailure)
    val punctuated = StreamWords("v.+", "chat")
    for (next in listOf(" 49", ", 49", ". 9223372036854775808")) {
        check(opening("48 v.+$next v.+", terms = punctuated).isFailure)
    }
    for (bad in listOf("1, 234", "1 234", ", 234")) {
        check(opening("$bad 1", terms = StreamWords("1", "chat")).getOrThrow() == listOf(StreamCue(1, Open)))
    }
    check(typed().getOrThrow() == stream)
    check(typed(captions = setOf(1)).exceptionOrNull()?.message == "BIND_STREAM_CAPTION_KIND")
    check(typed(captions = setOf(4)).exceptionOrNull()?.message == "BIND_STREAM_CAPTION_KIND")
    check(typed(effects = mapOf(1 to emptyList())).exceptionOrNull()?.message == "BIND_STREAM_EFFECT")
    for (bad in listOf(emptyList(), listOf(other), listOf(carrier, carrier), listOf(carrier.copy(kind = "external")),
        listOf(carrier, other.copy(label = carrier.label)))) check(typed(apps = bad).isFailure)
    for (bad in listOf(event(notice, "other"), event(notice - "text"), event(notice - "app"),
        event(notice + ("text" to " ")), event(notice + ("app" to app.value)),
        event(notice + ("app" to other.label)), ops[1], ops[2])) check(typed(opening = bad).isFailure)
    check(typed(opening = event(notice + ("text" to "x"))).getOrThrow().cues.none { it.kind == Count })
    check(bind(captions = setOf(1)).exceptionOrNull()?.message == "BIND_STREAM_CAPTION_KIND")
    check(bind(kind = "external").isFailure && bind(open = 1).isFailure)
    check(bind(listOf(Notice(AppId("b"), "0 viewers")) + items.drop(1)).isFailure)
    for (bad in listOf(Int.MIN_VALUE, -1, items.size, Int.MAX_VALUE)) {
        check(bind(open = bad).isFailure && bind(end = bad).isFailure && bind(captions = setOf(bad)).isFailure)
    }
    for (bad in listOf("9223372036854775808 viewers", "1 viewers 2 viewers", "chat \"✨\" chat \"☆\"")) {
        check(bind(listOf(Notice(app, bad)) + items.drop(1)).isFailure)
    }
    for (bad in listOf("12,34 viewers", "a1 viewers", "-2 viewers", "1.2 viewers", "8 viewers2", "8 viewersX")) {
        check(words.count(Narration(listOf(bad))) == null)
    }
    for (bad in listOf("1\u202f234", "1\u00a0234", "1   234", "−2", "1/2", "1/ 2", "3 – 4")) {
        check(words.count(Narration(listOf("$bad viewers"))) == null)
    }
    check(words.count(Narration(listOf("7", "viewers"))) == null)
    check(words.count(Narration(listOf("0 viewers"))) == Stated(0, 0L))
    for (bad in listOf("chat \"word\"", "webchat \"☆\"", "chat ☆", "\"☆\" chat", "chat \"☆A\"", "chat \"☆")) {
        check(words.reaction(Narration(listOf(bad))) == null)
    }
    check(words.reaction(Narration(listOf("chat", "\"☆\""))) == null)
    val literal = StreamWords("v.x", "c+t")
    check(literal.count(Notice(app, "4 vox 6 v.x")) == Stated(0, 6L))
    check(literal.reaction(Narration(listOf("cct \"☆\"", "c+t \"∞\""))) == Stated(1, "∞"))
    val long = "☆ ".repeat(19_999) + "☆"
    check(words.reaction(Narration(listOf("chat \"$long\""))) == Stated(0, long))
    check(words.reaction(Narration(listOf("chat \"${long}A\""))) == null)

    val start = StreamStep(0, 7L)
    val stage = StreamStep(2, 20L, inScene = true)
    val away = StreamStep(5, 25L, away = true)
    val end = StreamStep<Long>(4, null)
    check(stream.report(listOf(stage, end)) == null)
    val explicit = checkNotNull(stream.report(listOf(start, stage, end, away)))
    check(explicit.close == StreamClose.Explicit && explicit.at == end)
    check(explicit.window.map { it.step } == listOf(start, stage, end))
    check(explicit.window[1].cues.map { it.kind } == listOf(Effect, Effect, Effect))
    val remote = stage.copy(inScene = false)
    val left = checkNotNull(stream.report(listOf(start, remote, away, StreamStep(3, 30L))))
    check(left.close == StreamClose.Away && left.at == away)
    check(left.window.map { it.step } == listOf(start, remote))
    check(left.window.last().cues.first().kind == Caption)
    val finish = checkNotNull(bind(end = null).getOrThrow().report(listOf(start, end, away.copy(away = false))))
    check(finish.close == StreamClose.Episode && finish.at == null && finish.window.last().step.item == 5)
    println("P33.07 synthetic, 1 count, 1 quoted reaction, 3 effects, 4 paths, 20,000 spaced symbols")
    println("Typed ops match, 5 invalid app lists, 8 invalid openings, 2 rejected caption kinds, empty effects rejected")
}
