package studio.sim

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.query.CallLog
import studio.engine.query.callLog
import studio.engine.save.AtomicStore
import studio.engine.session.CallState
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.session.callLine
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** Asha and Kavya both know Ravi. He rings the one and then the other, and neither phone hears of the other call. */
internal class TwoCallsOneFriendTest {
    @get:Rule
    val title = WrittenTitle()

    @Test
    fun theSecondCallEndsOnItsOwnPhone() {
        Phone(title.compile(NIGHT, CAST)).use { phone ->
            val frames = phone.play(phone.open()) { it.status == SessionStatus.EPISODE_ENDED }
            val ended = frames.mapNotNull { frame -> (frame.call as? CallState.Ended)?.let { frame.hand() to it.with } }
            assertEquals(listOf(ASHA to ravi, KAVYA to ravi), ended.distinct())
            assertEquals(listOf(SHORT), frames.last { it.hand() == KAVYA }.lengths())
            assertEquals(ASHA to listOf(LONG), frames.last().hand() to frames.last().lengths())
        }
    }

    @Test
    fun aStopInTheMiddleOfTheSecondCallGoesOnWithIt() {
        Phone(title.compile(NIGHT, CAST)).use { phone ->
            val spoken = { it: SessionState ->
                it.hand() == KAVYA && (it.call as? CallState.Connected)?.speaking == ravi
            }
            val first = phone.open()
            val before = phone.play(first, spoken).last()
            phone.stop(first)
            val again = phone.open()
            val after = again.state.value
            assertEquals(before.view.revealed, after.view.revealed)
            assertEquals(ravi, assertIs<CallState.Connected>(after.call).with)
            assertEquals(OpContext.InThread(ThreadId("kavya-call-ravi")), after.callLine)
            val rest = phone.play(again) { it.status == SessionStatus.EPISODE_ENDED }
            val ended = rest.mapNotNull { it.call as? CallState.Ended }.distinct()
            assertEquals(listOf(ravi to SHORT), ended.map { it.with to it.durationSec })
            assertEquals(listOf(SHORT), rest.last { it.hand() == KAVYA }.lengths())
        }
    }

    /** Nobody took it, and then somebody else's phone is in the hand. That one is silent and knows nothing of it. */
    @Test
    fun aRingStopsWhenThePhoneChangesHands() {
        Phone(title.compile(RINGS, CAST)).use { phone ->
            val frames = phone.play(phone.open()) { it.status == SessionStatus.EPISODE_ENDED }
            val calls = frames.map { it.hand() to it.call }.distinct()
            assertEquals(listOf(ASHA to CallState.Ringing(ravi)), calls.filter { (_, call) -> call != CallState.Idle })
            assertEquals(emptyList(), frames.last { it.hand() == KAVYA }.callLog().calls)
            val missed =
                frames
                    .last()
                    .callLog()
                    .calls
                    .single()
            assertEquals(
                Triple(ASHA, ravi, CallLog.Way.Missed),
                Triple(frames.last().hand(), missed.contact, missed.way),
            )
        }
    }

    private fun SessionState.hand(): String = assertNotNull(Phones.inHand(this)).phone.value

    private fun SessionState.lengths(): List<Int?> = callLog().calls.map { it.seconds }

    /** One phone with its store. A process may die on it, and the next one reads what was saved. */
    private class Phone(
        private val data: CompiledInputs,
    ) : AutoCloseable {
        private val store = AtomicStore(Shelf())
        private var time = process()

        private fun process() =
            VirtualDirector(
                { scope, clock ->
                    val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    Loader(scope, Installed(data), { store }, clock, worker, worker)
                },
                { MutableStateFlow(Unit) },
            )

        fun open(): TitleSession {
            var loaded: Outcome<TitleSession>? = null
            time.scope.launch { loaded = time.director.open(data.title.manifest.id) }
            time.advance(NOW)
            return assertNotNull(assertNotNull(loaded).getOrNull())
        }

        /** He leaves the app, and later the phone needs the room. */
        fun stop(session: TitleSession) {
            session.intent(Intent.Pause)
            time.advance(NOW)
            time.close()
            time = process()
        }

        /** Take the phone up, open what asks for him, send what is written, until [done]. */
        fun play(
            session: TitleSession,
            done: (SessionState) -> Boolean,
        ): List<SessionState> {
            val frames = mutableListOf(session.state.value)
            session.intent(Intent.Resume)
            repeat(TICKS) {
                if (done(frames.last())) return frames
                next(session.state.value)?.let(session::intent)
                time.advance(TICK_MS)
                frames += session.state.value
            }
            error("Not reached: ${frames.last().call} ${frames.last().director.mode}")
        }

        private fun next(state: SessionState): Intent? {
            val director = state.director
            val notice = director.notices.lastOrNull()
            return when {
                director.locked -> Intent.Unlock(notice)
                director.mode == DirectorMode.WAITING_FOCUS && notice != null -> Intent.Focus(notice.context)
                director.ready != null -> Intent.Play(Input.Send)
                else -> null
            }
        }

        override fun close() = time.close()
    }

    private class Installed(
        private val data: CompiledInputs,
    ) : PackSource {
        override suspend fun titles(): List<TitleId> = listOf(data.title.manifest.id)

        override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(data.title)

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
            Outcome.Ok(data.episodes.first { it.header.episode == key.episode })

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("No picture belongs to this night")
    }

    private class Shelf : FileSpace {
        private val files = mutableMapOf<String, ByteArray>()

        override fun read(name: String): ByteArray? = files[name]?.copyOf()

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) {
            files[name] = bytes.copyOf()
        }

        override fun sync(name: String) = Unit

        override fun rename(
            from: String,
            to: String,
        ): Boolean {
            files[to] = files.remove(from) ?: return false
            return true
        }

        override fun delete(name: String) {
            files.remove(name)
        }

        override fun list(): PersistentList<String> = files.keys.toPersistentList()
    }

    private companion object {
        const val NOW = 0L
        const val TICK_MS = 100L
        const val TICKS = 6_000
        const val LONG = 40
        const val SHORT = 20
        const val ASHA = "asha"
        const val KAVYA = "kavya"
        val ravi = ContactId("ravi")

        const val NIGHT = """
            = EP 1 | Third floor | 3 Nov 2030 | He rings two people.
            # PHONE: Asha, from 21:00
            @ Ravi
            21:00 Ravi: Are you awake?
            * 21:01 · Incoming voice call · Ravi
            @ CALL · Ravi
            21:01 Ravi: I found it.
            21:01 ME: Where was it?
            21:02 Ravi: In my own coat.
            * Voice call ended · Ravi · 0 min 40 sec
            # PHONE: Kavya, from 21:10
            @ Ravi
            * 21:10 · Incoming voice call · Ravi
            @ CALL · Ravi
            21:10 Ravi: Can I come up?
            21:10 ME: The door is open.
            * Voice call ended · Ravi · 0 min 20 sec
            @ Ravi
            21:11 Ravi: Second floor?
            # PHONE: Asha, from 21:20
            @ Ravi
            21:21 Ravi: Kavya has let me in.
            ! 21:22 · Ravi: Kavya has let me in.
        """
        const val RINGS = """
            = EP 1 | Third floor | 3 Nov 2030 | He rings one of two.
            # PHONE: Asha, from 21:00
            @ Ravi
            21:00 Ravi: Are you awake?
            * 21:01 · Incoming voice call · Ravi
            # PHONE: Kavya, from 21:10
            @ Ravi
            21:11 Ravi: Second floor?
            # PHONE: Asha, from 21:20
            @ Ravi
            21:21 Ravi: Kavya has let me in.
            ! 21:22 · Ravi: Kavya has let me in.
        """
        const val CAST = """
            contacts = [
                { id = 'me', name = 'ME', kind = 'ME' },
                { id = 'asha', name = 'Asha' },
                { id = 'ravi', name = 'Ravi' },
                { id = 'kavya', name = 'Kavya' },
            ]
        """
    }
}
