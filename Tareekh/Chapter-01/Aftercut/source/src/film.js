;(()=>{
 const $=q=>document.getElementById(q),app=$('app')
 let resume=false
 try{resume=JSON.parse(localStorage.getItem('tareekh.01.recut.v1'))?.route?.length>1}catch{}
 const box=document.createElement('section')
 box.id='lobby';box.setAttribute('aria-label','Tareekh • Shuruaat')
 box.innerHTML=`<img class="keyArt" alt=""><canvas id="veil" aria-hidden="true"></canvas>
 <div id="credits">
  <small>Mumbai &nbsp; / &nbsp; 22 Feb 2028</small>
  <h1>Tareekh</h1><h2>01 &nbsp; / &nbsp; Shaadi Mein Qatl</h2>
  <p>Tum Mysa ho. Jis aadmi ka case tumne jeeta tha, aaj uski jaan khatre mein hai.</p>
  <button id="filmPlay">Kahani suno &nbsp;·&nbsp; 56 sec</button>
 </div>
 <div id="theatre" hidden>
 <video id="prologue" playsinline controls preload="metadata" aria-label="Mysa ki kahani, Hindi mein"></video>
 <div id="filmText"></div><div id="cannot" hidden></div></div>
 <button id="filmSkip">${resume?'Jaari rakho':'Seedha khelo'}</button>`
 document.body.append(box)
 box.querySelector('img').src=DATA.art.hero
 const film=$('prologue'),skip=$('filmSkip'),play=$('filmPlay'),fallback=$('cannot'),cap=$('filmText')
 let frame,scroll,focus
 function open(){
   window.filmActive=app.inert=true;box.hidden=false;scroll=document.documentElement.style.overflow
   document.documentElement.style.overflow='hidden';window.syncWorld()
 }
 function close(){
   film.pause();cancelAnimationFrame(frame);box.hidden=true
   document.documentElement.style.overflow=scroll;app.inert=window.filmActive=false;window.syncWorld()
   const clip=app.querySelector('video[data-hold]')
   if(clip){delete clip.dataset.hold;clip.play().catch(()=>{})}
   if(focus && focus.isConnected)focus.focus({preventScroll:true})
   else {app.tabIndex=-1;app.focus({preventScroll:true})}
 }
 function fail(){
   film.hidden=cap.hidden=true;fallback.hidden=false
   fallback.innerHTML='<p>Yahaan video nahi chal paaya. Mysa ki kahani padh lo.</p>'
   DATA.subs.forEach(row=>{const p=document.createElement('p');p.textContent=row[2];fallback.append(p)})
   skip.textContent='Khelo'
 }
 function show(){
   cancelAnimationFrame(frame);box.classList.add('screening');$('theatre').hidden=false
   skip.textContent='Film chhodo';film.muted=false
   const cut=innerWidth<innerHeight*.95?'portrait':'prologue'
   $('theatre').classList.toggle('tall',cut==='portrait')
   if(film.dataset.cut!==cut){
      film.dataset.cut=cut
      film.src=DATA.movies[cut]
   }
   else if(film.readyState>0)film.currentTime=0
   film.play().catch(e=>{if(e.name==='NotSupportedError')fail()})
   film.focus()
 }
 window.replayFilm=()=>{focus=document.activeElement;open();show()}
 play.onclick=show;skip.onclick=close;film.onended=close;film.onerror=fail
 film.ontimeupdate=()=>{
   const t=film.currentTime
   cap.textContent=DATA.subs.find(([a,b])=>a<=t&&b>t)?.[2]||''
 }
 box.onkeydown=e=>{if(e.key==='Escape'&&!document.fullscreenElement)close()}
 document.addEventListener('visibilitychange',()=>{if(document.hidden)film.pause()})
 open()
 const canvas=$('veil'),p=canvas.getContext('2d')
 const rand=n=>Math.sin(n*4598)*.5+.5
 let x=-1e3,y=-1e3,last=0,prev=0
 box.onpointermove=e=>{x=e.clientX;y=e.clientY;last=performance.now()}
 function rain(t){
   frame=requestAnimationFrame(rain)
   if(t-prev<33||document.hidden)return
   prev=t
   const w=box.clientWidth,h=box.clientHeight
   if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h}
   p.clearRect(0,0,w,h)
   for(let i=0;i<Math.min(590,w*h/2100);i++){
      const z=rand(i*2+961),b=(rand(i+809)*h+t*(.31+.63*z))%(h+35)-30
      let a=(rand(i+33)*w+2*w-.105*b+9*Math.sin(i+t*.0005))%w
      const gust=Math.exp(-Math.hypot(x-a,y-b)/84-Math.max(0,t-last)/800)
      a+=gust*(a<x?-65:65)
      p.beginPath();p.strokeStyle='rgba(198,230,255,'+(.04+z*.128)+')';p.lineWidth=.47+z*.6
      p.moveTo(a,b);p.lineTo(a-z*2,b+4+17*z);p.stroke()
   }
 }
 if(!matchMedia('(prefers-reduced-motion:reduce)').matches)frame=requestAnimationFrame(rain)
})()
