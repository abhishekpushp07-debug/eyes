package studio.script.model.ir

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

/** Supply the top-level JSON value as rendered, including quotes. Only an absent field is null. */
internal fun <T : Any> decodeReadingPack(
    minorToken: String?,
    readerMinor: Int = READING_MINOR,
    interactions: (T) -> Collection<InteractionDef>,
    decode: () -> Outcome<T>,
): Outcome<T> {
    require(readerMinor in ORIGINAL_MINOR..READING_MINOR)
    val token = minorToken ?: ORIGINAL_MINOR.toString()
    if (token.isEmpty() || token.any { it !in '0'..'9' } || (token.length > 1 && token.first() == '0')) {
        return readingFormatError(ProblemCode.PACK_INVARIANT, "Invalid pack minor")
    }
    val minor = token.toIntOrNull()
    if (minor == null || minor > readerMinor) {
        return readingFormatError(ProblemCode.PACK_FORMAT_TOO_NEW, "Unsupported pack minor")
    }
    val result = decode()
    if (result is Outcome.Ok && interactions(result.value).readingPackMinor() != minor) {
        return readingFormatError(ProblemCode.PACK_INVARIANT, "Pack minor does not match its targets")
    }
    return result
}

private fun readingFormatError(code: ProblemCode, message: String): Outcome.Err =
    Outcome.Err(listOf(Problem(code, Severity.ERROR, message)))
