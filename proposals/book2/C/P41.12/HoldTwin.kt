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
        bound = targets
        active = twoPress
        original = targets.map(label)
        faces = targets.mapIndexed { index, target -> Face(target, original[index]) }
    }

    /** Supply a completed click from the displayed face after refreshing time and preference. */
    fun press(face: Face<T>, down: Long): Boolean {
        if (finished || !active || down !in 0..age || face !in faces) return false
        if (armed === face.target) {
            if (down < armedAt) return false
            close()
            return true
        }
        window = maxOf(baseMs, recommendedTimeoutMs(baseMs)).toLong()
        armedAt = age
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

/** Own the sheet from presentation. Its director still decides expiry and the explicit untimed exit. */
internal class FusePresses(private val sheet: FuseChoice, private val twin: HoldTwin<Row>) {
    val faces get() = twin.faces
    val disarmInMs get() = twin.disarmInMs
    private var lastAge = 0L

    fun update(
        sample: Sample, twoPress: Boolean, face: HoldTwin.Face<Row>? = null, down: Long = sample.ageMs
    ): FuseChoice.Exit? {
        if (sample.ageMs < lastAge) return null
        lastAge = sample.ageMs
        sheet.advance(sample)?.let {
            twin.close()
            return it
        }
        twin.refresh(sheet.rows, sample.ageMs, twoPress, Row::label)
        if (face == null || face !in faces || down !in 600L..sample.ageMs) return null
        if (twoPress && !twin.press(face, down)) return null
        return sheet.tap(face.target, down, sample)?.also { twin.close() }
    }
}
