(()=>{
const games=window.GAMES={},mk=(e,cls,p,text)=>{const t=document.createElement(e);t.className=cls;if(text)t.textContent=text;p.append(t);return t}
function make(layer,api){
 const root=mk('div','gx',layer),{act,art,sound}=api
 const block=(cls='',par=root,v='')=>mk('div',cls,par,v)
 const image=(id,par=root)=>{const i=mk('img','',par);i.alt='';i.draggable=false;i.src=art(id);return i}
 const btn=(par,t,cb,c='')=>{const b=mk('button',c,par,t);b.onclick=e=>{e.stopPropagation();sound('click');cb(e,b)};return b}
 const jump=(goto,label,set,note)=>act({label,goto,set,note})
 function tabs(par,titles,fn){
  let all=titles.map((t,i)=>btn(par,t,()=>select(i)))
  function select(i){all.forEach((b,j)=>b.setAttribute('aria-pressed',String(i===j)));fn(i)}
  select(0);return select
 }
 return {root,block,image,btn,jump,tabs,...api}
}
games.curtain=(layer,api)=>{
 const {block,image,btn,jump,sound}=make(layer,api)
 image('clearwing')
 const zone=block('swipe'),halves=[-1,1].map(()=>{const d=block('half',zone);image('finale',d);return d})
 const hand=block('actions',zone)
 let start=0,opened=false,tid
 function move(value,animate){
  halves.forEach((d,i)=>{d.style.transition=animate?'transform .46s cubic-bezier(.2,.7,.2,1)':'none';d.style.transform='translateX('+((i?1:-1)*value*100)+'%)'})
  hand.style.opacity=1-value
 }
 function open(){
  if(opened)return
  opened=true;sound('paper');move(1,true)
  tid=setTimeout(()=>jump('back','Parde ke peechhe dekha'),480)
 }
 btn(hand,'‹   Parda kheecho   ›',open,'ok')
 zone.onpointerdown=e=>{if(opened)return;start=e.clientX;zone.setPointerCapture(e.pointerId)}
 zone.onpointermove=e=>{if(!opened&&zone.hasPointerCapture(e.pointerId))move(Math.min(1,Math.abs(e.clientX-start)*2/zone.clientWidth),false)}
 zone.onpointerup=open
 zone.onpointercancel=()=>{if(!opened)move(0,true)}
 return ()=>clearTimeout(tid)
}
function target(layer,api,stage=false){
 const {block,image,btn,jump,tabs,say,sound,scene}=make(layer,api)
 const img=image(scene.art),probe=block('probe'),bar=block('actions')
 let found=false,seen=new Set(),done=false
 function conf(){
  if(!found||done)return
  if(seen.size!==2){say('Isi jagah ko doosri photo mein bhi dekho. Neeche waqt badlo.');return}
  done=true;btn(bar,stage?'Panel dekho':'Peti dekho',()=>jump(stage?'screws':'crate',stage?'Stage ka kona':'Peti ka kona'),'ok')
  say(stage?'Kone mein ek panel hai. Bada karke dekho.':'Peechhe ki mez par neeli peti. Dono waqt ka close-up mila.');sound('latch')
 }
 tabs(bar,stage?['16:05','19:31']:['20:54','20:56'],i=>{img.src=api.art((stage?'stage':'ritual')+(i+1));seen.add(i);conf()})
 const places=stage?[[0,54,38,45,'Baaya kona'],[35,11,21,60,'Seedhi','Seedhi hat gayi hai. Bijli ka saamaan dekho.'],[59,0,18,82,'Ladi','Ek ladi neeche aa gayi. Ab bijli ka saamaan dekho.'],[78,15,21,68,'Raasta','Tray ke saath koi guzra. Datta ne kis cheez ko band bataaya tha?']]:[[73,43,27,39,'Peechhe ki mez'],[30,19,40,55,'Daksh aur Ira','Peda aadha hua. Ira ne bataaya tha. Uske kandhe ke paar dekho.'],[0,40,29,42,'Mehmaan','Mehmaan ka phone dono mein hai. Doosri taraf mez ka kinaara dekho.']]
 places.forEach(([x,y,w,h,name,msg],index)=>{
  const b=btn(probe,'',(e,b)=>{if(!index){b.classList.add('glow');found=true;conf()}else say(msg)})
  b.setAttribute('aria-label',name)
  Object.assign(b.style,{left:x+'%',top:y+'%',width:w+'%',height:h+'%'})
 })
 probe.onclick=()=>say(stage?'Left wing, neeche ka saamaan dekho.':'Ira ke peechhe mez par kya hai?')
}
games.photos=(l,a)=>target(l,a)
games.stage=(l,a)=>target(l,a,true)
function closeup(layer,api,stage=false){
 const {block,image,btn,jump,tabs,say,sound,scene,art}=make(layer,api)
 const box=block('magnifier'),img=image(scene.art,box)
 const width=stage?528:274,x=stage?-20:972,y=stage?405:366
 img.style.width=1280/width*100+'%';img.style.height=1280/width*100+'%'
 img.style.left=-100*x/width+'%';img.style.top=-100*y/width*16/9+'%'
 const grid=block(stage?'screws':'shelf'),bar=block('actions'),picked=new Set(),seen=new Set()
 const size=stage?1:2,keys=stage?[4]:[4,12]
 tabs(bar,stage?['16:05','19:31']:['20:54','20:56'],i=>{img.src=art((stage?'stage':'ritual')+(i+1));seen.add(i)})
 const counter=block('counter',bar,'0 / '+size)
 let tries=0
 const slots=Array.from({length:stage?4:12},(_,j)=>{
  const index=j+1
  const b=btn(grid,'',()=>{
   if(picked.has(index))picked.delete(index)
   else{if(picked.size>=size)picked.delete([...picked][0]);picked.add(index)}
   slots.forEach((t,i)=>{const on=picked.has(i+1);t.classList.toggle('chosen',on);t.setAttribute('aria-checked',String(on))})
   counter.textContent=picked.size+' / '+size
   say(picked.size===size?'Dono waqt mila liye? Phir “Pakki baat” dabaao.':stage?'Ek pench chuno.':'Ek aur khaana chuno.')
  })
  b.setAttribute('role','checkbox');b.setAttribute('aria-checked','false')
  b.setAttribute('aria-label',stage?['Upar baaya','Upar daaya','Neeche baaya','Neeche daaya'][j]:'Khaana '+index)
  if(stage)Object.assign(b.style,{position:'absolute',left:((j%2?404:98)-x)/width*100-7+'%',top:((j>1?604:467)-y)/width*16/9*100-12+'%',width:'14%',height:'24%'})
  else mk('span','',b,String(index))
  return b
 })
 btn(bar,'Pakki baat',()=>{
  if(seen.size<2)return say('Doosre waqt par bhi tap karo. Nishaan wahin rahenge.')
  if(picked.size!==size)return say(stage?'Ek pench chuno.':'Dono badli hui jagah chuno.')
  if(keys.every(k=>picked.has(k))){
    sound('latch')
    if(stage)jump('guard','Chaandi ka pench',tries?'rigHint':'rigEye',{id:'screw',title:'16.05 → 19.31  /  Panel',art:'stage2',text:'Neeche daayin taraf pehle seedhi jhirri thi. Ab chaandi jaisa pench hai, beech mein chaukona gaddha. Andar kya hai, abhi pata nahi.'})
    else jump('count','4 aur 12',tries?'crateHint':'crateEye',{id:'switch',title:'20.54 → 20.56  /  Gyarah',art:'ritual2',text:'Pehle 4 khaali, 5 par R, 12 par kaali lakeer. Phir 4 mein saaf dhakkan, 5 par R, 12 khaali. Isse yeh saabit nahi hota ki Daksh ne kaunsi bottle li.'})
  }else{sound('error');tries++;say(stage?'Iski jhirri ab bhi seedhi hai. '+(tries>1?'Neeche daayin taraf dekho.':'Ek pench ka rang bhi badla hai.'):tries>1?'Pehli photo mein 4 dekho. Doosri mein neeche daaya kona.':'R waali bottle abhi bhi paanch mein hai. Dono baar khaali jagah dhoondho.')}
 },'ok')
}
games.crate=(l,a)=>closeup(l,a)
games.screws=(l,a)=>closeup(l,a,true)
games.clocks=(layer,api)=>{
 const {block,image,btn,jump,say,sound}=make(layer,api)
 image('cuttings')
 const table=block('twins'),left=block('',table),right=block('',table)
 mk('b','',left,'Group se hataaya');mk('b','',right,'Maut ki khabar')
 const active=[null,null],win=new Set()
 function card(side,value,t,sub){
  const b=btn(side?right:left,t,()=>{
   active[side]?.b.classList.remove('pick')
   active[side]={b,value};b.classList.add('pick')
   if(!active[0]||!active[1])return
   if(active[0].value!==active[1].value){sound('error');say('Dopahar 1:10 ko 24 ghante waali ghadi par kya likhenge?');active.forEach(o=>o.b.classList.remove('pick'))}
   else{sound('latch');win.add(value);active.forEach(o=>{o.b.disabled=true;o.b.className='matched';o.b.prepend('✓ ')});say('Ek waqt mil gaya. Ab doosra dekho.')}
   active.fill(null)
   if(win.size===2)jump('yash','Ghadiyaan milaayi','clock',{id:'clock',title:'Rohit aur Yash  /  Do haadse',text:'Rohit Sanghvi • 29 Feb 2024, 23:52\nYash Bhatia • 9 Aug 2026, 13:10\nDono baar maut ka waqt aur group se hataane ka minute ek hai. Akhbaar agle din ka tha. Din police se pakka karna hoga.'})
  })
  mk('span','',b,sub)
 }
 card(0,0,'Rohit  ·  23:52','29 Feb 2024')
 card(0,1,'Yash  ·  13:10','9 Aug 2026')
 card(1,1,'Dopahar 1:10','Site launch  ·  10 Aug ’26')
 card(1,0,'Raat 11:52','Office party  ·  1 Mar ’24')
}
games.cams=(l,a)=>{
 const {block,image,btn,jump,say,root}=make(l,a)
 const table=block('switchboard')
 ;['Gate 2','Driveway','Lawn','Tent','Stage','Lift'].forEach((n,i)=>{
  let b=btn(table,'',()=>{
   table.hidden=true;table.style.display='none'
   const box=block(),z=image('cam'+i,box)
   z.style.objectFit='contain'
   block('stamp',box,'0'+(i+1)+'  /  '+n)
   say(['Yahaan do petiyaan saath aayin. Neeli waali ke saath peela rumaal hai.','Safed peti andar. Peela rumaal daayin taraf gaya.','Yahaan phool lag rahe hain. Rumaal nahi dikh raha.','Paani, neeli peti aur peela rumaal. Neeche frame bacha lo.','Safed waali mein cable hai.','Lift khaali hai.'][i])
   const row=block('actions',box)
   btn(row,'‹ Chhe camera',()=>{box.remove();table.style.display='grid';table.hidden=false;say('')})
   btn(row,'Frame rakho',()=>{if(i===3)jump('blind','Cam 4', 'cam4',{id:'water',title:'13.52  /  Neeli peti',text:'Peela rumaal paani ki peti leke tent mein gaya. Doosri peti mein taar the.',movie:'W0101'})
   else say('Bunty|Sir, jahaan usne neeli peti rakh di woh shot chahiye. Tent dekhu?')},'ok')
  })
  image('cam'+i,b);mk('span','',b,'0'+(i+1)+' '+n)
 })
}
function sweep(b,draw,finish){
 let start=0,busy=false,id,down=false,at=0
 const set=p=>{at=Math.min(1,Math.max(0,p));draw(at)}
 function run(){
  if(busy)return
  busy=true;let before=performance.now(),from=at
  function next(t){set(from+(t-before)/850);if(at<1)id=requestAnimationFrame(next);else finish()}
  id=requestAnimationFrame(next)
 }
 b.onpointerdown=e=>{if(busy)return;down=true;start=e.clientX;b.setPointerCapture(e.pointerId)}
 b.onpointermove=e=>{if(down&&!busy)set((start-e.clientX)/(b.clientWidth*.65))}
 b.onpointerup=()=>{down=false;run()};b.onpointercancel=()=>{down=false;if(!busy)set(0)}
 b.onclick=run
 return ()=>{cancelAnimationFrame(id);busy=true}
}
games.cap=(l,a)=>{
 const {image,btn,jump,root,block}=make(l,a)
 image('cap');const b=btn(root,'',()=>{},'turn');b.setAttribute('aria-label','Dhakkan ghumaao')
 block('stamp',root,'21:22  /  Lawn')
 return sweep(b,p=>b.style.setProperty('--deg',-205*p+'deg'),()=>jump('near','Dhakkan khola','openCap'))
}
games.erase=(l,a)=>{
 const {image,block,root,scene,btn,jump}=make(l,a)
 image('screen');const wrap=block('phone')
 mk('b','',wrap,'DAKSH  /  20:41     ·     DRAFT')
 const txt=mk('p','',wrap),str=mk('span','',txt,scene.draft);mk('i','',txt,'│')
 const b=btn(wrap,'‹   Mitaane ke liye kheecho',()=>{},'rail')
 return sweep(b,p=>{b.style.setProperty('--wipe',p*100+'%');str.textContent=scene.draft.slice(0,Math.ceil((1-p)*scene.draft.length))},()=>jump('post','Draft mitaaya','erased'))
}
games.echo=(l,a)=>{
 const {image,block,scene,btn,jump,sound}=make(l,a)
 image('screen');const wrap=block('phone')
 mk('b','',wrap,'COURT ROOM 6     /     ~KHATA')
 const txt=mk('p','',wrap,'typing…'),bar=block('actions',wrap)
 let start=performance.now(),id
 function tick(t){
  const p=Math.max(0,(t-start-820)/2450)
  if(p>0)txt.textContent=scene.draft.slice(0,Math.ceil(p*scene.draft.length))
  if(p<1)id=requestAnimationFrame(tick)
  else{sound('note');btn(bar,'Meri chat kholo',()=>jump('chat','Sent messages dekhe'),'ok')}
 }
 id=requestAnimationFrame(tick)
 return ()=>cancelAnimationFrame(id)
}
})()
