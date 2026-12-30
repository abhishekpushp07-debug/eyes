#!/usr/bin/env python3
"""A real browser plays one chapter.
  python3 tools/play.py 04 --lang hi --size 390x844 --shots      every screen (before, solved) + random full plays
  python3 tools/play.py 04 --only p2,mirror --shots              just these screens
  python3 tools/play.py 04 --only mirror --slow --shots          with real timing (lines arriving, typing, stamps)
  python3 tools/play.py 04 --only mirror --part '{"put":["a"]}' --shots   opens a play with this saved state, to see it half way
  python3 tools/play.py 04 --walks 6                             more random full plays, no pictures
Sizes to pass: 390x844, 360x640, 844x390, 1280x800. Pictures: review/cNN/shots/<size>-<lang>/
Exit code 1 when something is wrong. The browser is shared: the tool waits for its turn by itself."""
import argparse, fcntl, http.server, json, os, pathlib, random, re, socketserver, subprocess, sys, threading, time
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent
ap = argparse.ArgumentParser(); ap.add_argument('n'); ap.add_argument('--lang',default='hi'); ap.add_argument('--size',default='390x844'); ap.add_argument('--shots',action='store_true'); ap.add_argument('--gate',action='store_true',help='the page as it is before a puzzle: story, who is here, calm or risk'); ap.add_argument('--only',default=''); ap.add_argument('--walks',type=int,default=2); ap.add_argument('--slow',action='store_true'); ap.add_argument('--seed',type=int,default=1); ap.add_argument('--wait',type=int,default=2600); ap.add_argument('--flags',default=''); ap.add_argument('--part',default='')
try: os.nice(-10)
except OSError: pass
a = ap.parse_args(); NN = str(int(a.n)).zfill(2); W,H = map(int,a.size.split('x')); only = [x for x in a.only.split(',') if x]
site = pathlib.Path(f'/tmp/tk-play/{NN}-{os.getpid()}'); site.parent.mkdir(exist_ok=True)
b = subprocess.run(['node',str(ROOT/'tools/build.cjs'),NN],env={**os.environ,'OUT':str(site),'LINK':'1'},capture_output=True,text=True)
if b.returncode or f'built {int(NN)}' not in b.stdout: print('BUILD FAILED\n'+b.stdout+b.stderr); sys.exit(1)
TYPES = {'.html':'text/html','.webp':'image/webp','.mp3':'audio/mpeg','.mp4':'video/mp4','.ttf':'font/ttf','.js':'text/javascript','.css':'text/css'}
class Page(http.server.BaseHTTPRequestHandler):
    def log_message(self,*x): pass
    def do_GET(self):
        p = site/(self.path.split('?')[0].lstrip('/') or 'index.html')
        if not p.is_file(): self.send_response(404); self.end_headers(); return
        n = p.stat().st_size; m = re.match(r'bytes=(\d+)-(\d*)',self.headers.get('Range','')); s,e = 0,n-1
        if m: s = int(m[1]); e = int(m[2]) if m[2] else n-1
        self.send_response(206 if m else 200); self.send_header('Content-Type',TYPES.get(p.suffix,'application/octet-stream')); self.send_header('Accept-Ranges','bytes'); self.send_header('Content-Length',str(e-s+1))
        if m: self.send_header('Content-Range',f'bytes {s}-{e}/{n}')
        self.end_headers()
        try:
            with open(p,'rb') as f: f.seek(s); self.wfile.write(f.read(e-s+1))
        except (BrokenPipeError,ConnectionResetError): pass
class Srv(socketserver.ThreadingMixIn,http.server.HTTPServer): daemon_threads = True
srv = Srv(('127.0.0.1',0),Page); threading.Thread(target=srv.serve_forever,daemon=True).start(); URL = f'http://127.0.0.1:{srv.server_port}/'
SLOTS = 5 if a.slow else 3; lock = None; t0 = time.time()
while lock is None:
    for i in range(SLOTS):
        f = open(f'/tmp/tk-play/'+('slow' if a.slow else 'slot')+str(i),'w')
        try: fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB); lock = f; break
        except OSError: f.close()
    else: time.sleep(1)
if time.time()-t0 > 5: print(f'(waited {time.time()-t0:.0f}s for the browser)')
STATES = '''seed => { const TK=TAREEKH, c=TK.debug.chapter, seen={}; let s=seed; const rnd=()=>(s=(s*16807)%2147483647)/2147483647
 const first=JSON.parse(JSON.stringify(TK.debug.route[0])); const G=[['RIG','GATE'],['went','far'],['sleep','awake'],['stay','late'],['yes','delay','no'],['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'],['STAY12','LEFT12']],B=['DOCTOR','WADHWA_DEAD','DIYA','EARLY11','HUM13','LAMP_GONE'], own=c.sets||[]
 for(let k=0;k<1500;k++){ let st=JSON.parse(JSON.stringify(first)), road=[]; if(k>400){ for(const g of G) if(!g.some(x=>own.includes(x))&&g.some(x=>st.flags[x])){ g.forEach(x=>delete st.flags[x]); st.flags[g[Math.floor(rnd()*g.length)]]=true } for(const x of B) if(!own.includes(x)){ if(rnd()<.5) st.flags[x]=true; else delete st.flags[x] } } for(let i=0;i<220;i++){ if(!seen[st.id]) seen[st.id]={state:st,before:road.slice(-1)}; const m=TK.moves(c,st); if(!m.length) break; road.push(st); const a=m[Math.floor(rnd()*m.length)]; st=TK.step(c,st,a,a.extra) } } return seen }'''
LOOK = '''() => { const bad=[], W=innerWidth, H=innerHeight, app=document.getElementById('app'), vis=e=>{const r=e.getBoundingClientRect(), s=getComputedStyle(e); return r.width>0&&r.height>0&&s.visibility!=='hidden'&&+s.opacity>.05}
 const name=e=>(e.className&&e.className.baseVal===undefined?e.className:e.tagName)+' "'+(e.textContent||'').trim().slice(0,34)+'"'
 for(const e of app.querySelectorAll('.t-story button,.t-story p,.t-story h1,.t-story input')){ if(!vis(e)||e.closest('.k-strip')) continue; const r=e.getBoundingClientRect(); if(r.right>W+2||r.left<-2) bad.push('off the side: '+name(e)); if(e.scrollWidth>e.clientWidth+3&&getComputedStyle(e).overflowX!=='visible') bad.push('cut text: '+name(e)); if(e.tagName==='BUTTON'&&!e.matches('.t-name,.t-speaker')&&r.height<34) bad.push('small button '+Math.round(r.height)+'px: '+name(e)) }
 const f=app.querySelector('.t-frame'); if(f){ const fr=f.getBoundingClientRect(); for(const e of f.querySelectorAll('button,p,span,b,li,small,strong')){ if(!vis(e)||!e.textContent.trim()||e.closest('.k-strip,.k-inner,.t-slam,.t-screen-body,.k-stack,.t-fx')) continue; const r=e.getBoundingClientRect(); if(app.querySelector('.t-page.framed')&&(r.right>fr.right+3||r.left<fr.left-3||r.bottom>fr.bottom+3||r.top<fr.top-3)) bad.push('leaves the picture: '+name(e)) } }
 for(const i of app.querySelectorAll('img')) if(!i.getAttribute('src')) bad.push('picture missing: '+name(i)); for(const v of app.querySelectorAll('video')) if(!v.getAttribute('src')) bad.push('film missing')
 for(const e of app.querySelectorAll('.t-missing')) bad.push('play missing '+e.textContent)
 const s=app.querySelector('.t-story'); const over=s?Math.round((s.scrollHeight-s.clientHeight)/H*100):0; const first=app.querySelector('.t-choices button:not([hidden]),.t-controls button:not([hidden])'); return {bad:[...new Set(bad)].slice(0,8),over} }'''
report,bugs = [],[]; shots = ROOT/f'review/c{NN}/shots'/f'{a.size}-{a.lang}{"-gate" if a.gate else ""}'
if a.shots: shots.mkdir(parents=True,exist_ok=True)
def words(p): return p.evaluate("document.getElementById('app').innerText.split(/\\s+/).length")
with sync_playwright() as pw:
    br = pw.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--mute-audio','--autoplay-policy=no-user-gesture-required','--disable-dev-shm-usage','--disable-background-networking','--disable-component-update','--disable-sync','--no-first-run'])
    cx = br.new_context(viewport={'width':W,'height':H},has_touch=W < 1000,is_mobile=W < 1000,device_scale_factor=1)
    cx.add_init_script(f"window.TAREEKH_FAST={'false' if a.slow else 'true'};window.TAREEKH_GATE={'true' if a.gate else 'false'};try{{localStorage.setItem('tareekh.season.1',JSON.stringify({{lang:'{a.lang}',muted:true,timer:true,flags:{json.dumps({x:True for x in a.flags.split(',') if x})},ch:{{}}}}))}}catch{{}}")
    p = cx.new_page(); p.set_default_timeout(9000)
    where = ['home']; p.on('pageerror',lambda e: bugs.append(f'{where[0]}: script error {str(e)[:220]}')); p.on('console',lambda m: bugs.append(f'{where[0]}: console {m.text[:200]}') if m.type == 'error' and '404' not in m.text else None); p.on('response',lambda r: bugs.append(f'{where[0]}: not found {r.url[len(URL):]}') if r.status == 404 and 'favicon' not in r.url else None)
    def go():
        p.goto(URL); p.wait_for_selector('.f-go'); p.evaluate(f'TAREEKH.go({int(NN)},true)'); p.wait_for_selector('.t-page')
        if p.query_selector('.o-go button'): p.click('.o-go button'); p.wait_for_function('!document.querySelector(".opening")')
    go(); seen = p.evaluate(STATES,a.seed); order = p.evaluate('TAREEKH.debug.chapter.scenes.map(s=>s.id)')
    todo = only or [x for x in order if x in seen]
    for x in order:
        if x not in seen and not only: bugs.append(f'{x}: no road reached it')
    settle = a.wait if a.slow else 240
    if a.shots or only:
        for i,x in enumerate(todo):
            if x not in seen: bugs.append(f'{x}: not reachable'); continue
            where[0] = x
            try: p.evaluate('x => TAREEKH.debug.at(x.state,x.before)',{**seen[x],'state':{**seen[x]['state'],**({'part':json.loads(a.part)} if a.part else {})}})
            except Exception as e: bugs.append(f"{x}: does not open: {str(e).splitlines()[0][:200]}"); continue
            p.wait_for_timeout(settle)
            if p.query_selector('.opening') or p.evaluate("document.querySelector('.t-page').dataset.scene") != x: bugs.append(f'{x}: another page is on the screen')
            k = order.index(x); L = p.evaluate(LOOK); bugs += [f'{x}: {q}' for q in L['bad']]; report.append(f"{x:14} words {words(p):3}  below the fold {L['over']}%")
            if a.shots: p.screenshot(path=str(shots/f'{k:02}-{x}.jpg'),type='jpeg',quality=80)
            if p.evaluate('!!TAREEKH.playing'):
                kind = p.evaluate('TAREEKH.playing.type'); live = p.evaluate("!!(TAREEKH.view(TAREEKH.debug.chapter,TAREEKH.debug.route.at(-1).id,TAREEKH.debug.route.at(-1).flags).win)")
                try: p.evaluate('TAREEKH.playing.solve()')
                except Exception as e: bugs.append(f"{x}: solve() failed: {str(e).splitlines()[0][:200]}"); continue
                try:
                    if live: p.wait_for_function("id=>TAREEKH.debug.route.at(-1).id!==id||document.querySelector('.t-page.solved')||!document.querySelector('.t-page[data-play]')||document.querySelector('.t-page').dataset.scene!==id",arg=x,timeout=5000)
                except Exception: bugs.append(f'{x}: {kind} did not finish after solve()')
                p.wait_for_timeout(120 if not a.slow else 700)
                if p.evaluate("!!document.querySelector('.t-page.solved')"):
                    L = p.evaluate(LOOK); bugs += [f'{x} (solved): {q}' for q in L['bad']]
                    if a.shots: p.screenshot(path=str(shots/f'{k:02}-{x}-solved.jpg'),type='jpeg',quality=80)
    if not only and not a.gate:
        R = random.Random(a.seed)
        for w in range(a.walks):
            go(); road = []; stuck = 0
            for _ in range(260):
                s = p.evaluate("()=>{const g=document.querySelector('.t-page');return {id:g.dataset.scene,end:g.classList.contains('end'),solved:g.classList.contains('solved'),play:!!TAREEKH.playing,n:TAREEKH.debug.route.length,win:!!TAREEKH.debug.live().win}}"); where[0] = s['id']
                if not road or road[-1] != s['id']: road.append(s['id'])
                if s['end']: break
                if s['solved']: p.evaluate("document.querySelector('.t-controls .t-choice.main').click()")
                elif s['play'] and (s['win'] or not p.query_selector('.t-choices button')):
                    p.evaluate('TAREEKH.playing.solve()')
                else:
                    q = p.evaluate("[...document.querySelectorAll('.t-choices button,.t-spot')].filter(b=>b.offsetWidth).length")
                    if q: p.evaluate("k=>[...document.querySelectorAll('.t-choices button,.t-spot')].filter(b=>b.offsetWidth)[k].click()",R.randrange(q))
                p.wait_for_timeout(45); n = p.evaluate("[TAREEKH.debug.route.length,document.querySelector('.t-page').classList.contains('solved')]")
                if n == [s['n'],s['solved']]: stuck += 1; p.wait_for_timeout(120)
                else: stuck = 0
                if stuck > 14: bugs.append(f"{s['id']}: stuck on this screen"); break
            else: bugs.append('a road never ended')
            print(f"walk {w+1}: {len(road)} scenes → {road[-1]}")
    br.close()
srv.shutdown(); subprocess.run(['rm','-rf',str(site)])
if only or a.shots: print('\n'.join(report))
bugs = list(dict.fromkeys(bugs)); print(f'\n{len(bugs)} problems' if bugs else '\nclean'); print('\n'.join('✗ '+x for x in bugs[:60])); sys.exit(1 if bugs else 0)
