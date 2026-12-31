package verification

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import studio.app.RehearsalScan

class RehearsalArtifactTest {
    private val work = File(System.getProperty("rehearsal.work"))
    private val manifest = work.resolve("merged.xml")
    private val mapping = work.resolve("mapping.txt")
    private val apk = work.resolve("fixture.apk")

    private fun fixture(
        element: String = "",
        source: String = "studio.app.Main",
        secondary: String = "Lstudio/developer/Main;",
    ) {
        manifest.writeText("""<manifest xmlns:a="http://schemas.android.com/apk/res/android">$element</manifest>""")
        mapping.writeText("$source -> a.b:\n")
        ZipOutputStream(apk.outputStream()).use { zip ->
            for (entry in listOf("AndroidManifest.xml", "classes.dex", "classes2.dex")) {
                zip.putNextEntry(ZipEntry(entry))
                zip.write((if (entry == "classes2.dex") secondary else "Lstudio/app/Main;").encodeToByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test fun checkIdentityAndSourceSelectionInPatchedInputs() {
        val gradle = work.resolve("app/build.gradle.kts").readText()
        val rehearsal = gradle.substringAfter("buildTypes.create(\"rehearsal\") {").substringBefore("\n    }")
        val suffix = rehearsal.substringAfter("applicationIdSuffix = \"").substringBefore('"')
        assertEquals(".rehearsal", suffix)
        assertTrue("Studio Rehearsal" in rehearsal)
        assertTrue("applicationId = publicId.get()" in gradle)
        assertTrue("buildTypes.create(\"rehearsal\")" in work.resolve("ui/hub/build.gradle.kts").readText())
        val overlay = work.resolve("app/src/rehearsal/AndroidManifest.xml").readText()
        assertTrue("android:allowBackup=\"false\"" in overlay && "ic_menu_edit" in overlay)
        assertTrue("uses-permission tools:node=\"removeAll\"" in overlay)
        val audit = work.resolve("app/src/test/kotlin/studio/app/ReleaseAuditTest.kt")
        assertTrue("RehearsalScan.inspect(manifest, mapping, apk)" in audit.readText())
    }

    @Test fun refuseSurvivingObfuscatedClassAndSecondaryDexOrJumpLiteral() {
        fixture()
        RehearsalScan.inspect(manifest, mapping, apk)
        fixture(source = "studio.ui.hub.dev.RehearsalBuild")
        assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, mapping, apk) }
        for (marker in listOf("Lstudio/app/dev/JumpLink;", "Lé/dev/M;", "Ldev/Debug;", "Studio://title/")) {
            fixture(secondary = marker)
            assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, null, apk) }
        }
    }

    private val jumpTypes = listOf(
        "JumpSelection", "Jump", "LocalSlot\$Rehearsal", "LocalSlot", "Effect", "Past", "Step", "Jump\$Changed",
    )

    @Test fun refuseSurvivingJumpTypesByOriginalName() {
        for (name in jumpTypes) {
            fixture(source = "studio.script.cli.$name")
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, mapping, apk) }
        }
    }

    @Test fun refuseJumpDescriptorsEvenInUnshrunkSecondaryDex() {
        for (name in jumpTypes.reversed()) {
            fixture(secondary = "Lstudio/app/Main;Lstudio/script/cli/$name;")
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, null, apk) }
        }
    }

    @Test fun permitOtherCliTypesAndSimilarNamesInOtherPackages() {
        for (name in listOf(
            "studio.script.cli.JumpTable", "studio.script.cli.JumpSelectionState", "studio.script.cli.Stepper",
            "studio.script.cli.PlayDraft\$Revision", "studio.script.other.Jump", "studio.app.Effect",
        )) {
            fixture(source = name, secondary = "L${name.replace('.', '/')};")
            RehearsalScan.inspect(manifest, mapping, apk)
        }
    }

    @Test fun refuseMergedJumpFilterAndToolPermission() {
        for (entry in listOf(
            """<data a:scheme="stud&#105;o" a:host="title"/>""",
            """<uses-permission a:name="studio.app.dev.TEST"/>""",
            """<activity a:name="studio.app.dev.JumpLink"/>""",
            """<activity a:name="studio.script.cli.JumpSelection"/>""",
        )) {
            fixture(element = entry)
            assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, mapping, apk) }
        }
    }
}
