@file:JvmName("ClipBodies")

package studio.script.model.ir

/** Addition to Body.Media's open kind vocabulary. No new serialized field or body subtype. */
public const val CLIP_KIND: String = "clip"
public const val MAX_CLIP_SECONDS: Int = 90

/** The writer supplies the assigned minor. Combine feature floors once, before encoding. */
public fun clipPackMinor(current: Int, clipMinor: Int, bodies: Iterable<Body>): Int {
    require(current >= 0 && clipMinor > 0)
    return if (bodies.any { it is Body.Media && it.kind == CLIP_KIND }) maxOf(current, clipMinor) else current
}
