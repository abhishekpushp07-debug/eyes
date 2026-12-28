// Close views for small screens. These appear inside an earned exhibit only.
function closeView(k){
 const steel='#8eada8',rice='#fff1cb',wax='#d7a85b',nut='#663c2b',dark='#0b1e24',chili='#8eaa65';
 const loop=(n,f)=>Array.from({length:n},(_,j)=>f(j)).join('');
 const shape=(d,f,s='none',w=1)=>'<path d="'+d+'" fill="'+f+'" stroke="'+s+'" stroke-width="'+w+'"/>';
 const oval=(x,y,a,b,c)=>'<ellipse cx="'+x+'" cy="'+y+'" rx="'+a+'" ry="'+b+'" fill="'+c+'"/>';
 const txt=(x,y,s,z=16,c=rice)=>'<text x="'+x+'" y="'+y+'" font-size="'+z+'" fill="'+c+'" font-family="press,monospace">'+esc(s)+'</text>';
 const plate=(x,y,r)=>oval(x,y+3,r+2,r+2,dark)+oval(x,y,r,r,steel)+oval(x,y,r-3,r-3,'#4f7271')+oval(x,y,r-10,r-10,'#213c41')+oval(x,y,r-12,r-12,'#29484a');
 const roti=(x,y,r)=>oval(x,y,r,r,wax)+loop(17,i=>oval(x+Math.cos(i*4.3)*(r-8)*(1-i%3*.32),y+Math.sin(i*4.3)*(r-9)*(1-i%3*.32),1+i%3,1+i%2,'#99552f'));
 let out='';
 switch(k){
 case 'P0603':
  out=shape('M16 15H464V78H29L16 90Z','#194647')+txt(33,40,'Madam main kal aapke waale',18)+txt(33,63,'kaagaz waapas le aaun?',18)
    +['Bheja','Pahuncha','Padha gaya'].map((s,i)=>txt(34,111+i*36,s,17,steel)+txt(320,111+i*36,['18.43.34','18.43.35','18.43.37'][i],18)).join('');break;
 case 'P0705':
  out=oval(238,153,180,23,'#001216')+shape('M207 73L401 77L385 161L197 144Z',rice)+shape('M385 161L346 156L390 135Z','#c64e34')+shape('M186 108Q114 85 49 136Q87 174 173 146Z',chili)+shape('M119 123L71 137','none','#355044',2)
    +loop(2,i=>'<g transform="translate(0 '+(26-i*26)+')">'+shape('M92 103L111 42Q221 10 357 44L376 112L342 141L105 138Z','#a76b36')+shape('M97 96L116 44Q218 18 351 46L364 105L339 124L111 122Z',rice)+loop(50,j=>oval(132+j*19%201,52+j*43%55,2,1,wax))+'</g>');break;
 case 'P0706':
  out=shape('M0 145L480 130V210H0Z','#796346')+shape('M300 210Q278 155 324 148L413 144L459 188L450 210Z','#eee6ce')+loop(47,i=>oval(320+i*41%88,166+i*9%31,1.7,1.1,'#93794c'))
   +shape('M58 79Q231 52 408 74L423 126Q297 142 55 129Z','#a67143')+loop(3,j=>loop(20,i=>oval(66+i*18,81+j*20+6*Math.cos(i/4),8,9,i<10?'#c48d5c':(i+j)%5?'#efc35a':'#b46c24')))+oval(216,161,10,7,wax);break;
 case 'P0801':
  out=shape('M35 14H445V197H35Z',rice)+txt(51,46,'01    BUDH     /    MARCH 2028',19,dark)+shape('M48 56H429M48 98H429M48 142H429M93 15V197M150 15V197','none','#c5ad83')+txt(54,87,'7     Doodh',19,'#214f83')+txt(54,129,'11    10.30  N. Bhave',19,'#214f83')+txt(350,128,'NB haan',14,'#214f83')+shape('M48 128L85 112','none','#214f83',3)+txt(54,174,'14    dub        18    gym',19,'#214f83')+oval(398,170,12,12,dark);break;
 case 'P0802':
  out=txt(26,35,'Yusuf   /   purana kaam   /   Kale',18)+txt(26,72,'Bachche ki kabr. Naam badhaana hai.')+txt(26,98,'Akshar ghar se aayenge.')+txt(26,138,'Daam ______         Waqt ______',18,wax)+shape('M24 155H453','none',steel)+txt(26,182,'Dukaan band                     5.15',18);break;
 case 'P0901':
  out=shape('M0 0H480V161H0Z','#51372e')+shape('M131 31L227 12L237 80L137 96Z',rice)+shape('M288 109Q337 23 395 109L399 121H285Z',steel,dark,2)+oval(342,118,58,7,'#30494b')+oval(342,79,23,5,'#c2cfca')+shape('M136 111Q117 96 89 99Q78 96 63 82Q66 108 100 110Z',chili)+shape('M134 111L145 117','none',chili,3)
   +shape('M180 210L209 153L402 157L443 210Z',rice)+shape('M282 210V174H367V208','none','#978777',2)+shape('M229 106Q295 115 302 140Q309 174 359 181L334 192Q299 185 278 161Q273 130 231 128Z',wax)+loop(20,i=>oval(222+6*i,120+Math.sin(i)*18+i*3,1+i%3,2,wax));break;
 case 'P1002':
  out=plate(207,103,100)+shape('M205 100Q190 135 221 159L217 195L207 195Q214 162 193 147L180 105Z',chili)+oval(167,100,39,39,rice)+oval(246,100,42,33,rice)+shape('M354 38L386 199','none',steel,11)+oval(353,50,20,38,steel)+oval(353,49,16,33,'#4f7271')+oval(346,68,4,6,nut);break;
 case 'P1101':
  out=txt(28,37,'+91 ••417',20,wax)+txt(28,68,'4 March    18.58',16,steel)+shape('M25 85H455V153H25Z','#174447')+txt(41,112,'Do minute mein main tumhe paani dungi.')+txt(41,136,'Is baar dekhna.')+txt(28,186,'Mila   5 March    22.41',16,steel);break;
 case 'P1202':
  out=loop(4,i=>shape('M40 '+(23+31*i)+'h'+[270,360,320,200][i],'none','#36474b',8))+shape('M38 140H441V190H38Z',rice)+txt(54,174,'9 March: sab.',23,dark);break;
 case 'P1303':
  out=plate(161,105,97)+loop(4,i=>'<g transform="translate('+(116+i*6)+' '+(56-i*4)+') rotate('+(i*3)+')">'+shape('M0 0Q95 3 98 100H0Z',i%2?rice:wax,nut)+loop(12,j=>oval(12+j*17%52,41+j*11%49,1.5,2,nut))+'</g>')+shape('M301 86L378 10L447 85V191H301Z','#ab9c79')+shape('M301 86H447L375 129Z',dark)+loop(6,i=>shape('M319 '+(138+i*8)+'h104','none',nut));break;
 case 'P1406':
  out=plate(125,62,58)+plate(305,62,58)+plate(215,155,53)+roti(125,62,39)+oval(149,38,5,9,'#fdce5a')+roti(305,62,39)+shape('M280 47L301 60M309 64L325 78','none','#637432',6)+oval(308,162,21,21,steel)+oval(308,162,17,17,dark);break;
 case 'P1502':
  out=plate(118,111,95)+plate(359,111,95)+plate(237,110,36)+oval(237,110,24,24,nut)+shape('M53 106A60 60 0 0 0 173 106Z',wax)+shape('M297 106A60 60 0 0 1 417 106L403 112L385 98L366 105Z',wax)+shape('M93 90l24 -11l16 15Z',wax)+shape('M73 0H124L149 41L133 77Q122 88 117 73L123 55L92 78Q75 73 82 62L98 40Z','#b47751');break;
 default:return ''
 }
 return '<div class="negative"><div class="plate-view"><svg aria-hidden="true" viewBox="0 0 480 210">'+out+'</svg></div></div>'
}
