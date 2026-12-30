import sys
C='apps/chat/src/main/kotlin/studio/apps/chat/'
A=[(C+'SavedLineRoute.kt','it.seq in lines','it.seq == lines.first()'),
(C+'timeline/AnnounceArrivals.kt','said(seq)?.takeIf { it != heard[seq] }','said(seq)'),
(C+'timeline/Rewording.kt','state.isScrollInProgress || !moves','!moves'),
(C+'timeline/Rewording.kt',' && it.offset + it.size <= layout.viewportEndOffset',''),
(C+'timeline/Rewording.kt','timed(REWORD_MS)','timed(REWORD_MS * 3)'),
(C+'timeline/Bubble.kt','val down = size.height - positions.size.height','val down = 0')]
if sys.argv[1]=='list': print('\n'.join(sorted({b[0] for b in A}))); sys.exit()
for f,a,b in A:
    s=open(f).read(); assert s.count(a)==1,(f,a,s.count(a)); open(f,'w').write(s.replace(a,b))
