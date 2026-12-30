"""lead-breaks.py check | NAME...   the lead's own breaks for P53.15 to .21, P61.18, P61.23. Run in the root of T/wt/open, never landed."""
import sys
C='apps/chat/src/main/kotlin/studio/apps/chat/'; P='ui/phone/src/main/kotlin/studio/ui/phone/shell/'; V='apps/evidence/src/main/kotlin/studio/apps/evidence/custody/CustodyLabel.kt'
M={
# P53.15
'a1':(C+'composer/ChannelComposer.kt','private const val ALL_LINES = 8','private const val ALL_LINES = 1'),              # he cannot read what he sends
'a2':(C+'composer/ChannelComposer.kt','if (sender.canOpen(state)) host.openWays(state)','host.openWays(state)'),              # the sheet opens over a page that is gone
'a3':(C+'composer/ChannelComposer.kt','channel.send(lexicon, host.title.cast.nameOf(sender.thread))','channel.send(lexicon, "")'),  # Send here to nobody
# P53.17
'b1':(C+'thread/SignState.kt','SIGN_STAYS_MS = 4_000L','SIGN_STAYS_MS = 900L'),
'b2':(C+'thread/SignState.kt','            PresenceLine(online)\n        }\n\n        else','            PresenceLine(line)\n        }\n\n        else'),  # she is away and nobody is online
'b3':(C+'thread/SignLabel.kt','if (line.short == null) return excerpt(line.shown, style)','if (line.short != "") return excerpt(line.shown, style)'), # the second word is cut off
'b4':(C+'thread/SignLabel.kt','?.let { Watch.stays(frame, thread, it) } == true','?.let { true } == true'),                    # it stands on after the window is shut
# P53.18
'c1':(C+'list/OpenedBadge.kt','border(RING_DP.dp, palette.accent, CircleShape)','background(palette.accent, CircleShape)'),
# P53.19
'd1':(C+'info/DevicesScreen.kt','if (sure) answering(way.answer) {} else asked = way.answer','answering(way.answer) {}'),
'd2':(C+'info/DevicesScreen.kt','&& frame.interaction?.index == question',''),                                                # an old button answers a new question
'd3':(C+'info/DevicesScreen.kt','val shown = if (asked) way.again else way.first','val shown = way.first'),
'd4':(C+'info/DevicesScreen.kt','color = if (row.open) ink.onSurfaceHigh else ink.onSurfaceMedium','color = ink.onSurfaceHigh'),
# P53.20
'e1':(P+'AskedPermission.kt','Modifier.fillMaxWidth().weight(SHARE)','Modifier.fillMaxWidth()'),
'e2':(P+'AskedPermission.kt','Modifier.weight(SHARE, fill = false).verticalScroll(rememberScrollState())','Modifier.verticalScroll(rememberScrollState())'), # a long request pushes the answers away
'e3':(P+'AskedPermission.kt','        shown,\n    )\n}','        persistentListOf(),\n    )\n}'),
# P53.21
'f1':(C+'watch/WatchedRows.kt','item.seq in seen','item.seq in seen || item is Item.Pill'),                                    # a narrator row he never read looks read
'f2':(C+'watch/WatcherScreen.kt','            Box(Modifier.matchParentSize().pointerInput(Unit) {})\n',''),
'f3':(C+'watch/WatcherScreen.kt','sight(page.read(row.item), contrast)','sight(page.read(row.item), false)'),
'f4':(C+'watch/WatcherScreen.kt','                if (sight != Sight.READ) {','                if (sight == Sight.DIMMED) {'),       # strong letters: he sees the line, the ear hears nothing
# the second as a whole, for SecondOnlineTest
's1':(C+'thread/SignLabel.kt','if (sign.voice) text else ""','""'),                                                            # nobody says it unasked
's2':(C+'thread/SignState.kt','"$line$APART$online",','line,'),                                                               # the ear has two, the eye has one
's3':(C+'thread/SignLabel.kt','BasicText(line.shown, style = style, maxLines = PAIR)','BasicText(line.shown, style = style, maxLines = SINGLE)'),   # at double letters the second line is gone
's4':(C+'composer/ChannelComposer.kt','    composer(remember(channel) { mutableStateOf(ComposerState.Ready(channel.words)) }, words, style, actions)','    LaunchedEffect(channel) { kotlinx.coroutines.delay(5_000L); sender.sendHere(state, channel) }\n    composer(remember(channel) { mutableStateOf(ComposerState.Ready(channel.words)) }, words, style, actions)'), # it sends itself
's5':('engine/src/main/kotlin/studio/engine/query/WatchSigns.kt','linked(thread, peer).any { it.openAt(now) && it.read(message) } && !gone(peer)','linked(thread, peer).isNotEmpty() && !gone(peer)'),                  # it stands after she threw him out
# P61.18
'g1':(V,'mark(at.takeIf { it != marked })','mark(at)'),
'g2':(V,'Input.Submit(question, gap).takeIf { question == asked }','Input.Submit(question, gap)'),
'g3':(V,'at in marked..marked.inc()','at == marked'),
}
a=sys.argv[1:]
if a==['check']:
    for n,(f,x,y) in M.items():
        k=open(f).read().count(x)
        if k!=1: print(n,'LOST',k,f)
    print(len(M),'breaks'); sys.exit()
for n in a:
    f,x,y=M[n]; t=open(f).read(); assert t.count(x)==1,(n,t.count(x)); open(f,'w').write(t.replace(x,y)); print('in',n,f)
