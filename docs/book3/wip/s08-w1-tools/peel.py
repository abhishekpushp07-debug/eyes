"""Takes the finished tree apart again, newest step first. Each stage is a dict path -> text (None: no such file)."""
import subprocess,sys,os,json
from order import order
R='/home/user/s08-w1'; BASE='4f5c49a5'
M='surfaces/src/main/kotlin/studio/surfaces/bench/'; T='surfaces/src/testDebug/kotlin/studio/surfaces/bench/'
def git(*a): return subprocess.run(['git','-C',R,*a],capture_output=True,text=True)
paths=sorted(set(git('diff','--name-only',BASE).stdout.split())|set(git('ls-files','-o','--exclude-standard').stdout.split()))
cur={p:open(f'{R}/{p}',encoding='utf8').read() if os.path.exists(f'{R}/{p}') else None for p in paths}
def base(p):
    r=git('show',f'{BASE}:{p}'); return r.stdout if r.returncode==0 else None
def sub(p,a,b,n=1):
    s=cur[p]; assert s.count(a)==n,(p,a[:70],s.count(a)); cur[p]=s.replace(a,b)
def cut(p,a,b,put=''):
    s=cur[p]; i=s.index(a); j=s.index(b,i); cur[p]=s[:i]+put+s[j:]
def imps(p,add=(),drop=()):
    L=cur[p].split('\n'); i=[k for k,l in enumerate(L) if l.startswith('import ')]
    al=sorted(({l for l in L if l.startswith('import ')}|{'import '+x for x in add})-{'import '+x for x in drop})
    L[i[0]:i[-1]+1]=al; cur[p]=order('\n'.join(L))
stages={5:dict(cur)}
W='script/model/src/main/kotlin/studio/script/model/words/P62Words.kt'; X='tools/book3/compose/tests.txt'
S='platform/src/main/kotlin/studio/platform/Settings.kt'; ST='platform/src/test/kotlin/studio/platform/SettingsStoreTest.kt'
A='app/src/main/kotlin/studio/app/book3/P62Wiring.kt'; BW='app/src/test/kotlin/studio/app/book3/BenchWalkTest.kt'
# 5 -> 4: kept over the end of the app
mem=cur[M+'BenchMemory.kt']; cur[M+'BenchMemory.kt']=None; cur[T+'BenchKeptTest.kt']=None; cur[T+'BenchDoorTest.kt']=base(T+'BenchDoorTest.kt')
body=mem[mem.index('/**\n * What stays'):]
def b(a,c):
    global body; assert body.count(a)==1,a[:60]; body=body.replace(a,c)
b('''/**
 * What stays while the episode is played: every recording as it was left, and what was shown and asked. One for each playback.
 * A phone that ends the app while the player is away keeps it too.
 */''','/** What stays while the episode is played: every recording as it was left, and what was shown and asked. One for each playback. */')
b('            ?.apply { left[note]?.let(::leave) }\n',''); b('    private val left = mutableMapOf<AssetId, List<Long>>()\n','')
body=body[:body.index('\n    /** Only the same [playback]')]+'}\n\n'
sub(M+'BenchScreen.kt','/**\n * The bench: the recording above',body+'/**\n * The bench: the recording above')
imps(M+'BenchScreen.kt',['studio.engine.bench.Bench','studio.kernel.AssetId','studio.script.model.story.SoundTable'])
cut(M+'BenchDesk.kt','    /** Place, levels, head and pin in numbers','    /** As it was sent: every')
sub(M+'BenchDesk.kt','/** A place, three levels and a turn. */\nprivate const val LEFT = 5\n\n','')
cut(M+'BenchDoor.kt','    private val playing =','\n    /** Around the [wave]')
sub(M+'BenchDoor.kt','        memory.keep(playing)\n','')
sub(X,':surfaces studio/surfaces/bench/BenchKeptTest.kt\n','')
stages[4]=dict(cur)
# 4 -> 3: the plate that shows it moves
sub(M+'BenchScreen.kt','[faders] and\n * [head] tell him once that they can be moved.','[head]\n * tells him once that it can be turned.')
sub(M+'BenchScreen.kt','    internal val faders: PullCoach = PullCoach.Over,\n','')
sub(M+'BenchScreen.kt','''            tools = {
                tools(desk, hours, asksHour, side) {
                    val place = side.padding(vertical = Studio.dimens.space8).edgesAreOurs()
                    benchFaders(desk, words.faders, reasons.phone.reader, place)
                }
            },
''','''            tools = { tools(desk, hours, asksHour, side) },
''')
sub(M+'BenchScreen.kt','''    side: Modifier,
    faders: @Composable () -> Unit,
) {
''','''    side: Modifier,
) {
    val kinds =
        remember(desk) {
            desk.bench.layers
                .map { it.kind }
                .sorted()
                .toPersistentList()
        }
''')
sub(M+'BenchScreen.kt','        faders()\n','        faders(kinds, { desk.hands }, desk::set, side.padding(vertical = Studio.dimens.space8).edgesAreOurs())\n')
sub(M+'BenchScreen.kt','drawer(fadersHigh(desk.bench.layers.size))','drawer(fadersHigh(kinds.size))')
imps(M+'BenchScreen.kt',['kotlinx.collections.immutable.toPersistentList'])
F=M+'Faders.kt'
cut(F,'/**\n * The faders of [desk].','/** One wide fader for each')
sub(F,'    modifier: Modifier = Modifier,\n    says: Boolean = false,\n','    modifier: Modifier = Modifier,\n')
sub(F,'fader(kind, read, set, says && kind == LayerKind.VOICE)','fader(kind, read, set)')
sub(F,'    set: (Hands) -> Unit,\n    says: Boolean,\n','    set: (Hands) -> Unit,\n')
sub(F,'        if (says) saysItSlides(Modifier.align(Alignment.CenterEnd))\n','')
cut(F,'/** The reader says of every fader how it is moved. */','/** One pull between 0 and 100')
sub(F,'\n/** A page that has just come is left alone first. */\nprivate const val REST_MS = 700L\n','')
imps(F,[],['androidx.compose.runtime.LaunchedEffect','kotlinx.coroutines.delay','kotlinx.collections.immutable.toPersistentList'])
H=M+'Hands.kt'
sub(H,'    private val lean: Float = NONE,\n',''); sub(H,'voice - lean\n','voice\n')
sub(H,'''        val held = copy(former = back, lean = NONE)
        return when (kind) {
            LayerKind.VOICE -> held.copy(voice = level)
            LayerKind.ROOM -> held.copy(room = level)
            LayerKind.BEHIND -> held.copy(behind = level)
        }
    }

    /** The voice stands so much lower without a hand on it: picture, words and ear go with it, and the next hand ends it. */
    fun leaning(by: Float): Hands = copy(lean = by)
''','''        return when (kind) {
            LayerKind.VOICE -> copy(voice = level, former = back)
            LayerKind.ROOM -> copy(room = level, former = back)
            LayerKind.BEHIND -> copy(behind = level, former = back)
        }
    }
''')
sub(H,'Mix(level(LayerKind.VOICE).roundToInt()','Mix(voice.roundToInt()'); sub(H,'            lean = NONE,\n',''); sub(H,'val loud = level(LayerKind.VOICE).','val loud = voice.')
D=M+'BenchDesk.kt'
sub(D,'    private var sways = false\n\n',''); sub(D,'        sways = false\n        hands = next\n','        hands = next\n')
cut(D,'    /**\n     * The voice goes a little down','    /** As it was sent: every')
s=cur[D]; cur[D]=s[:s.index('\nprivate const val SWAY_MS')]
imps(D,[],'androidx.compose.animation.core.animate studio.ui.kit.tokens.MotionTokens kotlin.math.PI kotlin.math.sin'.split())
sub(W,'    public const val SLIDE: String = "sound.level.slide"\n',''); sub(W,'            SLIDE to Line("Baayein khiskao", "बाएँ खिसकाओ", "Slide left"),\n','')
sub(S,'    /** He has moved a fader of a recording, or has seen that one moves. */\n    val knowsFaders: Boolean = false,\n','')
sub(S,'            put("knowsFaders", knowsFaders)\n',''); sub(S,'        knowsFaders = optionalFlag("knowsFaders", false),\n','')
sub(ST,'                    knowsFaders = true,\n',''); sub(ST,'"knowsPull", "knowsFaders", "knowsHead"','"knowsPull", "knowsHead"'); sub(ST,'                    "knowsFaders",\n','')
sub(A,'    val faders = rememberCoach(coached, { it.knowsFaders }) { it.copy(knowsFaders = true) }\n','')
sub(A,'readsNotes, faders, head)','readsNotes, head)',2)
sub(T+'BenchFixture.kt','BenchWords(asked, false, coach, coach)','BenchWords(asked, false, head = coach)')
sub(T+'BenchFrames.kt','the voice and the head say that they can be moved','the head says that it can be turned')
if 'coached plate' in cur[BW] or True: sub(BW,'''        see("one of the plates moved by itself, so I try the one that is in my way")
''','''        wonder("Three coloured plates. Nothing says that they can be pulled. I try the one that is in my way.")
''')
json.dump({'note':'ShownOnceTest is cut by hand below'},open('peel.json','w'))
O=T+'ShownOnceTest.kt'
sub(O,'/** What a player is told once: that a fader moves, and that the head turns. Whoever has done it is never told again. */','/** What a player is told once: that the head turns. Whoever has done it is never told again. */')
cut(O,'    @Test\n    fun theVoiceGoes','    /** They stand where a key will stand')
cut(O,'    private fun FingerScreen.words(','    private fun FingerScreen.sides(')
cut(O,'\n    /** Three plates of 56','}\n\0') if False else None
s=cur[O]; i=s.index('\n    /** Three plates of 56'); cur[O]=s[:i]+'}\n'
sub(O,'    private val bench = BenchFixture.bench\n    private val audio = QuietAudio(BenchFixture.TONE)\n    private val desk = BenchDesk(bench, BenchFixture.TONE)\n','    private val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)\n')
sub(O,'    private var open by mutableStateOf(true)\n','')
imps(O,[],'androidx.compose.foundation.layout.size studio.engine.bench.Bench.Mix studio.script.model.story.LayerKind studio.ui.kit.StudioTheme kotlin.math.abs kotlin.test.assertFalse'.split())
stages[3]=dict(cur)
# 3 -> 2: the words beside the head
cur[O]=None; sub(X,':surfaces studio/surfaces/bench/ShownOnceTest.kt\n','')
for p in [M+'Turn.kt',M+'NoteHandle.kt',M+'BenchDoor.kt',S,ST,A,T+'BenchFixture.kt']: cur[p]=base(p)
B=M+'BenchScreen.kt'
sub(B,' [head]\n * tells him once that it can be turned.',''); sub(B,'    internal val head: PullCoach = PullCoach.Over,\n','')
sub(B,'bar: @Composable (BenchWords) -> Unit','bar: @Composable () -> Unit'); sub(B,'{ bar(words) }','{ bar() }')
P=M+'BenchPlugin.kt'
sub(P,'CLOCK) { words ->','CLOCK) {'); sub(P,'askedSide(desk, words.head, answer)','askedSide(desk, answer)'); sub(P,'    coach: PullCoach = PullCoach.Over,\n',''); sub(P,'desk::set, coach) {','desk::set) {')
G=T+'BenchFrames.kt'
sub(G,'        "bench-first" to { firstFrame() },\n',''); cut(G,'/** Nobody has moved anything yet','/** The key that goes round'); imps(G,[],['studio.ui.kit.StudioTheme'])
sub(BW,'''        see("there is no key, but it says that my head can turn")
''','''        wonder("There is no key. At the bottom stands a small thing, a bell or a loudspeaker.")
''')
stages[2]=dict(cur)
# 2 -> 1: a new question begins whole, and one key back
for p in [M+'AsSent.kt',T+'AsSentTest.kt']: cur[p]=None
for p in [D,H,P,W,X,T+'BenchPluginTest.kt']: cur[p]=base(p)
sub(BW,'''            press("Voice")
            check(swipeUntil("One heavy stroke"))''','''            check(swipeUntil("One heavy stroke"))''')
sub(BW,'''        ask("hour")
        under(9.6)
        layTheBell()
''','''        ask("hour")
        under(9.6)
        wonder("No bell anywhere. It is still pulled down from the question before the last.")
        pull("Behind", 0f, 1f)
        layTheBell()
''')
sub(B,'    private val begun = mutableSetOf<Int>()\n',''); cut(B,'\n    /** What the last question had','}\n\n/**\n * The bench'); sub(B,'    putBack(desk)\n',''); sub(B,'internal fun figuresHigh','private fun figuresHigh')
stages[1]=dict(cur)
# what stage 1 leaves over the base must be the slips alone
left=[p for p in paths if cur[p]!=base(p)]
print('stage 1 differs from the base in',left)
out=sys.argv[1]
for n,st in stages.items():
    for p,t in st.items():
        q=f'{out}/{n}/{p}'; os.makedirs(os.path.dirname(q),exist_ok=True)
        open(q+('' if t is not None else '.gone'),'w',encoding='utf8').write(t or '')
