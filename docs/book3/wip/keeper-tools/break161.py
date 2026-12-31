"""Puts every break into the sources behind -Dstudio.break=NAME: one compile, one run for each."""
import pathlib,sys
R=pathlib.Path('/home/user/keeper/apps/chat/src/main/kotlin/studio/apps/chat/composer')
B='System.getProperty("studio.break")'
def sub(f,*pairs):
    p=R/f; t=p.read_text()
    for a,b in pairs:
        assert t.count(a)==1,(f,a,t.count(a)); t=t.replace(a,b)
    p.write_text(t)
sub('SessionControls.kt',
 # s1 the lock is no key · s2 the view is no key · s3 whose session it is is no key
 ('remember(this, request, state.view, playback.owns(state), open)',
  f'remember(this, request, if ({B} == "s2") 0 else state.view, if ({B} == "s3") 0 else playback.owns(state), if ({B} == "s1") 0 else open)'),
 # s4 "nothing" is kept
 ('if (it.request.interaction != null) kept.made = it',f'if (it.request.interaction != null || {B} == "s4") kept.made = it'),
 # s5 what stands goes while the page sleeps
 ('kept.made?.let { return it }',f'if ({B} != "s5" || lifecycle == Lifecycle.State.RESUMED) kept.made?.let {{ return it }}'),
 # s6 a sleeping page is asked as if it were awake: nobody looks at the lifecycle
 ('if (lifecycle != Lifecycle.State.RESUMED) return',f'if ({B} != "s6" && lifecycle != Lifecycle.State.RESUMED) return'),
 # s7 the touch asks the frame and not the story · s7 is the first of two in project()
 ('                if (!available(expected, owner)) return@deferred false',
  f'                if (if ({B} == "s7") !visible(expected, owner) else !available(expected, owner)) return@deferred false'),
 # s8 the old fault: what is drawn asks the live story
 ('val drawn = expected.interaction.takeIf { visible(expected, owner) }',
  f'val drawn = expected.interaction.takeIf {{ if ({B} == "s8") available(expected, owner) else visible(expected, owner) }}'),
 # s9 a session that is no longer ours still answers
 ('resumed() && playback.owns(state) &&',f'resumed() && ({B} == "s9" || playback.owns(state)) &&'),
 # s10 the reply is told as confirmed though the chat is shut
 ('val reveal = accepted && visible(session.state.value, owner)',f'val reveal = accepted && ({B} == "s10" || visible(session.state.value, owner))'),
)
sub('LiveProof.kt',
 # p1 the live story is asked for what is drawn
 ('val open = sender.visible(state)',f'val open = if ({B} == "p1") sender.visible() else sender.visible(state)'),
 # p2 ready is told once and not again when a pause ends · p3 ready is told while it is shut
 ('LaunchedEffect(presentation, sender.thread, open) {',f'LaunchedEffect(presentation, sender.thread, if ({B} == "p2") 0 else open) {{'),
 ('if (open) presentation.onConversationReady',f'if (open || {B} == "p3") presentation.onConversationReady'),
 # p4 a request lives on after the view moved
 ('val asked = remember(presentation, sender.thread, state.view)',f'val asked = remember(presentation, sender.thread, if ({B} == "p4") 0 else state.view)'),
 # p5 a request is asked for at every look and never kept · p6 "none yet" is kept
 ('val selection = asked.made ?: presentation.requestedProof(sender.thread).also { asked.made = it }',
  f'val none = remember(presentation, sender.thread, state.view) {{ presentation.requestedProof(sender.thread) }}\n'
  f'    val selection = when ({B}) {{ "p5" -> presentation.requestedProof(sender.thread); "p6" -> none; else -> asked.made ?: presentation.requestedProof(sender.thread).also {{ asked.made = it }} }}'),
 # p7 a picker of another thread stands here · p8 the picker stands while the chat is shut
 ('if (!open || proof.thread != sender.thread) return null',f'if ((!open && {B} != "p8") || (proof.thread != sender.thread && {B} != "p7")) return null'),
)
