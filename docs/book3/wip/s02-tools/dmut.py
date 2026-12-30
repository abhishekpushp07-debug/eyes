import re,sys,shutil,os
SRC='/home/user/w/d/engine/src/main/kotlin'; OUT='/home/user/w/mut-d/kotlin'
shutil.rmtree(OUT,ignore_errors=True); shutil.copytree(SRC,OUT)
R=OUT+'/studio/engine/'
open(R+'Brk.kt','w').write('package studio.engine\n\ninternal fun brk(id: String): Boolean = System.getProperty("brk") == id\n')
M=[
# holds, each list by itself
('stream','session/StreamSelector.kt','contexts.flatMap { rowsInHand(it) }','contexts.flatMap { if (ZZ) items(it) else rowsInHand(it) }'),
('calllog','query/CallLog.kt','.filter { it.phone == phone }','.filter { ZZ || it.phone == phone }'),
('callwords','query/CallLog.kt','.lastOrNull { it.phone == phone &&','.lastOrNull { (ZZ || it.phone == phone) &&'),
('callwords2','query/CallLog.kt','view.conversationsInHand\n','(if (ZZ) view.raw.cast.threads else view.conversationsInHand)\n'),
('callfold','query/CallLog.kt','Triple(it, line, phoneOf(context, it.seq))','Triple(it, line, if (ZZ) hand else phoneOf(context, it.seq))'),
('faces','query/LeakAnswer.kt','metIn(view.conversationsInHand)','metIn(if (ZZ) view.raw.cast.threads else view.conversationsInHand)'),
('met-held','query/LeakAnswer.kt','.filter { view.hasHeld(it.id) }','.filter { ZZ || view.hasHeld(it.id) }'),
('met-hand','query/LeakAnswer.kt','metIn(view.raw.cast.threads.filter','metIn((if (ZZ) view.conversationsInHand else view.raw.cast.threads).filter'),
('versions','query/Ledger.kt','frame.view.holds(OpContext.InThread(chat))','ZZ || frame.view.holds(OpContext.InThread(chat))'),
('seen','query/WatcherView.kt','&& frame.view.holds(','&& (ZZ || frame.view.holds('),
('channel','query/ChannelAnswer.kt','view.holds(OpContext.InThread(way.id)) &&','(ZZ || view.holds(OpContext.InThread(way.id))) &&'),
('devices','query/WatchDevices.kt','rule.threads.isEmpty() ||','ZZ || rule.threads.isEmpty() ||'),
('devices2','query/WatchDevices.kt','frame.view.conversationsInHand\n','(if (ZZ) frame.view.raw.cast.threads else frame.view.conversationsInHand)\n'),
('resort','query/TimelineSources.kt','.filter { here || thread to it.seq in kept }','.filter { ZZ || here || thread to it.seq in kept }'),
('resort-kept','query/TimelineSources.kt','.filter { here || thread to it.seq in kept }',None),
('banner-cue','director/CuePlayback.kt','title.banners(context, event.item, here)','title.banners(context, event.item, if (ZZ) ({ true }) else here)'),
('rows','query/RevealedRows.kt','conversationsInHand.mapNotNull','(if (ZZ) raw.cast.threads else conversationsInHand).mapNotNull'),
('incoming','director/Revealed.kt','by lazy { inHand(incoming) }','by lazy { if (ZZ) incoming else inHand(incoming) }'),
('notices','phone/PhoneCounts.kt','notices = inHand(screen.notices)','notices = if (ZZ) screen.notices else inHand(screen.notices)'),
('notice-seq','phone/PhoneCounts.kt','!holds(it.context, it.seq ?: revealed)','!holds(it.context, if (ZZ) revealed else it.seq ?: revealed)'),
('recap-hand','phone/PhoneCounts.kt','it.copy(lastNotices = inHand(it.lastNotices))','if (ZZ) it else it.copy(lastNotices = inHand(it.lastNotices))'),
('asksHere','phone/PhoneCounts.kt','holds(raw.pending.attempt(interaction).context)','ZZ || holds(raw.pending.attempt(interaction).context)'),
('option','search/SearchOptions.kt','.takeIf { view.holds(chat) }','.takeIf { ZZ || view.holds(chat) }'),
('search-other','search/SessionSearch.kt','state.view.rowsInHand(context)','if (ZZ) state.view.items(context) else state.view.rowsInHand(context)'),
('search-past','search/SessionSearch.kt','all.only { Phones.holds(','all.only { ZZ || Phones.holds('),
('search-key','search/SessionSearch.kt','if (known == phone) return part','if (ZZ || known == phone) return part'),
('search-base','search/SessionSearch.kt','?.takeIf { it.earlier === past }','?.takeIf { ZZ || it.earlier === past }'),
('feed','social/FeedLines.kt','.filter { view.holds(','.filter { ZZ || view.holds('),
('argument','query/ArgumentView.kt','    conversationsInHand\n','    (if (ZZ) raw.cast.threads else conversationsInHand)\n'),
('decision','session/SessionState.kt','&& view.holds(it) }','&& (ZZ || view.holds(it)) }'),
('recap-rows','session/Restore.kt','&& view.holds(it.context, it.item.seq) }','&& (ZZ || view.holds(it.context, it.item.seq)) }'),
('recap-seq','session/Restore.kt','event.recapNotices(title, view.onPhoneAt(event.item.seq))','event.recapNotices(title, if (ZZ) ({ true }) else view.onPhoneAt(event.item.seq))'),
('preview-here','session/Restore.kt','event.previews(title, this, view.onPhoneAt(event.item.seq))','event.previews(title, this, if (ZZ) ({ true }) else view.onPhoneAt(event.item.seq))'),
('wording-pack','session/UpdatePolicy.kt','wording(title, step, pack)','wording(title, step, pack.takeUnless { ZZ })'),
('route-late','session/MountedControls.kt','view.raw.hands.isEmpty() ||','ZZ || view.raw.hands.isEmpty() ||'),
('route-lock','session/MountedControls.kt','(!director.locked && intent.thread','((ZZ || !director.locked) && intent.thread'),
('page-gone','phone/LaidDown.kt','&& holds(place)','&& (ZZ || holds(place))'),
('page-exists','phone/LaidDown.kt','raw.cast.threads.any { it.id == place.id } &&','(ZZ || raw.cast.threads.any { it.id == place.id }) &&'),
('look-since','phone/LaidDown.kt','it.since == hand.since &&','(ZZ || it.since == hand.since) &&'),
('look-evening','phone/LaidDown.kt','it.season == view.raw.episode.season.value && it.episode == view.raw.episode.episode','(ZZ || (it.season == view.raw.episode.season.value && it.episode == view.raw.episode.episode))'),
('callsThrough','phone/LaidDown.kt','callsThrough = left?.callsThrough','callsThrough = if (ZZ) player.callsThrough else left?.callsThrough'),
('reelAt','phone/LaidDown.kt','reelAt = left?.reelAt','reelAt = if (ZZ) player.reelAt else left?.reelAt'),
('same-phone','phone/LaidDown.kt','if (old.since == new.since || old.phone == new.phone) return this','if (!ZZ && (old.since == new.since || old.phone == new.phone)) return this'),
('unread-laid','phone/PhoneCounts.kt','val through = view.laidDownAt(phone) ?: return NOTHING','val through = view.laidDownAt(phone)?.let { if (ZZ) view.revealed else it } ?: return NOTHING'),
('unread-never','phone/PhoneCounts.kt','val through = view.laidDownAt(phone)',None),
('named','phone/PhoneCounts.kt','?: named(it.id) }','?: named(it.id).takeUnless { ZZ } }'),
('scene-all','phone/PhoneCounts.kt','raw.phones.isEmpty() || place == OpContext.InScene -> all','raw.phones.isEmpty() || (place == OpContext.InScene && !ZZ) -> all'),
('row-seq','phone/PhoneCounts.kt','else -> all.filter { holds(place, it.seq) }','else -> all.filter { ZZ || holds(place, it.seq) }'),
# what he knows
('held-carriers','bench/RevealedSound.kt','.filter { hasHeld(it.id) }','.filter { ZZ || hasHeld(it.id) }'),
('held-message','bench/RevealedSound.kt','&& view.hasHeld(it.id) }','&& (ZZ || view.hasHeld(it.id)) }'),
('held-film','query/FilmQuery.kt','.filter { hasHeld(it.id) }','.filter { ZZ || hasHeld(it.id) }'),
('held-voice','sitting/Voices.kt','&& frame.view.hasHeld(thread.id)','&& (ZZ || frame.view.hasHeld(thread.id))'),
('held-paper','sitting/PaperNames.kt','if (!frame.view.hasHeld(thread))','if (!ZZ && !frame.view.hasHeld(thread))'),
('held-told','query/TimelineSources.kt','.filter { frame.view.hasHeld(thread) }','.filter { ZZ || frame.view.hasHeld(thread) }'),
('held-first','phone/PhoneCounts.kt','return Phones.handAt(this, FIRST_ROW)?.phone == phone ||','return (!ZZ && Phones.handAt(this, FIRST_ROW)?.phone == phone) ||'),
('held-now','phone/PhoneCounts.kt','raw.hands.any { it.since <= revealed && it.phone == phone }','raw.hands.any { (ZZ || it.since <= revealed) && it.phone == phone }'),
# a call
('laid-leave','director/HandOverPlayback.kt','    calls.layDown()\n    clocks','    if (!ZZ) calls.layDown()\n    clocks'),
('laid-restore1','director/RestorePlayback.kt','            calls.layDown()\n        }','            if (!ZZ) calls.layDown()\n        }'),
('laid-restore2','director/RestorePlayback.kt','if (changes.isNotEmpty()) calls.layDown()','if (changes.isNotEmpty() && !ZZ) calls.layDown()'),
('laid-screen','director/HandOverPlayback.kt','callScript = calls.script,','callScript = if (ZZ) current.callScript else calls.script,'),
('hush','director/HandOverPlayback.kt','    calls.hush()\n','    if (!ZZ) calls.hush()\n'),
('last-ring','director/HandOverPlayback.kt','    enqueueLastRing()\n','    if (!ZZ) enqueueLastRing()\n'),
('call-line','session/CallSelector.kt','lineTo(it, Phones.inHand(this)?.phone)','lineTo(it, Phones.inHand(this)?.phone.takeUnless { ZZ })'),
('track-line','director/CallTrack.kt','val line: Ctx? get() = other?.let { cast.lineTo(it, phone) }','val line: Ctx? get() = other?.let { cast.lineTo(it, phone.takeUnless { ZZ }) }'),
('free-line','director/CallTrack.kt','?.with?.let { cast.lineTo(it, phone) }','?.with?.let { cast.lineTo(it, phone.takeUnless { ZZ }) }'),
('by-hand','director/CallBook.kt','cast.lineTo(it, phoneOf(from))','cast.lineTo(it, phoneOf(from).takeUnless { ZZ })'),
# real time
('clock-over','director/HandOverPlayback.kt','    clocks.handOver(old, new)\n','    if (!ZZ) clocks.handOver(old, new)\n'),
('clock-save','director/ClockSnapshot.kt','elsewhere = elsewhere.mapValues { (_, stretch) -> stretch.saved() }.toPersistentMap()','elsewhere = if (ZZ) kotlinx.collections.immutable.persistentMapOf() else elsewhere.mapValues { (_, stretch) -> stretch.saved() }.toPersistentMap()'),
('clock-null','director/ClockSnapshot.kt','&& elsewhere.isEmpty()) return null','&& (ZZ || elsewhere.isEmpty())) return null'),
('clock-load','director/ClockSnapshot.kt','for ((phone, stretch) in saved.elsewhere)','if (!ZZ) for ((phone, stretch) in saved.elsewhere)'),
('turned','director/HandOverPlayback.kt','turnedAt = change.storyTime ?: turnedAt','turnedAt = if (ZZ) turnedAt else change.storyTime ?: turnedAt'),
('turned-once','director/SpanRun.kt','    turnedAt = null\n','    if (!ZZ) turnedAt = null\n'),
('read-by','director/HandOverPlayback.kt','    readBy = ZERO_MS\n','    if (!ZZ) readBy = ZERO_MS\n'),
('here-start','director/Playback.kt','here = RevealedWorld(step.world, current.revealed, pack).run { onPhoneAt(revealed) }','if (!ZZ) here = RevealedWorld(step.world, current.revealed, pack).run { onPhoneAt(revealed) }'),
('here-over','director/HandOverPlayback.kt','    here = view.onPhoneAt(view.revealed)\n','    if (!ZZ) here = view.onPhoneAt(view.revealed)\n'),
# the machine
('machine-else','vm/OpsSend.kt','if (world.phones.isEmpty()) return false','if (ZZ || world.phones.isEmpty()) return false'),
('machine-turn','vm/OpsSend.kt','event?.kind != StoryEvents.HANDOVER &&','(ZZ || event?.kind != StoryEvents.HANDOVER) &&'),
('machine-time','vm/Timeline.kt','if (elsewhere || pack.away(pc) != null) return null','if ((!ZZ && elsewhere) || pack.away(pc) != null) return null'),
# save
('save-view','session/SessionSave.kt','frame.viewState.takingUp(frame.view, shown)','(if (ZZ) frame.viewState else frame.viewState.takingUp(frame.view, shown))'),
('load-view','session/Restore.kt','viewState = player.takingUp(closed, this.view)','viewState = if (ZZ) player else player.takingUp(closed, this.view)'),
('fault-view','session/SessionState.kt','return copy(director = view.inHand(played))','return copy(director = if (ZZ) played else view.inHand(played))'),
]
bad=0; ids=[]
for n,f,a,b in M:
    if b is None: continue
    s=open(R+f).read()
    if s.count(a)!=1: print('NO MATCH',n,f,s.count(a)); bad+=1; continue
    b=b.replace('ZZ','studio.engine.brk("%s")'%n)
    if n=='seen': b=b; s=s.replace(a+'OpContext.InThread(it.id)) }',b+'OpContext.InThread(it.id))) }')
    else: s=s.replace(a,b)
    open(R+f,'w').write(s); ids.append(n)
open('/home/user/w/mut-d/ids','w').write('\n'.join(ids)+'\n'); print(len(ids),'breaks,',bad,'without a place')
