package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import studio.apps.evidence.detail.EvidenceModels
import studio.apps.evidence.objectviewer.LocalObjectAllowance
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectViewer
import studio.apps.evidence.objectviewer.resolveHeldObject
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.PinId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.filament.FilamentScene3d
import studio.render.scene3d.filament.ScenePolicy
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import java.io.InputStream

private const val MODEL_BYTES = 700_000
private const val MINIMUM_VIEWS = 2

internal class ViewerGrant(
    val pin: PinId,
    val pc: Int,
    val model: AssetId,
    val hash: ContentHash,
    val photos: List<AssetId>,
) {
    fun read(
        requested: AssetId,
        open: (AssetId, ContentHash) -> InputStream?,
    ): ByteArray {
        require(requested == model)
        return requireNotNull(open(model, hash)?.readPackBytes(MODEL_BYTES))
    }
}

/** MountedPinDetail supplies a revealed story pin. Never guess which of two grants was acquired. */
internal fun EpisodePack.viewerGrant(
    title: TitlePack,
    held: PinId,
): ViewerGrant? {
    if (header.title != title.manifest.id || pins.none { it.id == held }) return null
    val pc = ops.indices.singleOrNull { (ops[it] as? Op.Grant)?.pin == held } ?: return null
    if ("model.$pc" !in direction) return null
    val refs = header.assetRefs.filter { it.op == pc }
    val file = refs.singleOrNull { it.kind == "model" } ?: return null
    val model = AssetId.of(file.id).getOrNull() ?: return null
    val hash = title.verifiedModelHash(file) ?: return null
    val photos = title.verifiedPhotos(refs) ?: return null
    return ViewerGrant(held, pc, model, hash, photos)
}

private fun TitlePack.verifiedModelHash(file: AssetRef): ContentHash? {
    val hash = file.hash ?: return null
    if (file.placeholder || assets[file.id] != hash) return null
    return try {
        ContentHash(hash)
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun TitlePack.verifiedPhotos(refs: List<AssetRef>): List<AssetId>? {
    val photos = refs.filter { it.kind == "image" }.map { resolve(it)?.asset ?: return null }.distinct()
    return photos.takeIf { it.size >= MINIMUM_VIEWS }
}

private fun EpisodePack.hasModelsFor(key: EpisodeKey): Boolean =
    key.title == header.title && key.season == header.season && key.episode == header.episode &&
        header.assetRefs.any { it.kind == "model" }

internal fun viewerMedia(
    title: TitlePack,
    pack: EpisodePack,
    owner: TitleSession,
    images: AppImages,
    packs: PackSource,
): EvidenceModels? {
    val comparison = images.forComparison(title, pack)
    return viewerMedia(
        title,
        pack,
        owner,
        photo = { id -> comparison(id.value) },
        renderer = { grant ->
            rememberRenderer(grant) { requested ->
                grant.read(requested) { id, expected ->
                    packs.openVerifiedMedia(title.manifest.id, id, expected).getOrNull()
                }
            }
        },
    )
}

internal fun viewerMedia(
    title: TitlePack,
    pack: EpisodePack,
    owner: TitleSession,
    photo: @Composable (AssetId) -> ImageBitmap?,
    renderer: @Composable (ViewerGrant) -> Scene3d,
): EvidenceModels? {
    val opening = owner.state.value
    val episode = opening.episode
    val playback = opening.playback
    if (!pack.hasModelsFor(episode)) return null

    fun resolve(id: PinId): ViewerGrant? {
        val current = owner.state.value
        if (current.playback != playback || current.episode != episode) return null
        return pack.viewerGrant(title, id)
    }

    return EvidenceModels({ id -> resolve(id)?.pin?.value }) { entryKey ->
        val grant = remember(entryKey) { PinId.of(entryKey).getOrNull()?.let(::resolve) }
        if (grant != null) {
            key(grant) {
                val scene = renderer(grant)
                // Retain the decoded images for this detail, including across viewport changes.
                var loaded by remember { mutableStateOf<ObjectPin?>(null) }
                val pin = loaded
                if (pin == null) {
                    val pixels = grant.photos.mapNotNull { id -> photo(id)?.let { id to it } }.toMap()
                    if (pixels.size == grant.photos.size) {
                        val ready = pack.resolveHeldObject(grant.pin, scene, pixels, owner, grant.pc)
                        if (ready != null) SideEffect { loaded = ready }
                    }
                } else {
                    ObjectViewer({ pin })
                }
            }
        }
    }
}

/** One scene for one thing on the screen, closed when it leaves. [read] gives the bytes of its model. */
@Composable
internal fun rememberRenderer(
    thing: Any,
    read: (AssetId) -> ByteArray,
): Scene3d {
    val context = LocalContext.current.applicationContext
    val tier = rememberUpdatedState(LocalDeviceTier.current)
    val level = rememberUpdatedState(LocalObjectAllowance.current)
    val background = rememberUpdatedState(Studio.colors.surface0.toArgb())
    val scene =
        remember(context, thing) {
            TierScene({ tier.value }) { selected ->
                FilamentScene3d(
                    context,
                    read,
                    reference = selected == DeviceTier.HIGH,
                    floor = selected == DeviceTier.LOW,
                    policy = ScenePolicy(allowance = { level.value }, background = { background.value }),
                )
            }
        }
    DisposableEffect(scene) { onDispose(scene::close) }
    return scene
}

/** The pin retains this handle. A tier override takes effect only when the next viewer opens. */
internal class TierScene<T>(
    private val tier: () -> DeviceTier,
    private val create: (DeviceTier) -> T,
) : Scene3d,
    AutoCloseable where T : Scene3d, T : AutoCloseable {
    private var selected = tier()
    private var renderer by mutableStateOf(create(selected))
    private var closed = false
    override val availability get() = renderer.availability

    override fun open(model: ModelRef): Viewer3d = current().open(model)

    override fun openPlace(place: PlaceScene): PlaceViewer = current().openPlace(place)

    private fun current(): T {
        val next = tier()
        if (!closed && selected != next) {
            renderer.close()
            renderer = create(next)
            selected = next
        }
        return renderer
    }

    override fun close() {
        if (closed) return
        closed = true
        renderer.close()
    }
}
