const {chromium}=require('playwright'),fs=require('fs')
const Q='/tmp/claude-0/s/586396668877/scratchpad/qb/',B=Q+'desk/titles/mini/seasons/s1/e1.bind.toml',S=Q+'desk/titles/mini/seasons/s1/e1.story'
const url=fs.readFileSync(Q+'desk.log','utf8').match(/http:\S+/)[0]
;(async()=>{
 const b=await chromium.launch(),p=await b.newPage({viewport:{width:1400,height:900}})
 const errs=[];p.on('pageerror',e=>errs.push('PAGEERR '+e.message));p.on('console',m=>m.type()!=='log'&&errs.push('CONSOLE '+m.type()+' '+m.text()))
 await p.goto(url);await p.waitForSelector('#script .line')
 const idle=async()=>{await p.waitForTimeout(120);await p.waitForFunction(()=>document.querySelector('main').getAttribute('aria-busy')==='false'&&waiting===0,null,{timeout:60000})}
 const st=async l=>{await idle();const s=await p.evaluate(()=>({msg:message.textContent,now:document.querySelector('#script .now')?.innerText.replace(/\n/g,' '),point:!document.getElementById('point').hidden,opts:[...options.children].map(x=>x.innerText.replace(/\n/g,' ')),refusal:document.querySelector('.refusal')?.textContent,words:document.getElementById('draft').hidden?null:words.textContent,open:document.getElementById('open').textContent,thing:thing()?.key,name:document.getElementById('name').value}));console.log(l,JSON.stringify(s));return s}
 const shot=n=>p.screenshot({path:Q+'shots/'+n+'.png'})
 const text=()=>fs.readFileSync(B,'utf8'),before=text()
 // from the list of what is still open: a word in a paper
 await p.locator('#waiting .line',{hasText:/^55/}).click();await st('waiting hatch')
 await p.selectOption('#thing','paper slip');await st('paper');await shot('8-paper')
 const span=p.locator('.sheet p').nth(3).locator('span');const r=await span.boundingBox()
 await span.dblclick({position:{x:45,y:8}});await st('dblclick word');await shot('9-word')
 await p.locator('#drop').isVisible()&&await p.click('#drop');await st('no')
 await span.click({position:{x:5,y:8}});await st('whole line')
 await p.click('#write');await st('write paper')
 // Hindi name on a place, outline
 await p.locator('#waiting .line',{hasText:/^51/}).click();await st('waiting DIFF')
 await p.selectOption('#thing','picture return-gate');await st('pic')
 await p.fill('#name','खिड़की 🪟');await p.check('#outline')
 const pic=async()=>p.locator('.picture').boundingBox()
 const path=async pts=>{const bx=await pic();const at=([x,y])=>[bx.x+x*bx.width,bx.y+y*bx.height];await p.mouse.move(...at(pts[0]));await p.mouse.down();for(const q of pts.slice(1))await p.mouse.move(...at(q),{steps:4});await p.mouse.up()}
 await path([[.1,.18],[.38,.2],[.36,.57],[.12,.55],[.1,.18]]);await st('outline hindi');await shot('10-outline')
 await p.click('#write');await st('write hindi');console.log(text().match(/\[\[art\.regions\]\][^\[]*\[[^\]]*\][^\[]*/g)?.join('\n'))
 // scribble
 await p.locator('#options .line').nth(1).click();await st('cart option')
 await path([[.6,.7],[.7,.7],[.8,.7]]);await st('straight scribble');await shot('11-scribble')
 await path([[.62,.5],[.622,.502]]);await st('tap outside')
 await path([[.2,.3],[.2,.3]]);await st('tap on marked')
 await p.click('#write');await st('two answers same place')
 // film
 await p.locator('#waiting .line',{hasText:/^26/}).click();await st('waiting CLOCK')
 await p.selectOption('#thing','film hall');await st('film')
 await p.waitForTimeout(800);await shot('12-film')
 await p.locator('.film button',{hasText:'▶'}).click();await p.waitForTimeout(300)
 console.log(await p.locator('.film output').textContent())
 await p.locator('.film button',{hasText:'This moment'}).click();await st('moment')
 if(await p.locator('#write').isVisible()){await p.click('#write');await st('write moment')}
 // a script that changed under the desk
 const s0=fs.readFileSync(S,'utf8');fs.writeFileSync(S,s0.replace('@ Nell\n','# a new note\n# two of them\n@ Nell\n'))
 await p.locator('#waiting .line').first().click();await st('after script edit: waiting first')
 await p.selectOption('#thing','talk 0');await st('talk')
 await shot('13-talk')
 await p.locator('#stage [data-line]').first().click();await st('touch a message');
 if(await p.locator('#write').isVisible()){await p.click('#write');await st('write with a new script')}
 await shot('14-after')
 for(let i=0;i<8&&await p.locator('#undo').isVisible();i++){await p.click('#undo');await st('undo '+i)}
 fs.writeFileSync(S,s0)
 console.log('same file again',text()===before)
 console.log(errs.join('\n'))
 await b.close()
})().catch(e=>{console.error('FAIL',e.message);process.exit(1)})
