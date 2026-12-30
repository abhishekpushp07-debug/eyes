#!/usr/bin/env python3
"""The puzzles that came with version 1.1, played with real touches at normal speed. python3 tools/fingers.py [--shots DIR]"""
import argparse, functools, http.server, json, math, os, pathlib, re, socketserver, subprocess, sys, threading
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent; ap = argparse.ArgumentParser(); ap.add_argument('--shots',default='/tmp/fingers'); ap.add_argument('--only',default=''); a = ap.parse_args(); os.makedirs(a.shots,exist_ok=True)
site = '/tmp/fingers-site'; subprocess.run(['node',str(ROOT/'tools/build.cjs')],env={**os.environ,'OUT':site,'LINK':'1'},check=True,stdout=subprocess.DEVNULL)
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*x): pass
class S(socketserver.ThreadingMixIn,http.server.HTTPServer): daemon_threads = True
srv = S(('127.0.0.1',0),functools.partial(Q,directory=site)); threading.Thread(target=srv.serve_forever,daemon=True).start(); U = f'http://127.0.0.1:{srv.server_port}/'
STATES = re.search(r"STATES = '''(.*?)'''",(ROOT/'tools/play.py').read_text(),re.S)[1]; bad = 0
def check(name,ok,extra=''):
    global bad; bad += not ok; print(('ok   ' if ok else 'WRONG ')+name+('  '+str(extra) if extra != '' else ''),flush=True)
with sync_playwright() as pw:
    br = pw.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--mute-audio','--disable-dev-shm-usage','--disable-background-networking','--disable-component-update'])
    def scene(n,id,flags={}):
        cx = br.new_context(viewport={'width':390,'height':844},has_touch=True,is_mobile=True); cx.add_init_script("window.TAREEKH_FAST=false;try{localStorage.setItem('tareekh.season.1',JSON.stringify({lang:'en',muted:true,timer:false,flags:{},ch:{}}))}catch{}")
        p = cx.new_page(); p.set_default_timeout(9000); p.on('pageerror',lambda e: check(f'{n}:{id} script error',False,str(e)[:200])); p.goto(U); p.wait_for_selector('.f-go'); p.evaluate('window.TAREEKH_FAST=true'); p.evaluate(f'TAREEKH.go({n},true)'); p.wait_for_timeout(900); seen = p.evaluate(STATES,7); p.evaluate('window.TAREEKH_FAST=false')
        x = seen[id]; x['state']['flags'].update(flags); x['state'].pop('part',None); p.evaluate('x=>TAREEKH.debug.at(x.state,x.before)',x); p.wait_for_timeout(1500)
        for _ in range(16):
            g = p.query_selector('.p-begin')
            if g and g.is_visible() and p.evaluate("e=>+getComputedStyle(e).opacity>.9",g): g.tap(); break
            if not p.query_selector('.t-page.gate'): break
            p.mouse.click(200,300); p.wait_for_timeout(300)
        p.wait_for_timeout(1000); p.screenshot(path=f'{a.shots}/start-{n}-{id}.png'); p.cdp = cx.new_cdp_session(p); return p
    def box(p,s,k=0): return p.evaluate("([s,k])=>{const e=[...document.querySelectorAll('#app '+s)].filter(e=>e.offsetWidth)[k];if(!e)return null;e.scrollIntoView({block:'center',behavior:'instant'});const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height]}",[s,k])
    def touch(p,kind,pts): p.cdp.send('Input.dispatchTouchEvent',{'type':kind,'touchPoints':[{'x':x,'y':y,'id':i} for i,(x,y) in enumerate(pts)]})
    def tap(p,x,y): touch(p,'touchStart',[(x,y)]); p.wait_for_timeout(40); touch(p,'touchEnd',[])
    def draw(p,pts,ms=16):
        touch(p,'touchStart',[pts[0]])
        for q in pts[1:]: touch(p,'touchMove',[q]); p.wait_for_timeout(ms)
        touch(p,'touchEnd',[])
    here = lambda p: p.evaluate("()=>{const g=document.querySelector('.t-page');return {id:g.dataset.scene,solved:g.classList.contains('solved'),flags:TAREEKH.debug.route.at(-1).flags,say:document.querySelector('.t-feedback')?.innerText||''}}")
    shot = lambda p,k: p.screenshot(path=f'{a.shots}/{k}.png'); run = lambda k: not a.only or k in a.only.split(',')
    if run('thumb'):
        p = scene(4,'finger'); b = box(p,'.p-thumb'); touch(p,'touchStart',[(b[0]+b[2]/2,b[1]+b[3]/2)]); p.wait_for_timeout(2600); shot(p,'thumb'); s = here(p); check('thumb held: still reading',s['id'] == 'finger',p.inner_text('.p-reads')); touch(p,'touchEnd',[]); p.wait_for_timeout(1500); s = here(p); check('thumb lifted: Kunal reads the slip',s['id'] in ('pen','walk') and s['flags'].get('c4_late'),s['id'])
        p = scene(4,'finger'); b = box(p,'.p-thumb'); touch(p,'touchStart',[(b[0]+b[2]/2,b[1]+b[3]/2)]); p.wait_for_timeout(8600); touch(p,'touchEnd',[]); p.wait_for_timeout(1200); s = here(p); check('thumb kept down: slip stays hidden',s['id'] == 'walk' and s['flags'].get('c4_hid'),s['id'])
    if run('pen'):
        p = scene(5,'pen'); b = box(p,'.p-pad canvas'); half = [(b[0]+b[2]*(.05+.4*i/30),b[1]+b[3]*(.5+.28*math.sin(i*1.3))) for i in range(31)]; draw(p,half); p.wait_for_timeout(500); s = here(p); shot(p,'pen-half'); check('pen lifted half way: name unfinished',not s['solved'],s['say'].replace('\n',' ')[:60])
        draw(p,[(b[0]+b[2]*(.44+.52*i/36),b[1]+b[3]*(.5+.28*math.sin(i*1.3))) for i in range(37)]); p.wait_for_timeout(3600); s = here(p); shot(p,'pen-done'); check('name written with the finger',s['solved'] or s['id'] == 'likha',s['id']); ink = p.evaluate("TAREEKH.debug.db().ink?.doctor?.length||0"); check('the strokes are kept',ink >= 2,ink)
        c = p.query_selector('.t-controls .t-choice.main'); c and c.click(); p.wait_for_timeout(2500); shot(p,'pen-list'); check('the list shows your handwriting',bool(p.query_selector('.p-ink canvas')),here(p)['id'])
    if run('still'):
        p = scene(6,'d3'); p.wait_for_timeout(2200); b = box(p,'.p-still'); tap(p,b[0]+20,b[1]+20); p.wait_for_timeout(500); s = here(p); check('touching the screen starts it again',not s['solved'] and 'touched' in s['say'],s['say'][:60]); p.wait_for_timeout(8600); s = here(p); check('six seconds without a touch',s['solved'],s['id'])
    if run('glimpse'):
        p = scene(8,'pandrah'); p.wait_for_selector('.p-blur .clear'); b = box(p,'.p-blur .t-paper-body p'); tap(p,b[0]+60,b[1]+b[3]/2); p.wait_for_timeout(500); shot(p,'glimpse'); check('line caught in time','31' in here(p)['say'],here(p)['say'][:60]); [x for x in p.query_selector_all('.t-controls .t-choice.main') if x.is_visible()][-1].click(); p.wait_for_timeout(900); c = p.query_selector('.t-page.solved .t-controls .t-choice.main'); c and c.tap(); p.wait_for_timeout(900); check('and remembered',here(p)['flags'].get('c8_padha') is True,here(p)['id'])
    if run('claps'):
        p = scene(4,'mirrors'); b = box(p,'.c4-taal'); done = 0
        for _ in range(900):
            n = p.evaluate("document.querySelectorAll('.c4-taal .lamp.on').length+'|'+(document.querySelector('.k-count')?.textContent||'')+'|'+document.querySelector('.t-page').classList.contains('solved')")
            if n.endswith('true'): break
            if n.startswith('2|'): p.wait_for_timeout(620); touch(p,'touchStart',[(b[0]+80,b[1]+b[3]/2),(b[0]+b[2]-80,b[1]+b[3]/2)]); p.wait_for_timeout(40); touch(p,'touchEnd',[]); done += 1; p.wait_for_timeout(900)
            else: p.wait_for_timeout(25)
            if done > 7: break
        c = p.evaluate("document.querySelector('.k-count')?.textContent"); shot(p,'claps'); check('two thumbs clap',c and int(c[0]) >= 2,c)
    if run('chips'):
        p = scene(4,'plan')
        for w in ('the switch','Kale’s company','that box'): p.locator('.p-chip',has_text=w).first.tap(); p.wait_for_timeout(200)
        shot(p,'chips'); p.locator('.t-controls .t-choice.main').last.tap(); p.wait_for_timeout(1800); check('the plan in one sentence',here(p)['solved'])
        p = scene(6,'f6')
        for w in ('at home','right now'): p.locator('.p-chip',has_text=w).first.tap()
        p.locator('.k-list .t-choice.main').tap(); p.wait_for_timeout(4300); s = here(p); check('wrong place: nobody moves',not s['solved'] and 'moved' in s['say'],s['say'][:70])
        for w in ('downstairs at the office','right now'): p.locator('.p-chip',has_text=w).first.tap()
        shot(p,'bait'); p.locator('.k-list .t-choice.main').tap(); p.wait_for_timeout(13500); check('downstairs, right now: the shape gets up',here(p)['solved'])
    if run('join'):
        p = scene(14,'jodo')
        for i in range(3): p.locator('.p-note').nth(i).tap(); p.wait_for_timeout(150); p.locator('.p-joinface').tap(); p.wait_for_timeout(500)
        p.wait_for_timeout(1800); shot(p,'join'); check('three pins, one face',here(p)['solved'])
    if run('lines'):
        p = scene(13,'line23'); 
        def card(who,row): p.locator('.c13-card',has_text=who).first.tap(); p.wait_for_timeout(250); p.locator('.c13-row').nth(row).tap(); p.wait_for_timeout(700)
        card('Judge',2); s = here(p); shot(p,'lines1'); check('one card says nothing yet',not s['solved'],s['say'][:60]); card('Bhave',1); p.wait_for_timeout(500); s = here(p); check('both wrong: not yet','ot yet' in s['say'],s['say'][:60]); p.wait_for_timeout(1500); card('Judge',1); card('Bhave',2); p.wait_for_timeout(6000); shot(p,'lines2'); check('both right: both confirmed',here(p)['solved'])
    if run('mark'):
        p = scene(13,'mute'); b = box(p,'.k-press-hold'); touch(p,'touchStart',[(b[0]+b[2]/2,b[1]+b[3]/2)]); p.wait_for_timeout(4200); shot(p,'mute'); check('she asks while you hold mute','Ma' in here(p)['say'],here(p)['say'].replace('\n',' ')[:60]); touch(p,'touchEnd',[]); x = p.locator('.t-choices button',has_text='Lift your finger').first; x.tap(); p.wait_for_timeout(1200); s = here(p); check('or tells the truth',s['id'] == 'maine' and s['flags'].get('HUM13'),s['id'])
    if run('burst'):
        p = scene(11,'aakhri'); b = box(p,'.k-press-hold'); touch(p,'touchStart',[(b[0]+b[2]/2,b[1]+b[3]/2)]); p.wait_for_timeout(3700); touch(p,'touchEnd',[]); p.wait_for_timeout(1500); early = here(p)['solved']; p.wait_for_timeout(4200); check('sixty-one buzzes, then one',not early and here(p)['solved'])
    br.close()
print(bad,'problems'); sys.exit(1 if bad else 0)
