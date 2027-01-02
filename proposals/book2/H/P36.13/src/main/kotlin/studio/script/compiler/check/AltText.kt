package studio.script.compiler.check

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.UncheckedIOException
import java.nio.channels.Channels
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SecureDirectoryStream
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE
import java.nio.file.attribute.PosixFilePermission.OWNER_READ
import java.nio.file.attribute.PosixFilePermission.OWNER_WRITE
import java.nio.file.attribute.PosixFilePermissions
import java.security.DigestInputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Collections
import java.util.HexFormat
import java.util.IllformedLocaleException
import java.util.Locale
import kotlin.io.path.invariantSeparatorsPathString
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.emit.pictureMetadata
import studio.script.compiler.emit.writeTitle
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack

/**
 * Run once per title language, on visible uses with localized labels already resolved.
 * The language policy supplies both opening phrases and the word-boundary convention.
 */
internal class AltText(
    private val language: Locale,
    imageOf: String,
    pictureOf: String,
    private val requiresWordBoundary: Boolean = true,
) {
    private val openings = listOf(key(imageOf), key(pictureOf)).also { phrases ->
        require(phrases.none { it.isEmpty() })
    }

    enum class Kind { WALLPAPER, BACKDROP, AVATAR, CHAT_PHOTOGRAPH, OTHER }

    data class Region(val id: String, val label: String, val answeredOptionLabel: String)

    data class Image(
        val id: String,
        val kind: Kind,
        val description: String?,
        val alt: String? = null,
        val decorative: Boolean = false,
        val placeName: String? = null,
        val regions: List<Region> = emptyList(),
    )

    enum class Code {
        ASSET_ALT_MISSING,
        ASSET_ALT_NOT_DECORATIVE,
        ASSET_ALT_TOO_LONG,
        ASSET_ALT_PREFIX,
        BIND_REGION_LABEL_LEAKS,
    }

    data class Error(val code: Code, val imageId: String, val regionId: String? = null)
    data class BriefEntry(val imageId: String, val description: String?, val required: Boolean)
    data class Result(val errors: List<Error>, val writingBrief: List<BriefEntry>)
    data class CheckedUse(val episode: Int, val id: String, val ordinal: Int, val language: String, val result: Result)
    data class Use(val episode: Int, val id: String, val ordinal: Int)
    data class Question(val episode: Int, val pc: Int, val id: String, val ordinal: Int)

    fun check(images: Iterable<Image>, release: Boolean): Result {
        val errors = mutableListOf<Error>()
        val brief = mutableListOf<BriefEntry>()
        for (image in images) {
            val allowed = when (image.kind) {
                Kind.WALLPAPER, Kind.AVATAR -> true
                Kind.BACKDROP -> key(image.placeName.orEmpty()).isNotEmpty()
                else -> false
            }
            if (image.decorative && !allowed) {
                errors += Error(Code.ASSET_ALT_NOT_DECORATIVE, image.id)
            }

            val alt = image.alt.orEmpty()
            if (alt.codePointCount(0, alt.length) > 240) errors += Error(Code.ASSET_ALT_TOO_LONG, image.id)
            val text = key(alt)
            if (text.isEmpty()) {
                // Keep the writer's source description verbatim, never substitute it for alt.
                brief += BriefEntry(image.id, image.description, required = !(image.decorative && allowed))
                // A rejected decorative mark already has its own error.
                if (release && !image.decorative) errors += Error(Code.ASSET_ALT_MISSING, image.id)
            } else if (openings.any { text.hasOpening(it) }) {
                errors += Error(Code.ASSET_ALT_PREFIX, image.id)
            }

            for (region in image.regions) {
                val label = key(region.label)
                if (label.isNotEmpty() && label == key(region.answeredOptionLabel)) {
                    errors += Error(Code.BIND_REGION_LABEL_LEAKS, image.id, region.id)
                }
            }
        }
        return Result(errors, brief)
    }

    /** The upstream owner supplies the completed edition. Never infer approval from a working tree. */
    class ApprovedEdition(val id: String, sha256: Map<String, String>, val options: CompileOptions) {
        val sha256: Map<String, String> = Collections.unmodifiableMap(sha256.toSortedMap())
    }

    class EditionReport(
        approval: ApprovedEdition,
        packs: Map<String, ByteArray>,
        rows: List<VisibleArt.Finding>,
    ) {
        val editionId = approval.id
        val options = approval.options
        val sourceSha256 = approval.sha256
        val packSha256: Map<String, String> = Collections.unmodifiableMap(packs.mapValues { (_, bytes) ->
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        })
        val findings: List<VisibleArt.Finding> = java.util.List.copyOf(rows)
    }

    class OutputReport(val edition: EditionReport, files: Map<String, String>, dirs: Set<String>) {
        val outputSha256: Map<String, String> = Collections.unmodifiableMap(files.toSortedMap())
        val directories: Set<String> = Collections.unmodifiableSet(dirs.toSortedSet())
    }

    /** Compare all of writeTitle's output, including empty directories, to a stationary title root. */
    fun checkEmittedPhotos(
        titleDir: Path,
        selectedEditionId: String,
        approval: ApprovedEdition,
        options: CompileOptions,
        deliveryDir: Path,
    ): OutputReport? = withEdition(titleDir, selectedEditionId, approval, options) { source, prepared, report, stage ->
        if (report.findings.any { it.missing || it.errors.isNotEmpty() }) return@withEdition null
        val root = deliveryDir.toAbsolutePath()
        if (root.fileName?.toString() != source.manifest.id.value || stage.startsWith(root)) return@withEdition null
        val expected = writeTitle(source, stage.resolve("output"), prepared)
        val files = mutableMapOf<String, String>()
        val dirs = mutableSetOf<String>()
        Files.walk(expected).use { paths ->
            for (path in paths.iterator()) {
                if (path == expected) continue
                val key = expected.relativize(path).invariantSeparatorsPathString
                when {
                    Files.isDirectory(path, NOFOLLOW_LINKS) -> dirs += key
                    Files.isRegularFile(path, NOFOLLOW_LINKS) -> files[key] = hash(Files.newInputStream(path))
                    else -> return@withEdition null
                }
            }
        }
        if (!matchesTree(root, files, directories = dirs)) return@withEdition null
        OutputReport(report, files, dirs)
    }

    /** Verify a dedicated, stationary pack tree. Never accept a report or a digest list from the caller. */
    fun checkDeliveredPhotos(
        titleDir: Path,
        selectedEditionId: String,
        approval: ApprovedEdition,
        options: CompileOptions,
        deliveryDir: Path,
    ): EditionReport? {
        val report = checkApprovedPhotos(titleDir, selectedEditionId, approval, options) ?: return null
        if (report.findings.any { it.missing || it.errors.isNotEmpty() }) return null
        return readReport {
            report.takeIf { matchesTree(deliveryDir.toAbsolutePath(), it.packSha256) }
        }
    }

    /** Check one externally selected edition. Null stops the batch, including on snapshot cleanup failure. */
    fun checkApprovedPhotos(
        titleDir: Path,
        selectedEditionId: String,
        approval: ApprovedEdition,
        options: CompileOptions,
    ): EditionReport? = withEdition(titleDir, selectedEditionId, approval, options) { _, _, report, _ -> report }

    private fun <T> withEdition(
        titleDir: Path,
        selectedEditionId: String,
        approval: ApprovedEdition,
        options: CompileOptions,
        inspect: (TitleSource, PreparedTitle, EditionReport, Path) -> T?,
    ): T? {
        if (selectedEditionId.isBlank() || selectedEditionId != approval.id || options != approval.options) return null
        val inventory = approval.sha256
        if ("title.toml" !in inventory || "cast.toml" !in inventory) return null
        return readReport {
            val root = titleDir.toAbsolutePath()
            val owner = setOf(OWNER_READ, OWNER_WRITE, OWNER_EXECUTE)
            val stage = Files.createTempDirectory("alt-edition-", PosixFilePermissions.asFileAttribute(owner))
            try {
                if (stage.startsWith(root)) return null
                val snapshot = Files.createDirectory(stage.resolve("source"))
                if (!matchesTree(root, inventory, snapshot)) return null
                val source = ManifestReader.read(snapshot).getOrNull() ?: return null
                val prepared = Emitter.prepare(source, options)
                val findings = checkedPhotos(source, prepared, options) ?: return null
                inspect(source, prepared, EditionReport(approval, prepared.files, findings), stage)
            } finally {
                val paths = Files.walk(stage).use { it.toList() }
                for (path in paths) {
                    if (Files.isDirectory(path, NOFOLLOW_LINKS)) Files.setPosixFilePermissions(path, owner)
                }
                paths.asReversed().forEach { Files.delete(it) }
            }
        }
    }

    private inline fun <T> readReport(read: () -> T?): T? = try {
        read()
    } catch (_: IOException) {
        null
    } catch (_: UncheckedIOException) {
        null
    } catch (_: DirectoryIteratorException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private fun hash(input: InputStream, to: Path? = null): String {
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(input, digest).use {
            if (to == null) it.transferTo(OutputStream.nullOutputStream()) else Files.copy(it, to)
        }
        return HexFormat.of().formatHex(digest.digest())
    }

    // Anchor every lookup at an open directory. No approved key is ever used to resolve a path.
    private fun matchesTree(
        root: Path,
        inventory: Map<String, String>,
        snapshot: Path? = null,
        directories: Set<String>? = null,
    ): Boolean {
        if (root != root.normalize() || root.nameCount == 0) return false
        val pending = inventory.toMutableMap()
        val pendingDirs = directories?.toMutableSet()
        fun visit(dir: SecureDirectoryStream<Path>, prefix: String, target: Path?): Boolean {
            val before = pending.size
            for (file in dir) {
                val name = file.fileName
                val part = name.toString()
                if (part.isBlank() || '\\' in part || ':' in part || part.equals("builders", ignoreCase = true) ||
                    name != Path.of(part)
                ) return false
                val to = target?.resolve(name)
                val key = prefix + part
                val attrs = dir.getFileAttributeView(name, BasicFileAttributeView::class.java, NOFOLLOW_LINKS)
                    ?.readAttributes() ?: return false
                if (attrs.isDirectory) {
                    val required = pendingDirs?.remove(key) ?: pending.keys.any { it.startsWith("$key/") }
                    if (!required) return false
                    if (to != null) Files.createDirectory(to)
                    dir.newDirectoryStream(name, NOFOLLOW_LINKS).use { if (!visit(it, "$key/", to)) return false }
                } else {
                    if (!attrs.isRegularFile) return false
                    val expected = pending.remove(key) ?: return false
                    dir.newByteChannel(name, setOf(READ, NOFOLLOW_LINKS)).use { channel ->
                        if (hash(Channels.newInputStream(channel), to) != expected) return false
                    }
                    if (to != null) Files.setPosixFilePermissions(to, setOf(OWNER_READ))
                }
            }
            if (target != null) Files.setPosixFilePermissions(target, setOf(OWNER_READ, OWNER_EXECUTE))
            return pendingDirs != null || pending.size < before
        }
        fun descend(dir: SecureDirectoryStream<Path>, index: Int): Boolean {
            if (index == root.nameCount) return visit(dir, "", snapshot)
            return dir.newDirectoryStream(root.getName(index), NOFOLLOW_LINKS).use { descend(it, index + 1) }
        }
        return Files.newDirectoryStream(root.root).use {
            it is SecureDirectoryStream<Path> && descend(it, 0) && pending.isEmpty() && pendingDirs.isNullOrEmpty()
        }
    }

    /** Unapproved working-tree diagnostic. A partial copy may look clean. */
    fun checkBoundPhotos(source: TitleSource): List<VisibleArt.Finding>? {
        val fresh = ManifestReader.read(source.titleDir).getOrNull() ?: return null
        val manifest = fresh.manifest
        if (manifest != source.manifest || fresh.cast != source.cast ||
            fresh.scripts != source.scripts || fresh.bindings != source.bindings
        ) return null
        val options = CompileOptions()
        return checkedPhotos(fresh, Emitter.prepare(fresh, options), options)
    }

    private fun checkedPhotos(
        source: TitleSource,
        prepared: PreparedTitle,
        options: CompileOptions,
    ): List<VisibleArt.Finding>? {
        val manifest = source.manifest
        val season = manifest.seasons.singleOrNull() ?: return null
        val numbers = season.episodes.map { it.number }
        if (numbers.isEmpty() || numbers.distinct().size != numbers.size) return null
        if (prepared.compilation.problems.any { it.severity == Severity.ERROR }) return null
        val title = prepared.files["title.pack"] ?: return null
        val decoded = TitlePack.decode(title).getOrNull() ?: return null
        if (decoded.manifest != manifest || decoded.release != options.release) return null
        val checked = prepared.seasons.singleOrNull() ?: return null
        if (checked.tree.episodes.map { it.entry } != season.episodes) return null
        if (checked.episodes.size != numbers.size || prepared.compilation.packs.size != numbers.size) return null
        if (prepared.files.size != numbers.size + 1) return null
        val roster = mutableMapOf<Int, List<String>>()
        val images = mutableMapOf<Use, Image>()
        for ((i, number) in numbers.withIndex()) {
            val path = "${season.id}/e${number.toString().padStart(2, '0')}.pack"
            val bytes = prepared.files[path] ?: return null
            if (!bytes.contentEquals(prepared.compilation.packs[i])) return null
            val pack = PackCodec.V1.decode(bytes).getOrNull() ?: return null
            val header = pack.header
            if (header.title != manifest.id || header.season != season.id || header.episode != number) return null
            val shots = photos(checked.tree.episodes[i], checked.episodes[i], pack) ?: return null
            roster[number] = shots.map { it.id }
            val ordinals = mutableMapOf<String, Int>()
            for (image in shots) {
                val ordinal = ordinals[image.id] ?: 0
                images[Use(number, image.id, ordinal)] = image
                ordinals[image.id] = ordinal + 1
            }
        }
        val tag = manifest.locale
        return VisibleArt(setOf(tag), roster, mapOf(tag to this)) { episode, id, ordinal, _ ->
            images[Use(episode, id, ordinal)]
        }.check()
    }

    private fun photos(episode: SeasonEpisode, lowered: LoweredEpisode, pack: EpisodePack): List<Image>? {
        val data = episode.bindings.overrides
        if (data.models.isNotEmpty() || data.pins.values.any { it.model != null }) return null
        val refs = lowered.sources.refs
        if (refs.size != pack.ops.size || lowered.pack.ops != pack.ops ||
            lowered.pack.interactions != pack.interactions || lowered.pack.header.episode != episode.number
        ) return null
        val items = episode.ast?.items?.associateBy { it.ref } ?: return null
        val pictures = episode.media.filterValues { row ->
            row.media.any { it is Media.Photo || it is Media.Screenshot || it is Media.Scan }
        }
        if (pictures.keys != data.art.keys || pictures.values.any { it.media.singleOrNull() != Media.Photo(1) }) {
            return null
        }
        val pending = data.art.toMutableMap()
        val rows = pack.header.assetRefs.filter { it.kind == "image" }.iterator()
        val ordered = mutableListOf<ArtBinding>()
        for ((pc, op) in pack.ops.withIndex()) {
            val body = (op as? Op.Say)?.body as? Body.Media ?: continue
            if (body.kind != "photo") continue
            val art = pending.remove(refs[pc]) ?: return null
            if (art.item !is Item.Message || art.item !== items[refs[pc]] || body.count != 1) return null
            if (!rows.hasNext()) return null
            val row = rows.next()
            if (row.op != pc || art.assets.singleOrNull() != row.id || row.picture != art.pictureMetadata(row.id)) {
                return null
            }
            ordered += art
        }
        if (pending.isNotEmpty() || rows.hasNext()) return null
        val owners = ordered.groupBy { it.assets.single() }
        val answers = mutableMapOf<Pair<String, String>, String>()
        val asked = mutableSetOf<String>()
        for ((pc, op) in pack.ops.withIndex()) {
            if (op !is Op.Ask) continue
            val ask = pack.interactions.getOrNull(op.interaction) ?: return null
            val choice = items[refs[pc]] as? Item.Choice ?: return null
            if (choice.prompt != ask.prompt || choice.options.size != ask.options.size) return null
            val binding = data.choices[choice.ref]
            if (binding != null && binding.item !== choice) return null
            val block = binding?.block
            if (block != null) {
                val ids = block.strings("compare") + listOfNotNull(block["earlier"], block["later"], block["tapOn"])
                if (ids.any { owners[it]?.size != 1 }) return null
            }
            val used = mutableSetOf<String>()
            for ((index, option) in choice.options.withIndex()) {
                val emitted = ask.options[index]
                val targets = data.targets[option.ref]
                if (emitted.label != option.label || targets != null && targets != emitted.targets) return null
                if (hasNestedHotspot(emitted.targets)) return null
                for (target in emitted.targets.filterIsInstance<Target.Hotspot>()) {
                    if (targets == null || key(option.label).isEmpty()) return null
                    val id = target.asset.value
                    val owner = owners[id]?.singleOrNull() ?: return null
                    val region = owner.regions.singleOrNull { it.id == target.region } ?: return null
                    if (key(region.altLabel.orEmpty()).isEmpty() || id in asked) return null
                    if (answers.put(id to region.id, option.label) != null) return null
                    used += id
                }
            }
            asked += used
        }
        return ordered.map { art ->
            val id = art.assets.single()
            val regions = art.regions.map {
                Region(it.id, it.altLabel.orEmpty(), answers[id to it.id].orEmpty())
            }
            Image(id, Kind.CHAT_PHOTOGRAPH, null, art.alt, regions = regions)
        }
    }

    /** A private build output per language, including an empty list after the last correction. */
    fun writeBrief(buildDir: Path, result: Result): Path {
        val tag = language.toLanguageTag()
        val directory = Files.createDirectories(buildDir.resolve("alt-briefs"))
        val target = directory.resolve("missing-$tag.html")
        val pending = Files.createTempFile(directory, "brief-", ".tmp")
        try {
            Files.newBufferedWriter(pending).use { out ->
                out.appendLine("""<!doctype html><meta charset="utf-8"><title>Missing alt · $tag</title>""")
                out.appendLine("<style>td{white-space:pre-wrap;overflow-wrap:anywhere}</style>")
                out.appendLine("<table><caption>Missing alt · $tag · ${result.writingBrief.size}</caption>")
                out.appendLine("<tr><th>Image</th><th>Alt</th><th>Script description</th></tr>")
                for (entry in result.writingBrief) {
                    val status = if (entry.required) "Required" else "Optional"
                    out.append("<tr><td>").append(entry.imageId.html()).append("</td>")
                    out.append("<td>").append(status).append("</td><td>")
                    out.append(entry.description.orEmpty().html()).appendLine("</td></tr>")
                }
                out.appendLine("</table>")
            }
            return Files.move(pending, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(pending)
        }
    }

    private fun String.html() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun String.hasOpening(phrase: String): Boolean =
        startsWith(phrase) && (!requiresWordBoundary || length == phrase.length ||
            !Character.isLetterOrDigit(codePointAt(phrase.length)))

    private fun key(value: String): String =
        Normalizer.normalize(value.replace(invisible, ""), Normalizer.Form.NFKC)
            .replace(spaces, " ")
            .trim()
            .lowercase(language)

    companion object {
        /** Link every top-level Ask's hotspot assets to occurrences before reading any translation. */
        fun requiredRegions(
            visibleIds: Map<Int, List<String>>,
            packs: Map<Int, EpisodePack>,
            questions: List<Question>,
        ): Map<Use, Set<String>>? {
            if (packs.keys != visibleIds.keys) return null
            val first = packs.values.firstOrNull()?.header ?: return null
            val links = questions.associateBy { Triple(it.episode, it.pc, it.id) }.toMutableMap()
            if (links.size != questions.size) return null
            val required = mutableMapOf<Use, Set<String>>()
            for ((episode, pack) in packs) {
                val header = pack.header
                if (header.episode != episode || header.title != first.title || header.season != first.season) return null
                val counts = visibleIds.getValue(episode).groupingBy { it }.eachCount()
                for ((pc, op) in pack.ops.withIndex()) {
                    if (op !is Op.Ask) continue
                    val ask = pack.interactions.getOrNull(op.interaction) ?: return null
                    val options = ask.options.flatMap { it.targets }
                    if (hasNestedHotspot(options)) return null
                    val hotspots = options.filterIsInstance<Target.Hotspot>()
                    for ((id, targets) in hotspots.groupBy { it.asset.value }) {
                        val link = links.remove(Triple(episode, pc, id)) ?: return null
                        if (link.ordinal !in 0 until (counts[id] ?: 0)) return null
                        val regions = targets.map { it.region }.toSet()
                        if (regions.size != targets.size || regions.any { it.isBlank() }) return null
                        if (required.put(Use(episode, id, link.ordinal), regions) != null) return null
                    }
                }
            }
            return required.takeIf { links.isEmpty() }
        }

        // A compound target has no approved occurrence link. Never drop its picture or flatten its meaning.
        private fun hasNestedHotspot(targets: List<Target>): Boolean {
            val nested = ArrayDeque<Target>()
            fun descend(target: Target) {
                when (target) {
                    is Target.Against -> nested.addLast(target.target)
                    is Target.Sequence -> nested.addAll(target.items)
                    else -> Unit
                }
            }
            targets.forEach(::descend)
            while (nested.isNotEmpty()) {
                val child = nested.removeLast()
                if (child is Target.Hotspot) return true
                descend(child)
            }
            return false
        }

        /** Null means incomplete evidence. Resolve missing words as an Image with null alt. */
        fun checkVisible(
            languages: Set<String>,
            visibleIds: Map<Int, List<String>>,
            policies: Map<String, AltText>,
            resolve: (episode: Int, id: String, ordinal: Int, language: String) -> Image?,
        ): List<CheckedUse>? = checkVisible(languages, visibleIds, policies, emptyMap(), resolve)

        fun checkVisible(
            languages: Set<String>,
            visibleIds: Map<Int, List<String>>,
            policies: Map<String, AltText>,
            required: Map<Use, Set<String>>,
            resolve: (episode: Int, id: String, ordinal: Int, language: String) -> Image?,
        ): List<CheckedUse>? {
            if (languages.isEmpty() || policies.keys != languages || visibleIds.isEmpty()) return null
            val rules = languages.associateWith { policies.getValue(it) }
            val locales = mutableSetOf<Locale>()
            for ((tag, policy) in rules) {
                val locale = try {
                    Locale.Builder().setLanguageTag(tag).build()
                } catch (_: IllformedLocaleException) {
                    return null
                }
                if (locale.language.isEmpty() || locale != policy.language || !locales.add(locale)) return null
            }
            val roster = visibleIds.mapValues { (_, ids) -> ids.toList() }
            val checks = mutableListOf<CheckedUse>()
            for ((episode, ids) in roster) {
                if (episode < 1) return null
                val counts = mutableMapOf<String, Int>()
                for (id in ids) {
                    if (id.isBlank()) return null
                    val ordinal = counts[id] ?: 0
                    counts[id] = ordinal + 1
                    val expected = required[Use(episode, id, ordinal)].orEmpty()
                    var binding: Triple<Kind, Boolean, Map<String, Int>>? = null
                    for ((tag, policy) in rules) {
                        val image = resolve(episode, id, ordinal, tag) ?: return null
                        if (image.id != id) return null
                        // Translations may reorder labels but must cover the same targets for this use.
                        val targets = image.regions.groupingBy { it.id }.eachCount()
                        if (expected.any { targets[it] != 1 }) return null
                        val current = Triple(image.kind, image.decorative, targets)
                        if (binding != null && binding != current) return null
                        binding = current
                        val result = policy.check(listOf(image), release = true)
                        checks += CheckedUse(episode, id, ordinal, tag, result)
                    }
                }
            }
            return checks
        }

        // Drop invisible marks before composition. Keep visible Khmer vowel signs from U+17B6.
        private val invisible = Regex(
            """[\p{Cf}\p{Cc}\u034f\u115f\u1160\u17b4\u17b5\u3164\uffa0\u180b-\u180d\u180f""" +
                """\ufe00-\ufe0f\x{E0100}-\x{E01EF}&&[^\s\u0085]]""",
        )
        private val spaces = Regex("""[\p{Z}\s\u0085\u2800]+""")
    }
}

/** Compiler-owned roster. Recheck localized bindings on each call without exporting private writing. */
public class VisibleArt private constructor(
    languages: Set<String>,
    visibleIds: Map<Int, List<String>>,
    policies: Map<String, AltText>,
    private val required: Map<AltText.Use, Set<String>>?,
    private val resolve: (Int, String, Int, String) -> AltText.Image?,
) {
    /** Compatibility for callers without questions. Does not establish hotspot coverage. */
    internal constructor(
        languages: Set<String>,
        visibleIds: Map<Int, List<String>>,
        policies: Map<String, AltText>,
        resolve: (Int, String, Int, String) -> AltText.Image?,
    ) : this(languages, visibleIds, policies, emptyMap(), resolve)

    internal constructor(
        languages: Set<String>,
        visibleIds: Map<Int, List<String>>,
        policies: Map<String, AltText>,
        packs: Map<Int, EpisodePack>,
        questions: List<AltText.Question>,
        resolve: (Int, String, Int, String) -> AltText.Image?,
    ) : this(languages, visibleIds, policies, AltText.requiredRegions(visibleIds, packs, questions), resolve)

    private val declared = languages.toSet()
    private val episodes = visibleIds.mapValues { it.value.toList() }
    private val rules = policies.toMap()

    public val languages: Set<String> get() = declared.toSet()
    public val visibleIds: Map<Int, List<String>> get() = episodes.mapValues { it.value.toList() }

    public class Finding internal constructor(
        public val episode: Int,
        public val id: String,
        public val ordinal: Int,
        public val language: String,
        public val errors: List<String>,
        public val missing: Boolean,
    )

    /** Null means incomplete evidence. Empty means a checked roster with no visible uses. */
    public fun check(): List<Finding>? {
        val targets = required ?: return null
        return AltText.checkVisible(declared, episodes, rules, targets, resolve)?.map { row ->
            Finding(
                row.episode, row.id, row.ordinal, row.language,
                java.util.List.copyOf(row.result.errors.map { it.code.name }),
                row.result.writingBrief.any { it.required },
            )
        }
    }
}
