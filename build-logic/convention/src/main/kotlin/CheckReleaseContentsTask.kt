import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import groovy.json.JsonException
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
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
        val validation =
            tasks.register<CheckReleaseContentsTask>("checkReleaseContents$name") {
                group = "verification"
                packages.set(output)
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
        tasks.matching { it.name == "assemble$name" || it.name == "bundle$name" }.configureEach {
            dependsOn(validation)
        }
    }
}

@DisableCachingByDefault(because = "Validates final packaged content")
abstract class CheckReleaseContentsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val packages: DirectoryProperty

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
            packages
                .get()
                .asFile
                .walkTopDown()
                .filter { it.extension == "apk" }
                .toList()
        if (apks.isEmpty()) throw GradleException("No release APK to inspect")
        val forbidden =
            seed
                .get()
                .asFile
                .readLines()
                .map { it.substringBefore('#').trim().lowercase() }
                .filter(String::isNotEmpty)
        val originals = developmentClasses(mapping.get().asFile)
        for (apk in apks) {
            ZipFile(apk).use { inspectArchive(it, forbidden, originals) }
        }
        logger.lifecycle("Release APKs inspected=${apks.size}")
    }

    private fun inspectArchive(
        archive: ZipFile,
        forbidden: List<String>,
        originals: Set<String>,
    ) {
        for (entry in archive.entries().asSequence().filterNot { it.isDirectory }) {
            val bytes = archive.getInputStream(entry).use { it.readBytes() }
            inspectEntry(entry.name, bytes, forbidden, originals)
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
        if (name.startsWith("assets/titles/")) {
            val id = name.removePrefix("assets/titles/").substringBefore('/')
            if (id in fixtures && id !in requestedTitles.get()) reject("unrequested fixture")
        }
        if (name.endsWith(".pack")) {
            requireReleasePack(bytes)
            return
        }
        if (name.endsWith(".dex")) {
            checkClasses(bytes, originals)
        }
        val content = scanContent(name, bytes, requestedTitles.get())
        val ascii = content.toString(Charsets.ISO_8859_1)
        val plain = content.toString(Charsets.UTF_8)
        if (forbidden.any { plain.contains(it, true) || ascii.contains(it.utf16AsBytes(), true) }) {
            reject("title vocabulary outside a pack")
        }
    }
}

// Only the exact identifiers emitted by StudioTitleAssets and writeTitle may repeat a forbidden title word.
private fun scanContent(
    name: String,
    bytes: ByteArray,
    requested: Set<String>,
): ByteArray {
    if (name == "assets/titles/catalog") {
        val expected = requested.sorted().joinToString("\n", postfix = "\n")
        if (requested.isEmpty() || !bytes.contentEquals(expected.encodeToByteArray())) reject("invalid title catalog")
        return byteArrayOf()
    }
    val (id) = titleIndex.matchEntire(name)?.destructured ?: return bytes
    if (id !in requested) reject("unexpected title directory")
    return scanIndex(bytes, id)
}

private fun scanIndex(
    bytes: ByteArray,
    id: String,
): ByteArray {
    val index =
        try {
            JsonSlurper().parse(bytes) as? Map<*, *> ?: reject("invalid title index")
        } catch (_: JsonException) {
            reject("invalid title index")
        }
    // The compiler emits canonical JSON. A round trip also exposes duplicate keys collapsed by the parser.
    if (index["title"] != id || !bytes.contentEquals(JsonOutput.toJson(index).encodeToByteArray())) {
        reject("invalid title index")
    }
    return JsonOutput.toJson(index.mapValues { if (it.key == "title") "" else it.value }).encodeToByteArray()
}

private val titleIndex = Regex("""assets/titles/([^/]+)/index\.json""")
private val development = Regex("""(?:^|[./])(debug|gallery)(?:[./]|$)""")
private const val PACK_MAGIC = "STPK"
private const val PREFIX = 5
private const val PACK_LIMIT = 4 * 1024 * 1024
private const val PACK_PROBE = PACK_LIMIT + 1

private fun String.utf16AsBytes(): String = toByteArray(Charsets.UTF_16LE).toString(Charsets.ISO_8859_1)

private fun requireReleasePack(bytes: ByteArray) {
    if (bytes.size <= PREFIX || bytes.decodeToString(endIndex = PACK_MAGIC.length) != PACK_MAGIC) reject("invalid pack")
    val input = ByteArrayInputStream(bytes, PREFIX, bytes.size - PREFIX)
    val json = GZIPInputStream(input).use { it.readNBytes(PACK_PROBE) }
    if (json.size > PACK_LIMIT) reject("oversized pack")
    val pack = JsonSlurper().parse(json) as? Map<*, *> ?: reject("invalid pack data")
    val metadata = pack["header"] as? Map<*, *> ?: pack
    if (metadata["release"] != true) reject("development pack")
}

private fun developmentClasses(file: File): Set<String> =
    file.useLines { lines ->
        lines
            .filter { it.endsWith(':') && " -> " in it && development.containsMatchIn(it.substringBefore(" -> ")) }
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
        if (name in originals || development.containsMatchIn(name)) reject("debug or gallery class")
    }
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
