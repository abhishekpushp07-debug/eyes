package studio.benchmark

import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.benchmark.ClipBenchmark.Exit
import studio.benchmark.ClipBenchmark.Opening

/** JVM fixture only. Register these callbacks on one title-bound gate before the first skip. */
internal class FilmOpening(
    private val owner: FilmGate.Host, private val gate: FilmGate, phone: Int, run: Int, build: Int,
) {
    // Sole checkpoint writer for the fixture. Host.save refreshes the latest checkpoint.
    private val replay = requireNotNull(owner.save(gate)).visit.replay
    private var opening = Opening(phone, run, build, replay, null, null, null, null)

    fun skip(atNs: Long) {
        if (!gate.canSkip) return
        gate.skip()
        opening = opening.copy(skipAtNs = atNs)
    }

    fun takeExit(atNs: Long): FilmExit? = gate.takeExit()?.also {
        opening = opening.copy(exit = Exit.valueOf(it.name), exitAtNs = atNs)
    }

    fun responsiveLock(atNs: Long) {
        if (opening.skipAtNs == null || opening.exit != Exit.BEGIN_EPISODE || opening.lockAtNs != null) return
        if (owner.save(gate) != null) opening = opening.copy(lockAtNs = atNs)
    }

    /** Check identity before passing the immutable observation to compare. */
    fun forGate(original: FilmGate): Opening {
        require(original === gate) { "Different opening visit" }
        return opening
    }
}
