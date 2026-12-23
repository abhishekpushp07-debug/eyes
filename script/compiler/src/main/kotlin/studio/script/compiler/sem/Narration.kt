package studio.script.compiler.sem

import studio.kernel.PlaceId
import studio.kernel.Slug
import studio.kernel.Split

public data class SceneBeats(
    val place: PlaceId?,
    val beats: List<String>,
)

public class Narration {
    private val names = linkedMapOf<PlaceId, String>()
    public val places: Map<PlaceId, String> get() = names.toMap()

    public fun read(event: EventDef): SceneBeats {
        val location = event.kind == EventKinds.LOCATION
        val name = event.fields["place"]?.trim()?.takeIf { location && it.isNotEmpty() }
        val place = name?.let { PlaceId(Slug.of(it)) }
        if (place != null) names.putIfAbsent(place, name)
        val text = event.fields[if (location) "rest" else "text"].orEmpty()
        return SceneBeats(place, Split.outsideQuotes(text).value)
    }
}
