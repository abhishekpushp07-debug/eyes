package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryLine
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EarlierEpisodesTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()
    private val sender =
        fixture.cast.contacts
            .single { it.kind == ContactKind.PERSON }
            .id
    private val name =
        fixture.cast.contacts
            .single { it.id == sender }
            .name
    private val player =
        fixture.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val first = StoryInstant(fixture.pack.header.date, StoryClock(NOON))
    private val later = first + TWO_DAYS
    private val enter = Op.Enter(fixture.context)
    private val end = Op.Lock("Done", true)
    private val previous =
        EpisodePack(
            fixture.pack.header.copy(assetRefs = emptyList()),
            listOf(
                enter,
                Op.Say(sender, Body.Text(EARLIER), first),
                Op.Sys(SysEvent("draft.deleted", mapOf("text" to "Unsent", "at" to "12.00"))),
                end,
            ),
        ).withHashes()
    private val current =
        EpisodePack(
            previous.header.copy(episode = NEXT, date = later.date),
            listOf(
                enter,
                Op.Say(player, Body.Text(SENT), later),
                Op.Say(sender, Body.Text(REPLY), later),
                Op.Say(player, Body.Text("Continue")),
                end,
            ),
        ).withHashes()

    @Test
    fun installedListAndThreadKeepReadHistoryAcrossAnEpisodeChange() {
        playing().use { time ->
            val session = time.nextEpisode()
            assertTrue(
                session.state.value.view
                    .items(fixture.context)
                    .isEmpty(),
            )
            val graph = InstalledChat(session, fixture.title, current)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            val route = mutableStateOf(AppRoute(thread.host))
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route.value, graph.host) }
                }) { view ->
                    view.refresh(time)
                    val read =
                        graph.host.lex.text(
                            LexKeys.CHAT_DESCRIPTION_READ,
                            "title" to thread.title,
                            "preview" to EARLIER,
                        )
                    assertEquals(read, view.preview())
                    assertEquals(READ, plugin.badge(session.state.value))
                    session.intent(Intent.Play(Input.Send))
                    view.refresh(time)
                    assertTrue(REPLY in view.preview())
                    assertEquals(ONE, plugin.badge(session.state.value))
                    route.value = AppRoute(thread.host, thread.id)
                    view.refresh(time)
                    view.checkThread(ChatStrings(graph.host.lex))
                }
            }
        }
    }

    @Test
    fun seededConversationShowsTheTitlePrefixOnlyOnceBeforeEarlierEpisodes() {
        val seed = SeedEntry(SEED, thread.id, first, sender, PREFIX)
        val chat = ThreadDef(thread.id, thread.written, thread.kind, thread.title, thread.host, thread.members, true)
        val cast = Cast(fixture.cast.contacts, listOf(chat))
        val title = fixture.title.copy(cast = cast, seeds = SeedHistory(listOf(seed)))
        playing(title).use { time ->
            val session = time.nextEpisode()
            val graph = InstalledChat(session, title, current)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            val route = mutableStateOf(AppRoute(thread.host))
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route.value, graph.host) }
                }) { view ->
                    view.refresh(time)
                    assertTrue(EARLIER in view.preview())
                    route.value = AppRoute(thread.host, thread.id)
                    view.refresh(time)
                    val before = view.chatNodes().single { it.chatLabel()?.contains(PREFIX) == true }
                    val after = view.chatNodes().single { it.chatLabel()?.contains(EARLIER) == true }
                    assertTrue(before.boundsInRoot.top < after.boundsInRoot.top)
                    // Seed and archive rows do not advance the clock of the new episode.
                    assertNull(session.state.value.view.storyDate)
                    val labels = view.chatTexts()
                    assertEquals(ONE, labels.count { it == first.date.format() })
                    assertFalse(graph.host.lex.text(LexKeys.CHAT_TODAY) in labels)
                    assertFalse(graph.host.lex.text(LexKeys.CHAT_YESTERDAY) in labels)
                }
            }
        }
    }

    /** The evening before lies on the phone that was laid down. On this one nothing says that there is such a chat. */
    @Test
    fun theListHasNoConversationOfAnotherPhone() {
        val own = ThreadDef(ThreadId("kit-own"), "Own", thread.kind, "Own", thread.host, thread.members)
        val devices =
            listOf("ash" to thread, "kit" to own).map { (id, chat) ->
                Device(PhoneId(id), sender, listOf(chat.id))
            }
        val title =
            fixture.title.copy(
                cast = Cast(fixture.cast.contacts, listOf(thread, own)),
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        for ((device, shown) in devices.zip(listOf(true, false))) {
            val phone = device.id.value
            val chat = OpContext.InThread(device.threads.single())
            val ops = listOf(Op.Enter(chat), Op.Say(player, Body.Text("Continue")), end)
            val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId(phone), sender))
            val next = EpisodePack(current.header, ops).withTables(mapOf(PhoneTurns.TABLE.name to turns)).withHashes()
            playing(title, next).use { time ->
                val session = time.nextEpisode()
                val graph = InstalledChat(session, title, next)
                val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
                graph.host.use {
                    withConversation(content = {
                        StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(thread.host), graph.host) }
                    }) { view ->
                        view.refresh(time)
                        assertEquals(SessionStatus.PLAYING, session.state.value.status, phone)
                        assertEquals(shown, EARLIER in view.preview(), phone)
                    }
                }
            }
        }
    }

    /** Nobody but the changed words themselves tells the open thread that an old evening reads differently. */
    @Test
    fun anOldMessageChangesWhileTheThreadStandsOpen() {
        val change = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to name, Edit.WORDS to CHANGED)))
        val wait = Op.Say(player, Body.Text("Continue"))
        val script = listOf(enter, Op.Say(player, Body.Text(SENT), later), change, wait, end)
        val (old, now) = listOf(previous, current).map { it.header }
        val table =
            EditTable(
                listOf(
                    Edit(
                        StoryLine(now.season, now.episode, script.indexOf(change)),
                        StoryLine(old.season, old.episode, ONE),
                    ),
                ),
            )
        val tonight =
            EpisodePack(
                now,
                script,
                direction = mapOf(EditTable.TABLE.name to EditTable.TABLE.encode(table)),
            ).withHashes()
        playing(tonight = tonight).use { time ->
            val session = time.nextEpisode()
            val graph = InstalledChat(session, fixture.title, tonight)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(thread.host, thread.id), graph.host) }
                }) { view ->
                    fun shown(words: String) = view.chatNodes().any { it.chatLabel()?.contains(words) == true }
                    view.refresh(time)
                    assertTrue(shown(EARLIER) && !shown(CHANGED))
                    session.intent(Intent.Play(Input.Send))
                    view.refresh(time)
                    view.refresh(time)
                    assertTrue(shown(CHANGED) && !shown(EARLIER), view.chatTexts().toString())
                }
            }
        }
    }

    private fun MediaSession.nextEpisode(): TitleSession {
        open()
        assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        director.intent(Intent.StartEpisode(NEXT))
        advanceUntilIdle()
        open()
        assertEquals(NEXT, director.state.value.episode.episode)
        return director
    }

    private fun ComposeView.checkThread(words: ChatStrings) {
        val old = chatNodes().single { it.chatLabel()?.contains(EARLIER) == true }
        val sent = chatNodes().single { it.chatLabel()?.contains(SENT) == true }
        val reply = chatNodes().single { it.chatLabel()?.contains(REPLY) == true }
        assertTrue(old.boundsInRoot.top < sent.boundsInRoot.top)
        assertTrue(sent.boundsInRoot.top < reply.boundsInRoot.top)
        assertFalse(old.config.contains(SemanticsActions.OnLongClick))
        assertEquals(ONE, chatTexts().count { it == first.date.format() })
        assertEquals(ONE, chatTexts().count { it == words.divider(ONE) })
    }

    private fun ComposeView.preview(): String =
        chatNodes().mapNotNull { it.chatLabel() }.singleOrNull { thread.title in it }.orEmpty()

    private fun ComposeView.refresh(time: MediaSession) {
        layoutChat()
        time.advanceUntilIdle()
        layoutChat()
    }

    private fun MediaSession.open() {
        director.intent(Intent.SetPace(Pace.INSTANT))
        director.intent(Intent.Unlock())
        director.intent(Intent.Focus(fixture.context))
        advanceUntilIdle()
    }

    private fun playing(
        title: TitlePack = fixture.title,
        tonight: EpisodePack = current,
    ) = MediaSession(
        { scope, clock ->
            val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(
                scope,
                title,
                previous,
                clock,
                dispatcher = queue,
                episodes = { if (it == NEXT) tonight else previous },
                storage = SessionStorage(AtomicStore(ExchangeDisk()), queue),
            )
        },
        { it.state },
    )

    private companion object {
        const val SEED = -1L
        const val PREFIX = "First meeting"
        const val NOON = 720
        const val TWO_DAYS = 2880L
        const val NEXT = 2
        const val READ = 0
        const val ONE = 1
        const val EARLIER = "Old invitation"
        const val CHANGED = "New invitation"
        const val SENT = "Accepted"
        const val REPLY = "Meet outside"
    }
}
