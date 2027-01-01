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
    private val bundle = work.resolve("fixture.aab")
    private val app = mapOf("AndroidManifest.xml" to "<manifest/>", "classes.dex" to "Lstudio/app/Main;")
    private val base = mapOf(
        "base/manifest/AndroidManifest.xml" to "<manifest/>",
        "base/dex/classes.dex" to "Lstudio/app/Main;",
    )

    private fun archive(file: File, entries: Map<String, String>) {
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((path, text) in entries) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.encodeToByteArray())
                zip.closeEntry()
            }
        }
    }

    private fun fixture(
        element: String = "",
        source: String = "studio.app.Main",
        secondary: String = "Lstudio/developer/Main;",
        pkg: String = "studio.app",
    ) {
        val namespace = "http://schemas.android.com/apk/res/android"
        manifest.writeText("""<manifest package="$pkg" xmlns:a="$namespace">$element</manifest>""")
        mapping.writeText("$source -> a.b:\n")
        archive(apk, app + ("classes2.dex" to secondary))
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
        val audit = work.resolve("app/src/test/kotlin/studio/app/ReleaseAuditTest.kt").readText()
        val checks = audit.substringAfter("val payload = packaged(apk)").substringBefore("check(identity ==")
        assertTrue("RehearsalScan.inspect(manifest, mapping, apk)" in checks)
        assertTrue("RehearsalScan.inspectBundle(bundle)" in checks)
    }

    @Test fun hubImportsOnlyTheStripFromDebug() =
        checkImport("ui/hub", "RehearsalStrip", "src/debug/kotlin/studio/ui/hub/dev")

    @Test fun appImportsOnlyTheLinkFromDev() =
        checkImport("app", "JumpLink", "src/dev/kotlin/studio/app/dev")

    private fun checkImport(module: String, name: String, path: String) {
        val script = work.resolve("$module/build.gradle.kts").readText()
        val task = "stage$name"
        val source = """sourceSets.getByName("rehearsal").kotlin.directories.add"""
        val imports = script.lineSequence().map { it.trim() }.filter { it.startsWith(source) }
        assertEquals(listOf("$source(rehearsalSources.get().asFile.path)"), imports.toList(), module)
        assertTrue("""val rehearsalSources = layout.buildDirectory.dir("generated/rehearsal/$name")""" in script)
        val stage = script.substringAfter("""tasks.register("$task") {""").substringBefore("\n}")
        assertTrue("""val input = layout.projectDirectory.file("$path/$name.kt").asFile""" in stage)
        assertTrue("val projectRoot = layout.projectDirectory.asFile" in stage)
        assertTrue("val buildRoot = layout.buildDirectory.get().asFile" in stage)
        assertTrue("val output = rehearsalSources.get().asFile" in stage)
        val inputs = stage.lines().map { it.trim() }.filter { it.startsWith("inputs.") }
        assertEquals(listOf("inputs.files(input)"), inputs)
        val outputs = stage.lines().map { it.trim() }.filter { it.startsWith("outputs.") }
        assertEquals(listOf("outputs.dir(output)", "outputs.upToDateWhen { false }"), outputs)
        assertTrue("doLast {" in stage)
        val trigger = """name == "preRehearsalBuild" || name == "compileRehearsalKotlin""""
        assertTrue("if ($trigger) dependsOn($task)" in script)
    }

    @Test fun refuseBundleOnlyMarkersInBaseAndAdditionalModules() {
        fixture()
        RehearsalScan.inspect(manifest, mapping, apk)
        val clean = base + mapOf(
            "base/dex/classes2.dex" to "Lstudio/device/Main;",
            "feature/dex/classes.dex" to "Lfeature/Main;",
            "feature/dex/classes2.dex" to "Lfeature/Other;",
        )
        archive(bundle, clean)
        RehearsalScan.inspectBundle(bundle)
        for (path in clean.keys.filter { it.endsWith(".dex") }) {
            for (marker in listOf("Lfeature/dev/Panel;", "Lstudio/script/cli/Jump;", "studio://title/jump")) {
                archive(bundle, clean + (path to marker))
                assertFailsWith<IllegalStateException>("$path $marker") { RehearsalScan.inspectBundle(bundle) }
            }
        }
    }

    @Test fun requirePrimaryDexAndManifestInEachArchive() {
        fixture()
        for (path in base.keys) {
            val entries = base + ("feature/dex/classes.dex" to "Lfeature/Main;")
            for (bad in listOf(entries - path, entries + (path to ""))) {
                archive(bundle, bad)
                assertFailsWith<IllegalStateException>(path) { RehearsalScan.inspectBundle(bundle) }
            }
        }
        for (path in app.keys) {
            val entries = app + ("classes2.dex" to "Lstudio/app/Other;")
            for (bad in listOf(entries - path, entries + (path to ""))) {
                archive(apk, bad)
                assertFailsWith<IllegalStateException>(path) { RehearsalScan.inspect(manifest, mapping, apk) }
            }
        }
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

    private fun emitted(folder: String) = work.resolve(folder).run {
        walkTopDown().filter { it.extension == "class" }.map {
            it.relativeTo(this).invariantSeparatorsPath.removeSuffix(".class").replace('/', '.')
        }.sorted().toList()
    }

    private val jumpTypes = emitted("jump")

    @Test fun refuseEveryEmittedStripLinkAndPolicyClass() {
        val types = emitted("hub")
        assertTrue("studio.ui.hub.dev.RehearsalStrip" in types)
        assertTrue("studio.app.dev.JumpLink" in types)
        assertTrue("studio.ui.hub.dev.RehearsalBuild" in types)
        for (name in types) {
            fixture(source = name)
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, mapping, apk) }
            fixture("""<service a:name="$name"/>""")
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, null, apk) }
            val marker = "L${name.replace('.', '/')};"
            fixture(secondary = marker)
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, null, apk) }
            archive(bundle, base + ("feature/dex/classes.dex" to marker))
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspectBundle(bundle) }
        }
    }

    @Test fun refuseQualifiedOwnersAfterInliningIntoOrdinaryClasses() {
        fixture()
        val clean = mapping.readText() +
            "    # studio.app.dev.JumpLink.open() -> a\n" +
            "    1:1:void studio.script.cli.JumpTable.retire():2:2 -> a\n" +
            "    1:1:void studio.ui.hub.device.RehearsalStrip.hide():3 -> a\n" +
            "    1:1:void ordinary():1:1 -> a\n"
        mapping.writeText(clean)
        RehearsalScan.inspect(manifest, mapping, apk)
        val missed = mutableListOf<String>()
        for ((owner, method) in listOf(
            "studio.app.dev.JumpLink" to "open",
            "studio.ui.hub.dev.RehearsalStrip" to "hurry",
            "studio.script.cli.JumpSelection" to "retire",
        )) {
            val member = Class.forName(owner).declaredMethods.single { it.name == method }
            val args = member.parameterTypes.joinToString(",") { it.typeName }
            mapping.writeText(clean + "    2:2:${member.returnType.typeName} $owner.$method($args):4 -> b\n" +
                "    2:2:void ordinary():5:5 -> b\n")
            try {
                RehearsalScan.inspect(manifest, mapping, apk)
                missed += owner
            } catch (_: IllegalStateException) {
                // This qualified owner must be excluded even without a surviving class header.
            }
        }
        assertTrue(missed.isEmpty(), "Accepted rehearsal owners $missed")
    }

    @Test fun exclusionsMatchExactlyWhatJumpEmits() {
        assertTrue(jumpTypes.isNotEmpty())
        assertEquals(jumpTypes.map { it.substringBefore('$') }.toSet(), RehearsalScan.jumpClasses)
    }

    @Test fun refuseSurvivingJumpTypesByOriginalName() {
        for (name in jumpTypes) {
            fixture(source = name)
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, mapping, apk) }
        }
    }

    @Test fun refuseJumpDescriptorsEvenInUnshrunkSecondaryDex() {
        for (name in jumpTypes.reversed()) {
            fixture(secondary = "Lstudio/app/Main;L${name.replace('.', '/')};")
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, null, apk) }
        }
    }

    @Test fun resolveRelativeComponentNamesAgainstTheManifestPackage() {
        for (name in jumpTypes) {
            val simple = name.substringAfterLast('.')
            for (value in listOf(name, ".$simple", simple)) {
                fixture("""<activity a:name="$value"/>""", pkg = name.substringBeforeLast('.'))
                assertFailsWith<IllegalStateException>(value) { RehearsalScan.inspect(manifest, null, apk) }
            }
        }
        fixture("""<activity-alias a:targetActivity=".cli.Jump"/>""", pkg = "studio.script")
        assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, null, apk) }
        for (field in listOf("appComponentFactory", "backupAgent", "manageSpaceActivity", "zygotePreloadName")) {
            fixture("""<application a:$field=".JumpSelection"/>""", pkg = "studio.script.cli")
            assertFailsWith<IllegalStateException>(field) { RehearsalScan.inspect(manifest, null, apk) }
        }
        fixture("""<service a:name="Worker"/>""", pkg = "studio.app.dev")
        assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, null, apk) }
    }

    @Test fun leaveOtherPackagesAndNonClassNamesAlone() {
        fixture("""<activity a:name=".Jump"/><service a:name="Step"/>""")
        RehearsalScan.inspect(manifest, null, apk)
        fixture("""<meta-data a:name="Jump"/><activity a:name="studio.other.Jump"/>""", pkg = "studio.script.cli")
        RehearsalScan.inspect(manifest, null, apk)
    }

    @Test fun distinguishClassNamesFromToolPackages() {
        val fields = listOf(
            "activity" to "name", "activity-alias" to "targetActivity", "activity" to "parentActivityName",
            "application" to "backupAgent", "application" to "appComponentFactory",
            "application" to "manageSpaceActivity", "application" to "zygotePreloadName",
        )
        for ((tag, field) in fields) {
            for (name in listOf("RehearsalBuild", ".RehearsalStrip\$Frame", "studio.rehearsals.RehearsalBuild")) {
                fixture("""<$tag a:$field="$name"/>""", pkg = "studio.ui.hub.device")
                RehearsalScan.inspect(manifest, null, apk)
            }
            for (name in listOf(".dev.RehearsalStrip", ".rehearsal.Tool", "rehearsal.Tool", "studio.Rehearsal.Tool")) {
                fixture("""<$tag a:$field="$name"/>""")
                assertFailsWith<IllegalStateException>("$field=$name") { RehearsalScan.inspect(manifest, null, apk) }
            }
        }
    }

    @Test fun refuseRehearsalIdentityEvenWithoutAComponent() {
        for (pkg in listOf("studio.app.rehearsal", "studio.app.ReHeArSaL", "studio.rehearsal.extra")) {
            fixture(pkg = pkg)
            assertFailsWith<IllegalStateException>(pkg) { RehearsalScan.inspect(manifest, null, apk) }
        }
        fixture(pkg = "studio.rehearsals")
        RehearsalScan.inspect(manifest, null, apk)
    }

    @Test fun detectRehearsalPackageInMappingsAndUnshrunkCode() {
        for (name in listOf("studio.rehearsal.Host", "rehearsal.Panel\$Nested", "ReHEArSaL.Box")) {
            fixture(source = name)
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, mapping, apk) }
            fixture(secondary = "Lstudio/Lrehearsal/Host;[L${name.replace('.', '/')};")
            assertFailsWith<IllegalStateException>(name) { RehearsalScan.inspect(manifest, null, apk) }
        }
        for (name in listOf("studio.rehearsals.RehearsalBuild", "Lrehearsal.Host", "notes.XLRehearsal.Host")) {
            fixture(source = name, secondary = "L${name.replace('.', '/')};")
            RehearsalScan.inspect(manifest, mapping, apk)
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
            """<data a:scheme="https" a:host="studio.rehearsal"/>""",
            """<meta-data a:value="STUDIO://title/jump"/>""",
            """<uses-permission a:name="studio.app.dev.TEST"/>""",
            """<uses-permission-sdk-23 a:name="studio.app.rehearsal.JUMP"/>""",
            """<permission a:name="studio.app.REHEARSAL"/>""",
            """<service a:permission="studio.app.RehearsalAccess"/>""",
            """<activity a:name="studio.app.dev.JumpLink"/>""",
            """<activity a:name="studio.script.cli.JumpSelection"/>""",
        )) {
            fixture(element = entry)
            assertFailsWith<IllegalStateException> { RehearsalScan.inspect(manifest, mapping, apk) }
        }
    }
}
