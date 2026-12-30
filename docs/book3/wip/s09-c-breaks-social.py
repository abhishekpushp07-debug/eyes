import sys
S='apps/social/src/main/kotlin/studio/apps/social/'
A=[(S+'Pages.kt','        here?.let { left.removeState(it.key) }\n','        here?.key\n'),
(S+'Pages.kt','        LaunchedEffect(id) { leave() }\n','        LaunchedEffect(id) { }\n'),
(S+'SocialDesk.kt','frame.view, past, watched, show)','frame.view, past, show)'),
(S+'Pages.kt','{ story = it }, leave)','{ }, leave)')]
B=[(S+'Way.kt','restore = { Way(it.map(Place::of)) }','restore = { Way(it.map(Place::of).take(0)) }'),
(S+'SocialDesk.kt','frame.view, past, watched, show)','frame, past, watched, show)'),
(S+'SocialDesk.kt','{ value = Social.past(session) }','{ Social.past(session) }')]
C=[(S+'reel/ReelPager.kt','    PageBackHandler(acts.leave)\n',''),
(S+'reel/ReelPager.kt','        if (!stands) deck.hold()\n',''),
(S+'reel/ReelPager.kt','                NothingHere(words[P63Words.GONE])\n','                NothingHere("")\n'),
(S+'comments/PostScreen.kt','post.print.gone == null','true')]
D=[(S+'Pages.kt','val known = remember(here, desk.frame.playback) { views','val known = remember(views) { views')]
W={'a':A,'b':B,'c':C,'d':D}[sys.argv[0][-4]]
if sys.argv[1]=='list': print('\n'.join(sorted({b[0] for b in W}))); sys.exit()
for f,a,b in W:
    s=open(f).read(); assert s.count(a)==1,(f,a,s.count(a)); open(f,'w').write(s.replace(a,b))
