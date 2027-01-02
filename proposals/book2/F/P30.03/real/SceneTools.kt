package studio.script.compiler.bind

import java.nio.channels.Channels
import java.nio.file.DirectoryIteratorException
import java.nio.file.SecureDirectoryStream
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.*
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleWalker
import studio.script.model.pack.PackCodec
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.PlaceDef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** Verify a decoded episode against fresh lowering. Never interpret an Ask operand as an item offset. */
internal fun List<SceneBinding>.bindVerified(
    source: TitleSource,
    tree: SeasonTree,
    episode: SeasonEpisode,
    decoded: EpisodePack,
    places: Map<PlaceId, PlaceDef>,
    threads: Map<Int, ThreadId>,
    onLookup: () -> Unit = {},
): Outcome<List<SceneBinding.Run>> {
    if (isEmpty()) return Outcome.Ok(emptyList())
    fun invalid(at: SourceRef = first().ref) = Outcome.Err(
        listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_TOOL_MAP", at))
    )
    val items = episode.ast?.items ?: return invalid()
    if (tree.episodes.singleOrNull { it === episode } == null) return invalid()
    val choices = items.indices.filter { items[it] is Item.Choice }
    // The upstream overrides use a ref-keyed map. A collision there cannot be undone here.
    if (choices.map { items[it].ref }.toSet().size != choices.size) return invalid()
    return Lowering.lower(source, tree, episode).flatMap { lowered ->
        val refs = lowered.sources.refs
        // Placeholders supplies these three fields after lowering. Compare the canonical IR only.
        val expected = lowered.pack.withInfoPages(decoded.infoPages)
            .withAssets(decoded.header.release, decoded.header.assetRefs).withHashes()
        if (!decoded.encode().contentEquals(expected.encode()) || refs.size != decoded.ops.size ||
            decoded.interactions.size != choices.size) return@flatMap invalid()
        val tools = mutableSetOf<Int>()
        val directions = mutableMapOf<Int, String>()
        val headings = mutableMapOf<SourceRef, String>()
        val threadMessages = mutableSetOf<Int>()
        var context: OpContext? = null
        var ordinal = 0
        for ((pc, op) in decoded.ops.withIndex()) {
            if (op is Op.Enter) context = op.context
            if (op is Op.Narrate) {
                val beat = op.beats.firstOrNull() ?: continue
                if (headings.put(refs[pc], beat) != null) return@flatMap invalid(refs[pc])
            }
            if (op !is Op.Ask) continue
            val index = choices.getOrNull(ordinal) ?: return@flatMap invalid()
            if (op.interaction != ordinal || refs[pc] != items[index].ref) return@flatMap invalid(items[index].ref)
            val route = decoded.direction["choice.$pc"]?.get("route")
            if (route is JsonPrimitive) directions[index] = route.content
            val interaction = decoded.interactions[ordinal++]
            if (context is OpContext.InThread && interaction.options.any { option -> option.outcome.any { it is Op.Say } }) {
                threadMessages.add(index)
            }
            if (interaction.present == Presentation.TOOL || interaction.tool != null) tools.add(index)
        }
        if (ordinal != choices.size) return@flatMap invalid()
        // Match only emitted narration. A system event or a location label is not a narration line.
        val events = items.filterIsInstance<Item.Event>().map { it.ref }
        if (events.size != events.toSet().size) return@flatMap invalid()
        SceneBinding.bind(items, places, this, threads, tools) { event ->
            onLookup()
            headings[event.ref]
        }.flatMap verify@{ runs ->
            // Only choices covered by a scene belong here. A default or scene route has no thread.
            for (run in runs) for ((index, thread) in run.choices) {
                val route = directions[index]
                val agrees = if (thread == null) route == null || route == "scene" else route == "thread($thread)"
                if (!agrees) return@verify invalid(items[index].ref)
                if (run.binding.phone == "away" && index in threadMessages) {
                    return@verify Outcome.Err(listOf(Problem(
                        ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_AWAY_HAS_MESSAGE", items[index].ref
                    )))
                }
            }
            Outcome.Ok(runs)
        }
    }
}

/** Content pin for a stable title directory. It cannot distinguish equal-byte revisions. */
internal fun sceneInventory(root: Path): Map<String, String> =
    TitleWalker.files(root).associate { file ->
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(Files.newInputStream(file, NOFOLLOW_LINKS), digest).use {
            it.transferTo(java.io.OutputStream.nullOutputStream())
        }
        root.relativize(file).joinToString("/") to HexFormat.of().formatHex(digest.digest())
    }

/** One episode batch. The issuer must supply rows, places and routes from the approved edition. */
internal fun bindSceneBatch(
    root: Path,
    approved: Map<String, String>,
    options: CompileOptions,
    decoded: EpisodePack,
    rows: List<Pair<SourceRef, Map<String, String?>>>,
    places: Map<PlaceId, PlaceDef>,
    threads: Map<Int, ThreadId>,
    onLookup: () -> Unit = {},
): Outcome<List<SceneBinding.Run>> {
    val ref = rows.firstOrNull()?.first ?: SourceRef("title.toml", 1)
    fun stale() = Outcome.Err(
        listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_STALE_INPUT", ref))
    )
    val pins = approved.toMap()
    val fields = rows.map { (at, values) -> at to values.toMap() }
    val definitions = places.toMap()
    val routes = threads.toMap()
    try {
        if ("title.toml" !in pins || "cast.toml" !in pins || sceneInventory(root) != pins) return stale()
        val read = ManifestReader.read(root).flatMap(ManifestRules::validate)
        if (read is Outcome.Err) return read
        val source = checkNotNull(read.getOrNull())
        val prepared = Emitter.prepare(source, options)
        val compilation = prepared.compilation
        if (compilation.problems.any { it.severity == Severity.ERROR }) return Outcome.Err(compilation.problems)
        val bytes = PackCodec.V1.encode(decoded)
        if (compilation.packs.count { it.contentEquals(bytes) } != 1) return stale()
        val tree = prepared.seasons.singleOrNull { it.tree.season.id == decoded.header.season }?.tree ?: return stale()
        val episode = tree.episodes.singleOrNull { it.number == decoded.header.episode } ?: return stale()
        val items = episode.ast?.items ?: return stale()
        val resolve = Anchors(tree, episode)::at
        val scenes = fields.map { (at, values) ->
            when (val scene = SceneBinding.decode(items, values, at, resolve)) {
                is Outcome.Err -> return scene
                is Outcome.Ok -> scene.value
            }
        }
        val result = scenes.bindVerified(source, tree, episode, decoded, definitions, routes, onLookup)
        if (fields != rows || definitions != places || routes != threads || pins != approved ||
            sceneInventory(root) != pins) return stale()
        return result
    } catch (_: IOException) {
        return stale()
    } catch (_: UncheckedIOException) {
        return stale()
    }
}

/** An independent issuer must supply the complete edition, including the parsed scene side inputs. */
internal class SceneEdition(
    private val id: String,
    pins: Map<String, String>,
    private val options: CompileOptions,
    decoded: EpisodePack,
    rows: List<Pair<SourceRef, Map<String, String?>>>,
    places: Map<PlaceId, PlaceDef>,
    threads: Map<Int, ThreadId>,
) {
    private val inventory = pins.toSortedMap()
    private val pack = PackCodec.V1.encode(decoded)
    private val fields = rows.map { (at, values) -> at to values.toMap() }
    private val definitions = places.toMap()
    private val routes = threads.toMap()

    fun bind(
        root: Path,
        selected: String,
        requested: CompileOptions,
        decoded: EpisodePack,
        rows: List<Pair<SourceRef, Map<String, String?>>>,
        places: Map<PlaceId, PlaceDef>,
        threads: Map<Int, ThreadId>,
        onLookup: () -> Unit = {},
    ): Outcome<List<SceneBinding.Run>> {
        val at = fields.firstOrNull()?.first ?: SourceRef("title.toml", 1)
        fun stale() = Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_STALE_INPUT", at)))
        fun matches() = fields == rows && definitions == places && routes == threads &&
            pack.contentEquals(PackCodec.V1.encode(decoded))
        if (selected.isBlank() || selected != id || options != requested || !matches() ||
            "title.toml" !in inventory || "cast.toml" !in inventory) return stale()
        return try {
            val origin = root.toAbsolutePath()
            if (origin.nameCount == 0 || origin != origin.normalize()) return stale()
            val owner = PosixFilePermissions.fromString("rwx------")
            val snapshot = Files.createTempDirectory("scenes-", PosixFilePermissions.asFileAttribute(owner))
            try {
                if (snapshot.startsWith(origin) || !copyEdition(origin, snapshot)) return stale()
                val result = bindSceneBatch(snapshot, inventory, options, decoded, fields, definitions, routes, onLookup)
                if (matches()) result else stale()
            } finally {
                val paths = Files.walk(snapshot).use { it.toList() }
                for (path in paths) {
                    if (Files.isDirectory(path, NOFOLLOW_LINKS)) Files.setPosixFilePermissions(path, owner)
                }
                paths.asReversed().forEach { Files.delete(it) }
            }
        } catch (_: IOException) {
            stale()
        } catch (_: UncheckedIOException) {
            stale()
        } catch (_: DirectoryIteratorException) {
            stale()
        } catch (_: UnsupportedOperationException) {
            stale()
        } catch (_: SecurityException) {
            stale()
        }
    }

    // Match the isolated edition checker. Resolve only names obtained from the open directory.
    private fun copyEdition(origin: Path, snapshot: Path): Boolean {
        val remaining = inventory.toMutableMap()
        fun visit(dir: SecureDirectoryStream<Path>, target: Path): Boolean {
            val count = remaining.size
            for (entry in dir) {
                val name = entry.fileName
                val part = name.toString()
                if (name != Path.of(part) || part.isBlank() || ':' in part || '\\' in part ||
                    part.equals("builders", ignoreCase = true)) return false
                val file = target.resolve(name)
                val key = snapshot.relativize(file).joinToString("/")
                val attrs = dir.getFileAttributeView(name, BasicFileAttributeView::class.java, NOFOLLOW_LINKS)
                    ?.readAttributes() ?: return false
                when {
                    attrs.isDirectory -> {
                        if (remaining.keys.none { it.startsWith("$key/") }) return false
                        Files.createDirectory(file)
                        dir.newDirectoryStream(name, NOFOLLOW_LINKS).use { if (!visit(it, file)) return false }
                    }
                    attrs.isRegularFile -> {
                        val expected = remaining.remove(key) ?: return false
                        val hash = MessageDigest.getInstance("SHA-256")
                        dir.newByteChannel(name, setOf(READ, NOFOLLOW_LINKS)).use { channel ->
                            DigestInputStream(Channels.newInputStream(channel), hash).use { Files.copy(it, file) }
                        }
                        if (HexFormat.of().formatHex(hash.digest()) != expected) return false
                        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("r--------"))
                    }
                    else -> return false
                }
            }
            Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("r-x------"))
            return remaining.size < count
        }
        fun open(dir: SecureDirectoryStream<Path>, depth: Int): Boolean =
            if (depth == origin.nameCount) visit(dir, snapshot)
            else dir.newDirectoryStream(origin.getName(depth), NOFOLLOW_LINKS).use { open(it, depth + 1) }
        return Files.newDirectoryStream(origin.root).use {
            it is SecureDirectoryStream<Path> && open(it, 0) && remaining.isEmpty()
        }
    }
}
