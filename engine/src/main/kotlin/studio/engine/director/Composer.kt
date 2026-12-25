package studio.engine.director

import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.Graphemes
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import kotlin.math.ceil

/** A tap either reaches the last grapheme or submits the already completed line. */
internal class Composer(
    val context: Ctx,
    val text: String,
    val count: Int,
    val durationMs: Long,
) {
    val ready = ReadyToSend(context, text)

    fun at(elapsedMs: Long): Composing = Composing(context, text, progress(count, elapsedMs, durationMs))

    fun tap(typed: Int): Input.Send? = if (typed >= count) Input.Send else null
}

internal fun TitlePack.composer(
    context: Ctx,
    line: Op.Say,
): Composer =
    when (val body = line.body) {
        is Body.Text -> {
            playerLine(context, body.text)
        }

        is Body.Media -> {
            playerLine(context, body.caption)
        }

        is Body.Doc -> {
            playerLine(context, "")
        }

        is Body.Forward -> {
            val label = lexicon[LexKeys.MEDIA_FORWARD_LABEL] ?: Lexicons.defaults.text(LexKeys.MEDIA_FORWARD_LABEL)
            Composer(context, "$label ${body.what}", count = NONE, durationMs = ZERO)
        }
    }

internal fun TitlePack.playerLine(
    context: Ctx,
    text: String,
): Composer {
    val speed =
        cast.contacts
            .first { it.kind == ContactKind.ME }
            .typing.cps
    val count = Graphemes.count(text)
    return Composer(context, text, count, ceil(count * SECOND_MS / speed).toLong())
}

internal fun progress(
    count: Int,
    elapsedMs: Long,
    durationMs: Long,
): Int = if (elapsedMs >= durationMs) count else (count * elapsedMs.coerceAtLeast(ZERO) / durationMs).toInt()

internal val PacingProfile.autoSendMs: Long get() = maxReadMs

private const val SECOND_MS = 1_000.0
private const val ZERO = 0L
private const val NONE = 0
