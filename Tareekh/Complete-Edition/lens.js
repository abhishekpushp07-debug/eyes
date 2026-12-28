function pictures(v,vs){return n===2?deck2set.pictureChoices(v,vs):n===3?deck3set.pictureChoices(v,vs):vs.join('')}
function visual(k){return (n>=3?deck3set.visual(k):'')||(n>=2?deck2set.visual(k):'')||lens(k)||closeView(k)}
const filmCuts={
 V0502:['07 s','09 s','16 s','18 s'],
 P0408:['Poora','Kursi','Mez'],
 A0401:['00–10','10–32','49–68','68–72']
};
function viewFrame(k,j){
 const nav=filmCuts[k],title=vault[k]?.t||vault[k]?.title||'',t=(x,y,s,z=19,c='#fbe2ae')=>'<text x="'+x+'" y="'+y+'" fill="'+c+'" font-size="'+z+'" font-family="press, monospace">'+esc(s)+'</text>';
 const path=(d,col='#e2b376',w=2,fill='none')=>'<path d="'+d+'" stroke="'+col+'" stroke-width="'+w+'" fill="'+fill+'"/>',circ=(x,y,r,c)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+c+'"/>',many=(n,f)=>Array.from({length:n},(_,i)=>f(i)).join('');
 let v='',caption='',box='0 0 480 210';
 switch(k){
 case 'P401':
 v=path('M165 -4L165 214M246 214V-4','#496467',4)+path('M205 132V56l-8 10m8-10 8 10','#a2bcb8',3)+many(9,i=>path('M178 '+(i*24)+'v12','#5e7979'))+path('M165 35h81','#fff4d5',5)+circ(205,35,7,'#ffd177')+circ(205,175,7,'#f18b62')+t(16,39,'BANDRA')+t(16,179,'DADAR')+t(268,41,'A   23.49')+t(268,111,'27 kadam')+t(268,182,'B   00.01');break;
 case 'P0407':
 v=many(2,i=>circ(66+i*352,37,4,'#ffe2b1')+many(10,j=>path('M'+(57+i*352+Math.sin(j)*5)+' '+(47+j*4)+'h'+(17-j),'#d6a467',1)))+path('M0 113Q260 70 480 113V210H0Z','#071318',2,'#071318')+t(157,135,'22.39',45)+t(189,170,'P    0',19,'#95b1ad')+'<ellipse cx="381" cy="170" rx="66" ry="29" stroke="#dad6ae" stroke-width="6" fill="#a66636"/>'+path('M325 163Q369 127 431 165','#f4c986',3)+path('M19 169a57 57 0 0 1 111 0','#7b9a9d',4)+path('M74 161l-46 14','#f59962',4);break;
 case 'P0408':
 box=['0 0 480 210','4 60 210 118','261 68 218 123'][j];
 v=path('M14 180V56Q32 31 65 49V158H14M67 157H126V181M21 183V147H71','#537676',6)+path('M63 144h155v13H63ZM256 154h219v13H256Z','#925e42',2,'#8a543a')+many(2,i=>'<ellipse cx="'+(139+i*226)+'" cy="'+(126+i*10)+'" rx="64" ry="15" fill="#ad7437"/><ellipse cx="'+(139+i*226)+'" cy="'+(119+i*10)+'" rx="64" ry="15" fill="#f1bf63"/>')+path('M299 136Q345 163 430 137L430 150Q340 165 300 145Z','#80442e',2,'#b65d44')+path('M399 146l13 -2q7 0 2 4q-4 3-4 -4l6 -3','#fff3d6',2.4)+t(340,29,'00.13',16);break;
 case 'A0401':
 v=t(18,34,'01.12     /     Mahim',16)+many(144,i=>{let x=i/2;let h=3+(((x<8?27:x<10?44:x<32?(32-x)*1.4+6:x<49?0:x<68?(x-49)*1.55+5:0)*(1+Math.sin(i*4.31))*.8)+(i%4===1?7:0)+(i===137||i===140?30:0));return path('M'+(22+3*i)+' '+(103-h)+'v'+h*2,'#e4ba76',1.5)})+t(17,193,'00',16)+t(432,193,'72',16);
 caption=['Kunal paas hai. Phir darwaaza khulta hai.','Paanch tak awaaz. Uske baad sirf joote door jaa rahe hain.','Khat khat phir se. Is baar paas.','Angoothi ki do thak. Tik tik chal rahi hai.'][j];break;
 case 'V0502':
 {const lines=vault[k].detail.split('\n').filter(x=>/^[0-9]+ s/.test(x)).slice(1,5);
 if(!lines[j])return '';
 caption=lines[j];v=path('M14 65V14H68M402 14H466V65M14 152V196H72M403 196H466V152','#819d9d',3)+t(40,44,lines[j].split(' · ')[1],21)+t(324,44,'CAM   A',17)+path('M88 115h80q25 '+[13,14,0,0][j]+' 48 0h45','#c39579',4)+path('M168 115q25 -8 48 0','#bf8d78',4)+circ(354,112,43,'#95a09b')+circ(354,112,34,'#081719')+circ(345,104,12,'#293e45')+t(48,182,'21 FEB',16);break}
 default:return ''
 }
 return '<svg aria-hidden="true" viewBox="'+box+'">'+v+'</svg>'+(caption?'<div class="explain">'+esc(caption)+'</div>':'')
}
function lens(k){
 let plates=viewFrame(k,0);if(!plates)return '';
 return '<div class="negative" data-print="'+k+'"><div class="plate-view">'+plates+'</div>'+(filmCuts[k]?'<div class="edge">'+filmCuts[k].map((v,i)=>'<button data-shot="'+i+'" aria-pressed="'+(i===0)+'">'+esc(v)+'</button>').join('')+'</div>':'')+'</div>';
}
document.addEventListener('click',e=>{
 const b=e.target.closest('button[data-shot]');if(!b)return;
 const group=b.closest('.negative');group.querySelector('.plate-view').innerHTML=viewFrame(group.dataset.print,+b.dataset.shot);
 for(const x of group.querySelectorAll('[data-shot]'))x.setAttribute('aria-pressed',x===b?'true':'false')
})
