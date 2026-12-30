import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import studio.build.releaseNativePaths
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

@DisableCachingByDefault(because = "Validates final packaged content")
abstract class CheckReleaseContentsTask : DefaultTask() {
    @get:Optional
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val packages: DirectoryProperty

    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mapping: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val seed: RegularFileProperty

    /** Longer words that hold a word of [seed] by chance, each with its reason. Without the list no word is harmless. */
    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val harmless: RegularFileProperty

    /** The title.toml of every practice title: the starter and the folders of titles/_fixtures. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val fixtures: ConfigurableFileCollection

    @get:Input
    abstract val requestedTitles: SetProperty<String>

    /** True when the build was given sealed titles on purpose. Then no title of it may lie open. */
    @get:Optional
    @get:Input
    abstract val sealedBuild: Property<Boolean>

    private val practice: Set<String> by lazy {
        val slug = Regex("""^\s*(?:id|"id"|'id')\s*=\s*["']([a-z0-9_-]+)["']\s*(?:#.*)?$""")
        fixtures.files.flatMapTo(mutableSetOf()) { manifest ->
            val root = manifest.readLines().takeWhile { !it.trimStart().startsWith('[') }
            root.mapNotNull { slug.matchEntire(it)?.groupValues?.last() } + manifest.parentFile.name
        }
    }

    @TaskAction
    fun inspect() {
        val apks =
            packages.orNull
                ?.asFile
                ?.walkTopDown()
                ?.filter { it.extension == "apk" }
                ?.toList()
                .orEmpty()
        if (apks.isEmpty() && (packages.isPresent || !bundle.isPresent)) reject("no release APK")
        val forbidden =
            seed
                .get()
                .asFile
                .readLines()
                .map { it.substringBefore('#').trim().lowercase() }
                .filter(String::isNotEmpty)
        val harmlessWords = harmless.orNull?.let { explainedWords(it.asFile) }.orEmpty()
        val vocabulary = ReleaseVocabulary(forbidden, harmlessWords)
        val originals = developmentClasses(mapping.get().asFile)
        for (apk in apks) {
            ZipFile(apk).use { inspectArchive(it, vocabulary, originals, "") }
        }
        bundle.orNull?.let { file ->
            ZipFile(file.asFile).use { inspectArchive(it, vocabulary, originals, "base/") }
        }
        logger.lifecycle("Release APKs inspected=${apks.size}, bundle inspected=${bundle.isPresent}")
    }

    private fun inspectArchive(
        archive: ZipFile,
        vocabulary: ReleaseVocabulary,
        originals: Set<String>,
        prefix: String,
    ) {
        archive.entries().asSequence().forEach { refuseFixture(it.name) }
        val seals = ReleaseSeals.of(archive, prefix, requestedTitles.get(), sealedBuild.getOrElse(false))
        val inventory = ReleaseTitleInventory(requestedTitles.get())
        val libraries = apkLibrariesFor(prefix)
        val missing = mutableSetOf(CATALOG)
        for (id in requestedTitles.get()) titleMetadata.mapTo(missing) { "$TITLES$id$it" }
        val entries =
            archive.entries().asSequence().onEach {
                inventory.checkEntryName(
                    it.name,
                    prefix,
                    vocabulary.seed,
                )
            }
        for (entry in entries.filterNot(archive::emptyDirectory)) {
            val name = entry.name.removePrefix(prefix)
            if (TITLES in entry.name && !entry.name.startsWith(prefix + TITLES)) reject("misplaced title assets")
            if (name.startsWith(TITLES)) validateLocation(name, missing)
            if (prefix.isEmpty()) requireOpenInPlace(entry)
            val bytes = archive.getInputStream(entry).use { seals.read(name, it) }
            if (!name.endsWith(".pack") && bytes.hasPackEnvelope()) reject("disguised title pack")
            libraries?.checkApkLibrary(name, bytes)
            seals.hold(name, bytes) { inspectEntry(name, inventory.scanContent(name, bytes), vocabulary, originals) }
        }
        if (missing.isNotEmpty()) reject("missing title metadata")
        inventory.verify()
        seals.verify()
    }

    // Whole folder names only. A short ID such as p52 is an honest part of a digest, a class or a file name,
    // and the folder of a season. Asking for a fixture does not make it fit to ship.
    private fun refuseFixture(name: String) {
        val path = name.substringAfter("assets/", "")
        val folders = path.split('/').dropLast(1)
        val named = if (path.startsWith("titles/")) folders.drop(1).take(1) else folders
        named.firstOrNull(practice::contains)?.let { reject("fixture $it") }
    }

    private fun validateLocation(
        name: String,
        missing: MutableSet<String>,
    ) {
        if (name == CATALOG || titleMetadata.any { name.endsWith(it) }) {
            if (!missing.remove(name)) reject("duplicate or unexpected title metadata")
        } else {
            val path = name.removePrefix(TITLES).split('/')
            val id = path.first()
            if (id !in requestedTitles.get() || path.any(invalidSegments::contains)) {
                reject("unexpected title directory")
            }
        }
    }

    private fun inspectEntry(
        name: String,
        bytes: ByteArray,
        vocabulary: ReleaseVocabulary,
        originals: Set<String>,
    ) {
        val parts = name.lowercase().split('/')
        if ("builders" in parts) reject("authoring directory")
        if (name.endsWith(".pack")) {
            requireReleasePack(name, bytes)
            return
        }
        if (name.endsWith(".dex")) {
            checkClasses(bytes, originals)
        }
        if (vocabulary.isIn(bytes)) reject("title vocabulary outside a pack")
    }
}

// A film or a recording is played from its place in the APK. A compressed one would first be copied out whole. The bundle
// packs everything; there the rule reaches the phone through its own configuration.
private val titleAsset = Regex("""assets/titles/[^/]+/assets/[0-9a-f]{64}""")

private fun requireOpenInPlace(entry: ZipEntry) {
    if (titleAsset.matches(entry.name) && entry.method != ZipEntry.STORED) reject("compressed asset ${entry.name}")
}

private const val EMPTY_DIRECTORY_SIZE = 0L
private const val END_OF_STREAM = -1

// A trailing slash alone makes ZipEntry.isDirectory true, even when the entry stores a pack.
private fun ZipFile.emptyDirectory(entry: ZipEntry): Boolean {
    if (!entry.isDirectory) return false
    if (entry.size != EMPTY_DIRECTORY_SIZE || getInputStream(entry).use { it.read() } != END_OF_STREAM) {
        reject("nonempty directory")
    }
    return true
}

// NativeReport verifies the bundle separately. Check every APK after stripping and packaging.
private fun apkLibrariesFor(prefix: String): MutableSet<String>? =
    if (prefix.isEmpty()) releaseNativePaths().mapTo(mutableSetOf()) { "lib/$it" } else null

private fun MutableSet<String>.checkApkLibrary(
    name: String,
    bytes: ByteArray,
) {
    if (!name.endsWith(".so")) return
    if (!remove(name)) reject("unexpected or duplicate APK library")
    try {
        checkNativeElf(bytes, name.removePrefix("lib/").substringBefore('/'))
    } catch (invalid: IllegalArgumentException) {
        reject("invalid $name: ${invalid.message}")
    }
}

private val titleMetadata = listOf("/index.json", "/title.pack", "/catalog.days")
private val invalidSegments = setOf("", ".", "..")
private val development = Regex("""(?:^|/)(debug|gallery)(?:/|$)""")
private val developmentTypes = setOf("PlaceholderBrief", "BriefRenderer")
private val appTypes = setOf("StudioDebugApp", "ChatScrollActivity", "CompareActivity")

// Apply the same definition check to DEX names and the original names in an R8 mapping.
private fun isDevelopmentClass(name: String): Boolean {
    val path = name.replace('.', '/')
    if (development.containsMatchIn(path)) return true
    if (!path.startsWith("studio/")) return false
    val outer = path.substringBefore('$')
    val type = outer.substringAfterLast('/')
    return "/playtest/" in path ||
        type in developmentTypes ||
        type.endsWith("BenchmarkActivity") ||
        (outer.substringBeforeLast('/') == "studio/app" && type in appTypes)
}

private fun requireReleasePack(
    name: String,
    bytes: ByteArray,
) {
    if (!name.startsWith(TITLES)) reject("misplaced title pack")
    checkPackDirectory(name, releasePack(bytes))
}

private fun developmentClasses(file: File): Set<String> =
    file.useLines { lines ->
        lines
            .filter { it.endsWith(':') && " -> " in it && isDevelopmentClass(it.substringBefore(" -> ")) }
            .map { it.substringAfter(" -> ").removeSuffix(":").replace('.', '/') }
            .toSet()
    }

// Read class definitions only. A reference to an Android debug API does not define a debug class.
private const val STRINGS = 60
private const val TYPES = 68
private const val CLASS_COUNT = 96
private const val CLASS_OFFSET = 100
private const val CLASS_SIZE = 32
private const val INDEX_SIZE = 4
private const val MAX_STRING_PREFIX = 5
private const val NUL: Byte = 0

private fun checkClasses(
    bytes: ByteArray,
    originals: Set<String>,
) {
    val dex = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val strings = dex.getInt(STRINGS)
    val types = dex.getInt(TYPES)
    val start = dex.getInt(CLASS_OFFSET)
    repeat(dex.getInt(CLASS_COUNT)) { index ->
        val classId = dex.getInt(start + CLASS_SIZE * index)
        val string = dex.getInt(types + INDEX_SIZE * classId)
        val offset = dex.getInt(strings + INDEX_SIZE * string)
        var first = offset
        while (bytes[first++] < NUL) if (first - offset >= MAX_STRING_PREFIX) reject("invalid DEX length")
        var last = first
        while (bytes[last] != NUL) last++
        val name = bytes.decodeToString(first, last).removePrefix("L").removeSuffix(";")
        if (name in originals || isDevelopmentClass(name)) reject("development class")
    }
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
