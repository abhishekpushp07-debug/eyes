package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import kotlin.math.abs

/**
 * Takes a recording apart as somebody does who hears nothing: the voice down, and then from one sound to the next in words. Then
 * he marks the place, turns the head, lays an hour or picks the other room, and gives the answer that the key itself says.
 */
internal object BenchHand : Hand {
    override val answers = setOf("bench")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        // After a wrong answer the page is still there.
        if (glass.fader(asked) == null &&
            glass.button(asked.words.text(P62Words.IN_TURN)) == null
        ) {
            glass.openTool(asked)
        }
        when (val target = asked.targets.first()) {
            is Moment -> glass.mark(asked, target)
            is Target.Hotspot -> glass.turn(asked, target)
            is Target.Time -> glass.lay(asked, target.from.format())
            is Target.File -> glass.pick(asked, target.id)
            else -> throw Lost("A recording is not answered with $target")
        }
    }

    private fun Glass.mark(
        asked: Asked,
        place: Moment,
    ) {
        voiceDown(asked)
        val aim = place.frame.toLong() * SoundBench.FRAME_MS
        // Strokes of a reader go by the second and stop at every sound that begins.
        repeat(STROKES) {
            val off = aim - at(asked)
            if (abs(off) > SECOND_MS) step(await("the strip") { named(asked, P62Words.PLACE) }, up = off > HERE)
        }
        button(asked.words.text(P62Words.MARK))?.let(::press)
        repeat(NUDGES) {
            val off = aim - at(asked)
            // He stops well inside what still counts, as somebody does who reads the figures.
            if (abs(off) <= place.within * SoundBench.FRAME_MS / HALF) return answer(asked) { true }
            val key = asked.words.text(if (off > HERE) P62Words.LATER else P62Words.EARLIER)
            press(await("the key \"$key\"") { button(key) })
        }
        throw Lost("The pin never comes to ${place.frame}")
    }

    private fun Glass.turn(
        asked: Asked,
        side: Target.Hotspot,
    ) {
        val left = side.region == "left"
        val key = asked.words.text(if (left) P62Words.FROM_LEFT else P62Words.FROM_RIGHT)
        repeat(TURNS) {
            if (button(key) == null) step(await("the head") { named(asked, P62Words.TURN) }, up = !left)
        }
        pause(OPENING)
        press(await("the key \"$key\"") { button(key) })
    }

    /** Which hour belongs to which sound nobody tells him. He lays them until the key says the minute he means. */
    private fun Glass.lay(
        asked: Asked,
        begins: String,
    ) {
        voiceDown(asked)
        for (hour in SoundTable.of(asked.pack).hours) {
            repeat(SOUNDS) {
                val slip = find("the hour \"${hour.text}\"") { Can.PRESS in it.can && it.tells(hour.text) }
                press(slip)
                if (slip.selected == true) press(slip) // The first press took it back, the second one lays it here.
                if (key(asked) { it.tells(begins) } != null) return answer(asked) { it.tells(begins) }
                next(asked)
            }
        }
        throw Lost("No hour on any sound makes it begin at $begins")
    }

    private fun Glass.pick(
        asked: Asked,
        note: AssetId,
    ) {
        val sent = Bench.sent(asked.frame, note) ?: throw Lost("No message has brought ${note.value}")
        val at = sent.at ?: throw Lost("${note.value} has no day")
        val day = at.date.format().substringBeforeLast(' ')
        val name = asked.words.text(P62Words.SENT, "name" to sent.name, "day" to day, "time" to at.clock.format())
        press(await("the recording \"$name\"") { shown.firstOrNull { it.says(name) && it.selected != null } })
        answer(asked) { it.tells(name) }
    }

    /** The key takes no double tap for an answer, so he waits a moment. */
    private fun Glass.answer(
        asked: Asked,
        says: (Seen) -> Boolean,
    ) {
        pause(OPENING)
        press(await("the key that answers") { key(asked, says) })
    }

    private fun Glass.key(
        asked: Asked,
        says: (Seen) -> Boolean,
    ): Seen? {
        val means = asked.words.text(P62Words.ANSWER).substringBefore('{')
        return shown.firstOrNull { Can.PRESS in it.can && it.words.any { word -> word.startsWith(means) } && says(it) }
    }

    private fun Glass.voiceDown(asked: Asked) {
        val off = asked.words.text(P62Words.MUTE)
        await("the voice") { fader(asked) }.takeIf { off in it.actions }?.let { act(it, off) }
    }

    private fun Glass.next(asked: Asked) {
        val name = asked.words.text(P62Words.NEXT_SOUND)
        act(await("the strip") { shown.firstOrNull { name in it.actions } }, name)
    }

    /** What the strip says of its place, in the figures of every language. */
    private fun Glass.at(asked: Asked): Long {
        val figures = Regex("""\d+(\.\d+)?""")
        val told = await("the place") { named(asked, P62Words.PLACE) }.words.last()
        val (minutes, seconds) = (listOf("0") + figures.findAll(told).map { it.value }).takeLast(FIGURES)
        return (minutes.toLong() * MINUTE + seconds.toDouble()).times(SECOND_MS).toLong()
    }

    private fun Glass.fader(asked: Asked) = named(asked, P62Words.VOICE)

    private fun Glass.named(
        asked: Asked,
        key: String,
    ): Seen? = shown.firstOrNull { it.says(asked.words.text(key)) }

    private const val SECOND_MS = 1_000L
    private const val MINUTE = 60

    /** More than any practice recording has. */
    private const val HERE = 0L
    private const val STROKES = 40
    private const val HALF = 2
    private const val FIGURES = 2
    private const val SOUNDS = 12
    private const val NUDGES = 12
    private const val TURNS = 4
}
