function illustrate(n){
 const tint=['','#84432c','#41475b','#72433e','#6c273c','#46605b','#704552','#6c4f33','#493447','#923b3f','#243440','#344d56','#98714c','#182838','#9e673b','#7f2533'][n];
 let r=435+n*113;const rnd=()=>((r=r*16807%2147483647)/2147483647),rect=(x,y,w,h,fill,op=1)=>'<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" fill="'+fill+'" opacity="'+op+'"/>',circle=(x,y,d,c,op=1)=>'<circle cx="'+x+'" cy="'+y+'" r="'+d+'" fill="'+c+'" opacity="'+op+'"/>',line=(a,b,c,d,col,w=1,op=1)=>'<path d="M'+a+' '+b+'L'+c+' '+d+'" stroke="'+col+'" stroke-width="'+w+'" opacity="'+op+'"/>',rep=(m,f)=>Array.from({length:m},(_,i)=>f(i)).join(''),black='#08191e',gold='#ffd68b',x=145+Math.round(rnd()*470);
 let art='<svg class="art" aria-hidden="true" viewBox="0 0 760 218" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="dusk" x1="0" x2="0" y1="0" y2="1"><stop stop-color="#0a2028"/><stop offset=".57" stop-color="'+tint+'"/><stop offset=".72" stop-color="#d59159"/><stop offset="1" stop-color="#09292d"/></linearGradient><radialGradient id="fire"><stop stop-color="#ffda8d"/><stop offset="1" stop-color="#ff9460" stop-opacity="0"/></radialGradient></defs>'+rect(0,0,760,218,'url(#dusk)')+circle(x,92,162,'url(#fire)',.42)+circle(x,92,25,gold,.9);
 art+=rep(97,()=>circle(760*rnd(),rnd()*117,rnd()*.85,gold,rnd()*.8));
 for(let j=0;j<2;j++){
  for(let l=-40;l<780;){
   let w=13+rnd()*26,h=(18+rnd()**3*89)*(j?.76:1),b=145+j*10;
   let ink=j?'#09272c':'#28343b';art+=rect(l,b-h,w+2,h,ink,j?.97:.74);
   if(rnd()<.4)art+=rect(l+3,b-h-5,8,6,ink)+line(l+5,b-h,l+5,b-h-15,ink);
   for(let y=b-h+4;y<b-3;y+=7)for(let a=l+4;a<l+w-4;a+=6)if(rnd()<.32)art+=rect(a,y,2.6,2,gold,rnd()*.8+.14);
   l+=w
  }
 }
 art+=rect(0,155,760,63,'#0b2c33',.8)+rep(240,()=>rect(rnd()*760,155+rnd()*64,1+rnd()*29,.8,gold,rnd()*.38));
 if([2,7,13,14].includes(n)){
  art+=rep(5,i=>'<path d="M'+(i*160-20)+' 220V0h160v220h-16V100q0-43-64-78-64 35-64 78v120Z" fill="'+black+'"/>')+rect(0,189,760,30,black)+rep(71,i=>rect(11*i,166,3.5,32,black))+rect(0,164,760,5,black);
  art+=line(380,0,380,52,black,2)+circle(380,55,29,'url(#fire)')+circle(380,54,6,gold)
 }else if([1,4,6,9,10,15].includes(n)){
  art+=rep(31,i=>{let a=i*26-6,b=18+Math.sin(i*Math.PI/15)*32;return line(a,b,a+26,18+Math.sin((i+1)*Math.PI/15)*32,black,1.8)+line(a,b,a,b+6,black)+circle(a,b+7,15,'url(#fire)',.72)+circle(a,b+7,2.7,'#fff1c5')});
  art+=rect(0,190,760,28,black)+rep(2,i=>'<polygon points="'+(i?680:80)+',8 '+(i?345:208)+',194 '+(i?585:475)+',194" fill="#ffe2a5" opacity=".155"/>');
  if([9,15].includes(n))art+=rect(254,35,252,142,black)+rect(260,41,240,130,'#f5cb8b',.92)+circle(380,106,47,black,.13)+line(380,46,380,166,black,1,.24)+line(264,106,496,106,black,1,.24);
  art+=rep(28,i=>{let a=i*30-14,b=177+rnd()*23;return circle(a,b,8+rnd()*4,black)+circle(a,b+23,18,black)});
  for(const a of [54,693])art+=rect(a,0,13,192,black)+rep(9,i=>line(a-10,i*22,a+23,i*22+22,black,2))+rep(9,i=>line(a+23,i*22,a-10,i*22+22,black,2))
 }else{
  art+='<path d="M-6 207Q260 156 768 165V220H-6Z" fill="'+black+'"/>';
  art+=rep(18,i=>{let a=25+i*83-i*i*2.45,b=200-35*Math.sin(i/11),h=110/(1+i*.35);return line(a,b,a,b-h,black,4-i*.18)+line(a,b-h,a+12,b-h,black,2)+circle(a+12,b-h+2,h/2,'url(#fire)',.6)+circle(a+12,b-h+2,2.5,gold)});
  art+=rep(4,i=>'<path d="M-20 '+(i*8+6)+' Q330 '+(100+i*9)+' 770 '+(3+i*4)+'" stroke="'+black+'" stroke-width="1.6" fill="none"/>')
 }
 const path=(d,color=black,op=1)=>'<path d="'+d+'" fill="'+color+'" opacity="'+op+'"/>',
 group=(x,y,z,inside)=>'<g transform="translate('+x+' '+y+') scale('+z+')">'+inside+'</g>',
 ring=(x,y,d,w,col=black)=>'<circle cx="'+x+'" cy="'+y+'" r="'+d+'" stroke="'+col+'" stroke-width="'+w+'" fill="none"/>',
 lit=(a,b,c=gold)=>circle(a,b,19,'url(#fire)',.67)+circle(a,b,2.5,c);
 const glass='#c88b50', wine='#692c29';
 const taxi=(x,y,z)=>group(x,y,z,path('M0 0V-12Q1-18 22-18L34-36Q54-40 78-36L97-17L117-13Q122-12 122 0Z')+path('M24-17L35-35Q57-39 77-35L96-17Z',glass)+path('M30-19L40-32H54V-19ZM58-32H75L88-19H58Z')+rect(48,-42,16,5,glass)+circle(23,0,10,black)+circle(97,0,10,black)+ring(23,0,5,1,glass)+ring(97,0,5,1,glass)+lit(117,-9)+lit(4,-10,'#f18556'));
 const reel=(x,y,z)=>group(x,y,z,circle(0,0,50,black)+ring(0,0,46,.8,glass)+rep(6,j=>circle(Math.sin(j*Math.PI/3)*28,Math.cos(j*Math.PI/3)*28,12,glass,.86))+ring(0,0,6,1,glass));
 if(n===3||n===11){
   art+=rect(0,145,760,76,black)+rep(6,i=>group(i*144-70,88,1,rect(0,0,142,58,black)+rect(0,5,142,45,'#aa805d')+rect(0,32,142,17,wine)+rep(8,j=>rect(4+17*j,10,14,17,j===4?black:'#ffda92',.96)+circle(12+17*j,20+rnd()*5,4,black)+rect(7+17*j,24,10,7,black))+rect(70,7,17,43,black)+rect(78,7,1,43,glass)))+rep(3,j=>rect(125+j*331,0,9,156,black)+line(129+j*331,54,205+j*331,5,black,4))+rep(2,j=>line(0,20+j*13,760,35+j*13,black,2));
   art+=rep(17,j=>circle(30+j*44,145+rnd()*24,12,black)+circle(30+j*44,176,22,black))+rep(22,j=>rect(0,151+3*j,760,1,glass,.07));
 }else if(n===5||n===8||n===12){
   art+=path('M0 180Q278 196 760 150V220H0Z')+line(0,172,760,154,black,4)+rep(52,i=>line(i*15,168-i*.35,i*15,188-i*.35,black,2));
   art+=rep(5,i=>taxi(80+i*182-i*i*10,201-i*10,1.19-.167*i));
   if(n===8)art+=path('M0 0H760V28Q525 9 415 180H348Q307 37 0 35ZM60 0H195V201H60Z')+rep(9,i=>rect(72+13*i,24,4,160,glass,.1));
   if(n===12)art+=line(0,26,760,26,black,2)+rep(23,i=>line(i*36,26,i*36,34+i%3*7,black,1)+lit(i*36,36+i%3*7));
 }else if(n===6){
   art+=path('M205 103L640 30V178L205 135Z','#fff6c1',.24)+rect(573,23,195,163,black)+rect(583,32,184,143,'#ffd897',.88)+line(672,32,672,175,glass,1,.6)+line(583,98,766,98,glass,1,.6);
   art+=rect(65,88,132,91,black)+rect(39,172,184,48,black)+path('M181 110L229 95V145L181 132Z')+reel(79,65,.97)+reel(174,62,.9)+lit(228,119,'#fffceb')+rect(76,120,69,24,glass,.6)+rep(7,j=>rect(80+j*9,122,5,22,black));
   art+=rep(25,i=>{let a=i*31+8,b=204+rnd()*15;return circle(a,b,12,black)+circle(a,b+21,22,black)});
 }else if(n===4||n===10||n===15){
   const mic=(x,y,z)=>group(x,y,z,rect(-3,18,6,152,black)+rect(-19,-23,38,42,black)+circle(0,-23,19,black)+circle(0,17,19,black)+rep(9,i=>rect(-14,i*6-29,28,2,glass,.7))+line(-24,-6,-24,25,black,4)+line(24,-6,24,25,black,4)+line(-24,25,0,44,black,4)+line(24,25,0,44,black,4));
   if(n===4)art+=mic(357,114,1.4);
   if(n===10)art+=rep(5,j=>group(408+j*65,140+j%2*23,1,rect(-22,-14,49,31,black)+path('M-19 -4L-44 -16V18L-19 6Z')+rect(-9,-20,17,10,black)+line(4,15,-17,67,black,5)+line(4,15,26,67,black,5)+lit(17,-9,'#ed4931')));
   if(n===15)art+=path('M0 0H249Q239 87 80 127Q139 157 170 218H0ZM760 0H511Q522 87 680 127Q622 157 590 218H760Z','#401b1d')+rep(6,j=>'<path d="M'+(18+34*j)+' 0Q'+(21+25*j)+' 73 70 127Q'+(64+10*j)+' 157 '+(12+25*j)+' 220" fill="none" stroke="#b2533c" stroke-width="6" opacity=".46"/>')+mic(400,141,.7);
 }
 if(n===7){
  art+=rect(0,0,760,22,black)+rep(18,j=>{let a=40*j,b=45+Math.sin(j*.6)*29;return line(a,8,a,b,black,1)+circle(a,b,3,gold)+circle(a,b,15,'url(#fire)')})+path('M0 205Q280 126 484 195Q613 135 760 182V218H0Z');
 }else if(n===13||n===14){
  art+=path('M0 146L760 176V219H0Z')+line(5,147,755,176,glass,2,.75);
  if(n===13)art+=path('M138 155L359 132L524 157L300 191Z','#efcb8e')+rep(6,j=>line(197+j*13,154+j*2,347+j*13,139+j*2,wine,.8))+path('M327 165L552 93L567 109L360 166L317 172Z')+line(528,101,540,116,glass,3)+line(328,165,316,171,black,2);
  else art+=rep(2,j=>group(220+j*333,135+j*12,1,ring(49,0,17,7)+path('M-50-23H50Q45 29 17 34H-17Q-45 29-50-23Z')+line(-49,-21,49,-21,glass,2)+path('M-1-30Q-39-58 0-79Q26-98-12-122Q44-102 10-73Q-13-50 1-30Z','#f8d89a',.34)));
 }else if(n===11){
  art+=rect(0,0,760,32,black)+rect(443,0,24,219,black)+ring(455,80,47,9)+circle(455,80,43,'#eac883')+rep(12,j=>{let a=j*Math.PI/6;return line(455+34*Math.sin(a),80+34*Math.cos(a),455+40*Math.sin(a),80+40*Math.cos(a),black,2)})+line(455,80,470,58,black,4)+line(455,80,425,72,black,2);
 }else if(n===9){
  art+=rep(4,j=>line(607+30*j,0,607+30*j,218,black,3))+rect(550,9,200,12,black);
 }
 return art+'<path d="M0 217h760" stroke="'+gold+'" opacity=".35"/></svg>'
}
"use strict";
const $=q=>document.getElementById(q), esc=s=>String(s??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;'),fmt=s=>esc(s).replace(/~~([^~]+)~~/g,'<s>$1</s>'),num=n=>('0'+n).slice(-2),E=chapters.flatMap(c=>c.ev), allP=Object.assign({},...chapters.map(c=>c.p)),allM=Object.assign({},...chapters.map(c=>c.media),...chapters.map(c=>Object.fromEntries(Object.entries(c.media).filter(([k])=>k.slice(1,3)==num(c.n))))), vault={...allM,...allP},idb='tareekh_season1_dec28_final';
const btn=(k,t,cls='link',id='')=>'<button class="'+cls+'" data-k="'+k+'" data-i="'+esc(id)+'">'+t+'</button>';
let canSave=true,tm,storeY,dialogStack=[],textView=[],reader=false,n=1,ctx=null,current=null;
function load(){try{return JSON.parse(localStorage.getItem(idb)||'{}')}catch{canSave=false;return {}}}
const mem=Object.assign({n:1,m:1,h:[],places:{},marks:[],size:18,zoom:1,light:false,reads:false,started:false,studied:[]},load());
function save(){try{localStorage.setItem(idb,JSON.stringify(mem))}catch{canSave=false}}
function tip(t){clearTimeout(tm);$('toast').textContent=t;$('toast').hidden=false;tm=setTimeout(()=>$('toast').hidden=true,3300)}
function theme(){document.body.classList.toggle('light',!!mem.light);document.body.style.setProperty('--size',mem.size+'px')}
const gate=(g,set)=>!g||(g.match(/[+-]?\w+/g)||[]).every(tag=>tag[0]=='-'?!set.has(tag.slice(1)):set.has(tag.replace(/^\+/,'')));
function permitted(x,a,fs){return gate(a.g,fs)&&(!a.route4||fs.has('LIKHA')||fs.has('EMPTY4')&&fs.has('CUE4'))}
function candidates(x,fs){return x.o.map((a,i)=>i).filter(i=>permitted(x,x.o[i],fs))}
const preferred=['HOLD3','ASKSHOT','CAR3','EDGE3','LATEFRAME','FIRST3','STAMP3','CLEAR3','BULB3','REMOVED1','OWN2','SAATH_M','STEP3','ABHI1','ASKED','WENT','RIG','HOME','BLESSED','LIKHA','CUE4','EMPTY4','DOCTOR','DANCE','CREDIT','HUM13','STAY12','FILE','NAME','DIYA','SCREW','ROW15','VOICE15','SENT15'];
function best(x,fs){
 const open=candidates(x,fs),ok=open.filter(i=>!x.o[i].x&&!x.o[i].look);
 let chosen=ok.find(i=>x.o[i].f.some(t=>preferred.includes(t)));
 if(x.mode=='draft')chosen=ok.find(i=>x.o[i].f.includes('SEND16'));
 return chosen??ok[0]??open[0]
}
const FFT=Math.max(1,E.filter(v=>v.k=='q'&&v.o.some(o=>o.ff&&o.ff.length)).length);
// The final phone echoes the actual saved words, including two variable drafts.
// Always copy on read, so a rewind can select the other version.
function draftRecall(pages){
 const copies=[];
 for(const [n,id] of [[7,'141'],[12,'367']]){
  const chosen=pages[n].find(row=>row.v.i===id||row.v.i===id+'a')?.v;
  if(chosen?.i!==id+'a')continue;
  const quote=v=>v.t.split('"')[1];
  copies.push([quote(chapters[n-1].ev.find(v=>v.i===id)),quote(chosen)]);
 }
 if(!copies.length)return v=>v;
 const fill=t=>copies.reduce((s,[a,b])=>s.replaceAll(a,b),t);
 return v=>v.i==='321'?{...v,o:v.o.map(o=>({...o,a:fill(o.a)}))}:
  ['328','335','351','358','1018','1025'].includes(v.i)?{...v,t:fill(v.t)}:v;
}
function walk(upto,auto,history=mem.h){
 const fs=new Set(),seen=new Map(),pages={},questions=[],show=k=>{if(vault[k])seen.set(k,j)};
 let idx=0,q=null,j,pov='',sharp=0;
 const hidden=new Set(),hide=ks=>{for(const k of ks||[]){seen.delete(k);hidden.add(k)}};
 all:for(j=1;j<=upto;j++){
  const page=pages[j]=[];
  const recall=j===15?draftRecall(pages):null;
  for(const original of chapters[j-1].ev){
   const v=recall?recall(original):original;
   if(!gate(v.g,fs))continue;
   if(v.k=='phone')pov=v.t;hide(v.hide);if(v.k=='paper')show(v.t);
   for(const k of v.m||[])show(k);
   const row={v,idx,pov,failed:[]};page.push(row);
   if(v.k!='q')continue;
   for(const k of v.ref||[])show(k);
   row.opts=candidates(v,fs);questions.push({n:j,id:v.i,idx});
   let final=false;row.looked=[];row.trail=[];
   while(!final){
    const a=auto?best(v,fs):typeof history==='function'?history(v,fs,row,j):history[idx];
    if(!row.opts.includes(a)||row.looked.includes(a)){q=row;break all}
    const o=v.o[a];idx++;
    if(o.look){row.looked.push(a);row.trail.push(a);for(const k of o.p||[])show(k);continue}
    if(v.retry&&o.x){row.failed.push(a);row.trail.push(a);continue}
    row.sel=a;
    if(j===1&&v.i==='472')fs.add('PAPANOTE'+a);
    if(j===2&&v.i==='609')fs.add('PAPANIGHT'+a);
    for(const flag of o.f)fs.add(flag);
    if(!row.failed.length&&o.ff&&o.ff.length){for(const flag of o.ff)fs.add(flag);sharp++;if(sharp*3>=FFT)fs.add('KEEN1');if(sharp*3>=FFT*2)fs.add('KEEN2');if(sharp*10>=FFT*9)fs.add('KEEN3')}
    for(const k of o.p||[])show(k);hide(o.hide);final=true
   }
  }
 }
 return {n:Math.min(j,upto),pages,seen,fs,idx,q,questions,hidden};
}
function braced(s){return fmt(s).replaceAll('\n','<br>')}
function deposition(){
 const a=vault.P709,f=a.body.split(/\n\nPanna (\d+)\n/),page=mem.panna||1,last=(f.length-1)/2,stars=mem.tabs||[];
 let list='';
 const span=j=>{const m=(f[2*j]||'').match(/^\d+(?=\.)/gm);return m?' · Sawaal '+m[0]+(m.length>1?'–'+m[m.length-1]:''):''};
 for(let j=1;j<=last;j++)list+='<option value="'+j+'" '+(page===j?'selected':'')+'>Panna '+j+span(j)+(stars.includes(j)?' ◆':'')+'</option>';
 const select='<select class="pages" aria-label="Panna chuno">'+list+'</select>';
 return '<h3>'+fmt(a.t)+'</h3><details class="first"><summary>Shuruaat</summary><p>'+fmt(f[0])+'</p></details><div class="pagination">'+
 (page>1?btn('panna','←','',page-1):'<span></span>')+select+
 (page<last?btn('panna','→','',page+1):'<span></span>')+'</div>'+
 (page==1?'<p>'+fmt(f[0])+'</p>':'')+'<p>'+fmt(f[2*page])+'</p>'+
 btn('tab',stars.includes(page)?'◆ Is panne ka nishaan hataao':'◇ Panne par nishaan lagaao','own')+
 (stars.length?'<div class="mytabs">'+stars.map(j=>btn('panna','◆ '+j,'',j)).join('')+'</div>':'')
}
function refreshPages(){
 for(const e of document.querySelectorAll('.register')){e.innerHTML=deposition();e.scrollTop=0}
}
document.addEventListener('change',e=>{if(e.target.matches('select.pages'))action('panna',e.target.value)});
function rules(a){
 const ls=a.body.split('\n').filter(l=>/^\d+\.\s*\S/.test(l)),rest=a.body.split('\n').filter(l=>/^\d+\.\s*$/.test(l));
 if(ls.length<2)return '';
 const last=ls[ls.length-1],old=ls.slice(0,-1);
 return '<div class="leaf" style="font-size:'+mem.zoom+'em"><h3>'+fmt(a.t)+'</h3><details class="older"><summary>Pichhle '+old.length+' niyam</summary>'+old.map(l=>'<p>'+fmt(l)+'</p>').join('')+'</details><p class="newrule">'+fmt(last)+'</p>'+(rest.length?'<p class="blank">'+rest.length+' khaali</p>':'')+'</div>'
}
function card(k,show=true,inline=false){
 if(k=='P709')return '<div class="leaf register" style="font-size:'+mem.zoom+'em">'+deposition()+'</div>';
 const a=vault[k];if(!a)return '';
 if(inline&&a.t=='Niyam'&&a.body){const r=rules(a);if(r)return r}
 return '<div class="leaf" style="font-size:'+mem.zoom+'em"><h3>'+fmt(a.t||a.title)+'</h3>'+visual(k)+[a.body,a.description,a.words,a.detail].filter(Boolean).map((s,i)=>'<p>'+fmt(s)+'</p>').join('')+'</div>';
}
function label(k){let a=vault[k];return a?esc(a.t||a.title||'Kaagaz'):''}
const type={photo:'Tasveer',audio:'Awaaz',video:'Film',folder:'Album',sticker:'Sticker',object:'Cheez'};
const gone='<div class="act">Hata diya gaya.</div>';
function insert(k,open=false){
 if(ctx.hidden.has(k))return gone;
 if(!vault[k])return '';
 return '<details class="box" data-doc="'+k+'" '+(open?'open':'')+'><summary>'+label(k)+'<small class="tag">'+(type[vault[k].kind]||'Kaagaz')+' &nbsp; / &nbsp; Dekho</small></summary>'+card(k,true,true)+'<div class="ops">'+btn('inspect','Bada dekho','',k)+btn('mark',mem.marks.includes(k)?'◆ Nishaan hataao':'◇ Nishaan lagaao','',k)+'</div></details>';
}
function refrow(keys){return (keys||[]).filter(k=>ctx.seen.has(k)).map(k=>btn('inspect',label(k),'link',k)).join(' &nbsp; ')}
function intro(c){
 if(c.n<=3)return starts[c.n](c)+(c.n>1?btn('film','Kal raat ki film · 30 sec','link',c.n):'');
 
 return '<div class="open"><div class="label">Chapter &nbsp; '+num(c.n)+' &nbsp; / &nbsp; '+esc(c.date)+'</div><h2>'+esc(c.title)+'</h2>'+illustrate(c.n)+'<p>'+fmt(c.lead||"")+'</p></div>'+(c.n===4?btn('film','Kal raat ki film · 30 sec','link',4):'')+(c.n==1?'<div class="era">9 March 2028 &nbsp; · &nbsp; 20.57</div><div class="lock"><div><b>Mysa</b>Tablet · 21.00</div><div><b>Abhishek</b>Drafts (16)</div><div><b>Vikrant</b>Sai &nbsp; BABA TV PAR AAP HAIN</div></div><div class="era">Solah din pehle</div>':'')
}
function decision(row){
 const v=row.v;
 if(row.sel!=null&&v.mode==='act'){const o=v.o[row.sel];return '<div class="act did" id="a'+row.idx+'">↗ &nbsp; '+fmt(o.a)+'</div>'+(o.r?'<div class="beat">'+passage(o.r)+'</div>':'')}
 if(row.sel!=null){
  const o=v.o[row.sel];
  const tries=[];for(const i of row.trail||row.failed){const t=tries[tries.length-1];t&&t.i===i?t.n++:tries.push({i,n:1})}
  return '<div class="answered" id="a'+row.idx+'"><em>'+fmt(v.t)+'</em>'+tries.map(t=>'<p class="'+(v.o[t.i].look?'seen':'tried')+'">'+fmt(v.o[t.i].a)+(t.n>1?' <small>× '+t.n+'</small>':'')+'<br>'+fmt(v.o[t.i].r)+'</p>').join('')+'<p><strong>'+fmt(o.a)+'</strong></p>'+fmt(o.r)+(reader?'':'<div>'+btn('undo','Yahaan se badlo','link',row.idx)+'</div>')+'</div>'
 }
 const hs=(v.h||[]).filter(Boolean),left=row.opts.filter(i=>!(row.looked||[]).includes(i)),acts=left.filter(i=>!v.o[i].look),peeks=left.filter(i=>v.o[i].look),
 vs=acts.map((i,z)=>btn('select','<b>'+(acts.length===1?'↗':String.fromCharCode(65+z))+'</b><span>'+fmt(v.o[i].a)+'</span>','option',i)),
 ps=peeks.map(i=>btn('select','<b>◦</b><span>'+fmt(v.o[i].a)+'</span>','option peek',i));
 if(v.mode==='draft'){
   const skip=acts.filter(i=>!v.o[i].f.some(t=>/^SEND\d+$/.test(t)));
   if(skip.length===1){
    const j=acts.indexOf(skip[0]),quiet=btn('select',fmt(v.o[skip[0]].a),'option silent',skip[0]);
    vs.splice(j,1);vs.unshift(quiet)
   }
 }
 if(v.mode==='act')return '<section class="decision actq" id="pending">'+(v.t?'<h3>'+fmt(v.t)+'</h3>':'')+refrow(v.ref)+(row.trail||[]).map(i=>'<p class="flow">'+fmt(v.o[i].r)+'</p>').join('')+ps.join('')+pictures(v,vs)+'</section>';
 return '<section class="decision" id="pending"><div class="mini">'+esc(row.pov)+'　/　'+(v.retry?'Jaanch · phir koshish kar sakte ho':'Faisla')+'</div><h3>'+fmt(v.t)+'</h3>'+refrow(v.ref)+(row.trail||row.failed).map(i=>'<p class="flow">'+fmt(v.o[i].r)+'</p>').join('')+ps.join('')+pictures(v,vs)+hs.map((h,i)=>'<details><summary>Ishaara '+(i+1)+'</summary><p>'+fmt(h)+'</p></details>').join('')+'</section>'
}
function passage(raw){
 const text=raw.replace(/"([^"\n]+)"/g,'“$1”');
 const match=text.match(/^([A-Za-zÀ-ž~. '’-]{1,26})(?: · |: )(“[\s\S]*)$/);
 return match?'<span class="voice">'+esc(match[1])+'</span> '+fmt(match[2]):fmt(text)
}
function scene(row,previous){
 const v=row.v,t=fmt(v.t),m=(v.m||[]).map(k=>insert(k)).join('');
 switch(v.k){
  case 'q':return decision(row);
  case 'paper':return insert(v.t,true);
  case 'beat':return '<div class="beat">'+passage(v.t)+'</div>'+m;
  case 'phone':return '<section class="phone"><span class="micro">'+esc(v.time||'').replace(':','.')+' &nbsp; / &nbsp; Phone</span><b>'+t+'</b></section>'+aim(v);
  case 'to':return '<div class="to">'+t+'</div>';
  case 'msg':{
   let who=v.who=='ME'?(row.pov?'Tum · '+row.pov:'Tum'):v.who||'',same=previous&&previous.k=='msg'&&previous.who==v.who&&previous.time==v.time;
   return '<div class="msg '+(v.who=='ME'?'mine':who=='~Khata'?'court':'')+'">'+(same?'':'<div class="by"><span>'+fmt(who)+'</span><span>'+esc(v.time||'').replace(':','.')+'</span></div>')+t+'</div>'+m;
  }
  case 'away':return '<div class="era">'+t+'</div>';
  case 'act':return '<div class="act">↗ &nbsp; '+t+'</div>';
  default:return '<div class="'+v.k+'">'+t+'</div>'+m;
 }
}
function finish(){
 if(ctx.q&&!reader)return '';
 const next=(!reader?btn('export','Faisle ki copy rakho','link'):'')+(n<chapters.length?btn('next','Agla chapter &nbsp; →','gold'):('<div class="era">Tareekh &nbsp; ✦ &nbsp; Samaapt</div>'+btn('contents','Kisi aur chapter par jaao','border')));
 let roads='';
 if(!reader){
  const rows=ctx.pages[n]||[],list=(chapters[n-1].roads||[]).map(r=>{const row=rows.find(x=>x.v.k=='q'&&x.v.i===r.q&&x.sel!=null);return row&&!(r.skip||[]).includes(row.sel)?btn('undo',fmt(r.t),'past',row.idx):''}).filter(Boolean);
  if(list.length)roads='<details class="trail roads"><summary>Is din ke aur raaste</summary><p>Wahaan se dobara chaloge toh uske baad ke faisle phir se lene honge.</p>'+list.join('')+'</details>';
  const sh=chapters[n-1].shelf,end=sh&&rows.filter(r=>r.v.k=='ending').pop();
  if(end){
   const got=end.v.t.split('\n')[0].split('·').pop().trim();
   roads+='<details class="trail roads shelf"><summary>'+fmt(sh.t)+'</summary>'+sh.items.map(it=>{
    if(it.title===got)return '<div class="past got"><b>◆ '+fmt(it.title)+'</b></div>';
    let door='';
    for(const [c,q,label,ok] of it.at){const r=(ctx.pages[c]||[]).find(x=>x.v.k=='q'&&x.v.i===q&&x.sel!=null);if(r&&!ok.includes(r.sel)){door=btn('undo','Yahaan se badlo · '+esc(label),'past',r.idx);break}}
    return '<div class="past shut"><b>'+fmt(it.title)+'</b><p>'+fmt(it.t)+'</p>'+door+'</div>'
   }).join('')+'</details>'
  }
 }
 return '<div class="backline">'+next+btn('home','Sarwarq par lauto')+roads+'</div>'
}
function spot(){
 const el=$('spot');if(!el)return;
 if(!ctx||$('book').hidden){el.hidden=true;return}
 const tracks=$('root').querySelectorAll('[data-track]');let lo=0,hi=tracks.length;
 while(lo<hi){const mid=(lo+hi)>>1;if(tracks[mid].getBoundingClientRect().top<=Math.min(innerHeight*.42,240))lo=mid+1;else hi=mid}
 const name=lo?tracks[lo-1].dataset.track:'';
 const t=name||chapters[n-1].date;
 if(el.textContent!==t)el.textContent=t;el.hidden=false
}
function tracked(pg,j){
 const row=pg[j],v=row.v,stamp=(v.k==='phone'||v.k==='msg')?[row.pov,(v.time||'').replace(':','.')].filter(Boolean).join('  ·  '):'';
 return scene(row,pg[j-1]?.v).replace(/^<(\w+)/,'<$1 data-r="'+j+'"'+(stamp?' data-track="'+esc(stamp)+'"':''))
}
function positionKey(){return (reader?'r':'p')+n}
function remember(){if(!$('book').hidden){const el=document.elementFromPoint(Math.floor(innerWidth/2),Math.min(140,Math.floor(innerHeight/2)))?.closest('main > *');
 mem.places[positionKey()]={y:Math.round(window.scrollY),details:[...document.querySelectorAll('details.box[open]')].map(e=>e.dataset.doc),id:el?Array.prototype.indexOf.call($('root').children,el):-1,top:el?.getBoundingClientRect().top||0};save()}}
function render(where='top'){
 ctx=walk(n,reader);current=ctx.q;n=ctx.n;
 if(reader)mem.m=n;else mem.n=n;
 mem.reads=reader;mem.started=true;
 $('cover').hidden=true;$('book').hidden=false;
 $('chapter').textContent=num(n)+' / '+num(chapters.length)+' ▾';spot();
 let c=chapters[n-1],pg=ctx.pages[n];let html=intro(c);
 for(let j=0;j<pg.length;j++)html+=tracked(pg,j);
 $('root').innerHTML=html+finish();
 if(where=='last'){
  const pos=mem.places[positionKey()];
  if(typeof pos=='number')scrollTo(0,pos);else if(pos){
    for(const e of document.querySelectorAll('details.box'))e.open=pos.details.includes(e.dataset.doc);
    const el=$('root').children[pos.id];scrollTo(0,el?window.scrollY+el.getBoundingClientRect().top-pos.top:pos.y)
  }else scrollTo(0,0)
 }
 else if(where=='pending')$('pending')?.scrollIntoView({block:'center'});
 else scrollTo(0,0);if(n>1&&!mem.kaun){mem.kaun=1;tip('Kaun?  ·  mile hue log aur beete din yahaan')}save();update()
}
function select(i){
 let v=current.v,a=v.o[i];
 if(a.look){choose(i);return}
 if(['dispatch','route','draft','last','report','confirm'].includes(v.mode)||v.confirm){
  pop('Ek baar dekh lo','<p>'+braced(a.a)+'</p>'+btn('choose',esc(v.confirm||(v.mode=='dispatch'?'Tambe ko yahaan bhejo':'Pakka')),'gold',i)+btn('close','Waapas'));return
 }
 choose(i)
}
function choose(i){
 if(!current||!current.opts.includes(i)||current.looked.includes(i))return;
 const prev=current.idx, old=$('pending'),v=current.v,off=old.getBoundingClientRect().top,fs=ctx.fs;
 mem.h.length=ctx.idx;mem.h.push(i);let newer=walk(n,false);ctx=newer;current=ctx.q;
 const tail=ctx.pages[n].filter(r=>r.idx>=prev);
 const first=tail.findIndex(r=>r.v.i===v.i),chunk=tail.slice(first);
 old.outerHTML=chunk.map((r,j)=>tracked(ctx.pages[n],ctx.pages[n].length-chunk.length+j)).join('')+finish();
 if(ctx.hidden.size)for(const e of document.querySelectorAll('[data-doc]'))if(ctx.hidden.has(e.dataset.doc))e.outerHTML=gone;
 const dest=$('a'+prev)||$('pending');
 if(dest)window.scrollTo(0,Math.max(0,window.scrollY+dest.getBoundingClientRect().top-Math.min(145,Math.max(82,off))));
 remember();update();spot();sound()
}
function home(){
 remember();$('book').hidden=true;$('cover').hidden=false;$('continue').innerHTML=mem.started?btn('resume','Aage padho &nbsp; · &nbsp; '+num(mem.reads?mem.m:mem.n),'border')+((mem.reads?mem.m:mem.n)>1?btn('kaun','Ab tak ki kahani','link','ab'):''):'';
 $('cover').querySelector('[data-k=play]').innerHTML=mem.h.length?'Apni kahani &nbsp; · &nbsp; '+num(mem.n):'Seedha khelo &nbsp; →';
 scrollTo(0,0);update()
}
function pop(title,content,push=false){
 const box=$('panel');if(!push)dialogStack=[];
 if(push&&box.open)dialogStack.push([$('heading').textContent,$('content').innerHTML,box.scrollTop]);
 $('back').hidden=!dialogStack.length;$('heading').textContent=title;$('content').innerHTML=content;
 if(!box.open)box.showModal();box.scrollTop=0
}
function contents(){
 let st='<p>Seedha padhne ke liye koi bhi chapter kholo. Tumhaare apne faisle alag rahenge.</p>';
 if(mem.h.length)st+=btn('play','Apne faisle &nbsp; · &nbsp; '+num(mem.n),'gold');
 st+=chapters.map(c=>btn('jump','<b>'+num(c.n)+' &nbsp; '+esc(c.n===1?'Shaadi mein qatl':c.title)+'</b><span>'+esc(c.date)+'</span>','item',c.n)).join('');
 pop('Kitaab · '+chapters.length+' chapters',st)
}
function prefs(){
 let st='<p>Harf ka size</p>'+btn('minus','A −','border')+btn('plus','A +','border')+btn('theme',mem.light?'Raat ke rang':'Din ke rang','border')+btn('guide','Kaise padhein?');
 if(!reader)st+=btn('note','Meri diary','border')+btn('transfer','Faisle rakho ya laao','border')+btn('sound',mem.mute?'Awaaz chalaao':'Awaaz band karo','link')+'<p>'+(mem.h.length?btn('trail','Pichhle faisle','border'):'')+btn('restart','Shuru se padho')+'</p>';
 if(!canSave)st+='<p>Yeh browser kitaab ki jagah yaad nahi rakh sakta. Isi tab mein padhte rehna.</p>';
 pop(reader?'Kitaab':'Tumhaare faisle',st)
}
function shelf(){
 const keys=Array.from(visible().keys()).reverse();
 const pm=visible().has('P709')?(mem.tabs||[]).slice().sort((a,b)=>a-b).map(j=>btn('openpage','<b>◆ '+label('P709')+' · Panna '+j+'</b><span>'+num(ctx.seen.get('P709'))+' / Panna</span>','item pm',j)).join(''):'';
 const list=pm+keys.map(k=>btn('inspect','<b>'+(mem.marks.includes(k)?'◆ ':'')+label(k)+'</b><span>'+num(ctx.seen.get(k))+' / '+(type[vault[k].kind]||'Kaagaz')+'</span>','item',k)).join('');
 pop('Kaagaz · '+keys.length,'<input type="search" id="query" aria-label="Dhoondho" placeholder="Naam ya koi lafz"><div>'+btn('marks','Nishaan')+' &nbsp; '+btn('compare','Saath dekho')+'</div><div id="list">'+(list||'<p>Jo milega woh yahaan rahega.</p>')+'</div>')
}
function inspect(k){
 if(!visible().has(k))return;
 pop('Chapter · '+num(ctx.seen.get(k)),card(k)+'<div class="ops">'+btn('zoom','Aa +')+btn('mark',mem.marks.includes(k)?'◆ Nishaan hataao':'◇ Nishaan lagaao','',k)+btn('compare','Saath dekho')+'</div>',true)
}
function reached(cx){
 const evs=chapters[cx.n-1].ev,rows=cx.pages[cx.n]||[];
 if($('book').hidden&&reader)return -1;
 if($('book').hidden)return !reader&&rows.length?evs.findIndex(e=>e.i===rows.at(-1).v.i):-1;
 let last=-1;for(const e of document.querySelectorAll('#root > [data-r]')){if(e.getBoundingClientRect().top>innerHeight)break;last=Number(e.dataset.r)}
 return last<0||!rows[last]?-1:evs.findIndex(e=>e.i===rows[last].v.i)
}
function kaun(view='log'){
 const cx=ctx||walk(mem.reads?mem.m:mem.n,mem.reads),here=reached(cx),evs=chapters[cx.n-1].ev,done=here===evs.length-1||(!reader&&!cx.q&&$('book').hidden);
 const met=l=>evs&&(l.c<cx.n||(l.c==cx.n&&evs.some(e=>e.i==l.i)&&evs.findIndex(e=>e.i==l.i)<=here))&&gate(l.g,cx.fs);
 const tabs='<div class="chips">'+btn('kaun','Log',view=='log'?'chip on':'chip','log')+btn('kaun','Ab tak',view=='ab'?'chip on':'chip','ab')+'</div>';
 let st='';
 if(view=='ab'){
  const days=KAUN.ab.filter(d=>d.c<cx.n||(d.c==cx.n&&done)).map(d=>{const ls=d.l.filter(l=>gate(l.g,cx.fs));return ls.length?'<div class="who"><b>'+num(d.c)+' &nbsp;·&nbsp; '+fmt(d.d)+'</b>'+ls.map(l=>'<p>'+fmt(l.t)+'</p>').join('')+'</div>':''}).filter(Boolean);
  st=days.length?(days.length>2?'<details class="trail"><summary>Pehle ke din &nbsp;·&nbsp; '+(days.length-2)+'</summary>'+days.slice(0,-2).join('')+'</details>':'')+days.slice(-2).join(''):'<p>Pehla din abhi chal raha hai.</p>';
 }else{
  ['','List ke naam','Mysa ke paas','Abhishek ke paas','Vikrant ke paas','Adaalat','Baaki log'].forEach((title,g)=>{
   const rows=KAUN.log.filter(p=>p.grp===g).map(p=>{
    const ls=p.l.filter(met);if(!ls.length)return '';
    let a=ls.length-1;while(a>0&&ls[a].add)a--;
    const nm=ls.filter(l=>l.n).pop();
    return '<div class="who"><b>'+fmt(nm?nm.n:p.n)+'</b>'+ls.slice(a).map(l=>'<p>'+fmt(l.t)+'</p>').join('')+'</div>'
   }).filter(Boolean);
   if(rows.length)st+='<div class="era">'+title+'</div>'+rows.join('')
  });
  st=st?'<input type="search" id="kaunq" aria-label="Naam dhoondho" placeholder="Naam">'+st:'<p>Abhi kisi se mulaaqaat nahi hui.</p>';
 }
 pop('Kaun?',tabs+st)
}
function compare(){
 const all=mem.marks.filter(k=>visible().has(k)),keys=all.slice(-4);
 const head='<p class="micro">Tulna mein '+keys.length+' / 4'+(all.length>4?'  ·  '+(all.length-4)+' aur nishaan Kaagaz mein':'')+'</p><div class="chips">'+keys.map(k=>btn('unfold',label(k),'chip',k)).join('')+'</div>';
 pop('Saath dekho',keys.length?head+keys.map((k,j)=>'<details class="box cmp" data-doc="'+k+'" '+(j>=keys.length-2?'open':'')+'><summary>'+label(k)+'<small class="tag">'+(type[vault[k].kind]||'Kaagaz')+' &nbsp; / &nbsp; Chapter '+num(ctx.seen.get(k))+'</small></summary>'+card(k)+'</details>').join(''):'<p>Kisi kaagaz ya tasveer par nishaan lagaao. Phir yahaan mila kar dekhna.</p>',true)
}
function update(){
 spot();
 let ratio=window.scrollY/Math.max(1,document.documentElement.scrollHeight-innerHeight);
 $('progress').style.width=Math.min(100,100*ratio)+'%';$('progress').style.opacity=reader?1:0;
 $('downMarker').hidden=$('book').hidden||reader
}
document.querySelector('.endlink').id='downMarker';
function start(r,j,w='top'){remember();reader=r;n=j;render(w)}
function action(k,i){
 if(extra(k,i))return;
 const x=Number(i),p=$('panel');
 if(['home','play','read','resume','jump','next','choose','rewind','close','wipe'].includes(k)&&p.open)p.close();
 switch(k){
 case 'panna':mem.panna=x;save();refreshPages();break;
 case 'tab':{let page=mem.panna||1,stars=mem.tabs||[];mem.tabs=stars.includes(page)?stars.filter(i=>i!==page):[...stars,page];save();refreshPages();break}
 case 'panelBack':{const [t,b,y]=dialogStack.pop(),saved=dialogStack.slice();pop(t,b);dialogStack=saved;$('back').hidden=!saved.length;refreshPages();p.scrollTop=y;break}
 case 'home':home();break;
 case 'resume':start(mem.reads,mem.reads?mem.m:mem.n,'last');break;
 case 'play':start(false,mem.n,'last');break;
 case 'read':start(true,mem.m,'last');break;
 case 'jump':start(true,x);break;
 case 'next':if(n<chapters.length)start(reader,n+1);break;
 case 'select':select(x);break;
 case 'choose':choose(x);break;
 case 'down':if($('pending'))$('pending').scrollIntoView({block:'start'});else scrollTo(0,document.documentElement.scrollHeight);break;
 case 'trail':{
   let text='<p>Kisi faisle par lautoge toh uske baad ki kahani phir se tay karoge.</p>';
   for(let j=n;j>=1;j--){
    const rows=ctx.pages[j].filter(r=>r.sel!=null);
    if(!rows.length)continue;
    text+='<details class="trail" '+(j==n?'open':'')+'><summary>'+num(j)+' · '+esc(chapters[j-1].title)+'</summary>'+rows.map(r=>btn('undo',fmt(r.v.t)+'<br><small>'+fmt(r.v.o[r.sel].a)+'</small>','past',r.idx)).join('')+'</details>'
   }
   pop('Pichhle faisle',text,true);break
 }
 case 'undo':pop('Palatna hai?','<p>Is jawaab se aage ke faisle phir se lene honge.</p>'+btn('rewind','Yahaan se dobara','gold',x)+btn('close','Rehne do'),p.open);break;
 case 'rewind':mem.h.length=x;render('pending');remember();break;
 case 'restart':pop('Pehle panne se?','<p>Faisle, nishaan aur diary ke saare panne mit jaayenge. Pehle apne faislon ki copy rakhni ho toh Rehne do chuno.</p>'+btn('wipe','Mita ke phir se khelo','gold')+btn('close','Rehne do'));break;
 case 'wipe':mem.h=[];mem.n=1;mem.marks=[];mem.tabs=[];mem.diary={};mem.panna=1;for(let j=1;j<=15;j++)delete mem.places['p'+j];n=1;reader=false;render();break;
 case 'prefs':prefs();break;
 case 'contents':contents();break;
 case 'shelf':shelf();break;
 case 'marks':{const l=$('list');l.classList.toggle('only');const on=l.classList.contains('only');for(const b of l.querySelectorAll('.item'))b.hidden=on&&!b.classList.contains('pm')&&!mem.marks.includes(b.dataset.i);break}
 case 'openpage':mem.panna=x;save();inspect('P709');break;
 case 'unfold':{const e=document.querySelector('.cmp[data-doc="'+i+'"]');if(e){e.open=true;e.scrollIntoView({block:'nearest'})}break}
 case 'compare':compare();break;
 case 'kaun':kaun(i||'log');break;
 case 'inspect':inspect(i);break;
 case 'zoom':mem.zoom=mem.zoom>=1.4?.9:mem.zoom+.2;for(const a of document.querySelectorAll('.leaf'))a.style.fontSize=mem.zoom+'em';save();break;
 case 'mark':{const had=mem.marks.includes(i),live=mem.marks.filter(k=>ctx&&ctx.seen.has(k));if(!had&&live.length>=4)tip('Tulna mein 4 / 4  ·  “'+label(live[live.length-4])+'” ab Kaagaz ke nishaanon mein rahega')}
 mem.marks=mem.marks.includes(i)?mem.marks.filter(k=>k!=i):[...mem.marks,i];for(const b of document.querySelectorAll('button[data-k="mark"]'))if(b.dataset.i==i)b.textContent=mem.marks.includes(i)?'◆ Nishaan hataao':'◇ Nishaan lagaao';save();break;
 case 'minus':case 'plus':case 'theme':if(k=='theme')mem.light=!mem.light;else mem.size=Math.max(15,Math.min(25,mem.size+(k=='plus'?1:-1)));theme();save();prefs();break;
 case 'guide':pop('Teen phone, ek tareekh','<h3>Mumbai, February 2028</h3><p><b>Seedha khelo</b> mein tum ek waqt par ek phone thaamoge. Sawaal par kahani rukegi. Kisi ka jawaab badalna ho toh uske neeche “Yahaan se badlo” dabao. Pehle ke chapter ka jawaab badalne ke liye Aa mein “Pichhle faisle” kholo. Teer ↓ se agle sawaal tak jaao.</p><p><b>Kitaab padho</b> mein ek chuna hua raasta bina rukaawat padh sakte ho. Kisi bhi chapter par jaane se tumhaari apni kahani nahi mitegi.</p><p>Kuch tasveerein aur film ke frame saamne hain. Har tasveer aur awaaz ka haal lafzon mein bhi milega. Kaagaz kholkar padhna. Nishaan lagaaoge toh chaar cheezein saath dekh paaoge. Apne faisle lete waqt jitna mila hai, utna hi dikhega.</p><p><b>Kaun?</b> mein ab tak mile log aur beete din hain. Jitna tumne padha hai, utna hi.</p><p>Yeh kahani kalpanik hai. Browser ijazat de toh tumhaari jagah isi device par yaad rahegi. Font aur rang ke liye Aa dabao.</p>',true);break
 }
}
document.addEventListener('click',event=>{const b=event.target.closest('[data-k]');if(b&&!b.disabled)action(b.dataset.k,b.dataset.i)});
document.addEventListener('input',e=>{if(e.target.id=='kaunq'){const q=e.target.value.toLowerCase();for(const w of document.querySelectorAll('#content .who'))w.hidden=!w.textContent.toLowerCase().includes(q)}if(e.target.id=='query')for(const b of document.querySelectorAll('#list .item'))b.hidden=!JSON.stringify(vault[b.dataset.i]).toLowerCase().includes(e.target.value.toLowerCase())});
addEventListener('scroll',()=>{update();clearTimeout(storeY);storeY=setTimeout(remember,180)},{passive:true});
addEventListener('pagehide',remember);

