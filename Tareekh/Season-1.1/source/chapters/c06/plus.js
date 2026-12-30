// Version 1.1
TAREEKH.plus(6,({c,at,act,addSet,quiet,after,before,drop,keep,turn,echo,papa,every}) => {
  // secrets are looked at once
  for (const id of ['b1','c4','c5']) every(at(id),'spots').forEach(a => { if (a.goto == null) a.once = true })
  // pages that only said “next” are folded into the page after them
  const locker = at('d3'), dial = ['Tumne ek baar aur milaya. Jaali ke paar Abhishek ko dekhte hue.','You dial once more, watching Abhishek through the grille.'], six = ['Mysa|Chhe. Vaada poora.','Mysa|Six. Promise kept.']
  locker.text = [['Ladka|Didi, band dabbe mein phone baj raha hai. Ek aunty har ghanti pe ungli kholti hai. Chhe ho gayi.','Boy|Didi, there’s a phone ringing in a locked box. An aunty puts up a finger every time. She’s on six.'],six,dial]
  locker.variants = [...locker.variants || [],{if:'c6_UP',text:[['Ira|Ma’am, phone andar nahi jaata, dabbe mein band hai. Aunty har ghanti par ek ungli kholti hain. Chhe ho gayi.','Ira|Ma’am, phones aren’t allowed in. It’s in a locker. Aunty puts up a finger for every ring. She’s on six.'],six,dial]}]
  turn('d2a','d3'); turn('d2b','d3'); drop('d2a','d2b')
  turn('f5','f6',['f4']); act('f4',a => a.goto === 'f6').forEach(a => { a.note = ['khidki'] }); drop('f5')
  Object.assign(at('f6'),{text:[['Hira|Aaj Sunday hai na, madam? Toh aapke daftar ki khidki neeli kyun hai?','Hira|It’s Sunday, isn’t it, madam? Then why is your office window blue?'],['Saalon pehle tumne us computer par apna chat khola tha. Band kabhi nahi kiya.','Years ago you opened your chats on that computer. You never closed them.'],['Mysa|Koi wahan baith kar abhi mera phone padh raha hai.','Mysa|Somebody’s sitting there reading my phone right now.']],
    goal:['Abhishek ko aisi line bhejo ki padhne waala kursi chhod ke bhaage.','Send Abhishek a line that gets the reader out of that chair.'],hints:[['Woh wahin se uthega jahan use darr lage ki koi aa raha hai.','They’ll only get up if they think somebody’s coming.'],['Tum kahan ho, aur kab? Woh jagah, abhi.','Where are you, and when? That place, right now.']]})
  const w = at('f6').play; delete w.drafts; Object.assign(w,{line:['{1} main {0} hoon.','I’m {0} {1}.'],chips:[[['ghar par','at home'],['daftar ke neeche','downstairs at the office'],['film ke studio mein','at the film studio']],[['Kal subah','tomorrow morning'],['Abhi','right now']]],ok:[1,1],first:['Abhishek|Mere phone ke hisaab se tum Fort mein ho.','Abhishek|According to my phone, you’re in Fort.'],
    wrong:[['Hira|Kuch nahi hila, madam. Jo bhi hai, use farak nahi pada.','Hira|Nothing’s moved, madam. Whoever it is doesn’t care about that.'],['Hira|Neeli hi hai. Kal tak toh woh aaraam se baitha rahega.','Hira|Still blue. If it’s tomorrow, they’ve got all night.']]})
  // the dance: a drum in the hand, nothing else
  at('e3').mood = 'still'
  // two scenes where the right thing is to touch nothing
  Object.assign(at('d3'),{goal:['Haath hata lo. Dekho, us phone ko kaun chhoota hai.','Take your hands off. Watch who touches that phone.'],play:{type:'still',sec:6,sound:'buzz',label:['Ghanti baj rahi hai','It’s ringing'],slip:['Tumne screen chhu li. Call kat gaya. Phir se.','You touched the screen. The call dropped. Again.']}})
  Object.assign(at('e4'),{goal:['Bhaago mat. Kuch mat chhuo. Camera dekh raha hai.','Don’t run. Don’t touch anything. The camera is watching.'],play:{type:'still',sec:5,label:['Phone akela hai','The phone is alone'],slip:['Hil gayi toh saboot gaya. Phir se.','Move and the proof is gone. Again.']}})
  // whose chair was it?
  turn('f7','kursi',['f6'])
  after('f6',{id:'kursi',time:'19:24',place:['Andheri, seedhiyon par','Andheri, on the stairs'],art:{art:'c06_khidki',x:30,y:40,zoom:1.2},mood:'tense',title:['Kaun utha tha?','Who was it that got up?'],text:[['Hira|Bas saaya dikha, madam. Chehra nahi. Aaraam se utha, jaise roz wahin baithta ho.','Hira|I only saw a shape, madam. No face. It got up slowly, like someone who sits there every day.']],
    play:{type:'bet',key:'c6_kursi',ask:['Us kursi par kaun tha? Ek naam band karke rakho.','Who was in that chair? Seal one name.'],who:['ira','philo','gawde','ratan'],seal:['Lifaafa band. Ye bahut baad mein khulega.','Sealed. This one opens much later.']},win:{label:['Kadam ko phone karo','Ring Kadam'],goto:'f7'}})
  // the last line of the day is chosen here
  const n1 = at('n1'), lines = papa('x','n2',{}); drop('n1'); const text = n1.text, vars = n1.variants
  before('n2',{...lines,id:'n1',time:n1.time,place:n1.place,art:n1.art,title:n1.title,text,variants:vars,goal:['Phone rakhne se pehle, Papa ko ek line. Kya likhogi?','Before you put the phone down, one line to Papa. What is it?']})
  Object.assign(at('n3'),{ink:'doctor',inkIf:'DOCTOR'})
  // Sunday: no countdown on the pictures until the evening
  let evening = false; for (const s of c.scenes) { if (s.id === 'p4') evening = true; if (!evening && s.threat === undefined) s.threat = null }
  keep('c6_TYPED','c6_HELD','c6_GAVE','c6_KEPT','c6_FILM','c6_SIX','c6_ALL7')
})
