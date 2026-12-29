package studio.ui.hub.debug

/** One episode in map order. The host replaces the entire preview on each accepted request. */
internal class SoundDesk(
    episode: List<Row>,
    private val mix: (Context, Band, Boolean) -> Cell,
    private val play: (Request) -> Boolean,
) {
    enum class Context { CHAT, VOICE_NOTE, RECORDER, CALL, SCENE, STREAM, LOCK }
    enum class Band { CALM, UNEASY, ALERT, PEAK }
    enum class Kind { BED, TENSION, CUE, VOICE }

    data class Cell(val ambient: Float, val tension: Float, val cue: Float, val rampMs: Int)

    data class Layers(
        val bed: String? = null,
        val tension: String? = null,
        val cue: String? = null,
        val voice: String? = null,
    ) {
        init {
            require(listOfNotNull(bed, tension, cue, voice).none { it.isBlank() })
        }
    }

    data class Row(val site: String, val context: Context, val band: Band, val kind: Kind, val layers: Layers) {
        val id = requireNotNull(when (kind) {
            Kind.BED -> layers.bed
            Kind.TENSION -> layers.tension
            Kind.CUE -> layers.cue
            Kind.VOICE -> layers.voice
        })

        init {
            require(site.isNotBlank())
        }
    }

    data class Request(val index: Int, val row: Row, val band: Band, val cell: Cell, val solo: Boolean) {
        val audible = if (!solo) row.layers else when (row.kind) {
            Kind.BED -> Layers(bed = row.id)
            Kind.TENSION -> Layers(tension = row.id)
            Kind.CUE -> Layers(cue = row.id)
            Kind.VOICE -> Layers(voice = row.id)
        }
    }

    val rows = episode.toList()
    var current: Request? = null
        private set

    fun audition(index: Int, band: Band? = null, solo: Boolean = false): Boolean {
        val row = rows.getOrNull(index) ?: return false
        val chosen = band ?: row.band
        val cell = mix(row.context, chosen, row.layers.voice != null)
        val request = Request(index, row, chosen, cell, solo)
        if (!play(request)) return false
        current = request
        return true
    }

    fun next(): Boolean = audition((current?.index ?: -1) + 1)
}
