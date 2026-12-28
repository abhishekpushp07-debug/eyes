package studio.platform

import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import studio.platform.a11y.*
import studio.platform.settings.*

private val switches = listOf(Captions, ReduceMotion, BoldText, HighContrast, TwoPress)
private val raised = ComfortSnapshot(2f, true, true, true, 1.5f, 0.5f, true)

private fun resolution() {
    val missing = ComfortSnapshot()
    val inactive = ComfortSnapshot(1f, false, false, false, 1f, -0.5f, false)
    for (preference in switches) {
        for (phone in listOf(missing, inactive, raised)) {
            check(phone.resolve(preference, Follow.On))
            check(!phone.resolve(preference, Follow.Off))
            check(phone.resolve(preference, Follow.System) == (phone == raised))
            val forced = phone == raised && (preference == HighContrast || preference == TwoPress)
            check(phone.effective(preference, Follow.Off) == forced)
        }
    }
    val contrastOnly = raised.copy(screenReader = false)
    check(contrastOnly.effective(HighContrast, Follow.Off) && !contrastOnly.effective(TwoPress, Follow.Off))
    check(!ComfortSnapshot(contrast = 0f).effective(HighContrast, Follow.System))
    check(!ComfortSnapshot(contrast = Float.POSITIVE_INFINITY).effective(HighContrast, Follow.System))
}

private fun livePhone(scope: CoroutineScope) {
    val input = MutableStateFlow(ComfortSnapshot())
    var requested: Int? = null
    val port = ComfortPort(scope, input) { requested }
    check(port.reported.value == ComfortSnapshot())
    check(port.fontScale.value == 1f && port.contrast.value == null)
    check(!port.animationsOff.value && !port.screenReader.value && !port.captions.value)
    input.value = raised
    check(port.reported.value == raised)
    check(port.fontScale.value == 2f && port.contrast.value == 0.5f)
    check(port.animationsOff.value && port.screenReader.value && port.captions.value)
    input.value = ComfortSnapshot(fontScale = Float.NaN, captionScale = -1f, contrast = Float.POSITIVE_INFINITY)
    check(port.reported.value == ComfortSnapshot() && port.fontScale.value == 1f)
    check(port.recommendedTimeoutMs(3_000) == 3_000)
    requested = 10_000
    check(port.recommendedTimeoutMs(3_000) == 10_000 && port.recommendedTimeoutMs(15_000) == 15_000)
    requested = -1
    check(port.recommendedTimeoutMs(3_000) == 3_000)
    check(runCatching { port.recommendedTimeoutMs(-1) }.exceptionOrNull() is IllegalArgumentException)
}

private fun liveSettings(scope: CoroutineScope, file: Path) {
    val title = TitleId("sample.1")
    val input = MutableStateFlow(ComfortSnapshot())
    val port = ComfortPort(scope, input)
    val first = SettingsV2(file)
    first.set(Captions, Follow.Off)
    first.set(Captions, Follow.System, title)
    first.set(HighContrast, Follow.Off)
    first.set(TwoPress, Follow.Off)
    val store = SettingsV2(file)
    fun collect(preference: Preference, id: TitleId? = null): List<Boolean> {
        val seen = mutableListOf<Boolean>()
        port.observe(store, preference, id).onEach { seen.add(it) }.launchIn(scope)
        return seen
    }
    val local = collect(Captions, title)
    val global = collect(Captions, TitleId("sample.2"))
    val contrast = collect(HighContrast)
    val presses = collect(TwoPress)
    input.value = raised
    check(local.last() && !global.last() && contrast.last() && presses.last())
    store.set(Captions, Follow.Off, title)
    store.set(Captions, Follow.On)
    check(!local.last() && global.last())
    store.set(Captions, Follow.System, title)
    input.value = raised.copy(contrast = 0f)
    check(!contrast.last() && presses.last())
    input.value = ComfortSnapshot()
    check(local == listOf(false, true, false, true, false))
    check(global == listOf(false, true))
    check(contrast == listOf(false, true, false) && presses == contrast)
    scope.cancel()
    input.value = raised
    store.set(Captions, Follow.On, title)
    check(local.size == 5 && !local.last() && !presses.last())
}

fun main() {
    val dir = Files.createTempDirectory("synthetic-comfort-")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        resolution()
        livePhone(scope)
        liveSettings(scope, dir.resolve("prefs"))
        println("P41.03 synthetic only | 3 scenarios passed | 5 preferences x 3 phone states x 3 choices")
        println("4 live observers | title isolation, invalid readings, timeout floors and cancellation passed")
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}
