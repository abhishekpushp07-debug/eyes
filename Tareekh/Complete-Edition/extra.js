function aim(v){const t=(aims[n]||chapters[n-1].aim||{})[v.i];return t?'<div class="aim">'+fmt(t)+'</div>':''}
function visible(){
 if(!reader)return ctx.seen;
 const result=new Map(),to=reached(ctx),all=chapters[n-1].ev;
 for(let j=1;j<=n;j++)for(const row of ctx.pages[j]){
  const v=row.v;if(j===n&&all.findIndex(e=>e.i===v.i)>to)break;
  for(const k of [...v.ref||[],...v.m||[],...v.k==='paper'?[v.t]:[],...v.o?.[row.sel]?.p||[]])if(ctx.seen.has(k))result.set(k,j)
 }
 return result;
}
function exportSave(){
 const data={edition:'tareekh-season-one',n:mem.n,h:mem.h};
 const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([JSON.stringify(data)],{type:'application/json'}));a.download='Tareekh-Faisle-'+num(mem.n)+'.json';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),2000);
}
function decode(a){
 const check=b=>{if(!b)throw Error('save')};
 if(a.edition==='tareekh-season-one'){
  check(Number.isInteger(a.n)&&a.n>0&&a.n<=chapters.length&&Array.isArray(a.h)&&a.h.length<=25000);
  const w=walk(a.n,false,a.h);check(w.idx===a.h.length&&w.n===a.n);
  return {h:a.h,n:a.n}
 }
 check(a.chapter===3&&a.edition==='kinaara-v1'&&Array.isArray(a.decisions));let b=a.fromChapter2;
 check(Array.isArray(b)&&b.length===9&&b.every((x,j)=>Number.isInteger(x)&&x>=0&&x<([1,8].includes(j)?3:2)));
 const prior=[null,{'416':b[0],'386':b[1]===0?0:1},{'190m':b[1]-1,'448':b[2],'508Q':b[3],'412':b[4],'502':b[5],'554Q':b[6],'601':b[7],'609':b[8]}];
 const h=[];let k=0;
 const w=walk(3,false,(v,fs,row,j)=>{
   let pick;
   if(j<3)pick=prior[j][v.i]??best(v,fs);
   else{
    const r=a.decisions[k];check(r?.id===v.i&&Array.isArray(r.prior));
    const last=r.prior.length===row.trail.length;
    pick=last?r.index:r.prior[row.trail.length];const o=v.o[pick];
    check(Number.isInteger(pick)&&o&&last===!(o.look||v.retry&&o.x));
    if(last)k++;
   }
   check(h.length<5000&&row.opts.includes(pick));h.push(pick);return pick;
 });
 check(!w.q&&k===a.decisions.length);return {h,n:4,prior:true}
}
let pendingSave,filmChapter;
$('restore').onchange=async e=>{
 const file=e.target.files[0];e.target.value='';if(!file)return;
 try{
  if(file.size>350000)throw Error();pendingSave=decode(JSON.parse(await file.text()));
  pop('Chapter '+num(pendingSave.n),'<p>'+(pendingSave.prior?'Kinaara ke saare faisle aur pehle do din ke nau jawaab mil gaye. Jo pehle do din ki file mein nahi the, unke liye kitaab ka raasta liya hai.':'Is copy mein tumhaare jawaab hain.')+'</p><p>Yahaan ke faisle aur nishaan badal jaayenge. Diary saaf ho jaayegi.</p>'+btn('replace','Is copy se khelo','gold')+btn('close','Rehne do','border'))
 }catch{pendingSave=null;pop('File nahi khuli','<p>Kinaara, Sawa Nau ya poori kitaab mein bachaayi hui faislon ki JSON chuno.</p>'+btn('load','Doosri file chuno','border'))}
};
$('cinema').onclose=()=>{$('vid').pause();$('vid').removeAttribute('src');$('vid').load()};
function doneFilm(){
 $('cinema').close();if(filmChapter===1&&$('book').hidden)start(false,mem.n,'last')
}
$('vid').onended=doneFilm;
function extra(k,i){
 switch(k){
 case 'film':filmChapter=+i;$('vid').src=films[filmChapter];$('cinema').showModal();$('vid').play().catch(()=>{});break;
 case 'go':doneFilm();break;
 case 'leave':$('cinema').close();break;
 case 'sound':mem.mute=!mem.mute;save();prefs();break;
 case 'note':pop('Meri diary · '+num(n),'<textarea id="notes" rows="9" maxlength="2400" placeholder="Kiski baat yaad rakhni hai?"></textarea><p>Is chapter ke notes isi browser mein rahenge. Faislon ki copy mein nahi.</p>'+btn('close','Waapas','border'));mem.diary??={};$('notes').value=mem.diary[n]||'';$('notes').oninput=e=>{mem.diary[n]=e.target.value;save()};break;
 case 'transfer':pop('Apne faisle','<p>Apne jawaabon ki copy rakho, ya pichhli copy se aage khelo. Kinaara ki file se Chapter 04 shuru hoga. Sawa Nau ki file se tum apne faislon ke saath wahin se aage khel sakte ho.</p>'+(mem.h.length?btn('export','Is khel ki JSON rakho','gold'):'')+btn('load','Faislon ki JSON kholo','border'));break;
 case 'load':$('restore').click();break;
 case 'replace':if(!pendingSave)return true;$('panel').close();remember();Object.assign(mem,pendingSave,{diary:{},marks:[],places:{},tabs:[],panna:1});pendingSave=null;reader=false;n=mem.n;render('pending');break;
 case 'export':exportSave();break;
 default:return false
 }
 return true
}
function sound(){if(n===3&&current?.v.i==='537a'&&!mem.mute)$('kat').play().catch(()=>{})}
if('scrollRestoration'in history)history.scrollRestoration='manual';theme();home();
