package studio.benchmark

import studio.app.film.FilmEdition
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import studio.benchmark.ClipBenchmark.Exit
import studio.benchmark.ClipBenchmark.Opening

/** JVM fixture only. Register these callbacks on one title-bound gate before the first skip. */
internal class FilmOpening(
    private val owner: FilmGate.Host, private val gate: FilmGate, phone: Int, run: Int, build: Int,
    private val boundAtNs: Long,
) {
    init {
        require(boundAtNs >= 0)
    }

    // Sole checkpoint writer for the fixture. Host.save refreshes the latest checkpoint.
    private val replay = requireNotNull(owner.save(gate)).visit.replay
    private var opening = Opening(phone, run, build, replay, null, null, null, null)
    private var retired = false

    /** An independently reconstructed host cannot invalidate the original owner's gate. */
    fun retire() {
        retired = true
    }

    fun skip(atNs: Long) = skipFrom(this, atNs)

    private fun accepts(source: FilmOpening, atNs: Long) =
        source === this && !retired && atNs >= boundAtNs

    /** A replacement listener can be bound to the very same gate. Capture this registration when queuing. */
    fun skipFrom(source: FilmOpening, atNs: Long) {
        if (!accepts(source, atNs) || !gate.canSkip) return
        gate.skip()
        opening = opening.copy(skipAtNs = atNs)
    }

    fun takeExit(atNs: Long): FilmExit? = takeExitFrom(this, atNs)

    fun takeExitFrom(source: FilmOpening, atNs: Long): FilmExit? {
        if (!accepts(source, atNs) || atNs < (opening.skipAtNs ?: boundAtNs)) return null
        return gate.takeExit()?.also {
            opening = opening.copy(exit = Exit.valueOf(it.name), exitAtNs = atNs)
        }
    }

    private fun awaitingLock(atNs: Long): Boolean {
        if (retired) return false
        val skip = opening.skipAtNs ?: return false
        val exit = opening.exitAtNs ?: return false
        return opening.exit == Exit.BEGIN_EPISODE && opening.lockAtNs == null &&
            skip > 0 && skip <= exit && exit <= atNs && boundAtNs <= atNs
    }

    /** Only the owner that retires this gate can carry a pending response to its direct successor. */
    fun replaceForLock(film: FilmEdition, atNs: Long): Pair<FilmGate, FilmOpening>? {
        if (!awaitingLock(atNs)) return null
        val saved = owner.save(gate) ?: return null
        if (saved.edition != film) return null
        val next = owner.replaceFilm(saved.visit, film) ?: return null
        val visit = FilmOpening(owner, next, opening.phone, opening.run, opening.build, atNs)
        visit.opening = opening
        return next to visit
    }

    fun responsiveLock(atNs: Long) = lockFrom(this, atNs)

    fun lockFrom(source: FilmOpening, atNs: Long) {
        if (source !== this || !awaitingLock(atNs) || atNs == opening.skipAtNs) return
        if (owner.save(gate) != null) opening = opening.copy(lockAtNs = atNs)
    }

    /** Check identity before passing the immutable observation to compare. */
    fun forGate(original: FilmGate): Opening {
        require(original === gate) { "Different opening visit" }
        return opening
    }
}
