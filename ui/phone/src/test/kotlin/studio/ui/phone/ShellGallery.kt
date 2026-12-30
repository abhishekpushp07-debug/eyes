// Window sizes, badges, synthetic labels and clock positions are fixed visual test inputs.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.kit.LocalOpenSettings
import studio.ui.kit.Studio
import studio.ui.kit.components.Banner
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.notify.noticeShade
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.shell.HomeLayout
import studio.ui.phone.shell.IconContent
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.SystemPrompt
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.WallpaperPalette
import studio.ui.phone.shell.homeBadge
import studio.ui.phone.shell.homePill
import studio.ui.phone.shell.homeScreen
import studio.ui.phone.shell.installedDialog
import studio.ui.phone.shell.installedScene
import studio.ui.phone.shell.launcher
import studio.ui.phone.shell.statusBar
import studio.ui.phone.shell.tileTints
import studio.ui.phone.shell.wallpaper

internal enum class GalleryPage { HOME, NOTICE, APP, SHADE, DIALOG, SCENE }

internal object ShellGallery {
    private val ids =
        Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().filter {
            it.isNotBlank()
        }
    val primary by lazy { title(ids.first()) }
    val mini by lazy { title(ids.last()) }

    private fun title(id: String) =
        checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())

    private val scene by lazy {
        val pack = Fixtures.bytes("build/titles/${ids.first()}/s1/e04.pack")
        val episode = checkNotNull(PackCodec.V1.decode(pack).getOrNull())
        episode.ops.filterIsInstance<Op.Scene>().first()
    }

    @Composable
    fun backdrop(
        image: ImageBitmap? = null,
        layer: WallpaperLayer = WallpaperLayer.Home,
    ) {
        val ink = Studio.colors
        wallpaper({ image }, WallpaperPalette(ink.surface3, ink.surface0, ink.scrim, 12.dp), layer)
    }

    @Composable
    fun launcher(title: TitlePack): HomeLayout {
        val badges = listOf(0, 3, 12)
        val ink = Studio.colors
        val apps = title.manifest.apps
        val tints = ink.tileTints()
        val icons =
            apps
                .mapIndexed { index, app ->
                    val vector =
                        when (app.kind) {
                            "chat" -> Icons.Phone
                            "messages" -> Icons.Send
                            "files" -> Icons.Folder
                            "ledger" -> Icons.File
                            "recorder" -> Icons.Mic
                            else -> Icons.Pin
                        }
                    val content =
                        IconContent(mutableStateOf(badges[index % badges.size]), tints[index % tints.size]) {
                            Icon(vector, null, Modifier.size(32.dp), ink.onAccent)
                        }
                    app.id to content
                }.toMap()
        return title.manifest.phone.launcher(apps, icons)
    }

    @Composable
    fun home(title: TitlePack) = home(launcher(title))

    @Composable
    fun home(layout: HomeLayout) {
        val style = Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh)
        homeScreen(layout, style, {}, { backdrop() }) { homeBadge(it) }
    }

    @Composable
    fun clock(
        late: Boolean = false,
        count: Int = 1,
    ) {
        val instant = StoryInstant(StoryDate(2024, 2, 10), StoryClock(if (late) 1422 else 360))
        val profile = StatusProfile(primary.manifest.phone.carrier, if (late) 61 else 100, instant)
        val glyphs = listOf(Icons.Bell, Icons.Clock, Icons.Lock)
        statusBar(
            mutableStateOf(instant),
            profile,
            Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh),
            Modifier,
        ) {
            glyphs.take(count).forEach { Icon(it, null, Modifier.size(16.dp)) }
        }
    }

    @Composable
    fun scene(
        beats: Int = Int.MAX_VALUE,
        pin: Boolean = false,
    ) {
        val place = scene.place
        val pins = if (pin) persistentListOf(PinId("P01")) else persistentListOf()
        val state =
            SceneUi(
                place,
                primary.places[place.value],
                scene.at?.clock,
                scene.beats.take(beats).toPersistentList(),
                pins,
            )
        val advance = primary.lexicon[LexKeys.SCENE_ADVANCE] ?: Studio.lexicon.text(LexKeys.SCENE_ADVANCE)
        installedScene(state, advance, sheet = false) {}
    }

    @Composable
    fun notice(row: Int = 0) {
        val name = listOf("Jo Carter", "Jo Carter", "Workshop")[row]
        val line = listOf("Are you on your way?", "We’re upstairs.", "The meeting moved.")[row]
        Banner({ Icon(Icons.Phone, null) }, name, line, "Messages", Modifier.padding(8.dp))
    }

    @Composable
    fun shade(
        fraction: Float = 1f,
        empty: Boolean = false,
    ) {
        val style = rememberNoticeTheme(PhoneTitle(primary)) { backdrop() }.shade("10 Feb 2024")
        val messages: NoticeTarget =
            NoticeTarget.Open(
                OpContext.InApp(
                    primary.manifest.apps
                        .first()
                        .id,
                ),
            )
        val reminders: NoticeTarget =
            NoticeTarget.Open(
                OpContext.InApp(
                    primary.manifest.apps
                        .last()
                        .id,
                ),
            )
        val groups =
            if (empty) {
                emptyList()
            } else {
                listOf(
                    listOf(
                        Arrival(3L, messages, "Jo Carter", "Are you on your way?"),
                        Arrival(2L, messages, "Jo Carter", "We’re upstairs."),
                    ),
                    listOf(Arrival(1L, reminders, "Workshop", "The meeting moved.")),
                )
            }
        CompositionLocalProvider(LocalOpenSettings provides {}) {
            noticeShade(style, { groups }, { fraction }, { clock() }) {}
        }
    }

    @Composable
    fun prompt(long: Boolean = true) {
        val colors = Studio.colors
        val permission = "Show message previews while the phone is locked, including new contacts.\n\nAllow?"
        val question = if (long) permission else "Share this photo?"
        val actions = if (long) listOf("Allow", "Not now") else listOf("Share", "Save a copy", "Cancel")
        Box(Modifier.fillMaxSize().background(colors.scrim).padding(24.dp), contentAlignment = Alignment.Center) {
            val name = if (long) "Messages" else "Phone"
            val icon = if (long) Icons.Send else Icons.Lock
            installedDialog(
                SystemPrompt(name, question, actions),
                { Icon(icon, null, Modifier.size(32.dp), colors.accent) },
            ) {}
        }
    }

    @Composable
    fun app() {
        Column(
            Modifier.fillMaxSize().background(Studio.colors.surface1).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Messages", style = Studio.type.title)
            notice()
            notice(2)
        }
    }

    /** Use the installed card's actual type, inset and wrapping over the launcher. */
    @Composable
    private fun floatingNotice(title: TitlePack) {
        val theme = rememberNoticeTheme(PhoneTitle(title)) { backdrop() }
        val context =
            OpContext.InApp(
                title.manifest.apps
                    .first()
                    .id,
            )
        val row = Arrival<NoticeTarget>(1L, NoticeTarget.Open(context), "Jo Carter", "Are you on your way?")
        noticeCard(NoticeGroup(row, 1), theme.alert, announce = true) {}
    }

    @Composable
    fun page(
        page: GalleryPage,
        title: TitlePack = primary,
    ) {
        val background = if (page == GalleryPage.SCENE) Color.Transparent else Studio.colors.surface0
        Column(Modifier.fillMaxSize().background(background)) {
            if (page != GalleryPage.SCENE) clock()
            Box(Modifier.weight(1f)) {
                when (page) {
                    GalleryPage.APP, GalleryPage.DIALOG -> app()
                    GalleryPage.SCENE -> scene()
                    else -> home(title)
                }
                if (page == GalleryPage.NOTICE) floatingNotice(title)
                if (page == GalleryPage.DIALOG) prompt()
            }
            if (page != GalleryPage.SCENE) homePill("Home", Studio.colors.onSurfaceHigh) {}
        }
        if (page == GalleryPage.SHADE) shade()
    }
}
