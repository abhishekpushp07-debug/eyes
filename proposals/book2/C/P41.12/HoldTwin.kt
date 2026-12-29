package studio.surfaces.touch

import studio.surfaces.card.FuseChoice
import studio.surfaces.card.FuseChoice.Row
import studio.surfaces.card.FuseChoice.Sample

/** One per open question. Bind a fresh list and target identities on every answer revision. */
internal class HoldTwin<T : Any>(
    private val baseMs: Int,
    private val recommendedTimeoutMs: (Int) -> Int,
    private val confirmLabel: (String) -> String
) {
    init { require(baseMs > 0) }

    class Face<T : Any> internal constructor(val target: T, val label: String)
    private var bound: List<T>? = null
    private var original = emptyList<String>()
    private var armed: T? = null
    private var armedAt = 0L
    private var window = 0L
    private var age = 0L
    private var displayedAt = 0L
    private var active = false
    private var finished = false
    var faces = emptyList<Face<T>>()
        private set
    val disarmInMs get() = armed?.let { window - (age - armedAt) }

    fun refresh(targets: List<T>, now: Long, twoPress: Boolean, label: (T) -> String) {
        if (finished || now < age) return
        age = now
        if (bound === targets && active == twoPress && (armed == null || age - armedAt < window)) return
        armed = null
        displayedAt = age
        bound = targets
        active = twoPress
        original = targets.map(label)
        faces = targets.mapIndexed { index, target -> Face(target, original[index]) }
    }

    /** Supply a completed click from the displayed face after refreshing time and preference. */
    fun press(face: Face<T>, down: Long): Boolean {
        if (finished || !active || down !in displayedAt..age || face !in faces) return false
        if (armed === face.target) {
            if (down < armedAt) return false
            close()
            return true
        }
        window = maxOf(baseMs, recommendedTimeoutMs(baseMs)).toLong()
        armedAt = age
        displayedAt = age
        armed = face.target
        faces = bound.orEmpty().mapIndexed { index, target ->
            val text = original[index]
            Face(target, if (target === armed) confirmLabel(text) else text)
        }
        return false
    }

    fun close() {
        finished = true
        armed = null
        bound = null
        faces = emptyList()
    }
}

/** One immutable answer revision. Replace on edit or retry, discard the old face and its pending gestures. */
internal class FinalPresses<T : Any>(
    answer: T, private val label: String, private val commit: Boolean, private val twin: HoldTwin<T>
) {
    private var targets = listOf(answer)
    private var exploring = false
    private var latest = -1L
    private var shownAt = 0L
    val face get() = twin.faces.singleOrNull()
    val disarmInMs get() = twin.disarmInMs

    fun update(
        now: Long, twoPress: Boolean, reader: Boolean, clicked: HoldTwin.Face<T>? = null, down: Long = now
    ): T? {
        if (now < 0 || now < latest) return null
        latest = now
        if (reader != exploring) {
            exploring = reader
            // A new input owner needs a new face even if two presses were already enabled.
            targets = listOf(targets.single())
        }
        val paired = commit && (twoPress || reader)
        val before = face
        twin.refresh(targets, now, paired) { label }
        if (face !== before) shownAt = now
        if (clicked == null || clicked !== face || down !in shownAt..now) return null
        if (paired) return if (twin.press(clicked, down)) clicked.target else null
        if (commit && now - down < 400L) return null
        twin.close()
        return clicked.target
    }

    fun close() = twin.close()
}

/** Own the sheet from presentation. Its director still decides expiry and the explicit untimed exit. */
internal class FusePresses(
    private val sheet: FuseChoice, private val twin: HoldTwin<Row>, reader: Boolean, presentedAt: Long
) {
    init { require(presentedAt >= 0) }
    val faces get() = twin.faces
    val disarmInMs get() = twin.disarmInMs
    private var lastAge = presentedAt
    private var exploring = reader
    private var host = sheet.bind(reader)
    private var owned = sheet.rows

    fun update(
        sample: Sample, twoPress: Boolean, face: HoldTwin.Face<Row>? = null, down: Long = sample.ageMs,
        reader: Boolean = exploring
    ): FuseChoice.Exit? {
        if (sample.ageMs < lastAge) return null
        lastAge = sample.ageMs
        if (owned !== sheet.rows) {
            twin.close()
            return null
        }
        host.update(sample)?.let {
            twin.close()
            return it
        }
        if (reader != exploring) {
            exploring = reader
            host = sheet.bind(reader)
        }
        owned = sheet.rows
        val paired = twoPress || reader
        twin.refresh(sheet.rows, sample.ageMs, paired, Row::label)
        if (face == null || face !in faces || down !in host.delayMs..sample.ageMs) return null
        if (paired && !twin.press(face, down)) return null
        return sheet.tap(face.target, down, sample)?.also { twin.close() }
    }
}
