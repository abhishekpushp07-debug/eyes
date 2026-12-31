package studio.ui.phone.examine

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.PhoneProfile
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Device
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.NoticeProgram
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shellNodes
import kotlin.test.assertTrue

/** What a screen reader says of it. */
internal fun SemanticsNode.spoken(): List<String> =
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
        config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }

internal fun SemanticsNode.press() = assertTrue(checkNotNull(config[SemanticsActions.OnClick].action)())

/** The glass itself, not the tape and not the question above it. */
internal fun ComposeView.touchGlass() =
    shellNodes()
        .filter { node -> SemanticsActions.OnClick in node.config }
        .last { node -> node.spoken().none { "Item 4" in it || it == ShutSample.QUESTION } }
        .press()

/** A phone in a bag that nobody has opened yet. In the bag it got a message, and behind its glass lie all the apps. */
@Suppress("MagicNumber") // Story minutes and places in a small program.
internal class ShutSample(
    follow: Boolean = false,
    minutes: Int = 16,
    locked: Boolean = true,
    /** Another tool is asked for before the code. */
    early: Boolean = false,
    /** What comes in the bag after the first message, in another conversation. */
    last: Op.Say? = null,
) {
    /** Whose pages were ever put together, seen or not. */
    val composed = mutableListOf<String>()
    private val spare = PhoneId("spare")
    private val photos = AppDef(AppId("photos"), "photos", "Photos")
    private val asked = listOf(Op.Ask(0), Op.Ask(1))
    private val program =
        NoticeProgram(
            listOf(
                Op.Enter(group),
                Op.Say(sender, Body.Text("Yours for an hour"), at(530)),
                Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "spare", "holder" to player.value)), at(540)),
                Op.Enter(chat),
                Op.Say(sender, Body.Text(HIDDEN), at(541)),
            ) + last?.let { listOf(Op.Enter(sms), it) }.orEmpty() + if (early) asked.reversed() else asked,
            follow,
        )
    private val profile =
        PhoneProfile(carrier = "North", battery = 41, grid = listOf(photos.id), dock = listOf(AppId("files")))
    private val phones =
        PhonesTable(
            listOf(
                Device(PhoneId("own"), player, listOf(group.id)),
                Device(spare, sender, listOf(chat.id, sms.id), profile = profile),
            ),
        )
    val title =
        program.title.run {
            val withPhotos =
                TitleManifest(
                    manifest.id,
                    manifest.name,
                    manifest.version,
                    manifest.engineApi,
                    seasons = manifest.seasons,
                    apps = manifest.apps + photos,
                    attention = manifest.attention,
                )
            copy(manifest = withPhotos, tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(phones)))
        }
    private val episode =
        program.episode.run {
            val code = OptionDef("The day", result = ChoiceResult.RIGHT, targets = listOf(Target.Text(CODE)))
            val opens = InteractionDef(Presentation.TOOL, "unlock", Resolution.RETRY, QUESTION, null, listOf(code))
            val later =
                InteractionDef(Presentation.TOOL, "search", Resolution.RETRY, "Where was he?", null, listOf(code))
            val pad = LockPad(LockPad.Kind.DIGITS, 4, emptyList())
            val line = StoryLine(header.season, header.episode, ops.indexOf(Op.Ask(0)))
            val lock = LockDef("glass", pad, 4, LockDef.Door.Phone(spare), line)
            val exam = Exam(spare, minutes, note = "Item 4, store room", previews = false)
            EpisodePack(header, ops, listOf(opens, later)).withTables(
                mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("own"), player))),
                mapOf(
                    ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(exam))),
                    LockTable.TABLE.name to LockTable.TABLE.encode(LockTable(listOfNotNull(lock.takeIf { locked }))),
                ),
            )
        }

    fun session() = program.session(episode, title)

    fun phone(time: VirtualDirector<TitleSession, SessionState>): PhoneInstallation {
        val apps =
            title.manifest.apps
                .map { Page(it.kind, time.director, composed) }
                .distinctBy { it.kind }
        return PhoneInstallation(
            time.director,
            title,
            Plugins(apps, listOf(Tool("unlock"), Tool("card"))),
            time.clock,
        ) {
            Services
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    /** It listens to the story by itself like every real page, and says whose phone it draws. */
    private class Page(
        override val kind: String,
        private val session: TitleSession,
        private val composed: MutableList<String>,
    ) : AppPlugin {
        override val defaultIcon = Icons.Image
        override val labelKey = kind

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val frame by session.state.collectAsState()
            val phone =
                Phones
                    .inHand(frame)
                    ?.phone
                    ?.value
                    .orEmpty()
            composed += phone
            Text("$INSIDE $kind ${route.thread?.value.orEmpty()} of $phone")
        }

        override fun badge(state: SessionState) = 0
    }

    private class Tool(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(PAD, Modifier.clickable { host.submit(Target.Text(CODE)) })
    }

    companion object {
        /** What the app brings with that phone. The colour of the wall is nowhere else. */
        val walls: PhoneSet =
            Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).run {
                eraseColor(0xFF2FC98C.toInt())
                val picture = asImageBitmap()
                PhoneSet({ picture }, ShellCueOverrides(emptyMap()), { picture })
            }

        fun at(minute: Int) = StoryInstant(StoryDate(2024, 2, 10), StoryClock(minute))

        const val CODE = "1407"
        const val PAD = "Four empty places"
        const val INSIDE = "Inside"
        const val QUESTION = "What opens it?"
        const val HIDDEN = "The shelf is empty"
    }
}
