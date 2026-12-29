import ReleaseArchiveFixture.DAYS
import ReleaseArchiveFixture.EPISODE
import ReleaseArchiveFixture.EPOCH_DAY
import ReleaseArchiveFixture.ROOT_PACK
import ReleaseArchiveFixture.SECOND_EPISODE
import ReleaseArchiveFixture.archive
import ReleaseArchiveFixture.assetPath
import ReleaseArchiveFixture.days
import ReleaseArchiveFixture.episodePack
import ReleaseArchiveFixture.index
import ReleaseArchiveFixture.invalidEnvelopes
import ReleaseArchiveFixture.invalidIndexes
import ReleaseArchiveFixture.inventory
import ReleaseArchiveFixture.payloads
import ReleaseArchiveFixture.rootPack
import ReleaseArchiveFixture.sha256
import ReleaseArchiveFixture.writeArchive
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CheckReleaseContentsTaskTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val project by lazy { ProjectBuilder.builder().withProjectDir(temp.root).build() }
    private val apkDir by lazy { temp.newFolder("packages") }
    private val bundleFile by lazy { temp.root.resolve("release.aab") }
    private val apkTask by lazy { inspector("inspectApk").apply { packages.set(apkDir) } }
    private val bundleTask by lazy { inspector("inspectBundle").apply { bundle.set(bundleFile) } }
    private val titles = listOf("harbour", "island").associateWith { payloads(it) }
    private val island = titles.getValue("island")
    private val valid = archive(titles)

    @Test
    fun acceptsCompleteApkAndBundleMetadata() {
        val quoted = withIsland(island + (EPISODE to ReleaseArchiveFixture.quotedEpisode()))
        for (assets in listOf(valid, quoted)) {
            inspectBundle(assets)
            inspectApk(assets)
        }
    }

    @Test
    fun theIndexMayFollowItsPayloadsInTheArchive() {
        val reversed = valid.toList().asReversed().toMap()
        inspectBundle(reversed)
        inspectApk(reversed)
    }

    @Test
    fun requiresACatalogAndAnIndexForEveryApprovedId() {
        for (path in listOf("catalog", "harbour/index.json", "island/index.json")) {
            rejectBoth("missing $path", valid - path)
        }
        rejectBoth("root pack absent from files and archive", withIsland(island - ROOT_PACK))
        rejectBoth("days absent from files and archive", withIsland(island - DAYS))
    }

    @Test
    fun bothArchivesRejectAMissingListedEpisode() {
        rejectBoth("missing listed episode", valid - "island/$EPISODE")
    }

    @Test
    fun eachApkMustHaveItsOwnCompleteMetadata() {
        inspectApk(valid)
        val partial = (valid - "island/index.json").mapKeys { "assets/titles/${it.key}" }
        writeArchive(apkDir.resolve("partial.apk"), partial)
        assertThrows(GradleException::class.java) { apkTask.inspect() }
    }

    @Test
    fun rejectsDuplicateIndexedPathsAndUnlistedPayloads() {
        val files = inventory(island)
        rejectBoth("duplicate indexed path", withIndex("island", index("island", listOf(files.first()) + files)))
        val orphan = "unlisted fixture".encodeToByteArray()
        rejectBoth("unlisted asset", valid + ("island/${assetPath(orphan)}" to orphan))
    }

    @Test
    fun eachListedPayloadMustMatchBothSizeAndDigest() {
        val oldDays = island.getValue(DAYS)
        val resized = island + (DAYS to days(EPOCH_DAY, EPOCH_DAY.inc()))
        val wrongSize = index("island", inventory(resized, daysSize = oldDays.size))
        rejectBoth("longer payload with matching digest", withIsland(resized) + ("island/index.json" to wrongSize))
        rejectBoth("same length with changed bytes", valid + ("island/$DAYS" to days(EPOCH_DAY.inc())))
        val digest = sha256(oldDays)
        val original = valid.getValue("island/index.json").decodeToString()
        val uppercase = original.replace(digest, digest.uppercase()).encodeToByteArray()
        rejectBoth("uppercase digest", withIndex("island", uppercase))
    }

    @Test
    fun bothRootIdsAndEachEpisodeMustBelongToTheDirectory() {
        rejectBoth("wrong manifest", withIsland(island + (ROOT_PACK to rootPack("harbour", "island"))))
        rejectBoth("wrong catalog", withIsland(island + (ROOT_PACK to rootPack("island", "harbour"))))
        rejectBoth("development pack", withIsland(island + (ROOT_PACK to rootPack("island", release = false))))
        rejectBoth("wrong episode", withIsland(island + (EPISODE to episodePack("harbour"))))
        rejectBoth("wrong season", withIsland(island + (EPISODE to episodePack("island", season = "s2"))))
        rejectBoth("wrong number", withIsland(island + (EPISODE to episodePack("island", episode = SECOND_EPISODE))))
        rejectBoth("episode zero", withIsland(payloads("island", "s1/e00.pack")))
        rejectBoth("excess padding", withIsland(payloads("island", "s1/e001.pack")))
    }

    @Test
    fun duplicatePackFieldsCannotHideAMismatchedId() {
        for ((path, pack) in ReleaseArchiveFixture.duplicateIds()) {
            rejectBoth("duplicate ID in $path", withIsland(island + (path to pack)))
        }
    }

    @Test
    fun directoryRecordsCannotCarryPayloads() {
        val path = "assets/empty/"
        inspectApk(valid, mapOf(path to byteArrayOf()))
        inspectBundle(valid, mapOf("base/$path" to byteArrayOf()))
        val data = rootPack("elsewhere")
        assertThrows(GradleException::class.java) { inspectApk(valid, mapOf(path to data)) }
        assertThrows(GradleException::class.java) { inspectBundle(valid, mapOf("base/$path" to data)) }
    }

    @Test
    fun rejectsReindexedPacksWithInvalidEnvelopes() {
        for ((reason, pack) in invalidEnvelopes(island.getValue(EPISODE))) {
            rejectBoth(reason, withIsland(island + (EPISODE to pack)))
        }
    }

    @Test
    fun acceptsThreeDigitEpisodesAndASeasonNamedAssets() {
        for (path in listOf("s1/e100.pack", "assets/e01.pack")) {
            val assets = withIsland(payloads("island", path))
            inspectApk(assets)
            inspectBundle(assets)
        }
    }

    @Test
    fun aListedAssetStillRejectsSeedVocabulary() {
        val leak = "harbour".encodeToByteArray()
        rejectBoth("listed seed vocabulary", withIsland(island + (assetPath(leak) to leak)))
        assertThrows(GradleException::class.java) { inspectApk(valid, mapOf("assets/HARBOUR/x" to byteArrayOf())) }
        assertThrows(GradleException::class.java) { inspectBundle(valid, mapOf("feature/Harbour/" to byteArrayOf())) }
    }

    @Test
    fun rejectsAnExtraReleasePackOutsideApkTitles() {
        val extra = mapOf("assets/elsewhere/$ROOT_PACK" to rootPack("elsewhere"))
        assertThrows(GradleException::class.java) { inspectApk(valid, extra) }
    }

    @Test
    fun rejectsAnExtraReleasePackInAnyBundleModule() {
        for (module in listOf("base", "feature")) {
            val extra = mapOf("$module/assets/elsewhere/$ROOT_PACK" to rootPack("elsewhere"))
            assertThrows(module, GradleException::class.java) { inspectBundle(valid, extra) }
        }
    }

    @Test
    fun rejectsARenamedPackButAcceptsOrdinaryBinaryAssets() {
        val path = "assets/other.bin"
        for (neutral in listOf("clean fixture", "STPK is a label", "STP")) {
            val bytes = neutral.encodeToByteArray()
            inspectApk(valid, mapOf(path to bytes))
            inspectBundle(valid, mapOf("base/$path" to bytes))
        }
        val pack = rootPack("elsewhere")
        assertThrows(GradleException::class.java) { inspectApk(valid, mapOf(path to pack)) }
        assertThrows(GradleException::class.java) { inspectBundle(valid, mapOf("base/$path" to pack)) }
    }

    @Test
    fun rejectsAPackIndexedAsADigestNamedAsset() {
        val pack = rootPack("elsewhere")
        rejectBoth("pack as asset", withIsland(island + (assetPath(pack) to pack)))
    }

    @Test
    fun fixedCompilerKeysAreNotSecondIdValues() {
        val ids = setOf("engineapi", "files", "pack", "path", "sha256", "size", "title", "version")
        val assets = archive(ids.associateWith { payloads(it) })
        apkTask.requestedTitles.set(ids)
        bundleTask.requestedTitles.set(ids)
        val key = "path/index.json"
        val original = assets.getValue(key).decodeToString()
        val neutral = original.replaceFirst("\"title\":", "\"note\":1,\"title\":")
        val allowed = assets + (key to neutral.encodeToByteArray())
        inspectApk(allowed)
        inspectBundle(allowed)
        val misplaced = neutral.replaceFirst("\"note\":", "\"path\":")
        rejectBoth("file key at index root", assets + (key to misplaced.encodeToByteArray()))
    }

    @Test
    fun theSeasonMayStartWithADigitAndShareItsIdWithTheTitle() {
        bundleTask.requestedTitles.set(setOf("2-east"))
        inspectBundle(archive(mapOf("2-east" to payloads("2-east", "2-east/e01.pack"))))
    }

    @Test
    fun unrelatedPathPropertiesCannotHideASecondTitleId() {
        val original = valid.getValue("island/index.json").decodeToString()
        val root = original.replaceFirst("\"title\":", "\"island\":1,\"title\":")
        val file = original.replaceFirst("\"path\":", "\"island\":1,\"path\":")
        val nested = original.replaceFirst("\"path\":", "\"note\":{\"island\":1},\"path\":")
        rejectBoth("ID as root key", withIndex("island", root.encodeToByteArray()))
        rejectBoth("ID as file key", withIndex("island", file.encodeToByteArray()))
        rejectBoth("ID as nested key", withIndex("island", nested.encodeToByteArray()))

        val files = inventory(island)
        val note = """"note":{"path":"island/e01.pack"},"""
        val withNote = files.map { "{${note}${it.removePrefix("{")}" }
        rejectBoth("repeated ID in another path", withIndex("island", index("island", withNote)))
    }

    @Test
    fun acceptsOnlyTheSortedExactCatalog() {
        for (catalog in ReleaseArchiveFixture.invalidCatalogs()) {
            rejectBoth("invalid catalog $catalog", valid + ("catalog" to catalog.encodeToByteArray()))
        }
    }

    @Test
    fun checksTheRootIndexIdAndEveryOtherIndexField() {
        for ((id, payload) in titles) {
            for (body in invalidIndexes(id, inventory(payload))) {
                rejectBoth("invalid index for $id", withIndex(id, body))
            }
            for (path in listOf("${id.uppercase()}.pack", id)) {
                val extra = payload + (path to episodePack(id))
                rejectBoth("invalid compiler path $path", archive(titles + (id to extra)))
            }
        }
    }

    @Test
    fun rejectsUnapprovedDirectoriesAndIndexesAtAlternatePaths() {
        for ((path, content) in ReleaseArchiveFixture.unexpectedEntries(valid)) {
            rejectBoth("unexpected $path", valid + (path to content))
        }
    }

    @Test
    fun rejectsMisplacedBundleMetadataEvenWithAValidApkPresent() {
        inspectApk(valid)
        assertThrows("catalog outside the base module", GradleException::class.java) {
            inspectBundle(valid - "catalog", mapOf("extra/assets/titles/catalog" to valid.getValue("catalog")))
        }
        assertThrows("duplicate catalog outside the base module", GradleException::class.java) {
            inspectBundle(valid, mapOf("extra/assets/titles/catalog" to "island\n".encodeToByteArray()))
        }
        assertThrows("duplicate index outside the base module", GradleException::class.java) {
            inspectBundle(valid, mapOf("extra/assets/titles/island/index.json" to valid.getValue("island/index.json")))
        }
    }

    // One folder is named like its ID, the other one is not.
    private val practice by lazy {
        mapOf("p52" to "p52", "p53" to "north-pier").map { (folder, id) ->
            temp.newFolder("_fixtures", folder).resolve("title.toml").apply {
                writeText("name = \"Practice\"\nid = \"$id\" # practice\n[[seasons]]\nid = \"s1\"\n")
            }
        }
    }

    private fun inspector(name: String): CheckReleaseContentsTask =
        project.tasks.register(name, CheckReleaseContentsTask::class.java).get().apply {
            mapping.set(temp.root.resolve("mapping").apply { writeText("") })
            seed.set(temp.root.resolve("seed").apply { writeText("harbour") })
            fixtures.from(practice)
            requestedTitles.set(titles.keys)
        }

    @Test
    fun aPracticeTitleIsRefusedByNameEvenWhenItWasAskedFor() {
        for (id in listOf("p52", "p53", "north-pier")) {
            val leak = archive(titles + (id to payloads(id)))
            for (asked in listOf(titles.keys, titles.keys + id)) {
                apkTask.requestedTitles.set(asked)
                bundleTask.requestedTitles.set(asked)
                assertEquals("Release contains fixture $id", rejection { inspectApk(leak) })
                assertEquals("Release contains fixture $id", rejection { inspectBundle(leak) })
            }
        }
        val stray = mapOf("assets/models/p52/box.glb" to byteArrayOf())
        apkTask.requestedTitles.set(titles.keys)
        assertEquals("Release contains fixture p52", rejection { inspectApk(valid, stray) })
    }

    @Test
    fun anInnocentShortNameIsNoFixture() {
        val text = "studio.app.book3.P52Wiring p52 sha=9ap52c".encodeToByteArray()
        val season = archive(titles + ("island" to payloads("island", "p52/e01.pack")))
        val names = listOf("res/p52.webp", "res/p52/a.xml", "assets/p52", "assets/xp52/a", "kotlin/p52/p52.class")
        inspectApk(season, names.associateWith { text })
        inspectBundle(season, names.associate { "base/$it" to text })
    }

    @Test
    fun aFilmOrARecordingLiesOpenInTheApk() {
        val asset = payloads("harbour").keys.single { it.startsWith("assets/") }
        val apk = valid.mapKeys { "assets/titles/${it.key}" }
        writeArchive(apkDir.resolve("release.apk"), apk)
        apkTask.inspect()
        writeArchive(apkDir.resolve("release.apk"), apk, open = false)
        val refused = "Release contains compressed asset assets/titles/harbour/$asset"
        assertEquals(refused, rejection(apkTask::inspect))
    }

    private fun rejection(inspect: () -> Unit): String? =
        assertThrows(GradleException::class.java) { inspect() }.message

    private fun rejectBoth(
        reason: String,
        assets: Map<String, ByteArray>,
    ) {
        assertThrows("APK $reason", GradleException::class.java) { inspectApk(assets) }
        assertThrows("AAB $reason", GradleException::class.java) { inspectBundle(assets) }
    }

    private fun inspectApk(
        assets: Map<String, ByteArray>,
        extra: Map<String, ByteArray> = emptyMap(),
    ) {
        writeArchive(apkDir.resolve("release.apk"), assets.mapKeys { "assets/titles/${it.key}" } + extra)
        apkTask.inspect()
    }

    private fun inspectBundle(
        assets: Map<String, ByteArray>,
        extra: Map<String, ByteArray> = emptyMap(),
    ) {
        writeArchive(bundleFile, assets.mapKeys { "base/assets/titles/${it.key}" } + extra)
        bundleTask.inspect()
    }

    private fun withIsland(payload: Map<String, ByteArray>) = archive(titles + ("island" to payload))

    private fun withIndex(
        id: String,
        bytes: ByteArray,
    ) = valid + ("$id/index.json" to bytes)
}
