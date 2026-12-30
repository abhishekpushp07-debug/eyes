#!/usr/bin/env python3
"""Plays the whole season in one browser, chapter after chapter, with the saves carried on: python3 tools/season.py --lang hi --seed 1 [--from 1 --to 15]"""
import sys,re,pathlib
src=(pathlib.Path(__file__).parent/'play.py').read_text()
head=src[:src.index("STATES = ")].replace("ap.add_argument('n')","ap.add_argument('n',nargs='?',default='1'); ap.add_argument('--first',type=int,default=1); ap.add_argument('--last',type=int,default=15); ap.add_argument('--site',default='')")
head=re.sub(r"site = pathlib.*?sys\.exit\(1\)\n","site = pathlib.Path(a.site) if a.site else ROOT/'site'\nif not a.site: subprocess.run(['node',str(ROOT/'tools/build.cjs')],check=True)\n",head,flags=re.S)
head=re.sub(r'""".*?"""\n','"""season"""\n',head,count=1,flags=re.S)
body='''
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
        fl=p.evaluate("Object.keys(TAREEKH.debug.db().flags).filter(k=>!/^c\\\\d/.test(k)).join(' ')")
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
srv.shutdown(); print(len(bugs),'problems'); print('\\n'.join(dict.fromkeys(bugs)))
'''
open(pathlib.Path(__file__).parent/'_season.py','w').write(head+body)
import subprocess; sys.exit(subprocess.run([sys.executable,str(pathlib.Path(__file__).parent/'_season.py'),*sys.argv[1:]]).returncode)
