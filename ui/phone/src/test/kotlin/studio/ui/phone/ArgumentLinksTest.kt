package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ArgumentLinks
import studio.ui.phone.shell.InstalledRoutes
import studio.ui.phone.shell.messageRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArgumentLinksTest {
    private val incoming = listOf(Op.Enter(chat), Op.Say(sender, Body.Text(TEXT)))
    private val program = NoticeProgram(incoming, follow = false)
    private val chosen = mutableListOf<Target>()
    private var pinned = false

    private fun active(
        title: TitlePack = program.title,
        body: Body = Body.Text(TEXT),
    ): VirtualDirector<TitleSession, SessionState> {
        val answer = OptionDef("Show", targets = listOf(Target.Thread(chat.id)))
        val cross = InteractionDef(Presentation.TOOL, "cross", Resolution.RETRY, "Find", null, listOf(answer))
        val ask = program.episode.ops.indexOfFirst { it is Op.Ask }
        val fields = mapOf("choice.$ask" to JsonObject(emptyMap()))
        val ops = program.episode.ops.map { if (it is Op.Say) it.copy(body = body) else it }
        val episode = EpisodePack(program.episode.header, ops, listOf(cross), direction = fields)
        return VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = worker)
            },
            { it.state },
        ).also { time ->
            time.advance(START)
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            owner.intent(
                Intent.Unlock(
                    owner.state.value.director.notices
                        .single(),
                ),
            )
            time.advanceUntilIdle()
        }
    }

    @Test
    fun onlyTheWaitingSlotCanReceiveARevealedRowAndNothingIsSubmitted() {
        active().use { time ->
            val owner = time.director
            val original = owner.state.value
            val seq =
                original.view
                    .items(chat)
                    .single()
                    .seq
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            check(links.message(chat.id, seq) == null)
            val binding = checkNotNull(links.find(original, chosen::add))
            check(pinned && links.offer(Target.Thread(group.id)) == null)
            check(links.message(chat.id, seq.inc()) == null)
            val select = checkNotNull(links.message(chat.id, seq))
            owner.intent(Intent.Focus(null))
            time.advanceUntilIdle()
            check(select() && !pinned && !select())
            check(chosen.single() == Target.Message(chat.id, TEXT))
            binding.close()
            time.advanceUntilIdle()
            check(owner.state.value.committedInputs == original.committedInputs)
        }
    }

    @Test
    fun backReplacementAndDisposalRetireTheWholeConversationAction() {
        active().use { time ->
            val owner = time.director
            val frame = owner.state.value
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            val target = Target.Thread(chat.id)
            val first = checkNotNull(links.find(frame, chosen::add))
            val stale = checkNotNull(links.offer(target))
            check(links.resume() && !pinned && !stale())
            val replacement = checkNotNull(links.find(frame, chosen::add))
            first.close()
            check(!stale() && checkNotNull(links.offer(target))())
            check(chosen.single() == target)
            replacement.close()
            val pending = checkNotNull(links.find(frame, chosen::add))
            val last = checkNotNull(links.offer(target))
            pending.close()
            check(!last() && links.offer(target) == null && !links.resume())
            time.advanceUntilIdle()
            check(owner.state.value.committedInputs == frame.committedInputs)
        }
    }

    @Test
    fun seedMessagesNeedAGrantedFileAndNeverExposePrivateContactOrTranscriptText() {
        for (granted in listOf(false, true)) {
            val media = Body.Media("voice", caption = TEXT, transcript = PRIVATE_WORDS)
            active(archive(granted), media).use { time ->
                val owner = time.director
                val frame = owner.state.value
                val view = checkNotNull(frame.argumentView(checkNotNull(frame.interaction)))
                check(
                    view.evidence.none { (target, label) ->
                        PRIVATE_TITLE in label || PRIVATE_WORDS in label || EXCERPT in label ||
                            (target is Target.Message && PRIVATE_WORDS in target.fragment)
                    },
                )
                check(view.evidence.any { (target, name) -> target == Target.Thread(chat.id) && name == MASK })
                check(owner.argumentFiles(frame).any { file -> file.passages.any { it.second == EXCERPT } } == granted)
                val links = ArgumentLinks(owner, { pinned = it }, { pinned })
                val binding = checkNotNull(links.find(frame, chosen::add))
                check(links.offer(Target.Thread(group.id)) == null)
                val offered = links.message(group.id, SEED)
                check((offered != null) == granted)
                if (offered != null) {
                    check(offered() && chosen.single() == Target.Message(group.id, EXCERPT))
                }
                binding.close()
            }
        }
    }

    @Test
    fun aRevealedArchiveGoesToFilesWithoutOpeningAChatOrGuessingAnAddress() {
        for (granted in listOf(false, true)) {
            val title = archive(granted)
            val files =
                title.manifest.apps
                    .single { it.kind == "files" }
                    .id
            val hosts = title.cast.threads.associate { it.id to it.host }
            val installed = InstalledRoutes(hosts.values.toSet() + files, hosts)
            val noReader = InstalledRoutes(hosts.values.toSet(), hosts)
            active(title).use { time ->
                val owner = time.director
                val frame = owner.state.value
                val expected = if (granted) AppRoute(files, at = SEED.toLong()) else null
                check(owner.messageRoute(frame, title, installed, group.id, SEED) == expected)
                check(owner.messageRoute(frame, title, installed, group.id, SEED.dec()) == null)
                check(owner.messageRoute(frame, title, noReader, group.id, SEED) == null)
                val row =
                    frame.view
                        .items(chat)
                        .filterIsInstance<Item.Bubble>()
                        .single()
                val direct = AppRoute(hosts.getValue(chat.id), chat.id, row.seq.toLong())
                check(owner.messageRoute(frame, title, installed, chat.id, row.seq) == direct)
                check(owner.messageRoute(frame.copy(), title, installed, group.id, SEED) == null)
            }
        }
    }

    @Test
    fun twoFilesCannotClaimTheSameSearchAddress() {
        val source = archive(granted = true)
        val directory = checkNotNull(source.files)
        val original = directory.files.single()
        val duplicate = original.copy(id = AssetId("another"))
        val title = source.copy(files = FileDirectory(directory.folders, listOf(original, duplicate)))
        val hosts = title.cast.threads.associate { it.id to it.host }
        val installed =
            InstalledRoutes(
                title.manifest.apps
                    .map { it.id }
                    .toSet(),
                hosts,
            )
        active(title).use { time ->
            val owner = time.director
            val frame = owner.state.value
            check(owner.revealedFiles(frame)?.files == listOf(original, duplicate))
            check(owner.messageRoute(frame, title, installed, group.id, SEED) == null)
        }
    }

    @Test
    fun aLiveReplyInAChatWithARestrictedArchiveStillOpensTheConversation() {
        val base = archive(granted = false)
        val directory = checkNotNull(base.files)
        val old = directory.files.single().copy(source = FileContent.OldChat(chat.id))
        val title = base.copy(files = FileDirectory(directory.folders, listOf(old)))
        val hosts = title.cast.threads.associate { it.id to it.host }
        val installed =
            InstalledRoutes(
                title.manifest.apps
                    .map { it.id }
                    .toSet(),
                hosts,
            )
        active(title).use { time ->
            val owner = time.director
            val frame = owner.state.value
            val row =
                frame.view
                    .items(chat)
                    .filterIsInstance<Item.Bubble>()
                    .single()
            val direct = AppRoute(hosts.getValue(chat.id), chat.id, row.seq.toLong())
            check(owner.messageRoute(frame, title, installed, chat.id, row.seq) == direct)
        }
    }

    @Test
    fun anOrdinaryEarlierMessageIsAttachableWithoutBorrowingAnArchiveGrant() {
        val shared = archive(granted = false, kind = ThreadKind.CHAT)
        val released = archive(granted = true, kind = ThreadKind.CHAT)
        val directory = checkNotNull(released.files)
        val file = directory.files.single()
        val ambiguous = released.copy(files = FileDirectory(directory.folders, listOf(file, file.copy(id = AssetId("other")))))
        checkSeed(shared.copy(files = null), ordinary = true, available = true)
        checkSeed(shared, ordinary = false, available = false)
        checkSeed(released, ordinary = false, available = true)
        checkSeed(ambiguous, ordinary = false, available = false)
    }

    private fun checkSeed(
        title: TitlePack,
        ordinary: Boolean,
        available: Boolean,
    ) {
        active(title).use { time ->
            val owner = time.director
            val frame = owner.state.value
            val prompt = checkNotNull(frame.interaction)
            val view = checkNotNull(owner.argumentView(frame, prompt))
            val message = Target.Message(group.id, EXCERPT)
            check(view.evidence.any { it.first == message } == ordinary)
            check(owner.argumentView(frame.copy(), prompt) == null)
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            val selection = mutableListOf<Target>()
            val binding = checkNotNull(links.find(frame, selection::add))
            check((links.offer(Target.Thread(group.id)) != null) == ordinary)
            check((links.offer(message) != null) == available)
            val offered = links.message(group.id, SEED)
            check((offered != null) == available)
            if (offered != null) check(offered() && selection.single() == message)
            check(owner.state.value.committedInputs == frame.committedInputs)
            binding.close()
        }
    }

    private fun archive(
        granted: Boolean,
        kind: ThreadKind = ThreadKind.ARCHIVE,
    ): TitlePack {
        val base = program.title
        val threads =
            base.cast.threads.map { thread ->
                val role =
                    when (thread.id) {
                        chat.id -> ThreadKind.UNKNOWN_NUMBER
                        group.id -> kind
                        else -> return@map thread
                    }
                ThreadDef(
                    thread.id,
                    thread.written,
                    role,
                    PRIVATE_TITLE,
                    thread.host,
                    thread.members,
                    preexisting = true,
                )
            }
        val seed = SeedEntry(SEED.toLong(), group.id, StoryInstant(MINUTE), sender, EXCERPT)
        val header = program.episode.header
        val details = FileDetails(FOLDER, "Past messages", header.date)
        val rule = if (granted) FileVisibility.Always else FileVisibility.Granted(PinId("P01"), header.season)
        val file = FileDef(AssetId("old-chat"), details, FileContent.OldChat(group.id), rule)
        return base.copy(
            cast = Cast(base.cast.contacts, threads),
            seeds = SeedHistory(listOf(seed)),
            files = FileDirectory(listOf(FileFolder(FOLDER, "Files")), listOf(file)),
        )
    }

    private companion object {
        const val MINUTE = 1L
        const val SEED = -1
        const val PRIVATE_TITLE = "Private title"
        const val PRIVATE_WORDS = "Unopened transcript"
        const val EXCERPT = "A gated archive"
        const val FOLDER = "records"
        const val MASK = "••••"
        const val START = 0L
        const val TEXT = "At the station"
    }
}
