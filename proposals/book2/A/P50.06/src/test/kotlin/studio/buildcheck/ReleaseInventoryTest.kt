package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInventoryTest {
    private val ledger = setOf("sample.permission.READ")
    private val allowed = setOf("sample.Start")
    private val base = Archive(
        Part(Delivery.MODULE, "base"),
        listOf(Entry("classes.dex", 2500, listOf("sample.device.View", "sample.contest.Quiz"))),
        Manifest(ledger.toList(), listOf(Component("sample.Start", true), Component("sample.Hidden", false)))
    )
    private val feature = Archive(
        Part(Delivery.MODULE, "player"),
        listOf(Entry("res/values-en/strings.xml", 0), Entry("res/drawable/device.webp", 12)),
        Manifest(emptyList(), emptyList())
    )
    private val pack = Archive(
        Part(Delivery.ON_DEMAND, "audio_02"),
        listOf(Entry("assets/latest/part1.ogg", 3_000_000_000L), Entry("assets/part2.ogg", 45)),
        Manifest(emptyList(), emptyList())
    )
    private val plan = setOf(base.part, feature.part, pack.part)

    private fun report(vararg archives: Archive) = releaseContents(plan, archives.toList(), ledger, allowed)

    private fun rejects(reason: String, vararg archives: Archive) {
        val failure = assertThrows(IllegalArgumentException::class.java) { report(*archives) }
        assertTrue(failure.message, failure.message.orEmpty().contains(reason))
    }

    @Test fun deterministicInventoryWithLongByteCounts() {
        val expected = """
            | Delivery | Name | Files | Uncompressed bytes |
            | --- | --- | ---: | ---: |
            | Module | `base` | 1 | 2500 |
            | Module | `player` | 2 | 12 |
            | On-demand pack | `audio_02` | 2 | 3000000045 |
        """.trimIndent() + "\n"
        assertEquals(expected, report(pack, base, feature))
        assertEquals(expected, report(feature, base, pack.copy(entries = pack.entries.reversed())))
    }

    @Test fun reportsDeveloperClassOnReleaseClasspathByName() {
        for (pkg in listOf("dev", "debug", "fake", "test", "androidTest", "testFixtures")) {
            val path = "classes/sample/$pkg/Probe.class"
            rejects(path, base.copy(entries = base.entries + Entry(path, 8)), feature, pack)
        }
    }

    @Test fun checksIndividualNamesInsideDex() {
        for (type in listOf("sample.dev.Probe", "debug.Helper", "sample.fake.Pixel", "sample.Inspector")) {
            val dex = base.entries.single().copy(classes = listOf("sample.App", type))
            rejects(type, base.copy(entries = listOf(dex)), feature, pack)
        }
        rejects("class index", base.copy(entries = listOf(Entry("classes.dex", 99))), feature, pack)
    }

    @Test fun checksResourceNamesInBothModulesAndPacks() {
        for (path in listOf(
            "res/raw/demo_title.bin", "assets/demo/file", "assets/fixtures/file", "assets/fixture.bin",
            "assets/stress/one", "assets/demonstration/story", "res/raw/test_data.bin", "res/raw/rehearsal_strip.xml",
            "res/layout/inspector.xml", "assets/jump-link.xml", "res/values-en-rXA/strings.xml", "assets/ar-XB/one",
            "res/values-b+en+XA/strings.xml", "res/values-b+ar+XB/strings.xml",
            "assets/source.map", "assets/part.smap", "art/part.sidecar", "notes/brief.md", "notes/owed-list.txt",
            "notes/storyboards/one", "notes/reports/log"
        )) {
            val entry = Entry(path, 2)
            rejects(path, base, feature.copy(entries = feature.entries + entry), pack)
            rejects(path, base, feature, pack.copy(entries = pack.entries + entry))
        }
    }

    @Test fun rejectsExcludedPartsEvenWhenDeclaredWithNeutralFileNames() {
        for (name in listOf("demo", "stress_fixture", "test", "preview-en-rXA")) {
            val excludedPack = pack.copy(part = pack.part.copy(name = name))
            val failure = assertThrows(IllegalArgumentException::class.java) {
                releaseContents(plan + excludedPack.part, listOf(base, feature, pack, excludedPack), ledger, allowed)
            }
            assertTrue(failure.message, failure.message.orEmpty().contains(name))
        }
    }

    @Test fun permissionNeedsAnExactLedgerLine() {
        val extra = "sample.permission.READ_MORE"
        rejects(extra, base, feature.copy(manifest = feature.manifest.copy(permissions = listOf(extra))), pack)
    }

    @Test fun onlyExplicitlyExportedComponentsNeedListingAndDecisionsMustBeResolved() {
        for (component in listOf(Component("sample.StartAlias", true), Component("sample.Other", null))) {
            val manifest = pack.manifest.copy(components = listOf(component))
            rejects(component.name, base, feature, pack.copy(manifest = manifest))
        }
    }

    @Test fun censusRejectsMissingExtraRepeatedAndEmptyParts() {
        rejects("audio_02", base, feature)
        rejects("player", base, pack)
        rejects("Duplicate part", base, pack, feature, pack)
        rejects("Unexpected part", base, pack, feature, pack.copy(part = pack.part.copy(name = "other")))
        rejects("Empty part", base, feature, pack.copy(entries = emptyList()))
    }

    @Test fun avoidsDoubleCountingInvalidPathsOrSizes() {
        val first = pack.entries.first()
        rejects("duplicate", base, feature, pack.copy(entries = listOf(first, first)))
        for (path in listOf("/file", "assets//file", "./file", "assets/../file", "assets\\file")) {
            rejects("invalid path", base, feature, pack.copy(entries = listOf(Entry(path, 1))))
        }
        for (bytes in listOf(-1L, Long.MAX_VALUE)) {
            rejects("invalid size", base, feature, pack.copy(entries = listOf(first, Entry("second", bytes))))
        }
    }
}
