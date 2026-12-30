// Version 1.1. Opens at midnight, on a dead man's number.
TAREEKH.plus(13,({c,at,act,addSet,quiet,after,before,keep,turn,echo,part,papa,every}) => {
  const seen = {place:['Call · Court Room 6','On the call · Court Room 6'],day:1,threat:{label:['Tum','You'],time:'21:00',day:2}}
  before(c.scenes[0].id,{id:'raat0',time:'00:00',day:1,place:['Fort, tumhara office','Fort, your office'],art:{draw:'c13_ring',name:['••001','••001'],room:['Court Room 6','Court Room 6'],sub:['Aane waali call','Incoming call']},mood:'still',sfx:'buzz',slam:['00:00','00:00'],title:['Ye number band hona chahiye tha','This number should be dead'],text:[['Is number ka maalik 2011 mein mar chuka hai.','The man who owned this number died in 2011.'],['Phone phir bhi baj raha hai.','It’s ringing all the same.']],actions:[{label:['Satrah ghante peeche','Seventeen hours earlier'],goto:c.scenes[0].id}]})
  turn('ring','papa13',['joote'])
  after('joote',papa('papa13','ring',{time:'23:57',place:['Fort, tumhara office','Fort, your office'],text:[['Teen minute baaki hain. Ek line ka waqt hai.','Three minutes left. Long enough for one line.']]}))
  // a lie about lunch still counts
  for (const a of act('abhi',x => [].concat(x.set).includes('c13_jhooth'))) a.add = {n_lies:1}
  // the two new lines are confirmed together
  Object.assign(at('line23').play,{together:true,other:['Doosri line par bhi ek card rakho.','Now put a card on the other line.'],notyet:['Abhi nahi. Dono sahi honge, tab line khulegi.','Not yet. The lines open only when both are right.']})
  // Hira, if you gave her up
  echo('jagah','c6_GAVE','Hira|27 ko aapne ~Khata ko mera naam diya tha.','Hira|On the 27th you gave ~Khata my name.',{at:0})
  // the judge remembers your first question
  echo('rege','c1_whoru','Rege|Pehli raat aapne poochha tha, tum kaun ho.','Rege|On the first night you asked who I was.')
  echo('rege','c1_nine','Rege|Pehli raat aapne nau minute gine the.','Rege|On the first night you counted nine minutes.')
  echo('rege','c1_put','Rege|Pehli raat aapko uski maa ki fikr thi.','Rege|On the first night you worried about his mother.')
  // the hearing in three pieces
  turn('bhave','p3b',['jawab'])
  before('bhave',part('p3b','bhave',{...seen,at:2,time:'00:07',art:{art:'phoneMysa',x:50,y:38,zoom:1.7,tint:'night'},mood:'still',jump:['“Paanch minute. Darj.”','“Five minutes. Recorded.”'],title:['Ira par ilzaam','The charge against Ira'],ask:['Line 3 kya chhupa rahi hai?','What is Line 3 hiding?'],go:['Call par wapas','Back on the call'],
    text:[['Do naam mil gaye: Mugdha likhti hai, Rege judge hain.','Two names so far. Mugdha types. Rege is the judge.'],['Line 3 ab Ira ke khilaaf bolegi. Line 4 ab tak ek baar nahi bola.','Line 3 is about to speak against Ira. Line 4 hasn’t made a sound.'],['Ira line par hai. Woh sab sun rahi hai.','Ira is on the line. She can hear all of this.']]}))
  turn('ulta','p3c',['uchhli'])
  before('ulta',part('p3c','hisaab',{...seen,at:3,time:'00:13',art:{art:'phoneMysa',x:35,y:69,zoom:2.1,tint:'cold'},mood:'still',jump:['Line 4 band','Line 4 is gone'],title:['Ab tumhari baari','Your turn'],ask:['Tum apne jhooth sabke saamne maanogi?','Will you own up to your lies in front of them?'],go:['Suno','Listen'],
    text:[['Ira ka naam list se kat gaya. Tumne use bacha liya.','Ira’s name is off the list. You saved her.'],['Chautha kaun hai, ye pata nahi chala. Line kat gayi.','You didn’t find out who the fourth one is. The line went dead.'],['Baaki teen abhi bhi call par hain. Unke paas tumhara bhi ek panna hai.','The other three are still on the call. They have a page about you too.']]}),
    {id:'hisaab',...seen,time:'00:14',mood:'still',title:['Ye panna tumhara hai','This page is yours'],play:{type:'chat',quick:true,with:'khata',head:['Line 3 padh rahi hai','Line 3 is reading'],lines:[['Bhave|Har raat ek line likhi gayi. Jhooth waali padhti hoon.','Bhave|One line was written every night. I shall read the lies.'],['Bhave|Kul: {lies}.','Bhave|Total: {lies}.']]},book:{name:'led',from:1,to:12,at:1,lie:true,max:1,days:true,by:'Bhave|'},actions:[{label:['Sunti raho','Keep listening'],goto:'ulta'}]})
  // if you have already worked it out, you may say it. Nothing is confirmed.
  const pinned = {any:['pin_letter','pin_132','pin_1739'].map(k => ({flag:k,is:'philo'}))}
  at('chautha').actions.push({label:['“Philo.”','“Philo.”'],goto:'uchhli',set:'c13_philo',if:pinned})
  at('uchhli').variants = [...at('uchhli').variants || [],{if:'c13_philo',text:[['Tumne kaha: “Phi—”','You got as far as “Phi—”'],['Ek bada jhatka. Phir teen chhote. Phir line hi kat gayi.','One big jump. Three small ones. Then the line goes dead.'],['Rege|Us line ka jawaab aapko saamne milega. 9 March, 21:00.','Rege|That line will answer you in person. 9 March, 21:00.'],['Mugdha|Mahim waale ki patni ka naam, ma’am. Aapko abhi bhi batana hai.','Mugdha|The Mahim man’s wife, ma’am. You still owe them her name.']]}]
  // holding mute while she asks
  Object.assign(at('mute'),{text:[['Tumhari awaaz band hai. Ira ko nahi pata.','They can’t hear you. Ira doesn’t know that.']],goal:['Mute dabaye rakho. Ya ungli utha kar sach bolo.','Hold mute. Or lift your finger and tell the truth.']})
  at('mute').play.marks = [{at:.2,t:['Ira|Ma’am?','Ira|Ma’am?']},{at:.45,t:['Ira|Ma’am, kuch boliye.','Ira|Ma’am, say something.']},{at:.75,t:['Ab Ira kuch nahi pooch rahi.','Now Ira isn’t asking.']}]
  at('mute').actions = [{label:['Ungli utha lo. “Maine jhooth bola hai.”','Lift your finger. “I lied.”'],goto:'maine',set:['HUM13',{c13_chup:false}],bond:{ira:1}}]
  keep('c13_khud','c13_jhooth')
})
