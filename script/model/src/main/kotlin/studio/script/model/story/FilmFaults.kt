package studio.script.model.story

private const val NONE = 0
private const val ONE = 1
private const val RECT = 4
private const val TRIANGLE = 6
private const val PAIR = 2

/** Every reason why a film cannot be shown as it stands, in the order of its parts. */
internal class FilmFaults(
    private val film: FilmDef,
) {
    private val frames = NONE until film.size.frames

    fun all(): List<String> =
        if (film.size.clock == null || minOf(film.size.width, film.size.height) <= NONE) {
            listOf("the size is impossible")
        } else {
            strip() + words() + things()
        }

    private fun strip(): List<String> =
        with(film.stills.strip) {
            val most = minOf(frames.last + ONE, columns * rows)
            if (count in ONE..most) emptyList() else listOf("the strip has not that many stills")
        }

    private fun words(): List<String> {
        val seen = film.words.seen.filterNot { fits(it.from, it.to, it.text) }
        val heard = film.words.heard.filterNot { fits(it.from, it.to, it.text) }
        return seen.map { "the moment at frame ${it.from} has no words or lies outside the film" } +
            heard.map { "the line heard at frame ${it.from} has no words or lies outside the film" }
    }

    private fun fits(
        from: Int,
        to: Int,
        text: String,
    ): Boolean = from in frames && to in from..frames.last && text.isNotBlank()

    private fun things(): List<String> =
        film.things.repeated { it.id }.map { "two things are called '$it'" } +
            film.things.filterNot(::holds).map { "'${it.id}' has no name, no shape, or leaves the film" }

    private fun holds(thing: FilmThing): Boolean {
        val corners =
            thing.path
                .firstOrNull()
                ?.coords
                ?.size ?: return false
        val shaped = corners == RECT || (corners >= TRIANGLE && corners % PAIR == NONE)
        val ordered = thing.path.zipWithNext().all { (a, b) -> a.frame < b.frame && a.coords.size == b.coords.size }
        val placed = thing.path.all { it.frame in frames && thing.at(it.frame)?.valid() == true }
        return thing.label.isNotBlank() && shaped && ordered && placed
    }
}
