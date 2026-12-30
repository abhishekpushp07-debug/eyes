package tareekh.core

enum class Kind { FILM, PICTURE }

/** One thing to show. [x], [y] and [zoom] are the part of the picture to look at, 0 to 100, in the picture's own space. */
data class Shot(val kind: Kind, val file: String, val still: String?, val x: Double = 50.0, val y: Double = 50.0, val zoom: Double = 1.0, val tint: String? = null)

/**
 * What to show for a scene, best first. The caller shows the first one it can open and never waits for the others.
 * New pictures need no code: clip-04-truck.mp4, shot-04-rail.webp and face-kunal.webp are found by name once they are in assets.json.
 */
@Suppress("UNCHECKED_CAST")
class Gallery(assets: Map<String, Any?>) {
    private val media = (assets["media"] as List<Map<String, Any?>>).groupBy { it["kind"] as String + "/" + it["id"] as String }
    private val drawn = assets["drawn"] as Map<String, Map<String, String>>
    private val same = assets["same"] as Map<String, String>

    init { if (assets["format"] != "tareekh-assets/1") throw Json.Bad("Unknown asset format ${assets["format"]}") }

    private fun find(kind: String, id: String, l: Language): Map<String, Any?>? {
        val all = media["$kind/$id"] ?: return null
        val want = if (l == Language.ENGLISH) "en-IN" else "hi-Latn-IN"
        return all.firstOrNull { it["language"] == want } ?: all.firstOrNull { it["language"] == null } ?: all.first()
    }
    private fun film(id: String, l: Language) = find("video", id, l)?.let { Shot(Kind.FILM, it["file"] as String, it["still"] as String?) }
    private fun picture(id: String, l: Language) = find("picture", id, l)?.let { Shot(Kind.PICTURE, it["file"] as String, null) }

    fun face(person: String, given: String?, l: Language): Shot? = picture("face-$person", l) ?: given?.let { picture(it, l) }

    /** Any "art" value from a chapter file. A picture that is drawn in code on the web has a photograph of that drawing here. */
    fun art(a: Any?, l: Language): Shot? = when (a) {
        null -> null
        is String -> picture(a, l)
        is Map<*, *> -> {
            fun num(k: String, d: Double) = (a[k] as? Number)?.toDouble() ?: d
            when {
                a["art"] is String -> picture(a["art"] as String, l)?.copy(x = num("x", 50.0), y = num("y", 50.0), zoom = num("zoom", 1.0), tint = a["tint"] as? String)
                a["film"] is String -> film(a["film"] as String, l)
                else -> drawn[hash(Json.write(a))]?.let { Shot(Kind.PICTURE, it.getValue(if (l == Language.ENGLISH) "en" else "hi"), null) }
            }
        }
        else -> null
    }

    fun forScene(c: Chapter, v: View, l: Language, earlier: Any? = null): List<Shot> {
        val own = c.n.toString().padStart(2, '0') + "-" + v.id
        val places = (v.raw["spots"] as? List<*>).orEmpty().isNotEmpty()
        val a = v.art as? Map<*, *>
        // Words on paper, a screen or a camera stay what they are, and so does a drawing the player touches
        val fixed = a != null && (a["paper"] != null || a["screen"] != null || a["cctv"] != null || a["draw"] != null && places)
        val out = ArrayList<Shot?>()
        if (!fixed) for (key in listOf(own, same[own])) if (key != null) { out += film("clip-$key", l); out += picture("shot-$key", l) }
        out += art(v.art, l)
        val p = v.play
        out += art(p?.get("art"), l)
        out += art(((p?.get("frames") as? List<*>)?.firstOrNull() as? Map<*, *>)?.get("art"), l)
        out += art((p?.get("a") as? Map<*, *>)?.get("art"), l)
        out += art(earlier, l)
        out += art(c.raw["cover"], l)
        return out.filterNotNull().distinct()
    }

    companion object {
        fun hash(s: String): String { var h = 0x811c9dc5L; for (b in s.toByteArray()) { h = h xor (b.toLong() and 0xff); h = (h * 0x01000193L) and 0xffffffffL }; return h.toString(16).padStart(8, '0') }
    }
}
