package studio.ui.phone.motion

import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.Follow
import studio.platform.settings.ReduceMotion
import studio.platform.settings.SettingsV2
import studio.ui.phone.motion.StillMode.Cut
import studio.ui.phone.motion.StillMode.OpacityFade
import studio.ui.phone.motion.StillMode.Original
import studio.ui.phone.motion.StillMode.Rest
import studio.ui.phone.motion.StillMode.Token

fun main() {
    val dir = Files.createTempDirectory("live-motion")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val path = dir.resolve("prefs")
        val session = LiveMotion(scope)
        val input = MutableStateFlow(ComfortSnapshot())
        val phone = ComfortPort(scope, input)
        val replacement = MutableStateFlow(ComfortSnapshot())
        val newPhone = ComfortPort(scope, replacement)
        for (detached in listOf(false, true)) for (source in listOf("app", "system", "override")) {
            input.value = ComfortSnapshot()
            val saved = SettingsV2(path)
            saved.set(ReduceMotion, if (source == "override") Follow.Off else Follow.System)
            val first = session.mount(saved, phone)
            val queued = Token.entries.associateWith { checkNotNull(first.start(it, 300)) }
            check(queued.values.all { first.sample(it) is Original })
            if (detached) first.detach()
            // Both edges arrive with no intervening frame or poll.
            if (source == "app") {
                saved.set(ReduceMotion, Follow.On)
                saved.set(ReduceMotion, Follow.System)
            } else {
                input.value = ComfortSnapshot(animationsOff = true)
                input.value = ComfortSnapshot(animationsOff = false)
            }
            val before = Files.readAllBytes(path)
            val reopened = SettingsV2(path)
            val next = session.mount(reopened, newPhone)
            first.detach()
            check(first.start(Token.Tilt, null) == null)
            for ((token, request) in queued) {
                check(first.sample(request) == null)
                val expected = if (source == "override") Original(token, 300) else StillMode.resolve(token, 0, true)
                check(next.sample(request) == expected) { "$source detached=$detached token=$token" }
            }
            val tilt = checkNotNull(next.start(Token.Tilt, null))
            input.value = ComfortSnapshot(animationsOff = true)
            check(next.sample(tilt) == Original(Token.Tilt, null))
            check(before.contentEquals(Files.readAllBytes(path)))
            reopened.set(ReduceMotion, Follow.On)
            val banner = checkNotNull(next.start(Token.BannerIn, 500))
            check(next.sample(tilt) == Cut(Rest.Off))
            check(next.sample(banner) == OpacityFade(100))
            reopened.set(ReduceMotion, Follow.Off)
            val last = session.mount(SettingsV2(path), newPhone)
            check(last.sample(banner) == OpacityFade(100) && last.sample(tilt) == Cut(Rest.Off))
            check(last.sample(checkNotNull(last.start(Token.Tilt, null))) is Original)
            last.detach()
        }
        println("LiveMotion: 6 paused/detached cases, 120 queued requests, 6 retained fades, 6 stale phone updates")
    } finally {
        scope.cancel()
        dir.toFile().deleteRecursively()
    }
}
