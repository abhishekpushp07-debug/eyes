#!/usr/bin/env python3
"""The whole season with the real interface: opening cards, Begin, tea breaks, end screens. One browser, saves carried on.
  python3 tools/gated.py --lang en --seed 1 [--first 1 --last 15] [--size 390x844] [--shots DIR] [--site DIR]"""
import argparse, functools, http.server, json, os, random, socketserver, subprocess, threading, pathlib
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent
ap = argparse.ArgumentParser(); ap.add_argument('--lang',default='en'); ap.add_argument('--seed',type=int,default=1); ap.add_argument('--first',type=int,default=1); ap.add_argument('--last',type=int,default=15); ap.add_argument('--size',default='390x844'); ap.add_argument('--shots',default=''); ap.add_argument('--site',default='')
a = ap.parse_args(); W,H = map(int,a.size.split('x')); site = a.site or str(ROOT/'site')
if not a.site: subprocess.run(['node',str(ROOT/'tools/build.cjs')],check=True,stdout=subprocess.DEVNULL)
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*x): pass
class S(socketserver.ThreadingMixIn,http.server.HTTPServer): daemon_threads = True
srv = S(('127.0.0.1',0),functools.partial(Q,directory=site)); threading.Thread(target=srv.serve_forever,daemon=True).start(); U = f'http://127.0.0.1:{srv.server_port}/'
STATE = """()=>{const a=document.getElementById('app'),q=x=>a.querySelector(x),g=q('.t-page'),v=x=>{const e=q(x);return e&&e.offsetWidth};return {id:g?.dataset.scene||'',over:['.p-cards','.m-fell','.m-jirah','.m-mem','.m-break','.m-wind'].find(x=>q(x))||'',film:!!q('video.p-film,.p-film,.t-film,.o-film'),gate:!!q('.p-begin'),end:!!g?.classList.contains('end'),solved:!!g?.classList.contains('solved'),play:!!TAREEKH.playing,n:TAREEKH.debug?.route?.length}}"""
LOOK = """()=>{const W=innerWidth,bad=[];for(const e of document.querySelectorAll('#app button,#app p,#app h1,#app h2')){const r=e.getBoundingClientRect(),s=getComputedStyle(e);if(!r.width||s.visibility=='hidden'||+s.opacity<.05||e.closest('.k-strip,.t-frame,.k-hand,.m-strip,.p-pics'))continue;if(r.right>W+2||r.left<-2)bad.push('off the side: '+(e.className||e.tagName)+' '+e.textContent.trim().slice(0,40))}return bad.slice(0,4)}"""
R = random.Random(a.seed); shots = {}; bugs = []
with sync_playwright() as pw:
    b = pw.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--mute-audio','--autoplay-policy=no-user-gesture-required','--disable-background-networking','--disable-component-update'])
    cx = b.new_context(viewport={'width':W,'height':H},has_touch=W < 1000,is_mobile=W < 1000)
    cx.add_init_script("window.TAREEKH_FAST=true;window.TAREEKH_GATE=true;window.TAREEKH_META=true;try{if(!localStorage.getItem('tareekh.season.1'))localStorage.setItem('tareekh.season.1',JSON.stringify({lang:'%s',muted:true,timer:true,flags:{},ch:{}}))}catch(e){}" % a.lang)
    p = cx.new_page(); p.set_default_timeout(8000); where = ['home']; p.on('pageerror',lambda e: bugs.append(f'{where[0]}: {str(e)[:260]}')); p.on('response',lambda r: bugs.append(f'{where[0]}: not found {r.url[len(U):]}') if r.status == 404 and 'favicon' not in r.url else None)
    def snap(k,every=False):
        if not a.shots or k in shots and not every: return
        shots[k] = 1; os.makedirs(a.shots,exist_ok=True); p.wait_for_timeout(220); p.screenshot(path=f'{a.shots}/{k}.png')
    def tap(h):
        try: h.click(timeout=1200)
        except Exception:
            try: h.evaluate('e=>e.click()')
            except Exception: pass
    def look():
        for x in p.evaluate(LOOK): bugs.append(f'{where[0]}: {x}') if f'{where[0]}: {x}' not in bugs else None
    p.goto(U); p.wait_for_selector('.f-go'); snap('home0')
    for ch in range(a.first,a.last+1):
        where[0] = f'{ch}'; p.evaluate(f'TAREEKH.go({ch},true)') if ch == a.first else None; p.wait_for_timeout(250); last = None; stuck = 0; steps = 0; breaks = 0; gates = 0
        while steps < 1500:
            steps += 1; s = p.evaluate(STATE); where[0] = f'{ch}:{s["id"]}'; key = json.dumps(s); stuck = stuck+1 if key == last else 0; last = key
            if stuck > 25: bugs.append(f'STUCK {ch} {s} '+p.evaluate("document.getElementById('app').innerText.slice(0,300)")); snap(f'{ch}-stuck'); break
            o = s['over']
            if o == '.m-wind': p.wait_for_timeout(150); continue
            if o == '.p-cards': snap(f'{ch}-cards',True) if ch < 4 else None; look(); tap(p.query_selector('.p-cards .o-go button')); p.wait_for_timeout(120); continue
            if s['film']: snap(f'{ch}-film'); x = p.query_selector('#app .p-film button,#app .t-film button,#app .o-film button'); x and tap(x); p.wait_for_timeout(200); continue
            if o == '.m-break':
                snap(f'{ch}-break{breaks}',True); look(); breaks += 1
                x = [z for z in p.query_selector_all('.m-break button:not([disabled]):not(.t-text-btn)') if z.is_visible()]; c = [z for z in p.query_selector_all('.m-break .t-choice.main:not([disabled])') if z.is_visible()]
                pick = [z for z in p.query_selector_all('.m-break .m-pick:not(.lost)') if z.is_visible()]
                if pick and R.random() < .7: tap(R.choice(pick))
                elif c: tap(c[-1])
                elif x: tap(R.choice(x))
                p.wait_for_timeout(260); continue
            if o in ('.m-jirah','.m-mem','.m-fell'):
                snap(f'{ch}{o}'); x = [z for z in p.query_selector_all(o+' button:not([disabled])') if z.is_visible()]; x and tap(R.choice(x)); p.wait_for_timeout(220); continue
            if s['end']: break
            if s['gate']:
                gates += 1; snap(f'{ch}-gate'); look(); chip = p.query_selector('.m-chip:not(.p-edge)')
                if chip and chip.is_visible() and R.random() < .3: tap(chip); p.wait_for_timeout(60)
                tap(p.query_selector('.p-begin')); p.wait_for_timeout(140); continue
            if s['solved']: look(); c = p.query_selector('.t-controls .t-choice.main') or p.query_selector('.t-controls .t-choice'); c and tap(c); p.wait_for_timeout(90); continue
            if s['play']:
                if R.random() < .25: p.evaluate("TAREEKH.playing?.miss?.()"); p.wait_for_timeout(120)
                p.evaluate('TAREEKH.playing?.solve?.()'); p.wait_for_timeout(120)
            t = p.evaluate(STATE)
            if t['id'] == s['id'] and not t['solved'] and not t['over'] and not t['end']:
                x = [z for z in p.query_selector_all('.t-choices button:not([hidden]):not([disabled])') if z.is_visible()]
                if x: tap(R.choice(x)); p.wait_for_timeout(70)
                else:
                    y = [z for z in p.query_selector_all('.t-spot') if z.is_visible()]; y and tap(R.choice(y)); p.wait_for_timeout(80)
        p.wait_for_timeout(300); look(); n = p.evaluate("document.querySelector('.t-story').scrollHeight"); print(f'{ch:2d}  {steps} steps, {gates} begins, {breaks} breaks, end screen {round(n/H,1)} screens, next: {bool(p.query_selector("#app .p-next, #app .t-choice.main"))}',flush=True)
        if a.shots:
            for k in range(0,min(6,int(n/H)+1)): p.evaluate(f"document.querySelector('.t-story').scrollTop={k*(H-90)}"); snap(f'{ch}-end{k}',True)
        if ch < a.last:
            x = [z for z in p.query_selector_all('#app .t-choices .t-choice.main, #app .p-next')]; before = p.evaluate("document.querySelector('.t-page')?.dataset.ch")
            if x: tap(x[0]); p.wait_for_timeout(700)
            if p.evaluate("document.querySelector('.t-page')?.dataset.ch") == before and not p.query_selector('.p-cards'): bugs.append(f'{ch}: the next button did not open the next chapter'); p.evaluate(f'TAREEKH.go({ch+1},true)'); p.wait_for_timeout(400)
    p.goto(U); p.wait_for_selector('.f-go'); p.wait_for_timeout(500); look(); snap('home1'); 
    if a.shots: p.screenshot(path=f'{a.shots}/home1-full.png',full_page=True)
    print('save',p.evaluate("localStorage.getItem('tareekh.season.1').length")); b.close()
print(len(bugs),'problems'); [print('✗',x) for x in bugs[:30]]
