#!/usr/bin/env python3
"""season"""
import argparse, fcntl, http.server, json, os, pathlib, random, re, socketserver, subprocess, sys, threading, time
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent
ap = argparse.ArgumentParser(); ap.add_argument('n',nargs='?',default='1'); ap.add_argument('--first',type=int,default=1); ap.add_argument('--last',type=int,default=15); ap.add_argument('--site',default=''); ap.add_argument('--lang',default='hi'); ap.add_argument('--size',default='390x844'); ap.add_argument('--shots',action='store_true'); ap.add_argument('--gate',action='store_true',help='the page as it is before a puzzle: story, who is here, calm or risk'); ap.add_argument('--only',default=''); ap.add_argument('--walks',type=int,default=2); ap.add_argument('--slow',action='store_true'); ap.add_argument('--seed',type=int,default=1); ap.add_argument('--wait',type=int,default=2600); ap.add_argument('--flags',default=''); ap.add_argument('--part',default='')
try: os.nice(-10)
except OSError: pass
a = ap.parse_args(); NN = str(int(a.n)).zfill(2); W,H = map(int,a.size.split('x')); only = [x for x in a.only.split(',') if x]
site = pathlib.Path(a.site) if a.site else ROOT/'site'
if not a.site: subprocess.run(['node',str(ROOT/'tools/build.cjs')],check=True)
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

import time as _t
bugs=[]
with sync_playwright() as pw:
    br=pw.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--mute-audio','--disable-dev-shm-usage','--disable-background-networking','--disable-component-update'])
    cx=br.new_context(viewport={'width':W,'height':H},has_touch=True,is_mobile=W<1000)
    cx.add_init_script(f"window.TAREEKH_FAST=true;try{{if(!localStorage.getItem('tareekh.season.1'))localStorage.setItem('tareekh.season.1',JSON.stringify({{lang:'{a.lang}',muted:true,timer:true,flags:{{}},ch:{{}}}}))}}catch{{}}")
    p=cx.new_page(); p.set_default_timeout(15000); where=['home']
    p.on('pageerror',lambda e: bugs.append(f'{where[0]}: {str(e)[:220]}')); p.on('response',lambda r: bugs.append(f'{where[0]}: not found {r.url[len(URL):]}') if r.status==404 and 'favicon' not in r.url else None)
    p.goto(URL); p.wait_for_selector('.f-go'); R=random.Random(a.seed)
    p.evaluate(f'TAREEKH.go({a.first},true)'); p.wait_for_selector('.t-page')
    for ch in range(a.first,a.last+1):
        road=[]; stuck=0; t=_t.time()
        for _ in range(420):
            s=p.evaluate("()=>{const g=document.querySelector('.t-page');return {ch:g.dataset.ch,id:g.dataset.scene,end:g.classList.contains('end'),solved:g.classList.contains('solved'),play:!!TAREEKH.playing,n:TAREEKH.debug.route.length,win:!!TAREEKH.debug.live().win}}"); where[0]=s['ch']+'/'+s['id']
            if not road or road[-1]!=s['id']: road.append(s['id'])
            if s['end']: break
            if s['solved']: p.evaluate("document.querySelector('.t-controls .t-choice.main').click()")
            elif s['play'] and (s['win'] or not p.query_selector('.t-choices button')): p.evaluate('TAREEKH.playing.solve()')
            else:
                q=p.evaluate("[...document.querySelectorAll('.t-choices button,.t-spot')].filter(b=>b.offsetWidth).length")
                if q: p.evaluate("k=>[...document.querySelectorAll('.t-choices button,.t-spot')].filter(b=>b.offsetWidth)[k].click()",R.randrange(q))
            p.wait_for_timeout(45); n=p.evaluate("[TAREEKH.debug.route.length,document.querySelector('.t-page').classList.contains('solved')]")
            if n==[s['n'],s['solved']]: stuck+=1; p.wait_for_timeout(120)
            else: stuck=0
            if stuck>16: bugs.append(where[0]+': stuck'); break
        fl=p.evaluate("Object.keys(TAREEKH.debug.db().flags).filter(k=>!/^c\\d/.test(k)).join(' ')")
        env=p.evaluate("[...document.querySelectorAll('.t-envelope b')].map(x=>x.innerText)")
        print(f'{ch:2} {len(road)} scenes -> {road[-1]}  {_t.time()-t:.0f}s  {fl} {env}'); sys.stdout.flush()
        if a.shots: p.screenshot(path=f'/tmp/season-{a.lang}-{ch:02}.png')
        if stuck>16: break
        nx=p.evaluate("[...document.querySelectorAll('.t-choices button')].findIndex(b=>/Agla chapter|Next chapter/.test(b.innerText))")
        if ch<a.last:
            if nx<0: bugs.append(f'{ch}: no way to the next chapter'); break
            p.evaluate("k=>document.querySelectorAll('.t-choices button')[k].click()",nx); p.wait_for_function("n=>document.querySelector('.t-page')&&+document.querySelector('.t-page').dataset.ch===n",arg=ch+1)
    p.evaluate('TAREEKH.home()'); p.evaluate("document.getElementById('app').hidden=true;document.getElementById('front').hidden=false"); p.wait_for_timeout(400); p.screenshot(path=f'/tmp/season-{a.lang}-home.png',full_page=False); print('size of the save:',p.evaluate("localStorage.getItem('tareekh.season.1').length"))
    br.close()
srv.shutdown(); print(len(bugs),'problems'); print('\n'.join(dict.fromkeys(bugs)))
