#!/usr/bin/env python3
"""A real finger (browser touch events, with the browser's own scrolling and cancelling) on one screen.
  python3 tools/touch.py 08 --scene kamra --on .t-frame --path "20,60 45,60 70,40" --ms 1200 --hold 500
Points are per cent of the element given by --on. Several gestures: separate them with "/". Pictures before, during and after: review/cNN/touch-<scene>-*.jpg.
Prints pointer events that arrived, pointercancel (bad), and the saved state of the play afterwards. --slow for real time, --flags, --part, --lang, --size as in play.py."""
import argparse, fcntl, http.server, json, os, pathlib, random, re, socketserver, subprocess, sys, threading, time
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent
ap = argparse.ArgumentParser(); ap.add_argument('n'); ap.add_argument('--lang',default='hi'); ap.add_argument('--size',default='390x844'); ap.add_argument('--shots',action='store_true'); ap.add_argument('--only',default=''); ap.add_argument('--walks',type=int,default=2); ap.add_argument('--slow',action='store_true'); ap.add_argument('--seed',type=int,default=1); ap.add_argument('--wait',type=int,default=2600); ap.add_argument('--flags',default=''); ap.add_argument('--part',default=''); ap.add_argument('--scene',required=True); ap.add_argument('--on',default='.t-frame'); ap.add_argument('--path',required=True); ap.add_argument('--ms',type=int,default=900); ap.add_argument('--hold',type=int,default=0); ap.add_argument('--after',type=int,default=900)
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

out = ROOT/f'review/c{NN}'
with sync_playwright() as pw:
    br = pw.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--mute-audio','--disable-dev-shm-usage','--disable-background-networking','--disable-component-update'])
    cx = br.new_context(viewport={'width':W,'height':H},has_touch=True,is_mobile=True,device_scale_factor=1)
    cx.add_init_script(f"window.TAREEKH_FAST={'false' if a.slow else 'true'};try{{localStorage.setItem('tareekh.season.1',JSON.stringify({{lang:'{a.lang}',muted:true,timer:false,flags:{json.dumps({x:True for x in a.flags.split(',') if x})},ch:{{}}}}))}}catch{{}}")
    p = cx.new_page(); p.on('pageerror',lambda e: print('script error',str(e)[:300]))
    p.goto(URL); p.wait_for_selector('.f-go'); p.evaluate(f'TAREEKH.go({int(NN)},true)'); p.wait_for_selector('.t-page'); seen = p.evaluate(STATES,a.seed)
    if a.scene not in seen: print('not reachable'); sys.exit(1)
    p.evaluate('x => TAREEKH.debug.at(x.state,x.before)',{**seen[a.scene],'state':{**seen[a.scene]['state'],**({'part':json.loads(a.part)} if a.part else {})}}); p.wait_for_timeout(a.wait if a.slow else 400)
    p.evaluate("()=>{window.__e={};for(const t of ['pointerdown','pointermove','pointerup','pointercancel','click'])addEventListener(t,()=>{__e[t]=(__e[t]||0)+1},true)}")
    p.screenshot(path=str(out/f'touch-{a.scene}-0.jpg'),type='jpeg',quality=80); cdp = cx.new_cdp_session(p)
    for g,path in enumerate(a.path.split('/')):
        box = p.evaluate("s=>{const e=[...document.querySelectorAll('#app '+s)].find(e=>e.offsetWidth);const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height]}",a.on)
        pts = [(box[0]+float(x)/100*box[2],box[1]+float(y)/100*box[3]) for x,y in (q.split(',') for q in path.split())]
        cdp.send('Input.dispatchTouchEvent',{'type':'touchStart','touchPoints':[{'x':pts[0][0],'y':pts[0][1]}]}); steps = max(1,a.ms//30//max(1,len(pts)-1))
        for (x0,y0),(x1,y1) in zip(pts,pts[1:]):
            for i in range(1,steps+1): cdp.send('Input.dispatchTouchEvent',{'type':'touchMove','touchPoints':[{'x':x0+(x1-x0)*i/steps,'y':y0+(y1-y0)*i/steps}]}); p.wait_for_timeout(30)
        p.wait_for_timeout(a.hold); p.screenshot(path=str(out/f'touch-{a.scene}-{g+1}.jpg'),type='jpeg',quality=80)
        cdp.send('Input.dispatchTouchEvent',{'type':'touchEnd','touchPoints':[]}); p.wait_for_timeout(300)
    p.wait_for_timeout(a.after); p.screenshot(path=str(out/f'touch-{a.scene}-end.jpg'),type='jpeg',quality=80)
    print(p.evaluate("()=>({events:__e,scene:document.querySelector('.t-page').dataset.scene,solved:document.querySelector('.t-page').classList.contains('solved'),saved:TAREEKH.debug.route.at(-1).part,feedback:document.querySelector('.t-feedback')?.innerText})"))
    br.close()
srv.shutdown(); subprocess.run(['rm','-rf',str(site)])
