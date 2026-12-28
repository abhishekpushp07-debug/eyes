;(()=>{
 window.rainWindow=(frame,video)=>{
   const pane=document.createElement('canvas')
   pane.width=960;pane.height=540
   pane.className='mist'
   pane.setAttribute('aria-label','Sheesha saaf karne ke liye swipe karo ya Enter dabaao')
   pane.tabIndex=0;pane.setAttribute('role','button')
   const g=pane.getContext('2d'),w=pane.width,h=pane.height
   const wash=g.createLinearGradient(0,0,0,h)
   wash.addColorStop(0,'#33465c99')
   wash.addColorStop(.48,'#a6b5c6cc')
   wash.addColorStop(1,'#8f9eabb1')
   g.fillStyle=wash;g.fillRect(0,0,w,h)
   let seed=234
   function rand(){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296}
   for(let i=0;i<31000;i++){
     g.fillStyle=i%2?'#fff3d413':'#142b4012'
     g.fillRect(w*rand(),h*rand(),rand()*3,rand()*3)
   }
   for(let i=0;i<950;i++){
     const x=w*rand(),y=h*rand(),r=.55+5*rand()**6
     const glint=g.createLinearGradient(x,y-r*1.5,x,y+r*1.5)
     glint.addColorStop(0,'#00193275');glint.addColorStop(.6,'#1d314722');glint.addColorStop(.93,'#e4fbffac')
     g.beginPath();g.ellipse(x,y,r,r*1.5,.08,0,2*Math.PI);g.fillStyle=glint;g.fill()
   }
   g.globalCompositeOperation='destination-out'
   const brush=document.createElement('canvas')
   brush.width=brush.height=162
   const ctx=brush.getContext('2d'),soft=ctx.createRadialGradient(81,81,38,81,81,81)
   soft.addColorStop(0,'black');soft.addColorStop(.7,'#000b');soft.addColorStop(1,'transparent')
   ctx.fillStyle=soft;ctx.fillRect(0,0,162,162)
   let prev
   function wipe(e){
    const b=pane.getBoundingClientRect(),x=w*(e.clientX-b.left)/b.width,y=h*(e.clientY-b.top)/b.height
    const [a,c]=prev||[x,y],n=Math.ceil(Math.hypot(a-x,c-y)/12)||1
    for(let i=1;i<=n;i++)g.drawImage(brush,a+(x-a)*i/n-81,c+(y-c)*i/n-81)
    prev=[x,y]
   }
   pane.onpointerdown=e=>{prev=null;pane.setPointerCapture(e.pointerId);wipe(e);if(video.paused)video.play().catch(()=>{})}
   pane.onpointermove=e=>{if(pane.hasPointerCapture(e.pointerId))wipe(e)}
   pane.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();g.clearRect(0,0,w,h);if(video.paused)video.play().catch(()=>{})}}
   video.after(pane)
 }
})()
