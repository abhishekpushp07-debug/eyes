package studio.script.compiler

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import java.util.Locale
import kotlin.io.path.invariantSeparatorsPathString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.*
import studio.script.compiler.bind.*
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.Lowering
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.resolve.*
import studio.script.model.*
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.script.compiler.check.AltText
import studio.script.compiler.check.AltText.BriefEntry
import studio.script.compiler.check.AltText.Code
import studio.script.compiler.check.AltText.Error
import studio.script.compiler.check.AltText.Image
import studio.script.compiler.check.AltText.Kind
import studio.script.compiler.check.AltText.Region
import studio.script.compiler.check.VisibleArt

class AltTextTest {
    private val validator = AltText(Locale.ENGLISH, "image of", "picture of")
    private val image = Image("a", Kind.OTHER, description = "  fixture A  ")

    private fun check(vararg images: Image) = validator.check(images.asList(), release = true)

    private val french = AltText(Locale.FRENCH, "image de", "photo de")
    private val policies = mapOf("en" to validator, "fr" to french)
    private val roster = mapOf(1 to emptyList(), 2 to listOf("a", "b", "a"), 3 to listOf("a"))

    @Test
    fun statusRereadsBindingsButRetainsTheIndependentVisibleSequence() {
        val tags = policies.keys.toMutableSet()
        val episodes = roster.mapValues { it.value.toMutableList() }
        val rules = policies.toMutableMap()
        var translation: String? = "Y"
        var bound = true
        val current = VisibleArt(tags, episodes, rules) { episode, id, ordinal, tag ->
            if (!bound) null else image.copy(
                id = id, alt = if (episode == 2 && id == "a" && ordinal == 1 && tag == "fr") translation else "X",
            )
        }
        tags.clear()
        episodes.getValue(2).clear()
        rules.clear()
        assertEquals(roster, current.visibleIds)
        assertEquals(policies.keys, current.languages)
        assertTrue(current.check()!!.all { it.errors.isEmpty() && !it.missing })
        translation = null
        val rows = requireNotNull(current.check())
        assertEquals(8, rows.size)
        val debt = rows.single { it.missing }
        assertEquals(listOf(2, "a", 1, "fr"), listOf(debt.episode, debt.id, debt.ordinal, debt.language))
        assertEquals(listOf("ASSET_ALT_MISSING"), debt.errors)
        bound = false
        assertEquals(null, current.check())
    }

    @Test
    fun recheckEachOccurrenceAfterRolesChangeEvenWhenTheFileAndIdStayTheSame() {
        fun resolve(required: Int, translation: String?) =
            requireNotNull(AltText.checkVisible(setOf("fr", "en"), roster, policies) { episode, id, ordinal, tag ->
                if (episode == 2 && id == "a" && ordinal == required) {
                    image.copy(kind = Kind.CHAT_PHOTOGRAPH, alt = if (tag == "fr") translation else "X")
                } else {
                    image.copy(id = id, kind = Kind.AVATAR, decorative = true)
                }
            })
        assertTrue(resolve(1, "Y").all { it.result.errors.isEmpty() })
        val rows = resolve(0, null)
        assertEquals(8, rows.size)
        val debt = rows.single { it.result.writingBrief.any { entry -> entry.required } }
        assertEquals(AltText.CheckedUse(2, "a", 0, "fr", check(image)), debt)
        assertTrue(rows.filter { it.episode == 3 }.all { it.ordinal == 0 })
        assertEquals(Code.ASSET_ALT_PREFIX, resolve(1, "PHOTO DE X").flatMap { it.result.errors }.single().code)
    }

    @Test
    fun incompleteResolutionIsDifferentFromMissingWordsOrVerifiedNoUses() {
        val tags = setOf("en", "fr")
        assertEquals(null, AltText.checkVisible(tags, roster, policies) { _, _, _, _ -> null })
        assertEquals(null, AltText.checkVisible(tags, roster, policies) { _, _, _, _ -> image })
        val empty = mapOf(1 to emptyList<String>())
        for (rules in listOf(policies - "fr", policies + ("de" to french), policies + ("en" to french))) {
            assertEquals(null, AltText.checkVisible(tags, empty, rules) { _, _, _, _ -> error("unexpected use") })
        }
        assertEquals(null, AltText.checkVisible(tags, emptyMap(), policies) { _, _, _, _ -> image })
        assertEquals(emptyList<AltText.CheckedUse>(), AltText.checkVisible(tags, empty, policies) { _, _, _, _ ->
            error("unexpected use")
        })
    }

    @Test
    fun translationsCannotChangeTheUseOrItsDecorativeMark() {
        val avatar = image.copy(kind = Kind.AVATAR, decorative = true)
        val required = listOf(image.copy(kind = Kind.CHAT_PHOTOGRAPH), avatar.copy(decorative = false))
        for (use in required) {
            val rows = AltText.checkVisible(policies.keys, mapOf(1 to listOf("a")), policies) { _, _, _, tag ->
                if (tag == "fr") avatar else use.copy(alt = "X")
            }
            assertEquals(null, rows)
        }
    }

    @Test
    fun everyTranslationChecksTheSameRegionTargetsPerOccurrence() {
        val first = Region("r1", "L1", "A1")
        val second = Region("r2", "L2", "A2")
        val targets = listOf(first, second)
        var translated = listOf(second.copy(label = "X", answeredOptionLabel = "Y"), first)
        val current = VisibleArt(policies.keys, mapOf(1 to listOf("a", "a")), policies) { _, _, ordinal, tag ->
            val regions = when {
                ordinal == 0 -> emptyList()
                tag == "fr" -> translated
                else -> targets
            }
            image.copy(alt = "X", regions = regions)
        }
        assertTrue(requireNotNull(current.check()).all { it.errors.isEmpty() })
        for (changed in listOf(listOf(first), listOf(first, second.copy(id = "r3")), targets + first)) {
            translated = changed
            assertEquals(null, current.check())
        }
        translated = listOf(first, second.copy(label = "A2"))
        val leak = requireNotNull(current.check()).single { it.errors.isNotEmpty() }
        assertEquals("fr", leak.language)
        assertEquals(1, leak.ordinal)
        assertEquals(listOf("BIND_REGION_LABEL_LEAKS"), leak.errors)
    }

    @get:org.junit.Rule
    val temp = org.junit.rules.TemporaryFolder()

    private fun photoSource(
        repeat: Boolean = false,
        reverse: Boolean = false,
        partial: Boolean = false,
        plain: Boolean = false,
        nested: Boolean = false,
        model: Boolean = false,
    ): TitleSource {
        val root = temp.newFolder().toPath()
        val dir = Files.createDirectories(root.resolve("seasons/sample"))
        Files.writeString(root.resolve("title.toml"), """
            id="sample"
            name="Test"
            version=1
            engineApi=1
            [[seasons]]
            id="sample"
            name="Test"
            episodes=[{id="e1", number=1, file="e1.story"}]
        """.trimIndent())
        Files.writeString(root.resolve("cast.toml"), """
            contacts=[{id="self", name="Self", kind="ME"}, {id="peer", name="Peer"}]
            threads=[{id="peer", written="Peer", kind="CHAT", title="Peer", host="chat", members=["self","peer"]}]
        """.trimIndent())
        val keys = if (repeat) listOf("A", "B", "C") else listOf("A", "B")
        Files.writeString(dir.resolve("e1.story"), buildString {
            appendLine("= EP 1 | Test | 1 Jan 2026 | Fixture")
            appendLine("@ Peer")
            for ((i, key) in keys.withIndex()) appendLine("10:0${i + 1} Peer: $key [photo]")
            if (model) appendLine("+ P1 | Map | Map")
            appendLine("? Select\n- [ok] opt0\n- [ok] opt1\n! End")
        })
        Files.writeString(dir.resolve("e1.bind.toml"), buildString {
            for (key in if (reverse) keys.reversed() else keys) {
                val asset = if (key == "A") "other" else "wall"
                appendLine("[[art]]\nat='message(peer, \"$key\")'\nassets=['$asset']\nalt='Map$key'")
                for (i in 0..1) {
                    if (partial && key == "C" && i == 1) continue
                    appendLine("[[art.regions]]\nid='r$i'\ncoords=[0.$i,0.1,0.08,0.2]\naltLabel='area$i'")
                }
            }
            if (model) appendLine("[[pin]]\nid='P1'\nmodel='wall'")
            appendLine("[[choice]]\nat='Select'\nroute='scene'\npresent='card'\nresolve='commit'")
            if (plain) return@buildString
            if (!nested) appendLine("tool='compare'\nform='overlay'\nearlier='other'\nlater='wall'\ntapOn='wall'")
            for (i in 1 downTo 0) {
                val target = if (nested) "sequence(hotspot(wall, r$i), hotspot(other, r$i))" else "hotspot(wall, r$i)"
                appendLine("[[choice.option]]\nat='opt$i'\ntargets=['$target']")
            }
        })
        val result = ManifestReader.read(root)
        return requireNotNull(result.getOrNull()) { result.problemsOrEmpty() }
    }

    private val development = CompileOptions(strict = false, release = false)
    private fun digest(bytes: ByteArray) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    // Test-only approval inputs always come from a separate completed fixture.
    private fun inventory(reference: TitleSource): Map<String, String> {
        val root = reference.titleDir
        val manifests = listOf(root.resolve("title.toml"), root.resolve("cast.toml"))
        val paths = manifests + reference.scripts + reference.bindings
        return paths.associate { root.relativize(it).invariantSeparatorsPathString to digest(Files.readAllBytes(it)) }
    }

    private fun pair(leakingEpisode: Int? = null): TitleSource {
        val source = photoSource(reverse = true)
        val manifest = source.titleDir.resolve("title.toml")
        val extra = ",{id=\"e2\", number=2, file=\"e2.story\"}]"
        Files.writeString(manifest, Files.readString(manifest).replace("}]", "}$extra"))
        val script = source.scripts.single()
        Files.writeString(script.resolveSibling("e2.story"), Files.readString(script)
            .replace("EP 1", "EP 2").replace("1 Jan 2026", "2 Jan 2026"))
        val clean = Files.readString(source.bindings.single())
        for (episode in 1..2) {
            val data = if (episode == leakingEpisode) clean.replace("area", "opt") else clean
            Files.writeString(script.resolveSibling("e$episode.bind.toml"), data)
        }
        return requireNotNull(ManifestReader.read(source.titleDir).getOrNull())
    }

    private fun deliver(reference: TitleSource): Path {
        val root = temp.newFolder().toPath()
        val files = Emitter.prepare(reference, development).files
        assertEquals(listOf("title.pack", "sample/e01.pack", "sample/e02.pack"), files.keys.toList())
        for ((name, bytes) in files.entries.reversed()) {
            val path = root.resolve(name)
            Files.createDirectories(path.parent)
            Files.write(path, bytes)
        }
        return root
    }

    private val release = CompileOptions(release = true)

    // Synthetic headers for the compiler only. They contain no image data.
    private fun illustrated(shared: Boolean = false): TitleSource {
        val source = pair()
        val dir = Files.createDirectories(source.titleDir.resolve("assets/img/e1"))
        for ((index, id) in listOf("wall", "other").withIndex()) {
            val bytes = ByteArray(30)
            "RIFF".toByteArray().copyInto(bytes)
            "WEBPVP8X".toByteArray().copyInto(bytes, 8)
            bytes[24] = (if (shared) 40 else 40 + index).toByte()
            bytes[27] = 40
            Files.write(dir.resolve("$id.webp"), bytes)
        }
        return requireNotNull(ManifestReader.read(source.titleDir).getOrNull())
    }

    private fun fileHashes(root: Path): Map<String, String> = Files.walk(root).use { paths ->
        paths.filter { Files.isRegularFile(it) }.toList().associate {
            root.relativize(it).invariantSeparatorsPathString to digest(Files.readAllBytes(it))
        }
    }

    private fun emit(source: TitleSource, options: CompileOptions): Path {
        val result = Emitter.emit(source, temp.newFolder().toPath(), options)
        return requireNotNull(result.getOrNull()) { result.problemsOrEmpty() }
    }

    @Test
    fun fullOutputChecksTheActualWriterIncludingDistinctAndSharedAssetBytes() {
        for (shared in listOf(false, true)) {
            val reference = illustrated(shared)
            val approval = AltText.ApprovedEdition("A", fileHashes(reference.titleDir), release)
            val source = illustrated(shared).titleDir
            val output = emit(reference, release)
            val report = requireNotNull(validator.checkEmittedPhotos(source, "A", approval, release, output))
            val packs = setOf("title.pack", "sample/e01.pack", "sample/e02.pack")
            val assets = approval.sha256.filterKeys { it.startsWith("assets/") }.values.map { "assets/$it" }.toSet()
            assertEquals(if (shared) 1 else 2, assets.size)
            assertEquals(packs + assets + setOf("catalog.days", "index.json"), report.outputSha256.keys)
            assertEquals(setOf("assets", "sample"), report.directories)
            assertEquals(fileHashes(output), report.outputSha256)
            assertEquals(report.outputSha256.keys.sorted(), report.outputSha256.keys.toList())
            assertEquals(report.outputSha256.filterKeys { it in packs }, report.edition.packSha256)
            assertEquals(approval.sha256, report.edition.sourceSha256)
            assertEquals("A", report.edition.editionId)
            assertEquals(release, report.edition.options)
            assertEquals(4, report.edition.findings.size)
            assertThrows(UnsupportedOperationException::class.java) {
                (report.outputSha256 as MutableMap<*, *>).clear()
            }
            assertThrows(UnsupportedOperationException::class.java) { (report.directories as MutableSet<*>).clear() }
            assertEquals(null, validator.checkDeliveredPhotos(source, "A", approval, release, output))
        }
    }

    @Test
    fun aRecomputedIndexCannotAuthorizeDifferentCatalogDaysEvenWithOriginalPacksAndAssets() {
        val reference = illustrated()
        val approval = AltText.ApprovedEdition("A", fileHashes(reference.titleDir), release)
        val source = illustrated().titleDir
        val output = emit(reference, release)
        fun inspect() = validator.checkEmittedPhotos(source, "A", approval, release, output)
        val original = requireNotNull(inspect()).outputSha256
        val path = output.resolve("catalog.days")
        val days = Files.readAllBytes(path)
        assertEquals(8, days.size)
        val swapped = days.copyOfRange(4, 8) + days.copyOfRange(0, 4)
        val index = output.resolve("index.json")
        val canonical = Files.readString(index)
        val changed = canonical.replace(digest(days), digest(swapped))
        assertTrue(changed != canonical)
        Files.write(path, swapped)
        Files.writeString(index, changed)
        val diff = fileHashes(output).filter { (key, value) -> value != original[key] }
        assertEquals(setOf("catalog.days", "index.json"), diff.keys)
        assertTrue(Files.readString(index).contains(diff.getValue("catalog.days")))
        assertEquals(null, inspect())
        Files.write(path, days)
        Files.writeString(index, canonical)
        assertEquals(original, requireNotNull(inspect()).outputSha256)
    }

    @Test
    fun everyEmittedFileIsRequiredAtItsExactNameIncludingTheIndexItself() {
        val reference = illustrated()
        val approval = AltText.ApprovedEdition("A", fileHashes(reference.titleDir), release)
        val source = illustrated().titleDir
        val output = emit(reference, release)
        fun inspect() = validator.checkEmittedPhotos(source, "A", approval, release, output)
        val expected = requireNotNull(inspect()).outputSha256
        for (name in expected.keys) {
            val path = output.resolve(name)
            val bytes = Files.readAllBytes(path)
            Files.delete(path)
            assertEquals(null, inspect())
            Files.write(path, bytes + 0.toByte())
            assertEquals(null, inspect())
            Files.write(path, bytes)
            val extra = Files.move(path, path.resolveSibling(".misplaced"))
            assertEquals(null, inspect())
            Files.write(path, bytes)
            assertEquals(null, inspect())
            Files.delete(extra)
        }
        val extra = Files.createDirectory(output.resolve("assets/empty"))
        assertEquals(null, inspect())
        Files.delete(extra)
        assertEquals(expected, requireNotNull(inspect()).outputSha256)
    }

    @Test
    fun requireTheTitleRootAndEmptyAssetsDirectoryWithoutAcceptingLinksOrPackOnlyOutput() {
        val reference = pair()
        val approval = AltText.ApprovedEdition("A", inventory(reference), development)
        val source = pair().titleDir
        val output = emit(reference, development)
        fun inspect(dir: Path = output) = validator.checkEmittedPhotos(source, "A", approval, development, dir)
        val original = requireNotNull(inspect())
        assertEquals(setOf("assets", "sample"), original.directories)
        assertEquals(5, original.outputSha256.size)
        val packs = Files.move(deliver(reference), temp.newFolder().toPath().resolve("sample"))
        assertEquals(null, inspect(packs))
        assertEquals(original.edition.packSha256, requireNotNull(
            validator.checkDeliveredPhotos(source, "A", approval, development, packs)
        ).packSha256)
        val assets = output.resolve("assets")
        Files.delete(assets)
        assertEquals(null, inspect())
        Files.createDirectory(assets)
        for (path in listOf(output, assets, output.resolve("index.json"))) {
            val moved = Files.move(path, path.resolveSibling("renamed"))
            if (path == output) assertEquals(null, inspect(moved))
            Files.createSymbolicLink(path, moved)
            assertEquals(null, inspect())
            Files.delete(path)
            Files.move(moved, path)
        }
        assertEquals(original.outputSha256, requireNotNull(inspect()).outputSha256)
    }

    @Test
    fun exactEmissionStillRequiresIndependentSelectionSettingsCompleteSourceAndCleanFindings() {
        val reference = pair()
        val source = pair()
        val output = emit(reference, development)
        val note = Files.writeString(reference.titleDir.resolve(".note"), "approved")
        val live = Files.writeString(source.titleDir.resolve(".note"), Files.readString(note))
        val approval = AltText.ApprovedEdition("A", fileHashes(reference.titleDir), development)
        fun inspect(id: String = "A", options: CompileOptions = development) =
            validator.checkEmittedPhotos(source.titleDir, id, approval, options, output)
        assertEquals(4, requireNotNull(inspect()).edition.findings.size)
        assertEquals(null, inspect("B"))
        assertEquals(null, inspect(options = development.copy(strict = true)))
        assertEquals(null, inspect(options = release))
        assertEquals(null, french.checkEmittedPhotos(source.titleDir, "A", approval, development, output))
        Files.writeString(live, "different")
        assertEquals(null, inspect())
        Files.delete(live)
        assertEquals(null, inspect())
        for (leak in listOf(true, false)) {
            fun invalid(): TitleSource {
                if (leak) return pair(1)
                val missing = pair()
                val binding = missing.bindings.first()
                Files.writeString(binding, Files.readString(binding).replace("alt='MapB'", ""))
                return missing
            }
            val fixture = invalid()
            val selected = AltText.ApprovedEdition("B", inventory(fixture), development)
            val bad = invalid().titleDir
            val report = requireNotNull(validator.checkApprovedPhotos(bad, "B", selected, development))
            val errors = report.findings.flatMap { it.errors }
            val expected = if (leak) List(2) { "BIND_REGION_LABEL_LEAKS" } else listOf("ASSET_ALT_MISSING")
            assertEquals(expected, errors)
            val emitted = emit(fixture, development)
            assertEquals(null, validator.checkEmittedPhotos(bad, "B", selected, development, emitted))
        }
    }

    @Test
    fun exactDeliveryRequiresTheSelectedIdFlagsAndAllSourceBytesEvenIfPacksStayTheSame() {
        val reference = pair()
        val source = pair().titleDir
        val original = Files.write(reference.titleDir.resolve(".note"), byteArrayOf(1))
        val expected = inventory(reference) + (".note" to digest(Files.readAllBytes(original)))
        val approved = AltText.ApprovedEdition("C", expected, development)
        val delivery = deliver(reference)
        fun inspect(id: String = "C", options: CompileOptions = development) =
            validator.checkDeliveredPhotos(source, id, approved, options, delivery)
        assertEquals(null, inspect())
        val note = Files.write(source.resolve(".note"), byteArrayOf(1))
        val report = requireNotNull(inspect())
        assertEquals("C", report.editionId)
        assertEquals(development, report.options)
        assertEquals(expected, report.sourceSha256)
        assertEquals(expected.keys.sorted(), report.sourceSha256.keys.toList())
        assertEquals(4, report.findings.size)
        assertTrue(report.findings.all { it.errors.isEmpty() && !it.missing })
        val actual = report.packSha256.mapValues { digest(Files.readAllBytes(delivery.resolve(it.key))) }
        assertEquals(report.packSha256, actual)
        assertThrows(UnsupportedOperationException::class.java) { (report.sourceSha256 as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (report.packSha256 as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (report.findings as MutableList<*>).clear() }
        assertThrows(UnsupportedOperationException::class.java) {
            (report.findings.first().errors as MutableList<*>).clear()
        }
        assertEquals(null, inspect(id = "D"))
        assertEquals(null, inspect(options = development.copy(strict = true)))
        assertEquals(null, inspect(options = development.copy(release = true)))
        Files.write(note, byteArrayOf(2))
        assertEquals(null, inspect())
    }

    @Test
    fun everyTitleAndEpisodeMustExistUnchangedAtItsExactNameWithNoExtraFiles() {
        val reference = pair()
        val source = pair().titleDir
        val approved = AltText.ApprovedEdition("C", inventory(reference), development)
        val delivery = deliver(reference)
        fun inspect() = validator.checkDeliveredPhotos(source, "C", approved, development, delivery)
        val original = requireNotNull(inspect())
        for (name in original.packSha256.keys) {
            val path = delivery.resolve(name)
            val bytes = Files.readAllBytes(path)
            Files.delete(path)
            assertEquals(null, inspect())
            Files.write(path, bytes + 0.toByte())
            assertEquals(null, inspect())
            Files.write(path, bytes)
            val moved = Files.move(path, path.resolveSibling("other.pack"))
            assertEquals(null, inspect())
            Files.write(path, bytes)
            assertEquals(null, inspect())
            Files.delete(moved)
        }
        for (name in listOf(".hidden", "catalog.days", "index.json")) {
            val extra = Files.createFile(delivery.resolve(name))
            assertEquals(null, inspect())
            Files.delete(extra)
        }
        val empty = Files.createDirectory(delivery.resolve("assets"))
        assertEquals(null, inspect())
        Files.delete(empty)
        assertEquals(original.packSha256, requireNotNull(inspect()).packSha256)
    }

    @Test
    fun swappedActualEpisodesKeepTheTitleAndDigestMultisetButStopDeliveryUntilRestored() {
        val reference = pair()
        val source = pair().titleDir
        val approved = AltText.ApprovedEdition("C", inventory(reference), development)
        val delivery = deliver(reference)
        fun inspect() = validator.checkDeliveredPhotos(source, "C", approved, development, delivery)
        val original = requireNotNull(inspect()).packSha256
        val a = delivery.resolve("sample/e01.pack")
        val b = delivery.resolve("sample/e02.pack")
        val first = Files.readAllBytes(a)
        val second = Files.readAllBytes(b)
        Files.write(a, second)
        Files.write(b, first)
        val swapped = original.mapValues { digest(Files.readAllBytes(delivery.resolve(it.key))) }
        assertEquals(original["title.pack"], swapped["title.pack"])
        assertEquals(original.values.sorted(), swapped.values.sorted())
        assertTrue(original != swapped)
        assertEquals(null, inspect())
        Files.write(a, first)
        Files.write(b, second)
        assertEquals(original, requireNotNull(inspect()).packSha256)
    }

    @Test
    fun deliveryRejectsLinksEvenWithIdenticalBytesAndRejectsUnavailablePaths() {
        val reference = pair()
        val source = pair().titleDir
        val approved = AltText.ApprovedEdition("C", inventory(reference), development)
        val delivery = deliver(reference)
        fun inspect(path: Path) = validator.checkDeliveredPhotos(source, "C", approved, development, path)
        val link = temp.newFolder().toPath().resolve("link")
        assertEquals(null, inspect(link))
        Files.createSymbolicLink(link, delivery)
        assertEquals(null, inspect(link))
        Files.delete(link)
        val season = delivery.resolve("sample")
        Files.move(season, link)
        Files.createSymbolicLink(season, link)
        assertEquals(null, inspect(delivery))
        Files.delete(season)
        Files.move(link, season)
        val episode = season.resolve("e01.pack")
        Files.move(episode, link)
        Files.createSymbolicLink(episode, link)
        assertEquals(null, inspect(delivery))
        Files.delete(episode)
        Files.move(link, episode)
        assertEquals(4, requireNotNull(inspect(delivery)).findings.size)
    }

    @Test
    fun matchingPacksCannotClearAnswerLeaksOrMissingAltOrAnAbsentReport() {
        for (fault in listOf("leak", "missing", "locale")) {
            fun fixture(): TitleSource {
                val source = pair(if (fault == "leak") 1 else null)
                val path = source.bindings.first()
                val data = Files.readString(path)
                if (fault == "missing") Files.writeString(path, data.replace("alt='MapB'", ""))
                return source
            }
            val reference = fixture()
            val approved = AltText.ApprovedEdition("X", inventory(reference), development)
            val source = fixture().titleDir
            val delivery = deliver(reference)
            val policy = if (fault == "locale") french else validator
            val report = policy.checkApprovedPhotos(source, "X", approved, development)
            val errors = report?.findings?.flatMap { it.errors }
            when (fault) {
                "leak" -> assertEquals(List(2) { "BIND_REGION_LABEL_LEAKS" }, errors)
                "missing" -> assertEquals(listOf("ASSET_ALT_MISSING"), errors)
                "locale" -> assertEquals(null, report)
            }
            assertEquals(null, policy.checkDeliveredPhotos(source, "X", approved, development, delivery))
        }
    }

    @Test
    fun neitherHalfOfAnInterruptedUpdateCanClearEitherEdition() {
        val first = pair(2)
        val second = pair(1)
        val a = AltText.ApprovedEdition("A", inventory(first), development)
        val b = AltText.ApprovedEdition("B", inventory(second), development)
        val live = pair(2)
        fun observe(approval: AltText.ApprovedEdition) =
            validator.checkApprovedPhotos(live.titleDir, approval.id, approval, development)
        fun counts(rows: List<VisibleArt.Finding>) = (1..2).map { n ->
            rows.filter { it.episode == n }.sumOf { it.errors.size }
        }
        fun endpoint(approval: AltText.ApprovedEdition, reference: TitleSource, expected: List<Int>) {
            val report = requireNotNull(observe(approval))
            assertEquals(approval.id, report.editionId)
            assertEquals(development, report.options)
            assertEquals(inventory(reference), report.sourceSha256)
            val packs = Emitter.prepare(reference, development).files
            assertEquals(listOf("title.pack", "sample/e01.pack", "sample/e02.pack"), report.packSha256.keys.toList())
            assertEquals(packs.mapValues { digest(it.value) }, report.packSha256)
            assertEquals(listOf("other", "wall", "other", "wall"), report.findings.map { it.id })
            assertEquals(List(2) { "BIND_REGION_LABEL_LEAKS" }, report.findings.flatMap { it.errors })
            assertEquals(expected, counts(report.findings))
        }
        fun interrupted(expected: List<Int>) {
            assertEquals(expected, counts(requireNotNull(validator.checkBoundPhotos(live))))
            assertEquals(null, observe(a))
            assertEquals(null, observe(b))
        }
        endpoint(a, first, listOf(0, 2))
        assertEquals(null, observe(b))
        Files.write(live.bindings[1], Files.readAllBytes(second.bindings[1]))
        interrupted(listOf(0, 0))
        Files.write(live.bindings[0], Files.readAllBytes(second.bindings[0]))
        endpoint(b, second, listOf(2, 0))
        assertEquals(null, observe(a))
        Files.write(live.bindings[1], Files.readAllBytes(first.bindings[1]))
        interrupted(listOf(2, 2))
        Files.write(live.bindings[0], Files.readAllBytes(first.bindings[0]))
        endpoint(a, first, listOf(0, 2))
    }

    @Test
    fun selectedIdOptionsAndIndependentlyCapturedBytesMustAllAgree() {
        val expected = inventory(photoSource()).toMutableMap()
        val root = photoSource().titleDir
        val approved = AltText.ApprovedEdition("sample", expected, development)
        val release = CompileOptions(release = true)
        val restricted = AltText.ApprovedEdition("sample", expected, release)
        val blank = AltText.ApprovedEdition("  ", expected, development)
        expected.clear()
        assertEquals(2, validator.checkApprovedPhotos(root, "sample", approved, development)?.findings?.size)
        assertEquals(null, validator.checkApprovedPhotos(root, "other", approved, development))
        assertEquals(null, validator.checkApprovedPhotos(root, "  ", blank, development))
        assertEquals(null, validator.checkApprovedPhotos(root, "sample", approved, development.copy(strict = true)))
        assertEquals(null, validator.checkApprovedPhotos(root, "sample", approved, release))
        assertEquals(null, validator.checkApprovedPhotos(root, "sample", restricted, development))
        // Even matching release approvals cannot send development placeholders through the emitter.
        assertEquals(null, validator.checkApprovedPhotos(root, "sample", restricted, release))
    }

    @Test
    fun everyFileIncludingNonEmittedBytesMustMatchAndNoPathCanBeInferred() {
        val approved = inventory(photoSource())
        val live = photoSource()
        val root = live.titleDir
        fun checkTree(paths: Map<String, String>): AltText.EditionReport? {
            val approval = AltText.ApprovedEdition("chosen", paths, development)
            return validator.checkApprovedPhotos(root, "chosen", approval, development)
        }
        for ((key, value) in approved) {
            assertEquals(null, checkTree(approved - key))
            assertEquals(null, checkTree(approved + (key to value.dropLast(1))))
            assertEquals(null, checkTree(approved - key + ("./$key" to value)))
            val path = root.resolve(key)
            val bytes = Files.readAllBytes(path)
            Files.write(path, bytes + 10.toByte())
            assertEquals(null, checkTree(approved))
            Files.delete(path)
            assertEquals(null, checkTree(approved))
            Files.write(path, bytes)
        }
        val note = Files.writeString(root.resolve(".extra"), "synthetic")
        assertEquals(null, checkTree(approved))
        val exact = approved + (".extra" to digest("synthetic".toByteArray()))
        assertEquals(exact, checkTree(exact)?.sourceSha256)
        Files.writeString(note, "altered")
        assertEquals(null, checkTree(exact))
        Files.delete(note)
        assertEquals(null, checkTree(exact))
        Files.createDirectory(root.resolve("extra"))
        assertEquals(null, checkTree(approved))
        Files.delete(root.resolve("extra"))
        assertEquals(2, checkTree(approved)?.findings?.size)
    }

    @Test
    fun linksCannotStandInForTheRootDirectoryOrFileEvenWithIdenticalContent() {
        val reference = photoSource()
        val live = photoSource()
        val approval = AltText.ApprovedEdition("chosen", inventory(reference), development)
        fun inspect(root: Path) = validator.checkApprovedPhotos(root, "chosen", approval, development)
        val link = Files.createSymbolicLink(temp.newFolder().toPath().resolve("link"), live.titleDir)
        assertEquals(null, inspect(link))
        Files.delete(link)
        val binding = live.bindings.single()
        Files.delete(binding)
        Files.createSymbolicLink(binding, reference.bindings.single())
        assertEquals(null, inspect(live.titleDir))
        Files.delete(binding)
        Files.delete(live.scripts.single())
        Files.delete(binding.parent)
        Files.createSymbolicLink(binding.parent, reference.bindings.single().parent)
        assertEquals(null, inspect(live.titleDir))
        Files.delete(binding.parent)
        assertEquals(2, inspect(reference.titleDir)?.findings?.size)
    }

    @Test
    fun verifiedEditionDoesNotGrantAnUnsupportedPhotoOrLanguageBinding() {
        fun inspect(make: () -> TitleSource, policy: AltText = validator): List<VisibleArt.Finding>? {
            val approval = AltText.ApprovedEdition("chosen", inventory(make()), development)
            return policy.checkApprovedPhotos(make().titleDir, "chosen", approval, development)?.findings
        }
        assertEquals(null, inspect({ photoSource() }, french))
        assertEquals(null, inspect({ photoSource(repeat = true) }))
        assertEquals(null, inspect({ photoSource(nested = true) }))
        val plain = requireNotNull(inspect({ photoSource(repeat = true, plain = true) }))
        assertEquals(listOf(0, 0, 1), plain.map { it.ordinal })
    }

    @Test
    fun oldManifestOrCastCannotStandInForTheCurrentSource() {
        val source = photoSource()
        val title = source.titleDir.resolve("title.toml")
        Files.writeString(title, Files.readString(title).replace("version=1", "version=2"))
        assertEquals(null, validator.checkBoundPhotos(source))
        val current = requireNotNull(ManifestReader.read(source.titleDir).getOrNull())
        assertEquals(2, validator.checkBoundPhotos(current)?.size)
        val cast = source.titleDir.resolve("cast.toml")
        Files.writeString(cast, Files.readString(cast).replace("Self", "Player"))
        assertEquals(null, validator.checkBoundPhotos(current))
        Files.delete(title)
        assertEquals(null, validator.checkBoundPhotos(current))
    }

    @Test
    fun currentPhotoAndAnswerAreReadFromTheSameCompile() {
        val source = photoSource(reverse = true)
        fun errors(): List<String> {
            val rows = requireNotNull(validator.checkBoundPhotos(source))
            assertEquals(listOf("other", "wall"), rows.map { it.id })
            assertTrue(rows.first().errors.isEmpty())
            return rows.last().errors
        }
        assertTrue(errors().isEmpty())
        val path = source.bindings.single()
        val original = Files.readString(path)
        Files.writeString(path, original.replace("area", "opt"))
        assertEquals(List(2) { "BIND_REGION_LABEL_LEAKS" }, errors())
        Files.writeString(path, original.replace("area0", "opt1").replace("area1", "opt0"))
        assertTrue(errors().isEmpty())
        Files.writeString(path, original.replace("alt='MapB'", ""))
        assertEquals(listOf("ASSET_ALT_MISSING"), errors())
        assertEquals(null, french.checkBoundPhotos(source))
    }

    @Test
    fun repeatedPhotosStopInEitherDeclarationOrderEvenWithDifferentRegionSets() {
        for (reverse in listOf(false, true)) {
            for (partial in listOf(false, true)) {
                val source = photoSource(repeat = true, reverse = reverse, partial = partial)
                assertEquals(null, validator.checkBoundPhotos(source))
            }
        }
    }

    @Test
    fun modelIdsAndNestedHotspotsCannotBecomeDirectPhotoLinks() {
        assertEquals(null, validator.checkBoundPhotos(photoSource(model = true)))
        assertEquals(null, validator.checkBoundPhotos(photoSource(nested = true)))
    }

    @Test
    fun plainPickDoesNotSelectEitherRepeatedPhoto() {
        val source = photoSource(repeat = true, reverse = true, plain = true)
        val rows = requireNotNull(validator.checkBoundPhotos(source))
        assertEquals(listOf("other", "wall", "wall"), rows.map { it.id })
        assertEquals(listOf(0, 0, 1), rows.map { it.ordinal })
        assertTrue(rows.all { it.errors.isEmpty() && !it.missing })
    }

    private fun hotspotPack(target: (Int) -> String = { "hotspot(wall, r$it)" }): EpisodePack {
        val root = Files.createTempDirectory("alt-pack")
        try {
            val entry = EpisodeRef(EpisodeId("sample"), 1, "sample.story")
            val season = SeasonDef(SeasonId("sample"), "Test", listOf(entry))
            val manifest = TitleManifest(TitleId("sample"), "Test", 1, 1, seasons = listOf(season))
            val cast = Cast(listOf(Contact(ContactId("self"), "Self", kind = ContactKind.ME)))
            fun ref(line: Int) = SourceRef(entry.file, line)
            val labels = listOf("north", "south", "east")
            val question = Item.Choice("Locate", labels.mapIndexed { i, label ->
                Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, "", emptyList(), ref(i + 3))
            }, ref(2))
            val items = listOf(Item.Pin(PinId("P1"), "Map", "Map", ref(1)), question, Item.Notif("End", ref(6)))
            val path = root.resolve("e1.bind.toml")
            Files.writeString(path, buildString {
                appendLine("[[art]]\nat='pin(P1)'\nassets=['wall']")
                labels.indices.forEach { i ->
                    appendLine("[[art.regions]]\nid='r$i'\ncoords=[0.$i,0.1,0.08,0.2]")
                }
                appendLine("[[choice]]\nat='Locate'\nroute='scene'\npresent='card'\nresolve='commit'")
                for (i in labels.indices.reversed()) {
                    appendLine("[[choice.option]]\nat='${labels[i]}'\ntargets=['${target(i)}']")
                }
            })
            val source = TitleSource(root, manifest, cast, emptyMap(), TitleWalker.files(root))
            val ast = EpisodeAst(1, "Test", StoryDate(2026, 1, 1), "", items)
            val all = listOf(ast)
            val resolved = ResolveEpisodes.resolve(all, manifest, cast)
            val tables = SeasonRegistries(PinRegistry.build(all, resolved.contexts), FlagRegistry.build(all, emptyList()))
            val tree = SeasonTree(season, listOf(SeasonEpisode(entry, ast, emptyList())), resolved, tables, emptyList())
            val bound = Binder.apply(tree, mapOf(1 to requireNotNull(BindingFile.read(path).getOrNull())))
            assertTrue(bound.problems.isEmpty())
            val lowered = requireNotNull(Lowering.lower(source, bound, bound.episodes.single()).getOrNull())
            return requireNotNull(PackCodec.V1.decode(PackCodec.V1.encode(lowered.pack)).getOrNull())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun hiddenHotspotsStopBeforeTranslationEvenWithADirectLink() {
        for (wrapper in listOf("sequence(pin(P1), %s)", "against(C1, %s)", "against(C1, sequence(pin(P1), %s))")) {
            for (mixed in listOf(false, true)) {
                val pack = hotspotPack { index ->
                    val target = "hotspot(wall, r$index)"
                    if (mixed && index != 2) target else wrapper.replace("%s", target)
                }
                val pc = pack.ops.indices.single { pack.ops[it] is Op.Ask }
                val links = if (mixed) listOf(AltText.Question(1, pc, "wall", 0)) else emptyList()
                val art = VisibleArt(policies.keys, mapOf(1 to listOf("wall")), policies, mapOf(1 to pack), links) {
                        _, _, _, _ -> error("unsupported picture target")
                }
                assertEquals(null, art.check())
            }
        }
    }

    @Test
    fun compoundTargetsWithoutPicturesNeedNoQuestionLink() {
        val pack = hotspotPack { "against(C1, sequence(pin(P1), text(\"word$it\")))" }
        val art = VisibleArt(policies.keys, mapOf(1 to listOf("wall")), policies, mapOf(1 to pack), emptyList()) {
                _, id, _, _ -> image.copy(id = id, alt = "X")
        }
        assertEquals(2, art.check()?.size)
    }

    @Test
    fun allLanguagesMustCoverEachLoweredTargetExactlyOnceOnItsOwnUse() {
        val pack = hotspotPack()
        val pc = pack.ops.indices.single { pack.ops[it] is Op.Ask }
        val question = AltText.Question(1, pc, "wall", 1)
        val packs = mutableMapOf(1 to pack)
        val links = mutableListOf(question)
        val visible = mapOf(1 to listOf("wall", "wall"))
        val required = List(3) { Region("r$it", "L$it", "A$it") }
        val extra = Region("other", "L", "A")
        var second = required + extra
        val current = VisibleArt(policies.keys, visible, policies, packs, links) { _, id, ordinal, tag ->
            val regions = when {
                ordinal == 0 -> listOf(required.last())
                tag == "fr" -> second.reversed()
                else -> second
            }
            image.copy(id = id, alt = "X", regions = regions)
        }
        packs.clear()
        links.clear()
        assertEquals(4, current.check()?.size)
        for (bad in listOf(required.dropLast(1), required + required.last(), emptyList())) {
            second = bad + extra
            assertEquals(null, current.check())
        }
        second = required + extra
        assertTrue(requireNotNull(current.check()).all { it.errors.isEmpty() })
        val leak = VisibleArt(policies.keys, visible, policies, mapOf(1 to pack), listOf(question)) { _, id, n, tag ->
            val regions = when {
                n == 0 -> emptyList()
                tag == "fr" -> required.dropLast(1) + required.last().copy(label = "É", answeredOptionLabel = "é")
                else -> required
            }
            image.copy(id = id, alt = "X", regions = regions)
        }
        val row = requireNotNull(leak.check()).single { it.errors.isNotEmpty() }
        assertEquals(listOf("BIND_REGION_LABEL_LEAKS"), row.errors)
        assertEquals("fr", row.language)
        assertEquals(1, row.ordinal)
    }

    @Test
    fun missingAmbiguousOrStaleQuestionLinksStopBeforeTranslation() {
        val pack = hotspotPack()
        val pc = pack.ops.indices.single { pack.ops[it] is Op.Ask }
        val link = AltText.Question(1, pc, "wall", 0)
        val visible = mapOf(1 to listOf("wall"))
        fun rejected(packs: Map<Int, EpisodePack>, vararg links: AltText.Question) {
            val current = VisibleArt(policies.keys, visible, policies, packs, links.toList()) { _, _, _, _ ->
                error("incomplete question evidence")
            }
            assertEquals(null, current.check())
        }
        val packs = mapOf(1 to pack)
        rejected(emptyMap(), link)
        rejected(packs)
        rejected(packs, link, link)
        rejected(packs, link.copy(id = "other"))
        rejected(packs, link.copy(ordinal = 1))
        rejected(packs, link.copy(pc = pc + 1))
        rejected(packs, link, link.copy(pc = pc + 1))
        rejected(mapOf(1 to EpisodePack(pack.header, listOf(Op.Ask(99)))))
    }

    @Test
    fun callbacksCannotShrinkTheCapturedSeasonOrLanguageRules() {
        val tags = policies.keys.toMutableSet()
        val rules = policies.toMutableMap()
        val ids = mutableListOf("a", "a")
        val episodes = mutableMapOf(1 to listOf("a"), 2 to ids)
        val rows = AltText.checkVisible(tags, episodes, rules) { _, _, _, _ ->
            ids.clear()
            episodes.clear()
            tags.clear()
            rules.clear()
            image
        }
        assertEquals(6, rows?.size)
        assertEquals(1, rows?.last()?.ordinal)
    }

    @Test
    fun privateBriefEscapesDescriptionsKeepsRepeatedUsesAndClearsStaleRowsPerLanguage() {
        val root = Files.createTempDirectory("brief")
        try {
            val source = image.copy(id = "<a>", description = "  &\n</td><script>",
                regions = listOf(Region("r", "private label", "private option")))
            val result = check(source, source.copy(kind = Kind.AVATAR, decorative = true), image.copy(alt = "ok"))
            val path = validator.writeBrief(root, result)
            val html = Files.readString(path)
            assertTrue(html.contains("Missing alt · en · 2"))
            val rows = html.lines().filter { it.startsWith("<tr><td>") }
            assertEquals(listOf("Required", "Optional").map {
                "<tr><td>&lt;a&gt;</td><td>$it</td><td>  &amp;"
            }, rows)
            assertTrue(html.contains("\n&lt;/td&gt;&lt;script&gt;</td>"))
            assertTrue("private" !in html && "<script>" !in html)
            val second = AltText(Locale.FRENCH, "x", "y")
            val other = second.writeBrief(root, second.check(listOf(image), false))
            assertEquals(path, validator.writeBrief(root, check(image.copy(alt = "ok"))))
            assertTrue("<tr><td>" !in Files.readString(path))
            assertTrue(Files.readString(other).contains("Missing alt · fr · 1"))
            Files.list(path.parent).use { assertEquals(2L, it.count()) }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun releaseFailsOnOneMissingAltEvenWhenTheScriptHasADescription() {
        val result = check(image.copy(id = "ok", alt = "A"), image)
        assertEquals(listOf(Error(Code.ASSET_ALT_MISSING, "a")), result.errors)
        assertEquals(listOf(BriefEntry("a", "  fixture A  ", required = true)), result.writingBrief)
    }

    @Test
    fun draftPreservesAllMissingUsesInSourceOrderWithoutWritingAnyText() {
        val inputs = listOf(image, image.copy(id = "b", description = null, alt = "\u00a0\t\u200b"))
        val draft = validator.check(inputs, release = false)
        assertTrue(draft.errors.isEmpty())
        assertEquals(
            listOf(BriefEntry("a", image.description, true), BriefEntry("b", null, true)),
            draft.writingBrief,
        )
        val release = validator.check(inputs, release = true)
        assertEquals(draft.writingBrief, release.writingBrief)
        assertEquals(inputs.map { Error(Code.ASSET_ALT_MISSING, it.id) }, release.errors)
    }

    @Test
    fun aChatPhotographCannotBeDecorativeEvenWithAlt() {
        val photo = image.copy(kind = Kind.CHAT_PHOTOGRAPH, decorative = true)
        for (input in listOf(photo, photo.copy(alt = "B"))) {
            assertEquals(listOf(Error(Code.ASSET_ALT_NOT_DECORATIVE, "a")), check(input).errors)
        }
        assertTrue(check(photo).writingBrief.single().required)
    }

    @Test
    fun onlyExplicitlyMarkedEligibleUsesCanOmitAlt() {
        for (input in listOf(
            image.copy(kind = Kind.AVATAR),
            image.copy(kind = Kind.WALLPAPER),
            image.copy(kind = Kind.BACKDROP, placeName = "P"),
        )) {
            assertEquals(Code.ASSET_ALT_MISSING, check(input).errors.single().code)
            val result = check(input.copy(decorative = true))
            assertTrue(result.errors.isEmpty())
            assertEquals(listOf(BriefEntry("a", image.description, required = false)), result.writingBrief)
        }
        for (place in listOf(null, "", "\u200b\t")) {
            val backdrop = image.copy(kind = Kind.BACKDROP, decorative = true, placeName = place)
            assertEquals(Code.ASSET_ALT_NOT_DECORATIVE, check(backdrop).errors.single().code)
        }
        val unknown = image.copy(decorative = true, placeName = "P")
        assertEquals(Code.ASSET_ALT_NOT_DECORATIVE, check(unknown).errors.single().code)
    }

    @Test
    fun aSharedFileHasNoExemptionOutsideItsDecorativeUse() {
        val wallpaper = image.copy(kind = Kind.WALLPAPER, decorative = true)
        val photo = image.copy(kind = Kind.CHAT_PHOTOGRAPH, description = "B")
        val result = check(wallpaper, photo)
        assertEquals(listOf(Error(Code.ASSET_ALT_MISSING, "a")), result.errors)
        assertEquals(
            listOf(BriefEntry("a", image.description, required = false), BriefEntry("a", "B", required = true)),
            result.writingBrief,
        )
    }

    @Test
    fun invisibleSelectorsCannotStandInForWordsOrBreakOpeningPhrases() {
        val invisible = "\u034f\ufe0f\udb40\udd00"
        val backdrop = image.copy(kind = Kind.BACKDROP, decorative = true, placeName = invisible)
        assertEquals(Code.ASSET_ALT_MISSING, check(image.copy(alt = invisible)).errors.single().code)
        assertEquals(Code.ASSET_ALT_NOT_DECORATIVE, check(backdrop).errors.single().code)
        assertEquals(Code.ASSET_ALT_PREFIX, check(image.copy(alt = "Im${invisible}age of A")).errors.single().code)
    }

    @Test
    fun hangulFillersAndBrailleSpacesDoNotCountAsDescriptions() {
        for (blank in listOf("\u115f", "\u1160", "\u3164", "\uffa0", "\u2800")) {
            assertEquals(listOf(Error(Code.ASSET_ALT_MISSING, "a")), check(image.copy(alt = blank)).errors)
        }
        assertTrue(check(image.copy(alt = "\u2801\u2800\u2803")).errors.isEmpty())
    }

    @Test
    fun invisibleKhmerVowelsCannotSupplyAltOrAPlaceName() {
        for (mark in listOf("\u17b4", "\u17b5")) {
            val backdrop = image.copy(kind = Kind.BACKDROP, decorative = true, placeName = mark)
            assertEquals(Code.ASSET_ALT_MISSING, check(image.copy(alt = mark)).errors.singleOrNull()?.code)
            assertEquals(Code.ASSET_ALT_NOT_DECORATIVE, check(backdrop).errors.singleOrNull()?.code)
            assertEquals(Code.ASSET_ALT_PREFIX, check(image.copy(alt = "Im${mark}age of A")).errors.singleOrNull()?.code)
        }
    }

    @Test
    fun ignoreOnlyTheInherentVowelsWhenComparingKhmerLabels() {
        val regions = listOf(
            Region("r1", "\u1780\u17b4", "\u1780"),
            Region("r2", "\u1780\u17b5", "\u1780"),
            Region("r3", "\u1780\u17b6", "\u1780"),
            Region("r4", "\u1780\u17b7", "\u1780"),
        )
        val result = check(image.copy(alt = "\u1780\u17b6", regions = regions))
        assertEquals(
            listOf(Error(Code.BIND_REGION_LABEL_LEAKS, "a", "r1"), Error(Code.BIND_REGION_LABEL_LEAKS, "a", "r2")),
            result.errors,
        )
    }

    @Test
    fun lengthLimitCountsOriginalUnicodeCodePoints() {
        val text = "A".repeat(239) + "\uD83D\uDFE2"
        assertTrue(check(image.copy(alt = text)).errors.isEmpty())
        assertEquals(Code.ASSET_ALT_TOO_LONG, check(image.copy(alt = text + " ")).errors.single().code)
    }

    @Test
    fun blankAltHasALengthLimitIndependentOfWhetherWordsAreRequired() {
        val wallpaper = image.copy(kind = Kind.WALLPAPER, decorative = true)
        val absent = check(wallpaper)
        val tooLong = Error(Code.ASSET_ALT_TOO_LONG, "a")
        for (blank in listOf(" ", "\u200b", "\udb40\udd00")) {
            val limit = blank.repeat(240)
            assertEquals(absent, check(wallpaper.copy(alt = limit)))
            val optional = wallpaper.copy(alt = limit + blank)
            val rejected = absent.copy(errors = listOf(tooLong))
            assertEquals(rejected, check(optional))
            assertEquals(rejected, validator.check(listOf(optional), release = false))

            val required = image.copy(alt = limit + blank)
            val brief = listOf(BriefEntry("a", image.description, required = true))
            assertEquals(AltText.Result(listOf(tooLong), brief), validator.check(listOf(required), release = false))
            assertEquals(AltText.Result(listOf(tooLong, Error(Code.ASSET_ALT_MISSING, "a")), brief), check(required))
        }
    }

    @Test
    fun rejectsOnlyLeadingPhrasesAtWordBoundaries() {
        for (alt in listOf(" IMAGE\u00a0 OF A", "Picture\tof: A", "image of", "pi\u200bcture of A")) {
            assertEquals(Code.ASSET_ALT_PREFIX, check(image.copy(alt = alt)).errors.single().code)
        }
        for (alt in listOf("A picture of B", "Image office")) {
            assertTrue(check(image.copy(alt = alt)).errors.isEmpty())
        }
    }

    @Test
    fun acceptsTitleSuppliedLocalizedOpeningsIncludingJoinedText() {
        val french = AltText(Locale.FRENCH, "image de", "photo de")
        val japanese = AltText(Locale.JAPANESE, "画像：", "写真：", requiresWordBoundary = false)
        for ((policy, alt) in listOf(french to "PHOTO DE A", japanese to "画像：A")) {
            val result = policy.check(listOf(image.copy(alt = alt)), release = true)
            assertEquals(Code.ASSET_ALT_PREFIX, result.errors.single().code)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnEmptyLanguageRule() {
        AltText(Locale.ENGLISH, "image of", "\u200b")
    }

    @Test
    fun flagsOnlyCopiesOfTheAnsweredOptionIncludingEquivalentUnicode() {
        val regions = listOf(
            Region("r1", "A", "A"),
            Region("r2", "A", "B"),
            Region("r3", " E\u0301  B", "é b"),
        )
        val result = check(image.copy(alt = "C", regions = regions))
        assertEquals(
            listOf(Error(Code.BIND_REGION_LABEL_LEAKS, "a", "r1"), Error(Code.BIND_REGION_LABEL_LEAKS, "a", "r3")),
            result.errors,
        )
        assertTrue(result.writingBrief.isEmpty())
    }

    @Test
    fun aFormatMarkBetweenTheLetterAndAccentDoesNotHideAnAnswer() {
        val region = Region("r", "E\u200b\u0301", "é")
        val result = check(image.copy(alt = "A", regions = listOf(region)))
        assertEquals(listOf(Error(Code.BIND_REGION_LABEL_LEAKS, "a", "r")), result.errors)
    }

    @Test
    fun oneViolationCannotHideAnIndependentRegionLeak() {
        val input = image.copy(alt = "Picture of " + "B".repeat(240), regions = listOf(Region("r", "A", "A")))
        assertEquals(
            listOf(Code.ASSET_ALT_TOO_LONG, Code.ASSET_ALT_PREFIX, Code.BIND_REGION_LABEL_LEAKS),
            check(input).errors.map { it.code },
        )
    }
}
