"""Base 7cb4fd02f. Puts the breaks of s06-w3 into the tree (on) and takes them out (off). Set R and K to your own folders. Never commit them applied."""
import os,shutil,sys
R='/home/user/s06-w3/'; K=os.path.dirname(os.path.abspath(__file__))+'/keep2/'
B=lambda n:f'(System.getProperty("brk") == "{n}")'
E={
"apps/photos/src/main/kotlin/studio/apps/photos":[
 ('if (playback != run) seats.clear()',f'if (playback != run && !{B(1)}) seats.clear()'),
 ('seats.getOrPut(phone, ::Seat)',f'seats.getOrPut(if ({B(2)}) seats.keys.firstOrNull() ?: phone else phone, ::Seat)'),
 ('override fun badge(state: SessionState) = SILENT',f'override fun badge(state: SessionState) = if ({B(3)}) 1 else SILENT'),
 ('val tiles = remember(seat, here.place)',f'val tiles = remember(if ({B(4)}) Unit else seat, here.place)'),
 ('key(seat, place)',f'key(if ({B(5)}) Unit else seat, place)'),
 ('val under = if (here.open == null) Modifier',f'val under = if (here.open == null || {B(6)}) Modifier'),
 ('if (here.back() != null) PageBackHandler(back)',f'if (here.back() != null && !{B(7)}) PageBackHandler(back)'),
 ('seat.move { gallery.admit(it).back() ?: it }',f'seat.move {{ if ({B(8)}) Visit() else gallery.admit(it).back() ?: it }}'),
 ('place == Place.Bin)',f'place == Place.Bin && !{B(9)})'),
 ('(gallery.albums.isNotEmpty() || gallery.bin',f'({B(10)} || gallery.albums.isNotEmpty() || gallery.bin'),
 ('(if (album.rows == null) Modifier else press)',f'(if (album.rows == null && !{B(11)}) Modifier else press)'),
 ('rows?.pictures?.firstOrNull()',f'rows?.pictures?.let {{ if ({B(12)}) it.lastOrNull() else it.firstOrNull() }}'),
 ('.padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)\n            .semantics { heading() }',f'.padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)\n            .semantics {{ if (!{B(13)}) heading() }}'),
 ('padding(Studio.dimens.space8).semantics { heading() }',f'padding(Studio.dimens.space8).semantics {{ if (!{B(14)}) heading() }}'),
 ('copy(place = to, open = null)',f'copy(place = to, open = if ({B(15)}) open else null)'),
 ('?: Studio.lexicon.text(P58Words.NO_DAY)',f'?: if ({B(16)}) "" else Studio.lexicon.text(P58Words.NO_DAY)'),
 ('val here = gallery.admit(seat.visit)',f'val here = if ({B(17)}) seat.visit else gallery.admit(seat.visit)'),
 ('.flowOn(background)',f'.run {{ if ({B(19)}) this else flowOn(background) }}'),
 ('if (count == "$ONE")',f'if (count == "$ONE" && !{B(20)})'),
 ('.clearAndSetSemantics { contentDescription = said },',f'.clearAndSetSemantics {{ if (!{B(21)}) contentDescription = said }},'),
 ('val clip = clips[cover.asset] ?: return this',f'val clip = clips[cover.asset]?.takeUnless {{ {B(23)} }} ?: return this'),
 ('if (row is GridRow.Tile) ONE',f'if (row is GridRow.Tile || {B(24)}) ONE'),
 ('signCover(Icons.Lock)',f'signCover(if ({B(26)}) Icons.Clock else Icons.Lock)'),
 ('|| asset.placeholder ||',f'|| (asset.placeholder && !{B(27)}) ||'),
 ('album.count?.let',f'album.count?.takeUnless {{ {B(28)} }}?.let'),
 ('val badge = picture.badge ?: return@Box',f'val badge = picture.badge?.takeUnless {{ {B(29)} }} ?: return@Box'),
 ('daysLeft(row.days',f'daysLeft(if ({B(30)}) row.days + 1 else row.days'),
 ('if (widthDp < WIDE_DP) COLUMNS',f'if (widthDp < WIDE_DP || {B(220)}) COLUMNS'),
 ('val more = words.text(',f'val more = if ({B(221)}) null else words.text('),
 ('{ tiles.bring(rows, open.picture) }',f'{{ if (!{B(223)}) tiles.bring(rows, open.picture) }}'),
 ('albumList(gallery, images, seat.shelf)',f'albumList(gallery, images, if ({B(224)}) androidx.compose.foundation.lazy.rememberLazyListState() else seat.shelf)'),
 ('seat.move { it.keep(place, spot) }',f'if (!{B(241)}) seat.move {{ it.keep(place, spot) }}'),
 ('return left.copy(index = index)',f'return if ({B(242)}) left else left.copy(index = index)'),
 ('            .distinctBy(Picture::key)',f'            .run {{ if ({B(243)}) this else distinctBy(Picture::key) }}'),
 ('if (it.locked) null else',f'if (it.locked && !{B(244)}) null else'),
 ("padStart(TWO_DIGITS, '0')",f"padStart(if ({B(245)}) 1 else TWO_DIGITS, '0')"),
 ('Photo.Kind.SCREENSHOT -> P58Words.SCREENSHOT',f'Photo.Kind.SCREENSHOT -> if ({B(246)}) P58Words.PHOTO else P58Words.SCREENSHOT'),
 ('Pressable(back, Modifier.minimumTouchTarget(), description = words.text(P58Words.BACK)) {\n                Icon(Icons.Back, null)',f'Pressable(back, if ({B(247)}) Modifier else Modifier.minimumTouchTarget(), description = words.text(P58Words.BACK)) {{\n                Icon(Icons.Back, null)'),
 ('album.place == Place.Bin -> signCover(Icons.Clock)',f'album.place == Place.Bin && !{B(248)} -> signCover(Icons.Clock)'),
 ('Modifier.onPlaced { tiles.corner = it.positionInRoot() }',f'Modifier.onPlaced {{ if (!{B(249)}) tiles.corner = it.positionInRoot() }}'),
 ('rows.pictures.isEmpty() -> nothingIn(here.place)',f'rows.pictures.isEmpty() && !{B(250)} -> nothingIn(here.place)'),
],
'surfaces/src/main/kotlin/studio/surfaces/unlock':[
 ('if (it.pattern) it.cleared()',f'if (it.pattern || {B(58)}) it.cleared()'),
 ('{ digit -> change { it.press(digit) } }',f'{{ digit -> if ({B(204)}) state.press(digit).let {{ now -> change {{ now }} }} else change {{ it.press(digit) }} }}'),
],
'ui/phone/src/main/kotlin/studio/ui/phone/examine':[
 ('session.examination(frame, title) ?: last',f'session.examination(frame, title) ?: if ({B(77)}) null else last'),
 ('start = CoroutineStart.UNDISPATCHED',f'start = if ({B(79)}) CoroutineStart.DEFAULT else CoroutineStart.UNDISPATCHED'),
 ('it.tool == UNLOCK }',f'it.tool == UNLOCK || {B(76)} }}'),
 ('private val wall: @Composable () -> Unit = {',f'private val wall: @Composable () -> Unit = {{ val w = studio.ui.phone.shell.LocalLockWallpaperImage.current?.invoke(); if ({B(82)} && w != null) androidx.compose.foundation.Image(w, null, Modifier.fillMaxSize()) else'),
],
'ui/phone/src/main/kotlin/studio/ui/phone/media/PictureSheet.kt':[
 ('        row.bringIntoView()',f'        if (!{B(240)}) row.bringIntoView()'),
],
'script/compiler/src/main/kotlin/studio/script/compiler/check/ShutLocks.kt':[
 ('ways.isEmpty() || ways.any { it.isEmpty() }',f'ways.isEmpty() || (ways.any {{ it.isEmpty() }} && !{B(160)})'),
 ('?.id?.let { id -> id == phone } == true }',f'?.id?.let {{ id -> id == phone && !{B(161)} }} == true }}'),
 ('it.tooMany == null }',f'it.tooMany == null || {B(162)} }}'),
 ('.flatMap { it.ways() }\n',f'.flatMap {{ it.ways() }}.let {{ all -> if ({B(163)} && all.isNotEmpty()) listOf(all.flatten()) else all }}\n'),
 ('|| asked.def.resolve != Resolution.RETRY }',f'|| (asked.def.resolve != Resolution.RETRY && !{B(164)}) }}'),
 ('.flatMap { kept(it) }.distinct() }',f'.flatMap {{ kept(it) }}.distinct().let {{ if ({B(165)}) it.take(1) else it }} }}'),
 ('roads.find(here, ways.map',f'roads.find(here, (if ({B(166)}) ways.take(2) else ways).map'),
]}
if sys.argv[1]=='on':
    shutil.rmtree(K,ignore_errors=True)
    for d,es in E.items():
        files=[os.path.join(a,f) for a,_,fs in os.walk(R+d) for f in fs if f.endswith('.kt')] or [R+d]
        for old,new in es:
            hit=[f for f in files if old in open(f).read()]
            n=sum(open(f).read().count(old) for f in hit)
            if n!=1: print('!!',n,old); continue
            f=hit[0]; k=K+f[len(R):]
            if not os.path.exists(k): os.makedirs(os.path.dirname(k),exist_ok=True); shutil.copy(f,k)
            s=open(f).read().replace(old,new)
            if 'fillMaxSize()' in new and 'layout.fillMaxSize\n' not in s: s=s.replace('import androidx.compose.foundation.layout.height\n','import androidx.compose.foundation.layout.fillMaxSize\nimport androidx.compose.foundation.layout.height\n',1)
            open(f,'w').write(s)
else:
    for a,_,fs in os.walk(K):
        for f in fs: shutil.copy(os.path.join(a,f),R+os.path.join(a,f)[len(K):])
