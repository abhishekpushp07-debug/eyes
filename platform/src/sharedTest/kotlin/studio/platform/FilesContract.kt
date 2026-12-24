package studio.platform

import android.content.Context
import studio.kernel.TitleId

internal fun verifyStorage(context: Context) {
    val first = AndroidFileSpace(context, TitleId("store-test"))
    val second = AndroidFileSpace(context, TitleId("other-store-test"))
    for (name in first.list()) first.delete(name)
    val payload = "saved".encodeToByteArray()
    try {
        check(first.read(SAVE) == null)
        first.writeTemp(TEMP, payload)
        first.sync(TEMP)
        check(first.rename(TEMP, SAVE))
        check(!first.rename(TEMP, SAVE))
        check(first.read(SAVE).contentEquals(payload))
        check(second.read(SAVE) == null)
        first.writeTemp(TEMP, byteArrayOf())
        first.sync(TEMP)
        check(first.rename(TEMP, SAVE))
        check(first.read(SAVE).contentEquals(byteArrayOf()))
        check(first.list() == listOf(SAVE))
        check(runCatching { first.read("../slot.save") }.exceptionOrNull() is IllegalArgumentException)
        check(
            runCatching { AndroidFileSpace(context, TitleId("../bad")) }.exceptionOrNull() is IllegalArgumentException,
        )
    } finally {
        first.delete(TEMP)
        first.delete(SAVE)
    }
    check(first.list().isEmpty())
}

private const val SAVE = "slot.save"
private const val TEMP = "slot.tmp"
