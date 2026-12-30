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
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.ArgumentArchive.EXCERPT
import studio.ui.phone.ArgumentArchive.PRIVATE_TITLE
import studio.ui.phone.ArgumentArchive.SEED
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
        questions: Int = 1,
    ): VirtualDirector<TitleSession, SessionState> {
        val answer = OptionDef("Show", targets = listOf(Target.Thread(chat.id)))
        val asks =
            List(questions) {
                InteractionDef(Presentation.TOOL, "cross", Resolution.RETRY, "Find $it", null, listOf(answer))
            }
        val ask = program.episode.ops.indexOfFirst { it is Op.Ask }
        val fields = asks.indices.associate { "choice.${ask + it}" to JsonObject(emptyMap()) }
        val told = program.episode.ops.map { if (it is Op.Say) it.copy(body = body) else it }
        val ops = told.take(ask) + asks.indices.map(Op::Ask) + told.drop(ask.inc())
        val episode = EpisodePack(program.episode.header, ops, asks, direction = fields)
        return VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = worker)
            },
            { it.state },
        ).also { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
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
            check(chosen.single() == Target.Message(chat.id, TEXT, seq))
            binding.close()
            time.advanceUntilIdle()
            check(owner.state.value.committedInputs == original.committedInputs)
        }
    }

    /** On his way to a paper he saves a line for himself. He still looks for the paper. */
    @Test
    fun whoSavesALineOnHisWayStillFindsTheSlotWaiting() {
        active().use { time ->
            val owner = time.director
            val frame = owner.state.value
            val row = frame.view.items(chat).single()
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            val binding = checkNotNull(links.find(frame, chosen::add))
            val select = checkNotNull(links.message(chat.id, row.seq))
            owner.intent(Intent.Play(Input.SavePin(chat.id, row.seq)))
            time.advanceUntilIdle()
            check(owner.state.value.view !== frame.view)
            checkNotNull(links.message(chat.id, row.seq)) { "The row offers nothing any more" }
            check(select() && chosen.single() == Target.Message(chat.id, TEXT, row.seq))
            binding.close()
        }
    }

    /** Meanwhile his question is over and another one waits. What he finds now was not meant for that one. */
    @Test
    fun aPaperForAQuestionThatIsOverLandsNowhere() {
        active(questions = 2).use { time ->
            val owner = time.director
            val frame = owner.state.value
            val row = frame.view.items(chat).single()
            val target = Target.Thread(chat.id)
            val links = ArgumentLinks(owner, { pinned = it }, { pinned })
            val binding = checkNotNull(links.find(frame, chosen::add))
            val select = checkNotNull(links.offer(target))
            owner.intent(Intent.Play(Input.Submit(checkNotNull(frame.interaction).index, target)))
            time.advanceUntilIdle()
            check(
                owner.state.value.interaction
                    ?.index == 1,
            ) { "The next question does not wait" }
            check(links.message(chat.id, row.seq) == null && links.offer(target) == null) { "A row offers itself" }
            check(!select() && chosen.isEmpty()) { "It landed: $chosen" }
            binding.close()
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
                    check(offered() && chosen.single() == Target.Message(group.id, EXCERPT, SEED))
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
        val ambiguous =
            released.copy(
                files = FileDirectory(directory.folders, listOf(file, file.copy(id = AssetId("other")))),
            )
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
            val message = Target.Message(group.id, EXCERPT, SEED)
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
    ): TitlePack = ArgumentArchive.create(program, granted, kind)

    private companion object {
        const val PRIVATE_WORDS = "Unopened transcript"
        const val MASK = "••••"
        const val TEXT = "At the station"
    }
}
