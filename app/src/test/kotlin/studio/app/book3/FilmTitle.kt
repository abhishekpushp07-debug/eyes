package studio.app.book3

import android.app.ActivityManager
import android.graphics.SurfaceTexture
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.robolectric.Shadows.shadowOf
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.action
import studio.app.findRow
import studio.app.labels
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.Hash
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import studio.testkit.Fixtures
import java.io.File

/**
 * A title with two real films in a feed, which no compiled fixture has yet. It lies where a delivered title lies, because
 * films and recordings are only opened out of a verified folder.
 */
@Suppress("MagicNumber") // The lengths of two small films, a day and its minutes.
internal object FilmTitle {
    val ID = TitleId("two-films")
    val feed = AppId("square")
    val chat = AppId("chat")
    const val FIRST = "The yard this morning"
    const val SECOND = "The street at noon"
    private val season = SeasonId("s1")
    private val day = StoryDate(2030, 3, 1)
    private val ann = Contact(ContactId("ann"), "Ann")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val posts = ThreadId("posts")
    private val talk = ThreadId("talk")
    private val both = listOf(ann.id, me.id)
    private val sizes = mapOf("yard" to FilmSize(96, 24, 64, 36), "street" to FilmSize(60, 30, 64, 36))
    private val films =
        sizes.keys.associateWith { Fixtures.bytes("media/video/src/test/resources/films/$it.mp4") }
    private val manifest =
        TitleManifest(
            ID,
            "Two Films",
            1,
            EngineApi.CURRENT,
            seasons = listOf(SeasonDef(season, "One", listOf(EpisodeRef(EpisodeId("e1"), 1, "e1.story")))),
            apps = listOf(AppDef(feed, "social", "Square"), AppDef(chat, "chat", "Chat")),
        )
    private val cast =
        Cast(
            listOf(ann, me),
            listOf(
                ThreadDef(posts, "Ann", ThreadKind.APP, "Ann", feed, both),
                ThreadDef(talk, "Ann", ThreadKind.CHAT, "Ann", chat, both),
            ),
        )
    private val title =
        TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            films.mapValues { (_, bytes) -> Hash.sha256(bytes).hex },
            false,
        )

    fun install(files: File) {
        val media = films.values.associate { "assets/${Hash.sha256(it).hex}" to it }
        val all = media + ("title.pack" to title.encode()) + ("${season.value}/e01.pack" to PackCodec.V1.encode(pack()))
        val index =
            buildJsonObject {
                put("title", ID.value)
                put("version", manifest.version)
                put("engineApi", manifest.engineApi)
                putJsonArray("files") {
                    for ((path, bytes) in all) {
                        addJsonObject {
                            put("path", path)
                            put("size", bytes.size)
                            put("sha256", Hash.sha256(bytes).hex)
                        }
                    }
                }
            }
        for ((path, bytes) in all + ("index.json" to index.toString().encodeToByteArray())) {
            File(files, "titles/${ID.value}/$path").apply { parentFile?.mkdirs() }.writeBytes(bytes)
        }
    }

    private fun pack(): EpisodePack {
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(posts)),
                say(FIRST, 12),
                say(SECOND, 13),
                Op.Enter(OpContext.InThread(talk)),
                say("Did you see them?", 14),
                Op.Lock("Night", true),
            )
        val defs =
            sizes.map { (id, size) ->
                val strip = FilmStrip(AssetId("$id-sheet"), 5, 4)
                FilmDef(AssetId(id), size, FilmStills(AssetId("$id-poster"), strip))
            }
        val reels =
            defs.mapIndexed { at, film ->
                Reel(film.id.value, StoryLine(season, 1, at.inc()), film.id, film.stills.poster, "Nobody is there")
            }
        val tables =
            mapOf(
                SocialTable.TABLE.name to SocialTable.TABLE.encode(SocialTable(reel = reels)),
                FilmTable.TABLE.name to FilmTable.TABLE.encode(FilmTable(defs)),
            )
        // A film whose stills are not in the pack is a post like any other. These are named, and nobody draws them.
        val sheets =
            defs.map {
                val sheet = it.stills.strip.sheet.value
                AssetRef(sheet, "image", placeholder = false, hash = Hash.sha256(sheet.encodeToByteArray()).hex)
            }
        val header = PackHeader(ID, season, 1, "Two Films", day, "", assetRefs = sheets)
        return EpisodePack(header, ops).withTables(tables)
    }

    private fun say(
        text: String,
        hour: Int,
    ) = Op.Say(ann.id, Body.Text(text), StoryInstant(day, StoryClock(hour * 60)))
}

/** The library with [FilmTitle] on a phone with 4 GB, of which docs/book3/screens.toml speaks. */
internal class FilmApp : FrameApp() {
    override fun onCreate() {
        super.onCreate()
        val memory = ActivityManager.MemoryInfo().apply { totalMem = FOUR_GB }
        shadowOf(getSystemService(ActivityManager::class.java)).setMemoryInfo(memory)
        CountedDecoders.reset()
        FilmTitle.install(filesDir)
    }

    private companion object {
        const val FOUR_GB = 4_000_000_000L
    }
}

internal fun SlicePlayer.enter(title: TitleId) {
    if ((host.state.value as? RootState.InTitle)?.titleId == title) return
    advanceUntil("library") { host.startup.value != null && host.state.value is RootState.Hub }
    host.open(title)
    advanceUntil("title") { host.state.value is RootState.InTitle && host.title.value != null }
}

/** A film over a conversation: he comes from the chat to the feed and touches the first post. */
internal fun SlicePlayer.reel() {
    enter(FilmTitle.ID)
    session.intent(Intent.Unlock())
    for (app in listOf(FilmTitle.feed, FilmTitle.chat, FilmTitle.feed)) {
        session.intent(Intent.Route("app/${app.value}", null, state.playback))
        settle(OPENING)
    }
    press("reel", findRow { row -> row.action() != null && row.labels().any { FilmTitle.FIRST in it } })
}

/** Without a real screen Android never says that the window of a film is there. */
internal fun SlicePlayer.showWindows(): Unit =
    root.windows().filter { it.tag == null }.forEach { window ->
        window.tag = window
        window.surfaceTextureListener?.onSurfaceTextureAvailable(
            SurfaceTexture(NO_TEXTURE),
            window.width,
            window.height,
        )
    }

private fun View.windows(): Sequence<TextureView> =
    when (this) {
        is TextureView -> sequenceOf(this)
        is ViewGroup -> (FIRST_CHILD until childCount).asSequence().flatMap { getChildAt(it).windows() }
        else -> emptySequence()
    }

internal const val OPENING = 26
private const val FIRST_CHILD = 0
private const val NO_TEXTURE = 0
