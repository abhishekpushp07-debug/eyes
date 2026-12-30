package tareekh.check

import java.io.File
import java.security.MessageDigest
import kotlin.random.Random
import kotlin.system.exitProcess
import tareekh.core.*

/** Plays the same runs as the web game and compares every page. Usage: Check <shared folder> [more story-runs.json] */

private var bad = 0
private fun wrong(what: String) { if (bad++ < 12) println("  WRONG  $what") }

private fun fnv(s: String): Long { var h = 0x811c9dc5L; for (b in s.toByteArray()) { h = h xor (b.toLong() and 0xff); h = (h * 0x01000193L) and 0xffffffffL }; return h }
private fun pair(x: Any?): String = when (x) { is List<*> -> x.joinToString("\u0002") { if (it is String) it else pair(it) }; is String -> x; else -> "" }

private fun mind(f: Flags) = f.filterValues(Condition::truth).toSortedMap().entries.joinToString(",") { (k, x) -> "$k=" + if (x is Double) x.toInt().toString() else x.toString() }

private fun page(c: Chapter, p: Position): String {
    val v = c.view(p).raw
    val play = v["play"] as? Map<*, *>
    val type = play?.get("type") as? String ?: ""
    val via = (v["via"] as? Map<*, *>).orEmpty().entries.map { "${it.key},${it.value}" }.sorted().joinToString(",")
    val spoken = if (type == "chat" || type == "call") (play!!["lines"] as List<*>).joinToString("\u0003") { l -> pair(if (l is Map<*, *> && l["t"] != null) l["t"] else l) } else ""
    return listOf(c.n.toString(), p.id, pair(v["title"]), pair(v["ctx"]), via, pair(v["src"]), pair(v["eyes"]), (v["text"] as? List<*>).orEmpty().joinToString("\u0003", transform = ::pair),
        spoken, type, pair(v["goal"]), c.moves(p).joinToString("\u0003") { it.key }).joinToString("\u0001")
}

@Suppress("UNCHECKED_CAST")
private fun story(season: Season, file: File) {
    val runs = Json.map(file.readText())["seasons"] as List<List<Map<String, Any?>>>
    var pages = 0
    val seen = HashSet<String>()
    for ((i, run) in runs.withIndex()) {
        var kept: Flags = emptyMap()
        val done = HashSet<Int>()
        for (part in run) {
            val n = (part["n"] as Number).toInt()
            val c = season.chapter(n)
            var p = c.begin(kept, done, season.rules)
            if (p.flags != part["start"]) wrong("run $i chapter $n starts with other flags")
            for ((k, step) in (part["road"] as List<List<Any?>>).withIndex()) {
                pages++
                seen += "$n:${p.id}"
                if (fnv(page(c, p) + "\u0004" + mind(p.flags)) != (step[2] as Number).toLong()) { wrong("run $i chapter $n page $k (${p.id}) is not the same"); break }
                val m = (step[0] as Number).toInt()
                if (m < 0) { if (!c.view(p).end) wrong("run $i chapter $n should end at ${p.id}"); break }
                p = c.step(p, c.moves(p)[m], (step[1] as? Map<String, Any>).orEmpty())
            }
            kept = c.carry(p.flags, kept, season.rules) + (part["marks"] as? Map<String, Any>).orEmpty() // cups in a break, pins on the wall, a changed guess
            if (kept != part["kept"]) wrong("run $i chapter $n remembers something else")
            done += n
        }
    }
    val all = season.chapters.sumOf { season.chapter(it).scenes.size }
    println("Story: ${runs.size} whole seasons, $pages pages compared, ${seen.size} of $all scenes met (${file.name})")
}

@Suppress("UNCHECKED_CAST")
private fun score(file: File, season: Season) {
    val runs = Json.map(file.readText())["runs"] as List<Map<String, Any?>>
    var ops = 0
    for ((i, run) in runs.withIndex()) {
        val n = (run["n"] as Number).toInt()
        val r = Run((run["cup"] as Number).toInt())
        for (o in run["ops"] as List<List<Any?>>) {
            ops++
            fun int(k: Int) = (o[k] as Number).toInt()
            when (o[0]) {
                "take" -> Score.take(r, o[1] as String)
                "bank" -> if (Score.bank(r) != int(1)) wrong("score run $i: bank")
                "back" -> Score.back(r, int(1), int(2))
                "miss" -> {
                    val got = Score.miss(r, int(1), o[2] as Boolean, o[3] as Boolean, o[4] as Boolean)
                    val name = when (got) { Slip.Forgiven -> "forgiven"; is Slip.Safe -> "safe"; is Slip.Fall -> "fall"; Slip.None -> "none" }
                    val lost = when (got) { is Slip.Safe -> got.lost; is Slip.Fall -> got.lost; else -> 0 }
                    if (name != o[5] || lost != int(6)) wrong("score run $i: miss gives $name $lost, not ${o[5]} ${o[6]}")
                }
                "earn" -> {
                    val got = Score.earn(r, n, o[1] as String, o[2] as String, o[3] as Boolean, o[4] as Boolean, o[5] as Boolean)
                    val why = (o[7] as List<List<Any?>>).map { it[0] to it[1] }
                    if (got.points != int(6) || got.why.map { it.first.name.lowercase() to it.second } != why) wrong("score run $i: ${o[1]} gives ${got.points}, not ${o[6]}")
                }
            }
        }
        val e = run["end"] as Map<String, Any?>
        val mine = mapOf("pot" to r.pot, "score" to r.score, "m" to r.streak, "chai" to r.tea, "big" to r.biggest, "count" to r.count)
        for ((k, x) in mine) if ((e[k] as Number).toInt() != x) wrong("score run $i ends with $k $x, not ${e[k]}")
        if (e["wapsi"] != r.comeback) wrong("score run $i: comeback")
        if (Score.stars(r.score, season.chapter(n).par) != (run["stars"] as Number).toInt()) wrong("score run $i: stars")
    }
    println("Points: ${runs.size} runs, $ops steps compared")
}

/** The promises about taps, leaving, coming back and old saves. */
private fun promises(season: Season) {
    val rnd = Random(9)
    var taps = 0
    var saves = 0
    repeat(12) {
        var s: Session? = Session.start(season)
        while (s != null) {
            var now: Session = s
            var steps = 0
            while (!now.ended && steps++ < 400) {
                val open = now.moves
                val m = open[rnd.nextInt(open.size)]
                val bet = now.view.play?.takeIf { it["type"] == "bet" && m.kind == MoveKind.WIN }
                val extra = if (bet != null) mapOf<String, Any>("bet_${bet["key"]}" to "0") else emptyMap()
                if (rnd.nextInt(40) == 0) { now.mark("n_cup_philo", 1 + rnd.nextInt(7)); now.mark("pin_letter", listOf("ira", "hira", "philo")[rnd.nextInt(3)]) }
                val ticket = now.ticket
                val before = now.now
                repeat(3) { now.view; now.moves } // looking again is free
                if (now.now != before || now.ticket != ticket) wrong("looking changed something")
                if (rnd.nextInt(6) == 0) { // the app is closed just before the tap
                    val r = Session.restore(season, now.save()); saves++
                    if (r.lost != 0 || r.session.now.copy(note = emptyList()) != now.now.copy(note = emptyList()) || r.session.ticket != ticket) wrong("chapter ${now.chapter.n}: closed before the tap at ${before.id}, came back somewhere else")
                    now = r.session
                }
                if (now.choose(ticket, m, extra) !is Answer.Moved) wrong("chapter ${now.chapter.n}: an open move was refused at ${before.id}")
                val after = now.now
                if (now.choose(ticket, m, extra) != Answer.TooLate || now.now != after) wrong("the second tap counted") // two quick taps
                taps++
                if (rnd.nextInt(6) == 0) { // and just after it
                    val r = Session.restore(season, now.save()); saves++
                    if (r.lost != 0 || r.session.now.flags != after.flags || r.session.now.id != after.id || r.session.now.used != after.used) wrong("closed after the tap, came back somewhere else")
                    now = r.session
                }
                if (rnd.nextInt(25) == 0) { now.back(); if (now.now.id != before.id || now.now.flags != before.flags) wrong("going back is not going back") }
            }
            if (!now.ended) wrong("chapter ${now.chapter.n} did not end")
            val next = now.finish()
            val again = now.finish()
            if (next?.now != again?.now) wrong("ending a chapter twice changed the next one")
            s = next
        }
    }
    // Untimed: no page may become a dead end when timed choices are off
    for (n in season.chapters) { val c = season.chapter(n); for (id in c.scenes.keys) { val p = Position(id, c.defaults, emptySet()); if (!c.view(p).end && c.moves(p).isNotEmpty() && c.moves(p, timed = false).isEmpty()) wrong("chapter $n $id can only be left by the clock") } }
    // A save from an older story text: stop at the last page that still exists
    val s = Session.start(season)
    repeat(5) { s.choose(s.ticket, s.moves.first { it.goto != null }) }
    val old = s.save().replace("\"${s.now.id}\"", "\"a-page-that-is-gone\"")
    val r = Session.restore(season, old)
    if (r.lost == 0) wrong("an old save was not noticed") else if (r.session.moves.isEmpty()) wrong("an old save leaves a dead end")
    for (broken in listOf("", "{", "[1,2", "{\"format\":\"other/9\"}")) try { Session.restore(season, broken); wrong("a broken save was accepted") } catch (_: Json.Bad) {}
    println("Promises: $taps taps, each sent twice and counted once; app closed and opened $saves times")
}

@Suppress("UNCHECKED_CAST")
private fun media(dir: File, season: Season) {
    val list = Json.map(File(dir, "assets.json").readText())["media"] as List<Map<String, Any?>>
    fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    for (x in list) {
        val f = File(dir, x["file"] as String)
        if (!f.exists()) wrong("missing ${x["file"]}") else if (sha(f) != x["sha256"]) wrong("changed ${x["file"]}")
        if (x["kind"] == "video" && !File(dir, x["still"] as String).exists()) wrong("${x["file"]} has no still")
    }
    for ((name, x) in season.index["files"] as Map<String, Map<String, Any?>>) if (sha(File(dir, name)) != x["sha256"]) wrong("changed $name")
    // Every scene must have a picture, whatever is missing
    val g = Gallery(Json.map(File(dir, "assets.json").readText()))
    var scenes = 0
    var direct = 0
    for (n in season.chapters) { val c = season.chapter(n)
        for (id in c.scenes.keys) for (l in Language.entries) for (v in listOf(c.scenes.getValue(id)["art"]) + (c.scenes.getValue(id)["variants"] as? List<Map<String, Any?>>).orEmpty().map { it["art"] })
            if (v != null && g.art(v, l) == null) wrong("chapter $n $id: no file for its picture in $l")
        for (id in c.scenes.keys) for (l in Language.entries) { scenes++; val s = g.forScene(c, c.view(id, c.defaults), l); if (s.isEmpty()) wrong("chapter $n $id shows nothing in $l"); if (c.view(id, c.defaults).art != null) direct++
            for (x in s) if (!File(dir, x.file).exists()) wrong("chapter $n $id points to ${x.file}") } }
    println("Pictures: $scenes scene views have something to show, $direct of them their own picture")
    // A delivered picture must win without any change to the code
    val raw = Json.map(File(dir, "assets.json").readText()).toMutableMap()
    raw["media"] = (raw["media"] as List<*>) + mapOf("id" to "shot-04-rail", "kind" to "picture", "file" to "media/art/shot-04-rail.webp", "language" to null) + mapOf("id" to "clip-04-truck", "kind" to "video", "file" to "media/movies/clip-04-truck.mp4", "language" to null, "still" to "x.webp")
    val g2 = Gallery(raw)
    val c4 = season.chapter(4)
    fun top(id: String) = g2.forScene(c4, c4.view(id, c4.defaults), Language.ENGLISH).first().file
    if (top("rail") != "media/art/shot-04-rail.webp" || top("line") != "media/art/shot-04-rail.webp" || top("truck") != "media/movies/clip-04-truck.mp4") wrong("a delivered picture is not used")
    println("Files: ${list.size} pictures, videos, sounds and fonts are there and unchanged; every video has a still")
}

fun main(args: Array<String>) {
    val dir = File(args[0])
    val t = System.nanoTime()
    val season = Season { File(dir, it).readText() }
    season.chapters.forEach(season::chapter)
    println("Read ${season.chapters.size} chapters in ${(System.nanoTime() - t) / 1_000_000} ms")
    story(season, File(dir, "proof/story-runs.json"))
    args.drop(1).forEach { story(season, File(it)) }
    score(File(dir, "proof/score-runs.json"), season)
    promises(season)
    media(dir, season)
    println(if (bad == 0) "ALL THE SAME" else "$bad things are wrong")
    if (bad > 0) exitProcess(1)
}
