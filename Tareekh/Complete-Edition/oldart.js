const deck2set=(()=>{
function suitePlate(second, back=false) {
 const bent=second===40?12:second===41?46:0, pen=second===41?0:second===40?22:92, y=({39:145,40:91,41:47,44:145,45:145})[second];
 const boats=(second>=44?[77,166,242]:[77,242]).map(x=>'<path d="M'+x+' 95h55l-8 8h-39z m25 -32v29h-21z" fill="#124650"/>').join('');
 const windowPane='<rect x="24" y="14" width="316" height="107" fill="#f4b474"/><path fill="#82b5b5" d="M24 88H340V121H24z"/><circle cx="137" cy="55" r="20" fill="#fff0c3"/>'+boats+'<path d="M32 111h52m88 1h71M53 38h40m138 14h41" stroke="#fff1c5" stroke-opacity=".6" stroke-width="3"/>';
 const arm='<path d="M0 178Q58 169 114 196" fill="none" stroke="#bb794f" stroke-width="28"/><path d="M0 178Q28 173 63 183" fill="none" stroke="#f1ead8" stroke-width="40"/><path stroke="#a63021" stroke-width="7" d="M79 169l-9 29"/>';
 const moving=second===40?14:second===41?32:0;
 const sheet='<rect x="20" y="136" width="319" height="96" rx="4" fill="#87604b"/><g transform="rotate(-26 243 166)"><rect x="214" y="160" width="63" height="11" rx="5" fill="#103d88"/><rect x="264" y="160" width="4" height="11" fill="#ffd695"/></g><path d="M93 148H218L218 210H93Z" fill="#fff2d2"/><path d="M111 160h81m-81 9h53m-53 9h71m-71 9h41" stroke="#a79981" stroke-width="3"/><path fill="#fff2d2" d="M208 148 L'+(229+2*moving)+' '+(148-moving*.5)+' L'+(225+1.8*moving)+' 210H208Z"/>'+(moving?'<path fill="#d3ac79" d="M211 148 L'+(229+2*moving)+' '+(148-moving*.5)+' L214 193Z"/>':'')+arm;
 const side=back?'<path d="M350 233V151Q433 113 540 149V233" fill="#f6ebda"/><circle cx="443" cy="86" r="58" fill="#2a383a"/><path d="M408 144l35 36 39-36" fill="none" stroke="#bcae97" stroke-width="6"/>':'<rect x="362" y="15" width="174" height="210" fill="#97b7ad" stroke="#dba469" stroke-width="6"/><path d="M380 225v-61q41-60 82-11v72" fill="#354850"/><path d="M422 56q27 14 4 55" fill="none" stroke="#142528" stroke-width="13"/><path d="M408 113l32-9m-17 3l19 57m-19-57l-14 25" stroke="#081319" stroke-width="6"/><circle cx="421" cy="54" r="28" fill="#30484a"/><path stroke="#354850" stroke-width="19" fill="none" d="M450 163 L478 198L490 '+(y+40)+'"/><circle cx="490" cy="'+(y+39)+'" r="18" fill="#b97a53"/><g transform="translate(465 '+y+')"><rect width="41" height="63" rx="5" fill="#10191a"/><rect x="5" y="6" width="31" height="51" fill="#fbd39e"/></g>';
 const content=back?'<g transform="translate(560 0) scale(-1 1)">'+windowPane+sheet+side+'</g>':windowPane+sheet+side;
 return '<svg viewBox="0 0 560 245" class="clue" aria-hidden="true"><rect width="560" height="245" fill="#163439"/>'+content+'</svg>'
}
function cropPlate(i){
 const crop=['0 0 520 250','124 27 283 194','124 27 283 128'][i];
 return '<svg class="clue" preserveAspectRatio="none" viewBox="'+crop+'" aria-hidden="true" style="width:100%;height:auto;aspect-ratio:'+['520/250','283/194','283/128'][i]+';background:#17373b;overflow:hidden"><svg width="520" height="250"><rect width="520" height="250" fill="#855940"/><path d="M0 28h520M0 186h520M0 222h520" stroke="#573224" stroke-width="3"/><g transform="rotate(-9 60 140)"><rect x="-10" y="99" width="119" height="97" fill="#dbbb82"/><text x="1" y="143" font-size="15" font-style="italic" fill="#5b341e">Vakeel sahiba,</text></g><g stroke="#f7e7c4" stroke-width="9"><circle cx="461" cy="68" r="34" fill="#9f572d"/><circle cx="466" cy="178" r="34" fill="#d1bea6"/></g><rect x="130" y="32" width="271" height="182" fill="#f7efdc"/><g fill="#17373b" font-family="plain"><text x="148" y="71" font-size="22" font-weight="bold">Ledgerline</text><text x="148" y="95" font-size="17">Office keyboard</text><path d="M148 112H384" stroke="#17373b"/><text x="148" y="142" font-size="17">Ek copy is phone par.</text><text x="148" y="183" font-size="16">Ek daftar ke computer par.</text></g></svg></svg>'
}
function pictureChoices(v,vs){
 if(v.i==='447')return '<div class="cutList">'+[0,1,2].map(i=>btn('select',cropPlate(i)+'<span>'+v.o[i].a+'</span><small>'+['Notice, parchi aur cup','Notice ki dono linein aur heading','Heading aur pehli line'][i]+'</small>','tile',i)).join('')+'</div>';
 if(v.i!=='308')return vs.join('');
 const frames= [39,40,41,44,45],ids=[2,3,0,1,4];
 return '<div class="together"><div class="pinShot"><small>IRA &nbsp; / &nbsp; TASVEER</small>'+suitePlate(41,true)+'<div>Do naav. Kona utha hua. Pen nahi dikh raha.</div></div><div class="cutList">'+ids.map((id,i)=>btn('select',suitePlate(frames[i])+'<span>'+v.o[id].a+'</span><small>'+['Kona seedha. Phone neeche.','Kona zara sa muda. Pen ka sira.','Panna utha. Phone oopar.','Teesri naav. Pen neeche.','Panna gira hua. Teen naav.'][i]+'</small>','tile',id)).join('')+'</div></div>';
}

function visual(k){
 const frame=(body,desc)=>'<svg viewBox="0 0 560 245" class="clue" role="img" aria-label="'+esc(desc)+'"><rect width="560" height="245" fill="#163439"/>'+body+'</svg>';
 if(k==='P0107'||k==='P2Crate'){
 let rows='';
 for(let i=1;i<=12;i++){
 const x=65+86*((i-1)%6),y=i>6?176:72;
 rows+='<g transform="translate('+x+' '+y+')"><rect x="-41" y="-48" width="82" height="96" fill="#285358" rx="8"/><circle r="33" fill="#0a2327"/>'+(i===4?'':'<circle r="31" fill="#9fbcb6"/><circle r="20" fill="#205064" stroke="#7fa3a5" stroke-width="4"/>')+(i===5?'<text x="22" y="6" fill="#122d32" font-family="press" font-size="15">R</text>':i===12?'<path stroke="#020b10" stroke-width="5" d="M-13 13L13 -13"/>':'')+'<text text-anchor="middle" font-family="press" font-size="15" y="46" fill="#ffe1aa">'+i+'</text></g>';
 }
 return frame(rows,'Peti ka naksha. Upar se dekho.')+'<small>19.30   /   Tasveer ka naksha</small>'
 }
 if(k==='P2Shot')return suitePlate(41,true);
 if(k==='P0205')return cropPlate(0);
 if(k==='P2Mirror'){
 const ticks=[39,40,41,44,45];
 return '<div class="seq">'+ticks.map((t,i)=>'<div class="sample" '+(i?'hidden':'')+'>'+suitePlate(t)+'<small>18.03.'+t+' / Anaya</small></div>').join('')+'<div class="pick">'+ticks.map((t,i)=>'<button type="button" aria-label="18.03.'+t+'" aria-pressed="'+(!i)+'" data-frame2="'+i+'">'+t+'</button>').join('')+'</div><small>Second chuno · Film ke chune hue hisse</small></div>';
 }
 return ''
}
document.addEventListener('click',e=>{
 const b=e.target.closest('[data-frame2]');if(!b)return;
 const el=b.closest('.seq');el.querySelectorAll('.sample').forEach((n,i)=>n.hidden=i!==+b.dataset.frame2);el.querySelectorAll('[data-frame2]').forEach(n=>n.setAttribute('aria-pressed',String(n===b)))
});


return {visual,pictureChoices};})();
const deck3set=(()=>{
const frame=(s,desc,h=174)=>'<svg class="clue" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 360 '+h+'" role="img" aria-label="'+esc(desc)+'"><rect width="360" height="'+h+'" fill="#173037"/>'+s+'</svg>';
const txt=(x,y,t,size=14,c='#ffda95')=>'<text font-family="press,monospace" fill="'+c+'" x="'+x+'" y="'+y+'" font-size="'+size+'">'+t+'</text>';
const box3=(x,y,w,h,c,r=0)=>'<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" fill="'+c+'" rx="'+r+'"/>';
const dot3=(x,y,r,c)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+c+'"/>';
const times3=['17.58.56','17.59.01','17.59.02','17.59.04'];
function cam3(i){
 let x=i?137:61,y=i?104:81;
 let s=box3(0,0,360,124,'#64353f')+box3(0,115,360,8,'#f5caa1')+box3(0,121,360,46,'#a97e66');
 for(let a=8;a<360;a+=31)s+=dot3(a,27+9*Math.sin(.045*a),5,'#ffe49a');
 s+=box3(0,40,i?56:83,82,'#fff0d6',9)+box3(0,61,i?87:93,14,'#cc9178',6)+box3(0,85,i?67:75,12,'#cc9178',5);
 s+='<path d="M'+x+' '+y+'q10 -58 99 0" fill="#e4d4af"/>'+box3(x-5,y,110,8,'#f4efe4',3)+dot3(x+50,y-30,4,'#eee1c1');
 for(let j=0;j<(i===3?16:i===2?10:0);j++){
  for(let l=0;l<13;l++)s+=dot3((81+j*23+3*Math.sin(l*.8))%360,l*14,13,[(j%3?'#f5b73d':'#f4cf69'),'#e4832c'][(l+j)%2])
 }
 return frame(s+box3(0,142,360,32,'#102126')+txt(15,164,'CAM 4                   '+times3[i]),['Dhaki tray ladke ke haath mein','Tray mez pe hai. Haath alag.','Pehli ladi','Sirf genda'][i])
}
function gate3(){
 let s=box3(0,115,360,60,'#33505a')+box3(0,148,360,4,'#e4dfcc');
 for(let a of [11,190]){
  let b=a>100?15:0;
  s+=box3(a,12+b,159,105,'#091b24',4)+box3(a+8,18+b,143,88,'#8c6051')+box3(a,98+b,159,21,'#dbac63')+box3(a+10,118+b,22,14,'#0d1719',2)+box3(a+127,118+b,22,14,'#0d1719',2);
 }
 for(let i=0;i<4;i++)s+=box3(24+i*6,89-i*12,100-i*12,10,'#bbc9cb',5);
 s+=box3(122,35,26,63,'#d8b690')+txt(125,52,'17',16,'#372c2b')+dot3(260,73,40,'#ffe2a9')+dot3(273,61,36,'#8c6051')+box3(302,40,26,73,'#ddbf96')+txt(305,89,'18',16,'#372c2b')+'<path d="M200 34 Q238 95 284 71 Q303 71 333 37 V30 H200" fill="#d88d99"/>';
 return frame(s+txt(17,169,'BAAYIN')+txt(275,169,'DAAYIN'),'Baayin 17 pe bartan. Daayin 18 ke saath parda aur chaand. Iska tyre safed line ke paas.')
}
function stamp3(){
 let s=box3(0,0,360,140,'#d9c8a9');
 for(let j=0;j<4;j++){
 let x=9+174*(j%2),y=7+66*Math.floor(j/2);
 s+=box3(x,y,165,59,'#fff8e1',2)+txt(x+9,y+20,['12','14','16','6'][j],14,'#815b49')+txt(x+54,y+32,'COPY',22,'#1f528e')+box3(x+42,y+38,76,4,'#1f528e')+box3(x+113,y+37,4,4,'#fff8e1');
 }return frame(s,'Chaaron mein neeli lakeer ke daayein sire pe ek daant.',140)
}
const crop3=[126,219,321];
function survey3(i){
 let x=crop3[i],s=box3(0,0,360,176,'#b39b84')+box3(0,84,360,92,'#835240')+dot3(219,45,34,'#806c5b')+dot3(126,51,7,'#725550')+dot3(131,46,4,'#725550')+box3(119,95,208,66,'#ffeed6',2)+txt(171,121,'20 Feb',16,'#664739')+txt(171,146,'D. KALE',18,'#2b4458')+box3(251,32,47,47,'#f9e8c9',7)+'<circle cx="305" cy="55" r="13" stroke="#f9e8c9" stroke-width="6" fill="none"/>';
 s+=box3(x,0,360-x,176,'#102c34')+box3(x-1,0,2,177,'#ffc061');
 return frame(s,['Deewaar ke daag tak','Ghadi ki parchhaai tak','Cup ke kaan tak'][i],176)
}
function deck3(id){
 let opts=id==='ticket'?['09.15','09.16','09.17']:id==='cam'?times3:['Daag','Parchhaai','Kaan'],a=id==='ticket'?ticket3:id==='cam'?cam3:survey3;
 return '<div class="plates3" data-seq="'+id+'"><small>'+(id==='ticket'?'KHIDKI  /  TEEN TASVEEREIN':id==='cam'?'FILM ROKO  /  WAQT CHUNO':'SIRF PREVIEW  /  KINAARA BADLO')+'</small><div aria-live="polite">'+a(0)+'</div><div class="pick">'+opts.map((t,j)=>'<button type="button" data-frame3="'+j+'" aria-pressed="'+(!j)+'">'+t+'</button>').join('')+'</div></div>'
}
document.addEventListener('click',e=>{
 const b=e.target.closest('[data-frame3]');if(!b)return;
 const p=b.closest('.plates3');
 p.querySelector('[aria-live]').innerHTML=(p.dataset.seq==='ticket'?ticket3:p.dataset.seq==='cam'?cam3:survey3)(+b.dataset.frame3);
 for(const x of p.querySelectorAll('button'))x.setAttribute('aria-pressed',String(x===b))
});
function visual(k){
 if(k==='P0311')return deck3('ticket');if(k==='P0302')return stamp3();
 if(k==='V0104')return deck3('cam');
 if(k==='V0301')return gate3();
 if(k==='P0305')return deck3('crop');
 return ''
}
function pictureChoices(v,vs){
 const a={'96':'V0104','163':'V0301','257':'P0305','55':'P0302','371':'P0311'}[v.i];
 return (a?visual(a):'')+vs.join('')
}
function ticket3(i){
 const time=['09.15','09.16','09.17'][i];
 let s=box3(0,0,360,32,'#091e26')+txt(15,22,'DADAR     /     '+time)+box3(0,46,360,6,'#917659')+box3(12,54,336,58,'#20454a',5);
 const ticket=(x,y,mark)=>box3(x,y,66,32,'#fff3d4',2)+box3(x+6,y+8,33,3,'#a69576')+box3(x+6,y+14,46,3,'#a69576')+(mark?dot3(x+57,y+7,5,'#311f1c'):'');
 s+=box3(63,98,59,70,'#b97454',20)+box3(51,74,84,53,'#d29b75',20)+box3(250,91,55,63,'#ca8a70',13)+box3(232,77,78,46,'#d99f7b',21);
 for(let j=0;j<4;j++)s+=dot3(65+16*j,90+(j%2)*15,7,'#e5ba76');
 if(i===1)s+=ticket(209,79,1)+ticket(254,99,0);
 if(i===2)s+=ticket(105,79,1)+box3(264,115,24,42,'#fff3d4')+box3(268,115,1,28,'#cfbda0');
 s+=box3(225,128,91,48,'#a76361',4)+box3(32,140,115,43,'#36726f',5)+txt(43,166,'AADMI',14,'#fff')+txt(243,166,'LADKI',14,'#fff');
 return frame(s,['Khulle paise','Ladki ke haath mein do ticket, ek par kaala daag','Daag aadmi ke paas, doosra kaagaz ladki ki baayin aasteen pe'][i],177)
}


return {visual,pictureChoices};})();
const starts=[null,function intro(c){
 return '<div class="open"><div class="label">22 February 2028 &nbsp; / &nbsp; Juhu, Mumbai</div><h2>Shaadi mein qatl</h2>'+illustrate(1)+'<div class="label">Stage ke peechhe &nbsp; · &nbsp; Raat</div><p>“Ek baar aur!”</p><p>Saamne ki mez par ek bachchi dono haath sir se oopar utha ke taali baja rahi hai.</p><p>Parde ke peechhe koi ek aadmi ko peeth ke bal lita raha hai. Do ungliyaan uski gardan par. Phir wahi ungliyaan zara doosri taraf.</p><p>“Koi ambulance bulaao. Meri awaaz aa rahi hai?”</p></div><div class="bridge"><b>Usi din subah &nbsp; / &nbsp; 06.00</b>Teen phone se pata lagaao ki shaadi mein kya hua. Shuruaat Mysa ke phone par aayi ek list se karo.</div>'
},function intro(c){
 return '<div class="open"><div class="label">Mumbai &nbsp; / &nbsp; 23 February 2028</div><h2>Teen Niyam</h2>'+illustrate(c.n)+'</div><div class="bridge"><b>Kal raat &nbsp; / &nbsp; 22.29</b>Juhu ki shaadi mein Daksh Raizada stage tak nahi pahuncha. Uski maut ki khabar ke baad Court Room 6 mein ek aisa message aaya jo uski vakeel Mysa ne likh ke mita diya tha.<br><br>Kisi ne aakhri teen lafz Inspector Kadam ko bhej diye. “Mera kya hoga.”</div>'
},function intro(c){
 return '<div class="open"><div class="label">Dadar &nbsp; / &nbsp; 24 February 2028</div><h2>Kinaara</h2>'+illustrate(c.n)+'</div><div class="bridge"><b>Kal raat &nbsp; / &nbsp; 23.42</b>Juhu ki shaadi mein film star Daksh Raizada ki maut ke baad uski vakeel Mysa se Court Room 6 mein ek sawaal poochha gaya. Mahim mein jiski jaan gayi thi, uski patni ka naam.<br><br>Mysa ko yaad nahi aaya. Kisi ko uska baarah saal puraana message yaad tha. Papa ko likha tha usne.<br><br>“Aaj maine kuch poochha hi nahi.”<br><br>Usne phone se sign out kar diya.</div>'
}];
const aims=[null,{'0':'Tum Mysa Sahay ho. Mumbai mein case ladti ho. Apne client Daksh Raizada ka naam list mein dekho aur tay karo ki group ko kya jawaab dena hai.','151':'Ab tum Abhishek ho. Filmon ke editor aur Mysa ke jasoos. Show se pehle Daksh ke aas-paas ki cheezein jaancho.','243':'Ab tum Inspector Vikrant Kadam ho. Stage par nigaah rakho aur tay karo ki kis jagah ek aur sipahi chahiye.','345':'Phir se Mysa ka phone. Dopahar se aaye messages padho. Waqt dekhte rehna.','474':'Inspector Kadam ka phone. Apni report padho.'},{
'0':'Pehle tum Inspector Vikrant Kadam ho. Do sire hain. Stage ki pehli batti aur raat ka anjaan number. Pehle kisko phone karoge?',
'183':'Ab tum Mysa Sahay ho. Police tumhaari junior ko bula rahi hai. Pehle uski baat suno.',
'171a':'Kadam ke paas waapas. Jo likha hai aur jo kisi ne khud dekha hai, dono ka farq pakdo.',
'182a':'Mysa ka phone baj raha hai. Ira ko tay karne do ki use kiski madad chahiye.',
'290':'Kadam ka phone. Dono camera ek hi pal mein kya dikha rahe the?',
'373':'Ab tum Abhishek ho. Shaadi ki filmein edit karte ho. Mysa ke liye jaanch bhi karte ho. Uski file aa gayi hai.',
'468':'Phir Mysa ka phone. Ira tumse baat karna chahti hai. Aaj raat mandir mein Maa bhi tumhaara intezaar karengi.'
},{
'0':'Tum Mysa ho. Kal raat Philo ke liye ek message lagaaya tha. Dekho, uska jawaab aaya?',
'79':'Ab Abhishek ka phone tumhaare paas hai. Juhu ki film mein nau minute tak sirf phool hain. Parda kisne mangwaaya tha?',
'435':'Mysa ke phone par waapas. Pehle din bhar ki baatein padh lo. Phir tay karo ki beema company ko kya bhejna hai aur press ko kya.'
}];
