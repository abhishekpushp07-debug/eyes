package tareekh.core

/** Every text in the season is a pair. */
enum class Language { HINGLISH, ENGLISH }

data class Text(val hinglish: String, val english: String) {
    fun read(l: Language) = if (l == Language.ENGLISH) english else hinglish
    /** "Kadam · dheere se|Jug saaf hai." has a speaker, a manner and the words. A line with no bar is the story telling you something. */
    fun line(l: Language): Line {
        val s = read(l)
        val bar = s.indexOf('|')
        if (bar <= 0) return Line(null, null, s)
        val who = s.substring(0, bar).split(" · ", limit = 2)
        return Line(who[0].trim(), who.getOrNull(1)?.trim(), s.substring(bar + 1))
    }
    companion object {
        fun of(x: Any?): Text? = when (x) {
            is String -> Text(x, x)
            is List<*> -> if (x.isNotEmpty() && x[0] is String) Text(x[0] as String, x.getOrNull(1) as? String ?: x[0] as String) else null
            else -> null
        }
    }
}

data class Line(val speaker: String?, val manner: String?, val words: String)

typealias Flags = Map<String, Any>

/** Conditions are data in the story files: "flag", "-flag", [all of these], {any:[…]}, {not:…}, {flag,min}, {flag,is}. */
sealed interface Condition {
    fun holds(f: Flags): Boolean

    data class Const(val value: Boolean) : Condition { override fun holds(f: Flags) = value }
    data class Has(val flag: String) : Condition { override fun holds(f: Flags) = truth(f[flag]) }
    data class Lacks(val flag: String) : Condition { override fun holds(f: Flags) = !truth(f[flag]) }
    data class AllOf(val list: List<Condition>) : Condition { override fun holds(f: Flags) = list.all { it.holds(f) } }
    data class AnyOf(val list: List<Condition>) : Condition { override fun holds(f: Flags) = list.any { it.holds(f) } }
    data class Not(val inner: Condition) : Condition { override fun holds(f: Flags) = !inner.holds(f) }
    data class AtLeast(val flag: String, val min: Double) : Condition { override fun holds(f: Flags) = ((f[flag] as? Number)?.toDouble() ?: 0.0) >= min }
    data class Is(val flag: String, val value: Any) : Condition { override fun holds(f: Flags) = f[flag] == value }

    companion object {
        fun truth(x: Any?) = when (x) { null, false -> false; is Number -> x.toDouble() != 0.0; is String -> x.isNotEmpty(); else -> true }
        fun of(x: Any?): Condition = when (x) {
            null -> Const(true)
            is Boolean -> Const(x)
            is String -> if (x.startsWith("-")) Lacks(x.substring(1)) else Has(x)
            is List<*> -> AllOf(x.map(::of))
            is Map<*, *> -> when {
                x["any"] != null -> AnyOf((x["any"] as List<*>).map(::of))
                x["not"] != null -> Not(of(x["not"]))
                x["min"] != null -> AtLeast(x["flag"] as String, (x["min"] as Number).toDouble())
                x["is"] != null -> Is(x["flag"] as String, x["is"]!!)
                else -> throw Json.Bad("Unknown condition $x")
            }
            else -> throw Json.Bad("Unknown condition $x")
        }
    }
}

private fun shown(raw: Map<*, *>, f: Flags) = Condition.of(raw["if"]).holds(f) && !(raw["unless"] != null && Condition.of(raw["unless"]).holds(f))

enum class MoveKind { SPOT, ACTION, WIN, TIME }

/** One thing the player can do. */
class Move(val kind: MoveKind, val raw: Map<String, Any?>) {
    val label: Text? = Text.of(raw["label"])
    /** The name a save uses. The Hinglish label never changes with the language. */
    val key: String = label?.hinglish ?: ""
    val goto: String? = raw["goto"] as? String
    val once = raw["once"] == true
    val secret = raw["secret"] == true
    val say: Any? get() = raw["say"]
    val toast: Any? get() = raw["toast"]
    /** Place in the picture, 0 to 100, never a place on the screen. */
    val x get() = (raw["x"] as? Number)?.toDouble()
    val y get() = (raw["y"] as? Number)?.toDouble()
}

/** A scene as this player sees it now: the base, plus every variant that fits, plus the context line. */
class View(val id: String, val raw: Map<String, Any?>) {
    val title: Text? get() = Text.of(raw["title"])
    val time: Any? get() = raw["time"]
    val place: Text? get() = Text.of(raw["place"])
    /** Where you are and what is going on, shown before anything else. */
    val context: Text? get() = Text.of(raw["ctx"])
    /** Who speaks how: here, call, msg, video, voice, film, rec, note, ear, tv, far… */
    val via: Map<String, String> get() = (raw["via"] as? Map<*, *>).orEmpty().entries.associate { it.key as String to it.value.toString() }
    /** Whose words are being read, and who can read them. */
    val source: Text? get() = Text.of(raw["src"])
    val eyes: Text? get() = Text.of(raw["eyes"])
    val text: List<Text> get() = (raw["text"] as? List<*>).orEmpty().mapNotNull(Text::of)
    val goal: Text? get() = Text.of(raw["goal"])
    @Suppress("UNCHECKED_CAST")
    val play: Map<String, Any?>? get() = raw["play"] as? Map<String, Any?>
    val playType: String? get() = play?.get("type") as? String
    val art: Any? get() = raw["art"]
    val part: Int? get() = (raw["part"] as? Number)?.toInt()
    val end: Boolean get() = Condition.truth(raw["end"])
}

data class Position(val id: String, val flags: Flags, val used: Set<String>, val note: List<Any?> = emptyList())

class Rules(val groups: List<List<String>>, val owner: Map<String, Int>, val always: List<String>) {
    companion object {
        fun of(x: Map<*, *>) = Rules(
            (x["groups"] as List<*>).map { g -> (g as List<*>).map { it as String } },
            (x["owner"] as Map<*, *>).entries.associate { it.key as String to (it.value as Number).toInt() },
            (x["always"] as List<*>).map { it as String })
    }
}

/** One chapter file. It only reads: nothing here knows about a screen, a clock or a phone. */
@Suppress("UNCHECKED_CAST")
class Chapter(val raw: Map<String, Any?>) {
    val n = (raw["n"] as Number).toInt()
    val first = raw["first"] as String
    val title: Text get() = Text.of(raw["title"])!!
    val sets = strings("sets")
    val keep = strings("keep")
    val defaults = (raw["defaults"] as? Map<String, Any>).orEmpty()
    val scenes: Map<String, Map<String, Any?>> = (raw["scenes"] as List<Map<String, Any?>>).associateBy { it["id"] as String }
    val scored = strings("scored").toSet()
    val par = (raw["par"] as Number).toInt()
    private val context = (raw["context"] as? Map<String, List<Any?>>).orEmpty()
    private val echoes = (raw["echoes"] as? Map<String, List<Map<String, Any?>>>).orEmpty()
    private val days = (raw["days"] as? Map<String, String>).orEmpty()
    private val books = (raw["books"] as? Map<String, Map<String, List<Map<String, Any?>>>>).orEmpty()

    init { if (raw["format"] != "tareekh-chapter/1") throw Json.Bad("Unknown chapter format ${raw["format"]}") }

    private fun strings(k: String) = (raw[k] as? List<*>).orEmpty().map { it as String }

    fun view(p: Position) = view(p.id, p.flags)

    fun view(id: String, flags: Flags): View {
        val base = scenes[id] ?: throw NoSuchElementException("No scene $id in chapter $n")
        val v = LinkedHashMap(base)
        for (x in (base["variants"] as? List<Map<String, Any?>>).orEmpty()) if (shown(x, flags)) for ((k, y) in x) if (k != "if" && k != "unless") v[k] = y
        for (echo in echoes[id].orEmpty()) { // choices from earlier chapters come back: the first that fits, and every line marked "also"
            if (!shown(echo, flags)) continue
            fun put(list: List<Any?>): List<Any?> {
                val l = list.toMutableList()
                val swap = echo["swap"] as? Number
                if (swap != null) l[swap.toInt()] = echo["line"] else l.add(((echo["at"] as? Number)?.toInt() ?: l.size).coerceAtMost(l.size), echo["line"])
                return l
            }
            val play = v["play"] as? Map<String, Any?>
            if (play != null && play["type"] in listOf("chat", "call")) v["play"] = play + ("lines" to put(play["lines"] as List<Any?>)) else v["text"] = put((v["text"] as? List<Any?>).orEmpty())
            if (!Condition.truth(echo["also"])) break
        }
        (v["book"] as? Map<String, Any?>)?.let { b -> // lines written down in earlier chapters
            val got = written(b, flags)
            val at = (b["at"] as? Number)?.toInt()
            fun into(list: List<Any?>) = list.toMutableList().apply { addAll((at ?: size).coerceAtMost(size), got) }
            val play = v["play"] as? Map<String, Any?>
            if (play != null && play["type"] in listOf("chat", "call")) v["play"] = play + ("lines" to into(play["lines"] as List<Any?>)) else v["text"] = into((v["text"] as? List<Any?>).orEmpty())
        }
        val known = if (v["book"] != null) flags + ("lies" to written(mapOf("name" to "led", "from" to 1, "to" to 15, "lie" to true), flags).size) else flags + ("lies" to 0)
        (v["text"] as? List<Any?>)?.let { v["text"] = fill(it, known) }
        (v["play"] as? Map<String, Any?>)?.let { play -> if (play["type"] in listOf("chat", "call")) v["play"] = play + ("lines" to fill(play["lines"], known)) }
        context[id]?.let { x ->
            val o = (x.getOrNull(2) as? Map<String, Any?>).orEmpty()
            val alt = (o["alt"] as? List<List<Any?>>).orEmpty().firstOrNull { Condition.of(it[0]).holds(flags) }
            v["ctx"] = if (alt != null) listOf(alt[1], alt[2]) else if (Condition.truth(x[0])) listOf(x[0], x[1]) else null
            for (k in listOf("via", "src", "eyes")) ((alt?.getOrNull(3) as? Map<String, Any?>)?.get(k) ?: o[k])?.let { v[k] = it }
        }
        return View(id, v)
    }

    /** "{n_naam} seconds": numbers and names this player made. */
    private fun fill(x: Any?, f: Flags): Any? = when (x) {
        is String -> if ('{' in x) mark.replace(x) { plain(f[it.groupValues[1]]) } else x
        is List<*> -> x.map { fill(it, f) }
        is Map<*, *> -> if (x["t"] != null) x + ("t" to fill(x["t"], f)) else x
        else -> x
    }

    private fun written(b: Map<String, Any?>, f: Flags): List<Any?> {
        val name = b["name"] as String
        val out = ArrayList<Any?>()
        for (n in (b["from"] as Number).toInt()..(b["to"] as Number).toInt()) {
            val page = books[name]?.get(n.toString()).orEmpty()
            out.addAll(plain(f["${name}_$n"] ?: "").split(",").filter { it.isNotEmpty() }.mapNotNull { page.getOrNull(it.toInt()) }
                .filter { !Condition.truth(b["lie"]) || Condition.truth(it["lie"]) }.take((b["max"] as? Number)?.toInt() ?: 9).map { it["line"] as List<String> }
                .map { l -> if (Condition.truth(b["days"])) l.map { "${days[n.toString()]}. $it" } else l }.map { l -> (b["by"] as? String)?.let { by -> l.map { by + it } } ?: l })
        }
        return out
    }

    /** What ~Khata's ledger says about tonight, as line numbers in this chapter's page. */
    fun ledger(flags: Flags): List<Int> = page.indices.filter { Condition.of(page[it]["if"]).holds(flags) }
    val page: List<Map<String, Any?>> = (raw["ledger"] as? List<Map<String, Any?>>).orEmpty()

    private fun used(id: String, m: Move) = id + "/" + m.key

    /** Everything the player can do now. With [timed] false nothing runs out while somebody is still reading. */
    fun moves(p: Position, timed: Boolean = true): List<Move> {
        val v = view(p).raw
        val out = ArrayList<Move>()
        fun add(kind: MoveKind, k: String) { for (x in (v[k] as? List<Map<String, Any?>>).orEmpty()) { val m = Move(kind, x); if (shown(x, p.flags) && !(m.once && used(p.id, m) in p.used)) out += m } }
        add(MoveKind.SPOT, "spots")
        add(MoveKind.ACTION, "actions")
        (v["win"] as? Map<String, Any?>)?.let { if (shown(it, p.flags)) out += Move(MoveKind.WIN, it) }
        if (timed) (v["timer"] as? Map<String, Any?>)?.let { if (Condition.truth(it["goto"])) out += Move(MoveKind.TIME, linkedMapOf<String, Any?>("label" to listOf("(time)", "(time)")) + it) }
        return out
    }

    /** One step of the story. The position it is given is never changed. */
    fun step(p: Position, m: Move, extra: Map<String, Any> = emptyMap()): Position {
        val f = LinkedHashMap(p.flags)
        when (val s = m.raw["set"]) {
            is String -> f[s] = true
            is List<*> -> s.forEach { k -> if (k is Map<*, *>) k.forEach { (a, x) -> f[a as String] = x as Any } else f[k as String] = true }
            is Map<*, *> -> s.forEach { (k, x) -> f[k as String] = x as Any }
        }
        f.putAll(extra)
        (m.raw["bond"] as? Map<String, Number>)?.forEach { (who, by) -> f["bond_$who"] = ((f["bond_$who"] as? Number)?.toDouble() ?: 0.0) + by.toDouble() }
        (m.raw["add"] as? Map<String, Number>)?.forEach { (k, by) -> f[k] = ((f[k] as? Number)?.toDouble() ?: 0.0) + by.toDouble() }
        val to = m.goto ?: p.id
        if (to !in scenes) throw NoSuchElementException("No scene $to, asked for by ${p.id} in chapter $n")
        val note = when (val x = m.raw["note"]) { null -> emptyList(); is List<*> -> x; else -> listOf(x) }
        return Position(to, f, if (m.once || m.secret) p.used + used(p.id, m) else p.used, note)
    }

    fun begin(kept: Flags, done: Set<Int>, rules: Rules): Position {
        val season = kept.filterKeys { it !in sets }
        val d = LinkedHashMap(defaults)
        for (g in rules.groups) if (g.any { Condition.truth(season[it]) }) g.forEach(d::remove)
        d.keys.filter { rules.owner[it] in done }.forEach(d::remove)
        return Position(first, d + season, emptySet())
    }

    /** What the next chapters will remember. */
    fun carry(flags: Flags, kept: Flags, rules: Rules): Flags =
        kept.filterKeys { it !in sets } + flags.filterKeys { k -> k in sets || k in keep || rules.always.any(k::startsWith) } +
            (if (raw["ledger"] != null) mapOf("led_$n" to ledger(flags).joinToString(",")) else emptyMap())

    private companion object {
        val mark = Regex("\\{(\\w+)\\}")
        fun plain(x: Any?): String = when (x) { null -> "0"; is Number -> if (x.toDouble() % 1.0 == 0.0) x.toLong().toString() else x.toString(); else -> x.toString() }
    }
}
