package studio.render.scene3d.api

import kotlinx.coroutines.flow.StateFlow
import studio.render.scene3d.fake.FakePlace

private const val NO_PLACES = "places"

public sealed interface Availability {
    public data object NotProbed : Availability

    public data object Ready : Availability

    public data class Unavailable(
        val reason: String,
    ) : Availability
}

/** The title owns the scene service. All viewer operations run on the UI thread. */
public interface Scene3d {
    public val availability: StateFlow<Availability>

    public fun open(model: ModelRef): Viewer3d

    /** A scene that only knows objects refuses. The place then goes on with its pictures. */
    public fun openPlace(place: PlaceScene): PlaceViewer = FakePlace(place).also { it.fail(NO_PLACES) }
}
