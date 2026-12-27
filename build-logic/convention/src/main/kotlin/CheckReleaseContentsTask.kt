import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import studio.build.releaseNativePaths
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

internal fun Project.installReleaseInspection() {
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    val starter = rootProject.layout.projectDirectory.file("titles/_template/title.toml")
    val seeds = rootProject.layout.projectDirectory.file("config/genericity/seed.txt")
    val requested = providers.gradleProperty("studio.solo").orElse(providers.gradleProperty("studio.titles"))
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val output = variant.artifacts.get(SingleArtifact.APK)
        val obfuscation = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
        val outputBundle = variant.artifacts.get(SingleArtifact.BUNDLE)

        fun inspection(
            task: String,
            choose: CheckReleaseContentsTask.() -> Unit,
        ) = tasks.register<CheckReleaseContentsTask>(task) {
            group = "verification"
            choose()
            mapping.set(obfuscation)
            seed.set(seeds)
            template.set(starter)
            requestedTitles.set(
                requested.orNull
                    .orEmpty()
                    .split(',')
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .toSet(),
            )
        }

        val validation = inspection("checkReleaseContents$name") { packages.set(output) }
        val bundleCheck = inspection("checkBundleContents$name") { bundle.set(outputBundle) }
        tasks.matching { it.name == "assemble$name" || it.name == "bundle$name" }.configureEach {
            dependsOn(validation)
            if (this.name == "bundle$name") dependsOn(bundleCheck)
        }
    }
}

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

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val template: RegularFileProperty

    @get:Input
    abstract val requestedTitles: SetProperty<String>

    private val fixtures: Set<String> by lazy {
        val slug = Regex("""^\s*id\s*=\s*["']([a-z0-9_-]+)["']\s*(?:#.*)?$""")
        val id =
            template.get().asFile.useLines { lines ->
                lines
                    .takeWhile { !it.trimStart().startsWith('[') }
                    .mapNotNull { slug.matchEntire(it)?.groupValues?.last() }
                    .single()
            }
        setOf("mini", "_template", id)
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
        val originals = developmentClasses(mapping.get().asFile)
        for (apk in apks) {
            ZipFile(apk).use { inspectArchive(it, forbidden, originals, "") }
        }
        bundle.orNull?.let { file ->
            ZipFile(file.asFile).use { inspectArchive(it, forbidden, originals, "base/") }
        }
        logger.lifecycle("Release APKs inspected=${apks.size}, bundle inspected=${bundle.isPresent}")
    }

    private fun inspectArchive(
        archive: ZipFile,
        forbidden: List<String>,
        originals: Set<String>,
        prefix: String,
    ) {
        val inventory = ReleaseTitleInventory(requestedTitles.get())
        val libraries = apkLibrariesFor(prefix)
        val missing = mutableSetOf(CATALOG)
        for (id in requestedTitles.get()) titleMetadata.mapTo(missing) { "$TITLES$id$it" }
        val entries = archive.entries().asSequence().onEach { inventory.checkEntryName(it.name, prefix, forbidden) }
        for (entry in entries.filterNot(archive::emptyDirectory)) {
            val name = entry.name.removePrefix(prefix)
            if (TITLES in entry.name && !entry.name.startsWith(prefix + TITLES)) reject("misplaced title assets")
            if (name.startsWith(TITLES)) validateLocation(name, missing)
            val bytes = archive.getInputStream(entry).use { it.readReleaseEntry(name) }
            if (!name.endsWith(".pack") && bytes.hasPackEnvelope()) reject("disguised title pack")
            libraries?.checkApkLibrary(name, bytes)
            inspectEntry(name, inventory.scanContent(name, bytes), forbidden, originals)
        }
        if (missing.isNotEmpty()) reject("missing title metadata")
        inventory.verify()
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
            if (id in fixtures && id !in requestedTitles.get()) reject("unrequested fixture")
            if (id !in requestedTitles.get() || path.any(invalidSegments::contains)) {
                reject("unexpected title directory")
            }
        }
    }

    private fun inspectEntry(
        name: String,
        bytes: ByteArray,
        forbidden: List<String>,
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
        val ascii = bytes.toString(Charsets.ISO_8859_1)
        val plain = bytes.toString(Charsets.UTF_8)
        if (forbidden.any { plain.contains(it, true) || ascii.contains(it.utf16AsBytes(), true) }) {
            reject("title vocabulary outside a pack")
        }
    }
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

private fun String.utf16AsBytes(): String = toByteArray(Charsets.UTF_16LE).toString(Charsets.ISO_8859_1)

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
