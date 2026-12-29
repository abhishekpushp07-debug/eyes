package studio.render.scene3d

import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.render.scene3d.filament.Probe
import studio.render.scene3d.host.Scene3dPolicy
import studio.render.scene3d.host.Scene3dPolicy.Failures

class Scene3dPolicyTest {
    @get:Rule val folder = TemporaryFolder()

    private val capable = Probe(0x30000, floor = false, titleAllowsFloor = false, allowed = true)
    private val version = Int.MAX_VALUE + 7L

    private fun open(
        app: Long = version,
        saved: Failures? = null,
        probe: Probe = capable,
        disabled: Boolean = false,
        lite: Boolean = false,
        lighter: Boolean = false,
        off: Boolean = false,
        native: Boolean = false,
        viewer: Boolean = false,
    ) = Scene3dPolicy(
        app, saved, probe, processDisabled = disabled, liteTier = lite, lighterMode = lighter,
        offForModel = off, lastExitNativeCrash = native, viewerOpenAtLastExit = viewer,
    )

    @Test fun sixIndependentVetoes() {
        check(open().liveAllowed)
        val blocked = listOf(
            open(lite = true),
            open(lighter = true),
            open(probe = capable.copy(glesVersion = 0x2ffff)),
            open(off = true),
            open(saved = Failures(version, twice = true)),
            open(native = true, viewer = true),
        )
        for (opening in blocked) {
            check(!opening.liveAllowed)
            check(opening.onStartFailure() == opening.history)
        }
    }

    @Test fun onlyNativeCrashWithViewerInThatExit() {
        check(open(native = true).liveAllowed)
        check(open(viewer = true).liveAllowed)
        check(!open(native = true, viewer = true).liveAllowed)
    }

    @Test fun floorOverrideCannotLiftLiteOrGovernorRestrictions() {
        val floor = capable.copy(floor = true)
        check(!open(probe = floor).liveAllowed)
        val override = floor.copy(titleAllowsFloor = true)
        check(open(probe = override).liveAllowed)
        check(!open(probe = override, lite = true).liveAllowed)
        check(!open(probe = override, lighter = true).liveAllowed)
        check(!open(probe = override.copy(allowed = false)).liveAllowed)
    }

    @Test fun processBanPrecedesSecondStrike() {
        val once = open().onStartFailure()
        val blocked = open(saved = once, disabled = true)
        check(!blocked.liveAllowed && blocked.onStartFailure() == once)
        check(open(saved = once).liveAllowed)
    }

    @Test fun oneOpeningCanOnlyProposeOneStrike() {
        val first = open()
        val once = first.onStartFailure()
        check(once == Failures(version, twice = false))
        check(first.onStartFailure() == once)
        check(first.liveAllowed && first.history == null)
    }

    @Test fun modeAndConfigChangesOnlyAffectNewOpenings() {
        val current = open()
        val next = open(lighter = true, off = true)
        check(current.liveAllowed && !next.liveAllowed)
        check(open().liveAllowed && !next.liveAllowed)
    }

    @Test fun successfulOpenKeepsEarlierStrike() {
        val once = open().onStartFailure()
        val success = open(saved = once)
        check(success.liveAllowed && success.history == once)
        check(open(saved = success.history).onStartFailure() == Failures(version, twice = true))
    }

    @Test fun twoStartsSurviveReloadAndClearOnlyForNewVersion() {
        val file = folder.newFile()
        save(file, open().onStartFailure())
        val second = open(saved = read(file))
        check(second.liveAllowed && second.history == Failures(version, twice = false))
        save(file, second.onStartFailure())
        repeat(3) {
            val locked = open(saved = read(file))
            check(!locked.liveAllowed && locked.history == Failures(version, twice = true))
            save(file, locked.history)
        }
        val updated = open(app = version + 1, saved = read(file))
        check(updated.liveAllowed && updated.history == null)
        check(updated.onStartFailure() == Failures(version + 1, twice = false))
        check(!open(app = version + 1, saved = read(file), off = true).liveAllowed)
    }

    private fun save(file: File, value: Failures?) {
        java.io.DataOutputStream(file.outputStream()).use {
            it.writeLong(requireNotNull(value).versionCode)
            it.writeBoolean(value.twice)
        }
    }

    private fun read(file: File) = java.io.DataInputStream(file.inputStream()).use {
        Failures(it.readLong(), it.readBoolean())
    }
}
