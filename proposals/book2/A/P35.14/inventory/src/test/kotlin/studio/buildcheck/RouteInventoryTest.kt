package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val FIRST = "studio/buildcheck/RouteBuild"
private const val SECOND = "studio/buildcheck/RouteInput"
private const val BASE = "studio.buildcheck.RouteBuild -> a.b:\n"
private const val EXTRA = "studio.buildcheck.RouteInput -> c.d:\n"
private const val FULL = BASE + EXTRA + "org.junit.Test -> e.f:\n"

// Minimal declaration index, one definition per synthetic DEX.
private fun definition(name: String): ByteArray {
    val descriptor = "L$name;".toByteArray()
    val bytes = ByteBuffer.allocate(154 + descriptor.size).order(ByteOrder.LITTLE_ENDIAN)
    bytes.put("dex\n039\u0000".toByteArray())
    bytes.position(32)
    bytes.putInt(bytes.capacity()).putInt(112).putInt(0x12345678)
    bytes.position(56)
    bytes.putInt(1).putInt(112).putInt(1).putInt(116)
    bytes.position(96)
    bytes.putInt(1).putInt(120).putInt(bytes.capacity() - 152).putInt(152).putInt(152)
    bytes.position(152)
    bytes.put(descriptor.size.toByte()).put(descriptor).put(0)
    return bytes.array()
}

class RouteInventoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val build = RouteBuild("run42", "release", "shrink1")
    private lateinit var roots: List<RouteInput>
    private lateinit var observed: List<Path>
    private lateinit var mapping: RouteFile
    private lateinit var apk: RouteFile
    private lateinit var bundle: RouteFile

    private fun receipt(path: Path): RouteFile {
        val hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))
        return RouteFile(build, path, HexFormat.of().formatHex(hash))
    }

    private fun archive(name: String, vararg entries: Pair<String, ByteArray>): RouteFile {
        val path = folder.newFile(name).toPath()
        ZipOutputStream(Files.newOutputStream(path)).use { zip ->
            for ((entry, bytes) in entries) {
                zip.putNextEntry(ZipEntry(entry))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return receipt(path)
    }

    private fun compiled(name: String): Pair<String, ByteArray> =
        "$name.class" to checkNotNull(javaClass.getResourceAsStream("/$name.class")).use { it.readBytes() }

    private fun map(text: String) = receipt(Files.writeString(folder.newFile().toPath(), text))

    @Before fun setup() {
        roots = listOf(
            RouteInput("app/classes", archive("classes.jar", compiled(FIRST))),
            RouteInput("library.aar!/classes.jar", archive("library.jar", compiled(SECOND), compiled("org/junit/Test"))),
        )
        observed = roots.map { it.jar.path }.reversed()
        mapping = map(FULL)
        apk = archive("app.apk", "AndroidManifest.xml" to byteArrayOf(1),
            "classes.dex" to definition("a/b"), "classes2.dex" to definition("c/d"))
        bundle = archive("app.aab", "base/manifest/AndroidManifest.xml" to byteArrayOf(1),
            "base/dex/classes.dex" to definition("a/b"), "extra/dex/classes.dex" to definition("e/f"))
    }

    private fun audit() = auditReleaseRoutes(build, roots, observed, mapping, apk, bundle)

    private fun rejects(message: String? = null, check: () -> Unit = { audit() }) {
        val failure = assertThrows(IllegalArgumentException::class.java) { check() }
        if (message != null) assertEquals(message, failure.message)
    }

    @Test fun completeInventoryAndMappingCoverBothPackagesInAnyRootOrder() {
        assertEquals(7, audit())
    }

    @Test fun repeatedDiagnosticJarAndPhysicalAliasAreRejected() {
        val jar = observed.first()
        val alias = jar.resolveSibling("alias.jar")
        Files.createLink(alias, jar)
        for (other in listOf(jar, alias)) {
            rejects("Repeated archive") { auditRouteClasses(listOf(jar, other)) }
        }
    }

    @Test fun producerAndR8MustAgreeOnEveryRootExactlyOnce() {
        val first = observed.first()
        val extra = archive("extra.jar", compiled("studio/buildcheck/RouteFile")).path
        for (bad in listOf(emptyList(), listOf(first), listOf(first, first), observed + listOf(extra),
            listOf(first, extra))) {
            rejects { auditReleaseRoutes(build, roots, bad, mapping, apk, bundle) }
        }
        rejects { auditReleaseRoutes(build, emptyList(), emptyList(), mapping, apk, bundle) }
        roots = roots + roots.first()
        rejects()
    }

    @Test fun repeatedMissingOrAmbiguousProducerOriginsFail() {
        val original = roots.first()
        for (bad in listOf("", roots.last().origin, "app/./classes", "app//classes", "../classes")) {
            roots = listOf(original.copy(origin = bad), roots.last())
            rejects()
        }
    }

    @Test fun aByteForByteCopyCannotFillAnotherSlot() {
        val copy = Files.copy(observed.first(), folder.root.toPath().resolve("copy.jar"))
        roots = listOf(roots.first().copy(jar = receipt(copy)), roots.last())
        observed = roots.map { it.jar.path }
        rejects("Repeated artifact content")
    }

    @Test fun oneMappingOverlapCannotClearSecondaryDexOrAnExtraModule() {
        for (short in listOf(BASE, BASE + EXTRA, FULL.replace(EXTRA, ""))) {
            mapping = map(short)
            rejects("Unmapped DEX definition")
        }
    }

    @Test fun claimedOriginMustExistEvenWhenBothListsShareAnOmission() {
        roots = roots.take(1)
        observed = roots.map { it.jar.path }
        rejects("Mapping origin missing from program inputs")
    }

    @Test fun repeatedMappingOriginAndExplicitDeveloperOwnersFail() {
        mapping = map(FULL + "studio.buildcheck.RouteInput -> x.y:\n")
        rejects("Repeated mapping origin")
        mapping = map(FULL.replace("org.junit.Test", "studio.script.cli.SaveRoute"))
        rejects("P35.14 developer class in release: studio/script/cli/SaveRoute")
    }

    @Test fun badProgramInputStillStopsTheFullScanEvenWithMatchingReceipts() {
        val bad = archive("bad.jar", compiled("studio/engine/query/RouteReport"))
        roots = roots + RouteInput("extra", bad)
        observed = observed + listOf(bad.path)
        rejects("P35.14 developer class in release: studio/engine/query/RouteReport")
    }

    @Test fun unexpandedNestedBytecodeDoesNotDisappear() {
        val nested = archive("nested.jar", compiled(FIRST), "inner.JAR" to Files.readAllBytes(observed.first()))
        roots = listOf(roots.first().copy(jar = nested), roots.last())
        observed = roots.map { it.jar.path }
        rejects("Flatten nested archives before inspection")
    }

    @Test fun everyReceiptMustBelongToTheExpectedBuildVariantAndR8Invocation() {
        for (other in listOf(build.copy(id = "run43"), build.copy(variant = "debug"),
            build.copy(r8Invocation = "shrink2"))) {
            val different = roots.first().copy(jar = roots.first().jar.copy(build = other))
            rejects { auditReleaseRoutes(build, listOf(different, roots.last()), observed, mapping, apk, bundle) }
            rejects { auditReleaseRoutes(build, roots, observed, mapping.copy(build = other), apk, bundle) }
            rejects { auditReleaseRoutes(build, roots, observed, mapping, apk.copy(build = other), bundle) }
            rejects { auditReleaseRoutes(build, roots, observed, mapping, apk, bundle.copy(build = other)) }
            rejects { auditReleaseRoutes(other, roots, observed, mapping, apk, bundle) }
        }
    }

    @Test fun consistentButEmptyOrNonreleaseIdentityDoesNotCount() {
        for (other in listOf(build.copy(id = ""), build.copy(variant = "debug"), build.copy(r8Invocation = " "))) {
            val same = roots.map { it.copy(jar = it.jar.copy(build = other)) }
            rejects { auditReleaseRoutes(other, same, observed, mapping.copy(build = other),
                apk.copy(build = other), bundle.copy(build = other)) }
        }
    }

    @Test fun wrongArtifactRolesOrMissingFileFail() {
        rejects { auditReleaseRoutes(build, roots, observed, mapping, bundle, apk) }
        Files.delete(bundle.path)
        rejects("Missing release file")
    }

    @Test fun staleReceiptsFailBeforeInspectionForEveryRole() {
        for (file in roots.map { it.jar } + listOf(mapping, apk, bundle)) {
            val bytes = Files.readAllBytes(file.path)
            Files.write(file.path, bytes + 1.toByte())
            rejects("Release file hash mismatch")
            Files.write(file.path, bytes)
        }
    }

    @Test fun postScanDriftCannotReturnACount() {
        val files = roots.map { it.jar } + listOf(mapping, apk, bundle)
        for (file in files) {
            val bytes = Files.readAllBytes(file.path)
            rejects("Release file hash mismatch") {
                withStableRouteFiles(files) {
                    Files.write(file.path, bytes + 1.toByte())
                    6
                }
            }
            Files.write(file.path, bytes)
        }
    }
}
