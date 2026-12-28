package studio.platform

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import studio.platform.settings.*

private inline fun <reified E : Exception> rejects(action: () -> Unit) {
    val failure = runCatching(action).exceptionOrNull()
    check(failure is E) { "Expected ${E::class.simpleName}, got $failure" }
}

private val first = TitleId("sample.1")
private val other = TitleId("sample.2")
private val opaque = ("a/b/captions=custom\nX!/captions=9\n/reduceMotion=y\n" +
    "extra=x=y\r\nextra=\u0000\u00ff\u0085captions=On\nfuture=last").toByteArray(Charsets.ISO_8859_1)
private val old = ("schema=1\r\ncaptions=true\nsample.1/captions=false\r\nreduceMotion=false\n" +
    "boldText=true\ntwoPress=true\nhighContrast=false\ntextScale=1.5\n").toByteArray() + opaque
private val migrated = ("schema=2\r\ncaptions=On\nsample.1/captions=Off\r\nreduceMotion=Off\n" +
    "boldText=On\ntwoPress=On\nhighContrast=Off\ntextScale=1.5\n").toByteArray() + opaque

private fun migrationAndReopen(file: Path) {
    Files.write(file, old)
    val store = SettingsV2(file)
    check(Files.readAllBytes(file).contentEquals(migrated))
    check(store.get(Captions, first) == Follow.Off && store.get(Captions, other) == Follow.On)
    check(store.get(ReduceMotion) == Follow.Off && store.get(HighContrast) == Follow.Off)
    check(store.get(BoldText) == Follow.On && store.get(TwoPress) == Follow.On)
    check(store.get(TextScale, first) == 1.5f)
    store.set(Captions, Follow.System, other)
    store.set(TextScale, 2f)
    val reopened = SettingsV2(file)
    check(reopened.get(Captions, first) == Follow.Off && reopened.get(Captions, other) == Follow.System)
    check(reopened.get(Captions) == Follow.On && reopened.get(TextScale) == 2f)
    val expected = "sample.2/captions=System\n".toByteArray() +
        migrated.toString(Charsets.ISO_8859_1).replace("textScale=1.5", "textScale=2.0").toByteArray(Charsets.ISO_8859_1)
    check(Files.readAllBytes(file).contentEquals(expected))
}

private fun interrupted(file: Path, migration: Boolean): Int {
    val original = if (migration) old else migrated
    Files.write(file, original)
    val length = if (migration) migrated.size else migrated.size + "sample.2/captions=Off\n".length
    for (cut in 0..length) {
        val stop: (Int) -> Unit = { if (it == cut) throw IOException("Interrupted") }
        if (migration) {
            rejects<IOException> { SettingsV2(file, stop) }
        } else {
            val store = SettingsV2(file, stop)
            rejects<IOException> { store.set(Captions, Follow.Off, other) }
            check(store.changes.value == 0L && store.get(Captions, other) == Follow.On)
            check(SettingsV2(file).get(Captions, other) == Follow.On)
        }
        check(Files.readAllBytes(file).contentEquals(original))
        check(file.parent.toFile().list()!!.contentEquals(arrayOf(file.fileName.toString())))
    }
    check(SettingsV2(file).get(Captions, first) == Follow.Off)
    check(Files.readAllBytes(file).contentEquals(migrated))
    return length + 1
}

private fun invalidInput(file: Path): Int {
    val cases = listOf(
        "", "schema=3", "schema=2\nschema=1", "schema=1\ncaptions=maybe", "schema=2\ntextScale=NaN",
        "schema=2\ntextScale=0", "schema=2\ntextScale=Infinity", "schema=2\ncaptions=On\ncaptions=Off",
        "schema=2\nsample.1/captions=Off\nsample.1/captions=On", "schema=1\nsample.1/captions=0"
    )
    for (case in cases) {
        Files.write(file, case.toByteArray())
        rejects<IllegalArgumentException> { SettingsV2(file) }
        check(Files.readAllBytes(file).contentEquals(case.toByteArray()))
    }
    return cases.size
}

private fun revisions(file: Path) = runBlocking {
    Files.deleteIfExists(file)
    val store = SettingsV2(file)
    check(store.get(Captions) == Follow.System && store.get(TextScale) == 1f)
    rejects<IllegalArgumentException> { store.set(TextScale, Float.NaN) }
    rejects<IllegalArgumentException> { store.set(TextScale, 2f, first) }
    rejects<IllegalArgumentException> { TitleId("a\nb") }
    check(Files.notExists(file))
    val observed = mutableListOf<Long>()
    val reader = launch(start = CoroutineStart.UNDISPATCHED) { store.changes.take(3).toList(observed) }
    store.set(Captions, Follow.On)
    yield()
    store.set(Captions, Follow.On)
    check(store.changes.value == 1L)
    store.set(Captions, Follow.Off, first)
    yield()
    check(reader.isCompleted && observed == listOf(0L, 1L, 2L))
    check(SettingsV2(file).get(Captions, first) == Follow.Off)
}

private fun staleEdit(file: Path) {
    Files.write(file, migrated)
    val stale = SettingsV2(file)
    val delayed = SettingsV2(file) { if (it == 2) SettingsV2(file).set(TextScale, 2f) }
    rejects<IllegalStateException> { delayed.set(Captions, Follow.System) }
    rejects<IllegalStateException> { stale.set(Captions, Follow.Off) }
    check(stale.changes.value == 0L && delayed.changes.value == 0L)
    val current = SettingsV2(file)
    check(current.get(TextScale) == 2f && current.get(Captions) == Follow.On)
    current.set(Captions, Follow.Off)
    check(SettingsV2(file).get(TextScale) == 2f)
}

fun main() {
    val dir = Files.createTempDirectory("synthetic-settings-")
    try {
        val file = dir.resolve("prefs")
        migrationAndReopen(file)
        val migrationCuts = interrupted(file, migration = true)
        val editCuts = interrupted(file, migration = false)
        val rejected = invalidInput(file)
        revisions(file)
        staleEdit(file)
        println("P41.02 synthetic only | 6 scenarios passed | migration cuts=$migrationCuts | edit cuts=$editCuts")
        println("Malformed files rejected=$rejected | observed revisions=0,1,2 | stale edits rejected=2")
    } finally {
        dir.toFile().deleteRecursively()
    }
}
