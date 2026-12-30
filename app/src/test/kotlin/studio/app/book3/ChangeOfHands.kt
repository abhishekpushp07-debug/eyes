@file:Suppress("MagicNumber") // Frames of 16 ms and places on a glass of 360 by 640.

package studio.app.book3

import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSoundPool
import studio.engine.session.PackSource
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.TitleId
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.script.model.parsePhoneColor
import studio.script.model.story.PhonesTable
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice title of three phones, and nobody can take one of them for another. */
internal class PaintedPhones(
    private val packs: PackSource,
) : PackSource by packs {
    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        packs.title(id).map { title ->
            val phones = checkNotNull(PhonesTable.TABLE.of(title)).devices
            val painted = phones.map { it.copy(profile = LOOKS.getValue(it.id.value)) }
            title.copy(tables = title.tables + (PhonesTable.TABLE.run { name to encode(PhonesTable(painted)) }))
        }

    companion object {
        private val LOOKS =
            mapOf(
                "ash" to PhoneProfile("Ash", carrier = "North", case = "#3F7CB8"),
                "kit" to PhoneProfile("Kit", dark = false, carrier = "Hill", case = "#B8683C"),
                "nell" to
                    PhoneProfile(
                        "Nell",
                        tokens = mapOf("surface0" to "#1A0F22", "surface3" to "#6A3A7A"),
                        carrier = "Coast",
                        case = "#8E63B5",
                    ),
            )

        fun case(phone: PhoneId): Color = Color(checkNotNull(parsePhoneColor(LOOKS.getValue(phone.value).case)))

        /** The key at its side is painted in one colour, and in no other shape of the app. So a phone is known by it. */
        val keys: Map<Int, PhoneId> =
            LOOKS.keys.map(::PhoneId).associateBy { lerp(case(it), Color.Black, SHADE).toArgb() }
        private const val SHADE = 0.45f
    }
}

/** Opens the files of the app and counts what is really played. */
@Implements(SoundPool::class)
internal class CountedSounds : ShadowSoundPool() {
    private var samples = 0

    @Implementation
    fun load(
        asset: AssetFileDescriptor,
        priority: Int,
    ): Int {
        check(asset.length > 0)
        val name = "cue-${samples++}"
        Handler(Looper.getMainLooper()).post { notifyPathLoaded(name, true) }
        return super.load(name, priority)
    }

    @Implementation
    @Suppress("LongParameterList") // As Android has it.
    fun play(
        sample: Int,
        left: Float,
        right: Float,
        priority: Int,
        loop: Int,
        rate: Float,
    ): Int {
        check(sample > 0 && right == left && priority >= 0 && loop == 0 && rate > 0)
        return ++played
    }

    companion object {
        var played = 0
    }
}

/** What an eye takes in of one frame of the change: the phones on the glass, the hours and all other words. */
internal class Moment(
    glance: Glance,
    val said: List<String>,
    val opens: Boolean,
    val clicks: Int,
) {
    /** Where the case of each phone stands on the glass, or beside it. */
    val cases: List<Pair<PhoneId, RectF>> =
        glance.marks.zipWithNext().mapNotNull { (key, case) ->
            PaintedPhones.keys[key.colour]?.let { it to case.place }
        }
    val hours = glance.lines.filter { it.seen > UNSEEN && HOUR.matches(it.text.orEmpty()) }
    val words = glance.lines.filterNot { HOUR.matches(it.text.orEmpty()) }

    /** The brightest word of the page itself. */
    val page: Float = words.maxOfOrNull { it.seen } ?: 0f

    fun onGlass(phone: PhoneId): RectF? = cases.firstOrNull { (which, at) -> which == phone && at.isOnGlass() }?.second

    /** No phone at all. */
    val isDark: Boolean = cases.none { it.second.isOnGlass() }

    override fun toString() =
        cases.joinToString { (phone, at) -> "${phone.value} ${at.top.toInt()}..${at.bottom.toInt()}" } +
            " | " + hours.joinToString { "${it.text} ${it.place.top.toInt()} x${"%.2f".format(it.seen)}" } +
            " | page ${"%.2f".format(page)} opens $opens clicks $clicks said $said"

    companion object {
        const val HEIGHT = 640
        const val UNSEEN = 0.02f
        val HOUR = Regex("""\d\d:\d\d""")
    }
}

/** One after the other, each in one line, and at no moment two phones on the glass. Gives what a reader of the test wants to know. */
internal fun List<Moment>.laidDownAndTakenUp(
    name: String,
    from: PhoneId,
    to: PhoneId,
    whole: Int,
): String {
    val dark = indexOfFirst { it.isDark }
    assertTrue(dark > 0, "$name: the old phone never leaves the glass")
    val old = take(dark).map { assertNotNull(it.onGlass(from), name).top }
    assertTrue(abs(old.first() + CASE) < 2, "$name: the old phone begins at ${old.first()}")
    assertTrue(old.zipWithNext().all { (above, below) -> below >= above - 0.01f }, "$name: it goes down, $old")
    val new = drop(dark).dropWhile { it.isDark }.map { assertNotNull(it.onGlass(to), name).top }
    assertTrue(new.first() > Moment.HEIGHT / 3, "$name: the new phone begins at ${new.first()}")
    assertTrue(abs(new.last() + CASE) < 2, "$name: the new phone ends at ${new.last()}")
    assertTrue(new.zipWithNext().all { (below, above) -> above <= below + 0.01f }, "$name: it comes up, $new")
    assertTrue(all { moment -> moment.cases.count { it.second.isOnGlass() } <= 1 }, "$name: two phones on the glass")
    val step = (old.zipWithNext() + new.zipWithNext()).maxOf { (one, next) -> abs(next - one) }
    assertTrue(step < Moment.HEIGHT * 150 / whole / 5, "$name: it jumps by $step")
    return "$name: $size frames, dark from $dark to ${size - new.size}, the widest step $step"
}

/** How far the case stands out over the glass of a phone that is held close. */
private const val CASE = 15f

private fun RectF.isOnGlass() = bottom > 0 && top < Moment.HEIGHT

/** Ten frames beside each other, for whoever wants to look at it himself. */
internal class FilmStrip(
    private val count: Int,
) {
    private var sheet: Bitmap? = null
    private var at = 0

    fun add(frame: Bitmap) {
        if (at == count) return
        val wide = frame.width + GAP
        val whole = sheet ?: Bitmap.createBitmap(wide * count / 2, (frame.height + GAP) * 2, Bitmap.Config.ARGB_8888)
        sheet = whole
        val row = at / (count / 2)
        Canvas(whole).drawBitmap(frame, (at % (count / 2)) * wide.toFloat(), row * (frame.height + GAP).toFloat(), null)
        at++
    }

    fun save(name: String) {
        val file = File("build/reports/hand-over/$name.png").apply { parentFile?.mkdirs() }
        FileOutputStream(file).use { sheet?.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet?.recycle()
        sheet = null
        at = 0
    }

    private companion object {
        const val GAP = 8
    }
}
