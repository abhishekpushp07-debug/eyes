import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WakeLockPolicyTest {
    private val files = mutableMapOf(
        "platform/src/main/Flags.kt" to "window.addFlags(FLAG_KEEP_SCREEN_ON) // WakeLock",
        "app/src/test/Fixture.kts" to "/* outer /* newWakeLock */ */ val text = \"WakeLock\"",
        "media/video/src/debug/Lease.java" to "lease.acquire(clip, start); /* newWakeLock */",
    )

    private fun check() = wakeLockErrors(files.keys, files::getValue)

    @Test
    fun cleanModulesPassAndTheScratchAcquisitionFailsWithPosition() {
        assertTrue(check().isEmpty())
        files["platform/src/main/Flags.kt"] += "\npm.newWakeLock(mode, tag).acquire()"
        assertEquals(
            "platform/src/main/Flags.kt:2: forbidden newWakeLock. Use the foreground window flag.",
            check().single(),
        )
        assertTrue(wakeLockErrors(emptySet()) { error("unexpected read") }.isNotEmpty())
    }

    @Test
    fun catchesInterpolationImportAliasBackticksAndMethodReferences() {
        val snippets = listOf(
            "val diagnostic = \"\${pm.newWakeLock(mode, tag).acquire()}\"",
            "import android.os.PowerManager.WakeLock as Hold",
            "pm.`newWakeLock`(mode, tag)",
            "val make = pm::newWakeLock",
            "player.setWakeMode(context, mode)",
        )
        for (snippet in snippets) {
            files["app/src/test/Fixture.kts"] = snippet
            assertTrue(check().single().startsWith("app/src/test/Fixture.kts:1:"))
        }
    }

    @Test
    fun javaCommentsCloseAtFirstTerminatorAndEscapesAreDecoded() {
        files["media/video/src/debug/Lease.java"] =
            "/* /* */ pm.newWake\\u004cock(mode, tag).acquire(); // WakeLock"
        assertTrue(check().single().startsWith("media/video/src/debug/Lease.java:1: forbidden newWakeLock"))
    }
}
