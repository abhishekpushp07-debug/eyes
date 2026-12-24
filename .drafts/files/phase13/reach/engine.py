from pathlib import Path
for legacy in (True,False):
 root=Path('/workspace/runB')/('canonical' if legacy else 'combined')
 dest=Path('runtime' if legacy else 'sessionA')
 def stage(file, source):
  out=dest/file
  out.parent.mkdir(parents=True,exist_ok=True)
  out.write_text(source)
 def file(path):
  return (root/path).read_text()
 name='engine/src/main/kotlin/studio/engine/director/RevealLoop.kt'
 text=file(name).replace('    val autoSend: Boolean,','    var autoSend: Boolean,')
 text=text.replace('    override fun setPace(pace: Pace) {','''    internal fun setAutoSend(enabled: Boolean) {
        mailbox.trySend { changeAutoSend(enabled) }
    }

    override fun setPace(pace: Pace) {''')
 stage(name,text)
 name='engine/src/main/kotlin/studio/engine/director/SendPlayback.kt'
 text=file(name).replace('internal fun Playback.tapSend() {','''/** Invalidate just the pending send. A paused composer is rescheduled only when playback resumes. */
internal fun Playback.changeAutoSend(enabled: Boolean) {
    if (autoSend == enabled) return
    autoSend = enabled
    val line = composer.active ?: return
    if (current.ready == null) return
    cancelWait()
    val generation = ++composer.generation
    if (enabled) queue.addFirst { if (composer.generation == generation) advanceComposer(line) }
}

internal fun Playback.tapSend() {''')
 stage(name,text)
 name='engine/src/main/kotlin/studio/engine/session/TitleSession.kt'
 text=file(name)
 if legacy:
  text=text.replace('    private val autoSend: Boolean = false,','    autoSend: Boolean = false,').replace('    private var opening = world','    private var automatic = autoSend\n    private var opening = world').replace('                autoSend = autoSend,','                autoSend = automatic,')
  text=text.replace('    private suspend fun begin(','''    /** Apply a preference through the same mailbox as taps and episode changes. */
    public fun setAutoSend(enabled: Boolean) {
        mailbox.trySend {
            automatic = enabled
            loop.setAutoSend(enabled)
        }
    }

    private suspend fun begin(''')
  start=text.index('private fun RevealLoop.navigate')
  extra=text[start:].replace('private fun RevealLoop.navigate','internal fun RevealLoop.navigate')
  stage('engine/src/main/kotlin/studio/engine/session/PlaybackCommands.kt','''package studio.engine.session

import studio.engine.director.RevealLoop

'''+extra)
  text=text[:start].rstrip()+'\n'
 else:
  text=text.replace('    public suspend fun flush()', '''    /** Serialize preference changes with taps, pauses and episode changes. */
    public fun setAutoSend(enabled: Boolean) {
        actor.mailbox.trySend { actor.presenter.setAutoSend(actor.loop, enabled) }
    }

    public suspend fun flush()''')
  actor='engine/src/main/kotlin/studio/engine/session/SessionActor.kt'
  stage(actor,file(actor).replace('    private val presenter =', '    val presenter =').replace('    private val loop: RevealLoop', '    val loop: RevealLoop'))
  nav='engine/src/main/kotlin/studio/engine/session/Navigation.kt'
  stage(nav,file(nav).replace('    private val autoSend: Boolean,','    private var autoSend: Boolean,').replace('    fun start(','''    fun setAutoSend(
        loop: RevealLoop,
        enabled: Boolean,
    ) {
        autoSend = enabled
        loop.setAutoSend(enabled)
    }

    fun start('''))
 stage(name,text)
 name='engine/src/test/kotlin/studio/engine/TitleSessionTest.kt'
 text=file(name)
 assert 'private fun composing(' in text
 text=text.replace('    private fun composing(','''    @Test
    fun autoSendCanBeEnabledAndCancelledForAnAlreadyReadyMessage() {
        composing().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            assertNotNull(session.state.value.director.ready)
            session.setAutoSend(true)
            time.advance(FRAME_MS)
            session.setAutoSend(false)
            time.advanceUntilIdle()
            assertEquals(emptyList<Input>(), session.journal.inputs)
            assertNotNull(session.state.value.director.ready)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.setAutoSend(true)
            time.advance(FRAME_MS)
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    private fun composing(''')
 text+='\nprivate const val FRAME_MS = 16L\n'
 stage(name,text)
 name='engine/api/engine.api'
 text=file(name)
 start=text.index('public final class studio/engine/session/TitleSession {')
 line='\tpublic final fun intent (Lstudio/engine/session/Intent;)V\n'
 assert line in text[start:]
 text=text[:start]+text[start:].replace(line,line+'\tpublic final fun setAutoSend (Z)V\n',1)
 stage(name,text)
