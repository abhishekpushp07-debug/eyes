"""Run with a Chromium path as argument. Requires playwright."""
from pathlib import Path as P
from playwright.sync_api import sync_playwright
import sys,json
root=P(__file__).parent.resolve(); html=root/'Tareekh-Chapter-04.html'
(root/"plates").mkdir(exist_ok=True)
if "--shots" in sys.argv:(root.parent/"manual").mkdir(exist_ok=True)
with sync_playwright() as ap:
 b=ap.chromium.launch(executable_path=sys.argv[1] if len(sys.argv)>1 else None,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage'])
 for w in [360,980,320]:
  page=b.new_page(viewport={'width':w,'height':790},offline=True)
  err=[];page.on('pageerror',lambda x:err.append(str(x)))
  page.goto(html.as_uri())
  page.evaluate('document.fonts.ready')
  if '--shots' in sys.argv:page.screenshot(path=str(root.parent/f'manual/cover{w}.png'))
  page.locator('#film1').click()
  assert page.locator('#cinema').is_visible()
  page.locator('[data-k=go]').click()
  assert page.evaluate("n===4 && current.v.i==='9' && !reader")
  if '--shots' in sys.argv:page.screenshot(path=str(root.parent/f'manual/open{w}.png'))
  print(w, page.evaluate('''()=>{
   const check=(q,m)=>{if(!q)throw Error(m)};
   let roads=[],success=0,wide=0,checks=0;
   const run=(params,erase)=>{
    mem.h=seed4();mem.n=4;n=4;reader=false;render();let it=0,didLook=false;
    const h=mem.h.slice(),init=walk(3,false,h),decisions=init.pages[3].filter(r=>r.sel!=null).map(r=>({id:r.v.i,index:r.sel,prior:r.trail||[]}));
    let a=decode({chapter:3,edition:'kinaara-v1',fromChapter2:[0,0,0,0,0,0,0,0,0],decisions});check(a.n===4,'import');
    while(current&&it<128){
     it++;const v=current.v,k=v.i;
     if(k==='672'){action('mark','P0407');check(visible().has('P0407'),'missing photo')}
     const idx=k==='495'&&!didLook?2:k==='672'?erase:params[k]??best(v,ctx.fs);
     if(k==='495'&&idx===2)didLook=true;
     if(k==='495'){inspect('P0408');let zoom=$('panel').querySelector('[data-shot="2"]');check(zoom,'zoom');zoom.click();check(zoom.getAttribute('aria-pressed')==='true','edge');action('close')}
     const b=document.querySelector('#pending [data-k=select][data-i="'+idx+'"]');check(b,'button '+k+' '+idx);b.click();let box=$('panel');if(box.open)box.querySelector('[data-k=choose]').click();
     if(k==='672'){check(visible().has('P0407')===(erase===1),'photo retained');action('shelf');check(!!$('panel').querySelector('[data-i="P0407"]')===(erase===1),'photo shelf');action('close')}
     if(document.documentElement.scrollWidth>innerWidth+2)wide++;checks++;
    }
    check(it<128&&!current,'end');const fs=ctx.fs;
    const ending=fs.has('LIKHA')?'statement':!fs.has('CUE4')?'brass':fs.has('EMPTY4')?'safe':'glass';
    const saved=decode({edition:'tareekh-season-one',n:4,h:mem.h});check(walk(4,false,saved.h).idx===mem.h.length,'replay');
    const z=ctx.questions.find(x=>x.n===4&&x.id==='137');action('rewind',z.idx);check(current.v.i==='137','rewind');
    return ending;
   };
   const v=chapters[3].ev.find(v=>v.i==='137'),a=v.o.findIndex(o=>o.f.includes('LIKHA')),b=v.o.findIndex(o=>!o.f.includes('LIKHA')&&!o.look);
   for(const p of [{137:a},{137:b,495:0},{137:b,495:1,517:0},{137:b,495:1,517:1}])for(const erase of [0,1])roads.push(run(p,erase));
   check(new Set(roads).size===4,'outcome '+roads);check(wide===0,'overflow '+wide);
   const m=mem.h.slice();action('home');action('read');check(n===4&&reader&&!current,'read');action('play');check(current.v.i==='137'&&m.length===mem.h.length,'play');action('prefs');action('wipe');check(n===4&&current.v.i==='9','wipe');return {roads,wide,checks}
  }'''))
  assert not err,err
  if w==360:
   q=page.evaluate("""()=>{let a={};for(const k of ['P401','P0407','P0408','A0401'])for(const [i,x] of (filmCuts[k]||[k]).entries()){let b=document.createElement('div');b.innerHTML=viewFrame(k,i);let svg=b.querySelector('svg');svg.setAttribute('xmlns','http://www.w3.org/2000/svg');svg.setAttribute('style','background:#0c2027');a[k+'-'+(i+1)]=svg.outerHTML}return a}""")
   for name,s in q.items():(root/'plates'/(name+'.svg')).write_text(s)
  page.close()
 b.close()
