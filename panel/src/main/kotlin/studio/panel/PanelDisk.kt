package studio.panel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Whole or not at all: a phone that dies here keeps the older file. */
internal fun File.replace(text: String) {
    parentFile.mkdirs()
    val half = File(parentFile, "$name.half")
    half.writeText(text)
    if (!half.renameTo(this)) throw IOException("Cannot replace $name")
}

/** Beside the new one and never over an older one. An empty file holds nothing of his. */
internal fun File.putAside() {
    val free = generateSequence(1, Int::inc).map { File(parentFile, "$OLD$it.jsonl") }.first { !it.exists() }
    if (length() == 0L || !renameTo(free)) delete()
}

/** The pages of this drawer that were put aside. */
internal fun File.asides(): List<File> = listFiles().orEmpty().filter { it.name.startsWith(OLD) }

private const val OLD = "page-old-"

/**
 * For what he takes back on a full disk. No new file fits there, but less than before fits into the old one. If not even
 * that can be written, the old one goes: rather he is asked again than counted against his will.
 */
internal fun File.shrinkTo(text: String) {
    try {
        writeText(text)
    } catch (_: IOException) {
        delete()
    }
}

internal fun File.textOrNull(): String? =
    try {
        if (isFile) readText() else null
    } catch (_: IOException) {
        null
    }

internal fun <T> File.read(serializer: KSerializer<T>): T? =
    try {
        textOrNull()?.let { Json.decodeFromString(serializer, it) }
    } catch (_: IllegalArgumentException) {
        null
    }
