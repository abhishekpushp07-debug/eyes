// Names, hours, sizes and colours are samples.
@file:Suppress("MagicNumber")

package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.LockWidgetDef
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalPhoneSets
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.look
import kotlin.test.assertTrue

/**
 * Three phones as the compiler packs them, and one of them on the screen: a dark one, a light one and a dark one of another
 * colour, each with a wall, a carrier, a charge and an order of its own.
 */
internal class ThreePhones(
    opening: Int = 540,
    taken: Int = opening + 5,
    later: (StoryInstant) -> List<Op> = { emptyList() },
) {
    private val midnight = StoryInstant(20_000L * 1_440L)
    private val first = midnight + opening.toLong()
    private val change = midnight + taken.toLong()
    private val apps = listOf("chat", "messages", "files", "ledger").map(::AppId)
    private val ash =
        PhoneProfile("Ash", AssetId("sea"), carrier = "North", battery = 64, grid = apps, case = "#3F7CB8")
    private val kit =
        PhoneProfile(
            "Kit",
            AssetId("field"),
            dark = false,
            tokens = mapOf("accent" to "#8A3324", "onAccent" to "#FFFFFF", "bubbleOut" to "#F6DDD2"),
            carrier = "Hill",
            battery = 91,
            grid = apps.reversed(),
            widgets = listOf(LockWidgetDef("due", "Friday")),
            case = "#B8683C",
        )
    private val nana =
        PhoneProfile(
            "Nana",
            AssetId("dusk"),
            tokens = mapOf("accent" to "#E8B4F0", "onAccent" to "#3B1244", "bubbleOut" to "#4A2A55"),
            carrier = "Coast",
            battery = 17,
            grid = apps.drop(2) + apps.take(2),
            case = "#8E63B5",
        )
    val devices =
        listOf(ash, kit, nana).map { Device(PhoneId(it.owner.lowercase()), sender, emptyList(), profile = it) }
    private val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "kit", "holder" to sender.value))
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Are you coming?"), first),
            Op.Sys(turn, change),
            Op.Say(sender, Body.Text("I am here"), change + -3),
            Op.Say(sender, Body.Text("Where are you?"), change),
        ) + later(change)

    /** The first line after the change has waited for it. */
    private val away = PhoneTurns.Away(PhoneId("kit"), 3, 3)
    val program = NoticeProgram(ops, follow = true, opening = first)
    val title =
        program.title.copy(lexicon = program.title.lexicon + ("due" to "Due {value}")).with(devices)
    val heard = mutableListOf<String>()

    /** Every title for which apps and tools were made. */
    val installed = mutableListOf<TitlePack>()

    /** The language in which he plays, and what each phone looks and sounds like. */
    var words: Lexicon = Words.of(null)
    var sets: @Composable (PhoneProfile) -> PhoneSet = { set(it) }

    lateinit var installation: PhoneInstallation

    fun onPhone(
        phone: PhoneId?,
        title: TitlePack = this.title,
        button: (@Composable () -> Unit)? = null,
        reduced: Boolean = false,
        before: (VirtualDirector<TitleSession, SessionState>) -> Unit = {},
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) {
        val turns =
            phone?.let {
                mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(it, sender, listOf(away))))
            }
        val episode = if (turns == null) program.episode else program.episode.withTables(turns)
        program.session(episode, title).use { time ->
            time.advanceUntilIdle()
            before(time)
            val shown = listOf(Icons.ChatBubble, Icons.Send, Icons.Folder, Icons.Grid)
            val plugins = Plugins(apps.zip(shown) { app, icon -> Talk(app.value, icon) }, listOf(Card))
            val tools = PhoneTools(time.clock, button = button)
            val install = { phone: TitlePack -> plugins.also { installed += phone } }
            installation = PhoneInstallation(time.director, title, install, tools) { Handle }
            withShell({
                CompositionLocalProvider(
                    LocalPhoneSets provides sets,
                    LocalStudioLexicon provides words,
                ) {
                    StudioTheme(title.manifest.phone, reduceMotion = reduced) {
                        StoryPhone(installation, { null }, {
                            heard +=
                                it
                        }, {})
                    }
                }
            }) { view ->
                view.resizeShell(WIDTH, HEIGHT)
                view.settleShell(SETTLE)
                check(time, view)
            }
        }
    }

    @Composable
    fun set(look: PhoneProfile): PhoneSet =
        remember(look) {
            heard += "set of ${look.owner}"
            val picture = wall(look.wallpaper?.value)
            PhoneSet({ picture }, sounds.getValue(look.wallpaper?.value.orEmpty()), { picture })
        }

    private val sounds =
        mapOf("sea" to Sounds.pin, "field" to Sounds.card, "dusk" to Sounds.right)
            .mapValues { ShellCueOverrides(mapOf("lock" to it.value, "unlock" to it.value)) }

    private fun wall(name: String?): ImageBitmap {
        val (top, bottom) =
            when (name) {
                "sea" -> 0xFF12384F.toInt() to 0xFF2F8C8C.toInt()
                "field" -> 0xFFF3D9A4.toInt() to 0xFFC98B4B.toInt()
                else -> 0xFF2A1636.toInt() to 0xFFB0567A.toInt()
            }
        val picture = Bitmap.createBitmap(1, 2, Bitmap.Config.ARGB_8888)
        picture.setPixel(0, 0, top)
        picture.setPixel(0, 1, bottom)
        return Bitmap.createScaledBitmap(picture, 90, 160, true).asImageBitmap()
    }

    companion object {
        const val WIDTH = 360
        const val HEIGHT = 640
        const val SETTLE = 60
    }
}

internal fun TitlePack.with(phones: List<Device>): TitlePack =
    copy(tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(phones))))

internal fun ComposeView.pixels(): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

internal fun ComposeView.picture() = pixels().asImageBitmap()

/** The one button that says [words]. */
internal fun ComposeView.press(words: String) {
    val button = shellNodes().single { SemanticsActions.OnClick in it.config && it.says(words) }
    assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
}

/** The row on the lock screen opens its conversation. */
internal fun VirtualDirector<TitleSession, SessionState>.open(
    view: ComposeView,
    row: String,
) {
    view.press(row)
    advance(1)
    view.settleShell(ThreePhones.SETTLE)
}

internal fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }

private object Handle : PlaybackServices {
    override fun close() = Unit
}

/** A conversation in the colours that every app of the phone takes from the theme. */
private class Talk(
    override val kind: String,
    override val defaultIcon: ImageVector,
) : AppPlugin {
    override val labelKey = "inbox"

    override fun badge(state: SessionState) = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val colors = Studio.colors
        Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
            BasicText("Jo", style = Studio.type.title.copy(color = colors.onSurfaceHigh))
            val accent =
                "accent #" +
                    colors.accent
                        .toArgb()
                        .toUInt()
                        .toString(16)
            for ((words, ground, ink) in listOf(
                Triple("Are you coming?", colors.bubbleIn, colors.onBubbleIn),
                Triple("On my way", colors.bubbleOut, colors.onBubbleOut),
                Triple(accent, colors.accent, colors.onAccent),
            )) {
                BasicText(words, Modifier.background(ground).padding(12.dp), Studio.type.body.copy(ink))
            }
        }
    }
}

private object Card : SurfacePlugin {
    override val kind = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) = Unit
}
