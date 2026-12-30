TAREEKH.chapter(8, ({S,A,H}) => {

// The log on Datta's phone. The 17:39 message depends on what Mysa typed and on which door her office was told.
const log = last => ({style:'receipt', head:['Datta ka phone · aaj','Datta’s phone · today'], lines:[
  ['09:38 · ••84 se aaya · 12 sec','09:38 · from ••84 · 12 sec'],
  ['09:41 · aapko message','09:41 · text to you'],
  ['13:10 · ••27 se · uthaaya nahi','13:10 · from ••27 · missed'],
  ['15:05 · ghar kiya · 4 sec','15:05 · called home · 4 sec'],
  ['17:15 · ••84 se aaya · 18 sec','17:15 · from ••84 · 18 sec'],
  ['17:39 · message · number nahi','17:39 · text · hidden number'],
  last
]})
const raseed = {style:'receipt', head:['S. K. Decorators','S. K. Decorators'], lines:[
  ['D. Kale · folding kursi','D. Kale · folding chairs'],
  ['January · 4 kursi','January · 4 chairs'],
  ['February · 4 kursi','February · 4 chairs'],
  ['March · 5 kursi','March · 5 chairs'],
  ['Raat ko pahunchana. Pata phone par.','Deliver at night. Address by phone.']]}
const phoneWhy = {
  1:['Ye tumhe aaya tha: “Chai pee lena.” Isne kisi ko khabar nahi di.','That one came to you: “Have the tea.” It didn’t warn anybody.'],
  2:['Uthaaya hi nahi. Khabar kaise milti?','He never picked up. Nobody told him anything there.'],
  3:['Ghar par chaar second. Kuch bola nahi, rakh diya.','Four seconds to his home. He hung up without a word.']
}
const phonePlay = (last,why) => ({type:'line', paper:log(last), ok:[0,4], need:2, why:{...phoneWhy,5:why,6:why}, miss:['Ye ek hi baar aaya hai. Dono baar kaun tha?','That one’s only there once. Who’s there twice?']})
const ownLie = ['Ye tumhara hi jhooth hai. Office se kisi ne aage bheja. Par number chhupa hua hai, ••84 nahi.','That’s your own lie. Someone in your office passed it on. But the number’s hidden. It isn’t ••84.']

const twoLeaks = (hi,en) => A(['Is number par phone karo','Call that number'],'ghanti',{note:'log',learn:['••84 ne dono baar khabar di. '+hi+' Leak do hain.','••84 warned him both times. '+en+' There are two leaks.']})
const dcp = {label:['DCP ka sign','DCP signs'], time:'20:00'}, lockup = {label:['Lock-up','Lock-up'], time:'22:00'}

// Kadam at 22:20 remembers four things: the grave, the real register, what Sai was told, and who asked Gawde.
const night = (diya,sai,asked,asli) => [
  diya && asli ? ['Kadam|22:20. DCP ne deri mere naam likhi. Register ka G bhi.','Kadam|22:20. The DCP put the delay against my name. And the G in the register.']
    : diya ? ['Kadam|22:20. Raaste ki deri DCP ne mere naam likh di.','Kadam|22:20. The DCP has put the delay against my name.']
    : asli ? ['Kadam|22:20. DCP ne poochha, register mein G kisne likha. Bola, maine.','Kadam|22:20. The DCP asked who wrote the G. I said I did.']
    : ['Kadam|22:20. Datta lock-up mein. Time par.','Kadam|22:20. Datta’s in the lock-up. On time.'],
  sai ? ['Kadam|Sai darwaaze par baithi hai. Maushi ka intezaar kar rahi hai.','Kadam|Sai’s sitting by the door. She’s waiting for Maushi.'] : ['Kadam|Sai ne Maushi ki chappal andar rakh di.','Kadam|Sai brought Maushi’s slippers inside.'],
  ['Kadam|Usko sulaana mujhe nahi aata.','Kadam|I don’t know how to get her to sleep.'],
  asked ? ['Kadam|Gawde se aapne poochha. Main nahi poochh paata.','Kadam|You asked Gawde. I couldn’t have.'] : ['Kadam|Gawde se poochhna pada. Aawaaz nahi nikal rahi thi.','Kadam|I had to ask Gawde. I could hardly get it out.']
]
const nights = []
for (const d of [1,0]) for (const s of [1,0]) for (const a of [1,0]) for (const r of [1,0]) nights.push({if:[d ? 'DIYA' : '-DIYA', s ? 'c8_sai' : '-c8_sai', a ? 'c8_poochha' : '-c8_poochha', r ? 'c8_asli' : '-c8_asli'], text:night(d,s,a,r)})

const gawdeSeen = {type:'confront', who:'gawde', stamp:['TAALA KHULA THA','IT WAS OPEN'], lines:[
    {t:['Haan, phone maine kiya tha. Subah bhi, 17:15 par bhi.','Yes, I called him. This morning, and at 17:15 too.'],press:['Gawde|Subah bola, nikal jao. Shaam ko bola, mat aana. Jaal hai.','Gawde|This morning I said, get out. This evening I said, don’t come. It’s a trap.']},
    {t:['Maine toh use aane se mana kiya tha.','I told him not to come.'],press:['Gawde|Atharah second ki call thi, madam. Aadhi mein toh woh chup tha.','Gawde|It was an eighteen-second call, madam. He was silent for half of it.']},
    {t:['Andar kaise aaya, mujhe nahi pata. Purana gate toh band hai.','I don’t know how he got in. The old gate’s locked.'],press:['Gawde|Aaj subah khud dekha tha, madam. Taala laga tha.','Gawde|I checked it myself this morning, madam. It was locked.']}],
    lie:2, cards:['naksha','taala','log','arzi'], proof:'taala',
    wrong:{
      naksha:['Gawde|Band gate tha, madam. Nakshe mein kya likhti.','Gawde|It was a locked gate, madam. Why would I draw it?'],
      log:['Gawde|Phone toh maine maan liya na, madam.','Gawde|I’ve owned up to the calls, madam.'],
      arzi:['Gawde|Ye maine padha hai, madam. Isi liye toh phone kiya.','Gawde|I’ve read that, madam. That’s why I called him.']},
    miss:['Gawde ne sir hilaaya. Aankh nahi milaayi.','Gawde shakes her head. She won’t look at you.'],
    win:[
      ['Gawde|Taala maine khola. Socha, woh aa bhi gaya toh nikal toh paayega.','Gawde|I unlocked it. I thought, if he does come, at least he can get away.'],
      ['Gawde|Maine bola, mat aao. Usne bas itna poochha: “Kidhar se aaoon?”','Gawde|I said, don’t come. All he asked was, “Which way should I come?”'],
      ['Gawde|Andar uske bachche ka naam tha, saheb. Mujhse mana nahi hua.','Gawde|His child’s name was in there, saheb. I couldn’t say no.']]}

const newNumber = [
  ['Naye number se: “Is par sirf hum dono hain. Pehle naam bataiye.”','From a new number: “It’s just the two of us on this one. Name first, please.”'],
  ['Mysa|Mysa Sahay.','Mysa|Mysa Sahay.'],
  ['Abhishek|Abhishek. Film kaatta hoon. Kabhi kabhi bill bhi bhejta hoon.','Abhishek|Abhishek. I edit films. Sometimes I even send a bill.']
]
const lied = [
  ['Abhishek|Do constable the mere saath?','Abhishek|Were there two constables with me?'],
  ['Mysa|Nahi.','Mysa|No.'],
  ['Abhishek|Tumhe pata tha?','Abhishek|Did you know that?'],
  ['Mysa|Haan.','Mysa|Yes.']
]

const chit = named => ({type:'search', art:'c08_dehleez', dark:true, finds:[
  {x:55,y:36,r:11,name:['Folding kursi','A folding chair'],say:['Ek folding kursi. Tumhare darwaaze ki taraf muh karke rakhi hai.','A folding chair. It’s been placed facing your door.'],must:true},
  {x:53,y:47,r:6,name:['Kursi par chit','A note on the seat'],say:named,must:true},
  {x:68,y:83,r:8,name:['Chai ka gilaas','A glass of tea'],say:['Chai ka gilaas. Haath lagaaya. Ye abhi garam hai.','A glass of tea. You touch it. It’s still hot.'],must:true},
  {x:20,y:71,r:8,name:['Seedhi ka bulb','The stair bulb'],say:['Kisi ne bulb nikaala hai. Toda nahi. Seedhi par sambhaal kar rakha hai.','Somebody took the bulb out. It isn’t broken. They put it down carefully on the step.'],secret:true}
], miss:['Yahaan sirf farsh hai.','Just the floor here.']})

return {
title:['Jaal','The trap'], date:['Budhvaar, 1 March','Wednesday, 1 March'],
cover:{art:'c08_kursi'}, hook:['Aaj 17:30 par ek aadmi tumhare jaal mein aayega. Chaara uske bachche ka naam hai.','At 17:30 today a man walks into your trap. The bait is his child’s name.'],
threat:{label:['Datta','Datta'], time:'17:30'},
recap:[
  ['~Khata ki list mein chhe naam the, har naam ki ek tareekh. Agli 4 March hai. Tumhari 9 March.','~Khata’s list had six names, each with a date. The next is 4 March. Yours is 9 March.'],
  ['Datta stage ki light lagaata hai. ~Khata ke jaal bhi wahi banaata hai.','Datta rigs stage lights. He also builds ~Khata’s traps.'],
  ['Uska bachcha 2014 mein Matunga ke nursing home mein gaya, bistar 4 par. Us case mein tumne sach chhupaaya tha.','His baby died at the Matunga nursing home in 2014, in bed 4. You hid the truth in that case.']
],
line:[['09:41',['Khaali kamra','The empty room']],['11:05',['Do jhooth','Two lies']],['17:30',['Kaun aaya?','Who came?']],['17:46',['Do phone call','Two phone calls']],['19:32',['Datta bolega','Datta talks']],['21:40',['Raaste mein','On the way']]],
sets:['DIYA'], keep:['c8_jhooth','c8_asli','c8_naa','c8_parking'], defaults:{},

people:[
  {id:'gawde',names:['Gawde','Sunita'],name:'Constable Gawde',face:'face-gawde',say:['constable, Unit 9','constable, Unit 9'],about:['Kadam ki constable. Poora naam Sunita Gawde. Kadam ki beti Sai ko raat mein wahi sulaati hai. Sai use “Maushi” bulaati hai.','One of Kadam’s constables. Full name Sunita Gawde. She puts Kadam’s daughter Sai to bed at night. Sai calls her “Maushi”, auntie.']},
  {id:'datta',names:['Datta'],name:'Datta',say:['~Khata ke jaal banaata hai','builds ~Khata’s traps'],about:['Datta Kale. Stage ki light lagaata hai. Uska bachcha 2014 mein Matunga mein gaya. Tab se woh register mein uska naam likhwaana chahta hai.','Datta Kale. He rigs stage lights. His baby died at Matunga in 2014. He has been trying to get the name into the register ever since.']},
  {id:'shinde',names:['Shinde'],name:'Constable Shinde',face:'face-shinde',say:['constable, Unit 9','constable, Unit 9'],about:['Kadam ka constable. Har cheez naapta hai.','One of Kadam’s constables. Measures everything.']},
  {id:'tambe',names:['Tambe'],name:'Constable Tambe',face:'face-tambe',say:['constable, Unit 9','constable, Unit 9'],about:['Kadam ka constable. Sabko paani aur biscuit poochhta hai.','One of Kadam’s constables. Offers everyone water and biscuits.']},
  {id:'c8bachcha',link:false,names:['Bachcha','Kid'],name:['Bachcha','Kid'],say:['bansuri bajaata hai','plays the flute'],about:['Datta ke upar waale maale ka ladka.','The boy from the floor above Datta.']},
  {id:'sunanda',names:['Sunanda'],name:'Sunanda',say:['Datta ki biwi','Datta’s wife'],about:['Datta ki biwi. Bistar 4 ke bachche ki maa.','Datta’s wife. Mother of the baby in bed 4.']},
  {id:'c8team',link:false,names:['Baaki team'],name:['Kadam ki baaki team','The rest of Kadam’s team'],say:['',''],about:['Unit 9 ke baaki log.','The others at Unit 9.']},
  {id:'c8office',link:false,names:['Office ka koi'],name:['Mere office se koi','Someone in my office'],say:['',''],about:['Fort ke office mein paanch log kaam karte hain.','Five people work at the Fort office.']}
],

evidence:{
  chai:{title:['Garam chai','Hot tea'],text:['09:41 par Datta ke kamre mein chai garam thi. Woh bas thodi der pehle nikla tha.','At 09:41 the tea in Datta’s room was hot. He had only just left.'],art:{art:'c08_kamra',x:64,y:51,zoom:3.4}},
  arzi:{title:['Application number 14','Request number 14'],text:['Datta ne chaudah baar likha: register mein mere bachche ka naam Ganesh likh do. Har baar mana.','Datta has written fourteen times: put my son’s name, Ganesh, in the register. Refused every time.'],art:{art:'c08_kamra',x:31,y:97,zoom:3}},
  naksha:{title:['Gawde ka naksha','Gawde’s map'],text:['Gawde ne poora court chal kar banaya. Andar aane ke teen raaste: main gate, parking, terrace.','Gawde walked the whole court and drew it. Three ways in: main gate, parking, terrace.'],art:'c08_naksha'},
  plan:{title:['Court ka purana plan','The old plan of the court'],text:['Lift ke paas pital ka plan. Canteen ke peechhe ek chhota gate bana hua hai.','A brass plan by the lift. It shows a small gate behind the canteen.'],art:'c08_plan'},
  taala:{title:['Khula taala','The open padlock'],text:['Chhote gate ka taala toota nahi tha. Kisi ne andar se chaabi lagaayi thi.','The padlock on the small gate wasn’t broken. Somebody used a key, from inside.'],art:{art:'c08_gate',x:51,y:52,zoom:3.2}},
  log:{title:['Datta ke phone ki list','Datta’s call list'],text:['••84 ne do baar phone kiya: 09:38 par aur 17:15 par.','••84 called twice: at 09:38 and at 17:15.'],art:{art:'phoneVikrant',x:60,y:50,zoom:1.6}},
  raseed:{title:['Kursi ki raseed','The chair receipt'],text:['Har mahine chaar folding kursi. March mein paanch. Raat ko pahunchti hain.','Four folding chairs every month. Five in March. Delivered at night.'],art:{paper:raseed}},
  live:{title:['~Khata ka naya message','~Khata’s new message'],text:['Ye tab aaya jab Datta tumhare saamne khada tha. Uska phone Kadam ke paas hai.','This came while Datta was standing right in front of you. Kadam has his phone.'],art:{screen:{head:['Court Room 6','Court Room 6'],sub:['1 March','1 March'],lines:[['~Khata|Datta Kale. Giraftaar. List chalti rahegi. Darj.','~Khata|Datta Kale. Arrested. The list goes on. Recorded.']]}}}
},

questions:[
  {q:['Datta ko police ke aane ka pata kaise chalta hai?','How does Datta know when the police are coming?'],from:'kamra',to:'gawde',a:['Constable Gawde phone karti thi. Subah bhi, 17:15 par bhi.','Constable Gawde called him. In the morning, and again at 17:15.']},
  {q:['Datta court ke andar kaise aaya?','How did Datta get into the court?'],from:'farq',to:'gawde',a:['Canteen ke peechhe chhote gate se. Gawde ne taala khola tha.','Through the small gate behind the canteen. Gawde had unlocked it.']},
  {q:['Datta kya chhupa raha hai?','What is Datta hiding?'],from:'p5',to:'paanchvi',a:['Woh akela nahi hai. Chaar log hain, aur paanchvi kursi tumhare liye rakhi hai.','He isn’t alone. There are four of them, and they’re keeping a fifth chair for you.']},
  {q:['Baaki teen log kaun hain?','Who are the other three?'],from:'paanchvi'},
  {q:['Tumhare office se 17:39 ka message kisne bheja?','Who in your office sent the 17:39 message?'],from:'phone'},
  {q:['9 March ke liye kya bana kar rakha hai?','What have they built for 9 March?'],from:'ban'},
  {q:['Kursi tumhare darwaaze tak kaun laaya?','Who brought the chair to your door?'],from:'darwaaza'}
],

scenes:[

// ------------------------------------------------------------------ 1
S('p1',{part:1, at:0, time:'09:41', art:{art:'c08_kamra',x:84,y:22,zoom:1.12,tint:'cold',fx:'dust'}, mood:'tense', jump:['Khaali kamra','The empty room'], title:['17:30 par tum ek baap ko pakdogi','At 17:30 you will catch a father'],
  ask:['Datta ko har baar pehle se kaise pata chal jaata hai?','How does Datta always know in advance?'],
  text:[
    ['Tum Mysa ho, ek vakeel. ~Khata ki list mein tumhara naam 9 March par hai.','You’re Mysa, a lawyer. On ~Khata’s list, your date is 9 March.'],
    ['Datta naam ka aadmi ~Khata ke jaal banaata hai. Parson raat woh police ke saamne se nikal gaya.','A man called Datta builds ~Khata’s traps. The night before last he slipped right past the police.'],
    ['Aaj uska kamra mil gaya. Inspector Kadam darwaaze par hain, tum video call par. Tabhi Datta ka message aata hai.','Today they’ve found his room. Inspector Kadam is at the door, you’re on video. Then a message comes in, from Datta.']],
  actions:[A(['Darwaaza todiye','Break it open'],'kamra')]}),

S('kamra',{time:'09:41', place:['Parel · Datta ka kamra','Parel · Datta’s room'], title:['Andar koi nahi hai.','There’s nobody inside.'], mood:'tense', sfx:'door', shake:true,
  text:[
    ['Datta|Chai pee lena, madam. Kaagaz mat chhuna.','Datta|Have the tea, madam. Don’t touch the paper.'],
    ['Kadam|09:41. Kamra khaali. Batti nahi hai.','Kadam|09:41. Room’s empty. No light.'],
    ['Mysa|Torch dheere ghumaiye. Kaagaz dhoondhiye.','Mysa|Move the torch slowly. Find that paper.']],
  goal:['Ungli se torch ghumao. Teen cheezein dhoondho.','Drag the torch around. Find three things.'],
  play:{type:'search', art:'c08_kamra', dark:true, finds:[
    {x:63.5,y:53,r:7,name:['Chai ka gilaas','A glass of tea'],say:['Kadam|Garam hai. Woh bas nikla hi hai.','Kadam|It’s hot. He only just left.'],must:true,note:'chai'},
    {x:32,y:91,r:9,name:['Phata hua kaagaz','A torn-up paper'],say:['Kadam|Gusse mein phaada hai. Saare tukde yahin hain.','Kadam|Torn up in anger. All the pieces are here.'],must:true},
    {x:36,y:23,r:7,name:['Kursi ki raseed','A chair receipt'],say:['Kadam|Kursiyon ke kiraye ki raseed. Ek line kaali ki hui hai.','Kadam|A receipt for hired chairs. One line’s been blacked out.'],must:true},
    {x:15.5,y:31,r:7,name:['Chhoti si topi','A tiny cap'],say:['Kadam|Bachche ki topi. Dukaan ka tag abhi laga hua hai.','Kadam|A baby’s cap. The shop tag’s still on it.'],secret:true},
    {x:87,y:43,r:8,name:['Purani taar','Old wire'],say:['Kadam|Kapde waali purani taar. Stage par toh ye nahi lagti.','Kadam|Old cloth-covered wire. That’s not what they use on a stage.'],secret:true}],
    miss:['Kadam|Yahaan kuch nahi.','Kadam|Nothing here.']},
  hints:[['Khidki ke paas halki si bhaap uth rahi hai.','There’s a little steam rising near the window.'],['Ek cheez mez par hai, ek farsh par, ek deewaar par keel se latki hai.','One is on the table, one on the floor, one hangs from a nail on the wall.']],
  win:A(['Seedhi par kisi se poochho','Ask someone on the stairs'],'bansuri',{learn:['Chai garam hai. Datta bhaaga hai, aur bas abhi bhaaga hai.','The tea is hot. Datta ran, and he ran just now.']})}),

S('bansuri',{time:'09:48', place:['Parel · Seedhi par','Parel · On the stairs'], art:{art:'c08_kamra',x:80,y:14,zoom:2.1,tint:'dawn'}, title:['Ek ladka aur uski bansuri','A boy and his flute'], mood:'still',
  text:[
    ['Bachcha|Main bansuri record kar raha tha. Beech mein sabne shor kiya!','Kid|I was recording my flute. Then everyone started making noise!'],
    ['Kadam|09:48. Sur pehle se bigda hua tha.','Kadam|09:48. It was out of tune before that.']],
  goal:['Recording suno. Kis awaaz ne Datta ko bhagaaya?','Play the recording. Which sound made Datta run?'],
  play:{type:'listen', len:14, marks:[
    {at:1,kind:'voice',t:['Bansuri. Achhi nahi hai.','A flute. It isn’t good.']},
    {at:3.2,kind:'train',t:['Local train','A local train']},
    {at:5.6,kind:'ring',t:['Deewaar ke us paar ek phone','A phone, through the wall'],loud:.45},
    {at:7.4,kind:'glass',t:['Gilaas mez par rakha','A glass put down on a table']},
    {at:9,kind:'step',t:['Seedhi par tez kadam','Fast feet on the stairs']},
    {at:11.4,kind:'engine',t:['Police ki gaadi ruki','The police van pulls up']},
    {at:13,kind:'door',t:['Kadam ne darwaaza toda','Kadam breaks the door']}],
    ok:[2],
    why:{
      0:['Kadam|Bansuri buri thi. Par itni bhi nahi.','Kadam|The flute was bad. Not that bad.'],
      1:['Train din bhar guzarti hai. Uske liye koi chai nahi chhodta.','Trains go by all day. Nobody leaves his tea for one.'],
      3:['Gilaas usne jaane ke liye rakha. Par jaana kyun pada?','He put the glass down to go. But why did he have to go?'],
      4:['Ye toh Datta bhaag raha hai. Bhagaaya kisne?','That’s Datta running. What set him off?'],
      5:['Gaadi ruki tab tak Datta seedhi utar chuka tha.','By the time the van pulled up, Datta was already down the stairs.'],
      6:['Tab tak kamra khaali tha.','The room was empty by then.']},
    miss:['Ye nahi. Datta ke kadam se theek pehle suno.','Not that one. Listen just before Datta’s footsteps.']},
  hints:[['Pehle dhoondho Datta kab bhaaga. Phir usse pehle suno.','Find where Datta starts running. Then listen to what came before.'],['Police ki gaadi bahut baad mein aati hai. Use kisi aur ne khabar di.','The police van comes much later. Somebody else warned him.']],
  win:A(['Phata hua kaagaz uthao','Pick up the torn paper'],'phata',{learn:['Police ki gaadi aane se pehle Datta ka phone baja. Kisi ne use khabar di.','Datta’s phone rang before the police van arrived. Somebody warned him.']})}),

S('phata',{time:'09:55', place:['Parel · Datta ka kamra','Parel · Datta’s room'], title:['Do jagah, ek leak','Two places, one leak'], mood:'still', sfx:'paper',
  text:[
    ['Kadam|09:55. Hamaare aane ka pata do jagah tha. Meri team. Aapka office.','Kadam|09:55. Two places knew we were coming. My team. Your office.'],
    ['Mysa|Maine pata office mein khade ho kar bola tha. Paanch log wahin the.','Mysa|I said the address out loud in my office. Five people were standing there.']],
  goal:['Phata hua kaagaz jodo. Datta ko chahiye kya?','Put the torn paper together. What does Datta want?'],
  play:{type:'tear', cols:2, rows:3, paper:{style:'form', head:['Matunga Nursing Home','Matunga Nursing Home'], lines:[
    ['Register · bistar 4 · 11 March 2014','Register · bed 4 · 11 March 2014'],
    ['Maa: Sunanda','Mother: Sunanda'],
    ['Bachche ka naam: khaali','Child’s name: blank'],
    ['Yahaan likh dijiye: Ganesh','Please write here: Ganesh'],
    ['Application number 14','Request number 14']],
    foot:['Datta Kale, bachche ka papa','Datta Kale, the child’s father'], stamp:['NAHI HOGA','REFUSED']}},
  hints:[['Upar waale do tukdon par nursing home ka naam hai.','The top two pieces carry the name of the nursing home.'],['Laal mohar neeche daayin taraf hai.','The red stamp goes at the bottom right.']],
  win:A(['Kadam ko apna plan batao','Tell Kadam your plan'],'p2',{note:'arzi',learn:['Datta ko paise nahi chahiye. Woh chaudah baar ek hi cheez maang chuka hai: register mein bachche ka naam likh do.','Datta isn’t after money. He has asked for one thing fourteen times: write my child’s name in the register.']})}),

// ------------------------------------------------------------------ 2
S('p2',{part:2, at:1, time:'11:05', art:{art:'view08_1',x:90,y:30,zoom:1.1,tint:'sepia'}, mood:'still', jump:['Do jhooth','Two lies'], title:['Jaal ka plan','The plan'],
  ask:['Khabar police se ja rahi hai, ya tumhare office se?','Is the leak in the police, or in your office?'],
  text:[
    ['Datta ko khabar do jagah se mil sakti hai: Kadam ki team, ya tumhara office.','Datta could be getting his news from two places: Kadam’s team, or your office.'],
    ['Toh dono ko alag alag jhooth sunao. Har jhooth mein ek alag darwaaza.','So tell them two different lies. Each lie names a different door.'],
    ['Datta jis darwaaze par aayega, khabar wahin se gayi.','Whichever door Datta comes to, that’s where the leak is.']],
  actions:[A(['Chaara kya hoga?','What’s the bait?'],'dabba')]}),

S('dabba',{time:'11:20', place:['Unit 9 · Saboot ka kamra','Unit 9 · Evidence room'], art:{art:'c08_dabba',x:27,y:100,zoom:1.35}, title:['Dabbe mein kya hoga?','What goes in the box?'], mood:'still',
  text:[
    ['Mysa|Chaara hai Matunga ka register. Bistar 4 ka panna.','Mysa|The bait is the Matunga register. The page for bed 4.'],
    ['Kadam|11:20. Asli register gaya toh case gaya. Meri naukri bhi.','Kadam|11:20. Lose the real register and the case is gone. So is my job.'],
    ['Kadam|Khaali dabba rakhiye. Band hi toh rahega.','Kadam|Use an empty box. It’ll be shut anyway.']],
  goal:['Dabbe mein kya rakhogi?','What do you put in the box?'],
  actions:[
    A(['Asli register. Ye jhooth main nahi rakhungi.','The real register. I won’t fake this one.'],'mat',{set:'c8_asli',toast:['Kadam ne register apne naam par nikaala.','Kadam signed the register out in his own name.']}),
    A(['Khaali dabba. Register yahin rahega.','An empty box. The register stays here.'],'mat')]}),

S('mat',{time:'12:05', place:['Fort · Tumhara office','Fort · Your office'], art:'view08_2', title:['Paanch log, ek screen','Five people, one screen'], mood:'quiet',
  text:[
    ['Philo|Madam, jis screen par aapke message dikhte the, maine phir chalu kar di hai. Taar par mat daal diya hai.','Philo|Madam, I have switched on the screen that was showing your messages. And I have put a mat over the wire.'],
    ['Tum purane phone par jo likhogi, office ke paanch log yahaan padh sakte hain.','Whatever you type on your old phone, five people in the office can read here.']],
  play:{type:'call', with:'abhishek', lines:[
    ['Abhishek|Vakeel sahiba, roti mili? Do tukdon waali?','Abhishek|Vakeel sahiba, did you get the roti? The one in two pieces?'],
    ['Mysa|Mili. Chai aadhi thi.','Mysa|I did. The tea was half gone.'],
    ['Abhishek|Quality check. Dedh star. Ye seeti kisne maari?','Abhishek|Quality check. One and a half stars. Who just whistled?'],
    ['Mysa|Mat ne. Philo ko bachchon waala sasta mila.','Mysa|The mat. Philo bought a children’s one. It was cheap.'],
    ['Abhishek|Mat ko teen star. Shaam ko kya karna hai?','Abhishek|Three stars for the mat. What’s this evening about?'],
    ['Mysa|Court aana. Camera le kar. Jahaan bolun, wahin khade rehna.','Mysa|Come to the court. Bring a camera. Stand where I tell you.'],
    ['Abhishek|Theek hai. Khatra hai kya?','Abhishek|Okay. Is it dangerous?']]},
  goal:['Abhishek ko kya bologi?','What do you tell Abhishek?'],
  spots:[H(86,20,['Files ke peechhe','Behind the files'],null,{secret:true,once:true,say:['Philo ka biscuit ka dabba. Andar ek chit hai: “Madam, sirf do.”','Philo’s biscuit tin. There’s a note inside: “Madam, only two.”']})],
  actions:[
    A(['“Kadam ne bataane se mana kiya hai.”','“Kadam said I can’t tell you.”'],'naksha',{set:'c8_ishaara'}),
    A(['“Nahi. Bas khade rehna hai.”','“No. You just have to stand there.”'],'naksha')]}),

S('naksha',{time:'15:10', place:['Fort · Court ka corridor','Fort · The court corridor'], art:'c08_corridor', title:['Gawde aaj saadi mein hai','Gawde’s in a sari today'], mood:'quiet',
  text:[
    ['Gawde|Poora court chal kar dekha, madam. Andar aane ke teen raaste hain.','Gawde|I’ve walked the whole court, madam. There are three ways in.'],
    ['Mysa|Main aapko pehchaan hi nahi paayi.','Mysa|I didn’t even recognise you.'],
    ['Gawde|Saadi Sai ne chuni hai. Boli, police jaisi mat lagna.','Gawde|Sai picked the sari. She said, don’t look like police.']],
  goal:['Naksha uthao. Gawde se do baat bhi kar lo.','Pick up the map. Have a word with Gawde too.'],
  spots:[
    H(31,79,['Naksha','The map'],null,{once:true,set:'c8_map',note:'naksha',say:['Main gate. Parking. Terrace. Dabba isi bench par rahega.','Main gate. Parking. Terrace. The box will be on this bench.']}),
    H(65,52,['Gawde ki chaabiyaan','Gawde’s keys'],null,{once:true,say:['Gawde|Ye saheb ke ghar ki hai. Sai roz apni kho deti hai. Raat ko main hi sulaati hoon.','Gawde|This one’s for saheb’s house. Sai loses hers every day. I put her to bed at night.']}),
    H(50,33,['Deewaar par kuch hai','Something on the wall'],null,{secret:true,once:true,set:'c8_plan',say:['Court ka purana plan. Canteen ke peechhe ek chhota gate bana hai. Gawde: “Woh? Barson se band hai, madam.”','An old plan of the court. There’s a small gate behind the canteen. Gawde: “That? It’s been locked for years, madam.”']})],
  actions:[A(['Naksha mez par bichhao','Spread the map on the table'],'jaal',{if:'c8_map'})]}),

S('jaal',{time:'15:30', place:['Court · Record room','Court · Record room'], title:['Kaun kahaan khada hoga?','Who stands where?'], mood:'tense',
  text:[
    ['Kadam|15:30. Do jhooth, do darwaaze. Sach sirf hum paanch jaante hain: dabba hilega nahi.','Kadam|15:30. Two lies, two doors. Only the five of us know the truth: the box won’t move.'],
    ['Tambe|Saheb, parson raat Datta ne mera chehra dekha tha.','Tambe|Saheb, Datta saw my face the other night.'],
    ['Gawde|Saadi mein mujhe koi police nahi samjhega.','Gawde|In a sari nobody’ll take me for police.']],
  goal:['Kise kaunsa jhooth? Phir teeno constable ko khada karo.','Who hears which lie? Then place the three constables.'],
  play:{type:'c08_jaal', tall:true, secrets:1,
    ask1:['Lifaafe se dhaaga kheencho, darwaaze tak.','Pull a thread from an envelope to a door.'],
    test:{
      gate:['Socho Datta <b>main gate</b> par aaya. Khabar kisne di?','Say Datta turns up at the <b>main gate</b>. Who tipped him off?'],
      parking:['Socho Datta <b>parking</b> par aaya. Khabar kisne di?','Say Datta turns up at the <b>parking</b>. Who tipped him off?'],
      no:['Kadam|15:40. Dhaaga dekhiye. Us darwaaze ka naam kisne suna tha?','Kadam|15:40. Look at the thread. Who was told that door?'],
      yes:[['Kadam|15:40. Aur kahin aur se aaya toh?','Kadam|15:40. And if he comes some other way?'],['Mysa|Kahin aur se raasta hi nahi hai.','Mysa|There is no other way.']],
      yesPlan:[['Kadam|15:40. Aur kahin aur se aaya toh?','Kadam|15:40. And if he comes some other way?'],['Mysa|Bas woh purana gate hai. Gawde ne dekha hai, band hai.','Mysa|There’s only that old gate. Gawde checked. It’s locked.']]},
    darkLabel:['Naksha ka andhera hissa','The dark part of the map'],
    dark:[
      ['Gawde|Us taraf aankh ki zaroorat nahi, madam. Wahaan bas deewaar hai.','Gawde|You don’t need eyes on that side, madam. It’s just a wall.'],
      ['Gawde|Wahi purana gate, madam. Aaj subah bhi dekha. Taala laga hai.','Gawde|That’s the old gate, madam. I checked it this morning. It’s locked.']],
    lies:[
      {id:'gate',t:['“Register main gate se niklega.”','“The register leaves by the main gate.”'],s:['“Register main gate se.”','“Register, main gate.”']},
      {id:'parking',t:['“Register parking se niklega.”','“The register leaves by the parking.”'],s:['“Register parking se.”','“Register, parking.”']}],
    circles:[
      {id:'team',t:['Kadam ki baaki team','The rest of Kadam’s team'],got:['Chhe logon ko bata diya.','Six people have been told.']},
      {id:'office',t:['Mera office','My office'],got:['Office ko ye tab pata chalega jab tum Abhishek ko likhogi.','Your office will find out when you type it to Abhishek.']}],
    places:[
      {id:'bench',x:44,y:49,t:['Bench · dabba','Bench · the box']},
      {id:'terrace',x:60,y:17,t:['Terrace','Terrace']},
      {id:'gate',x:12,y:49,t:['Main gate','Main gate']},
      {id:'parking',x:87,y:31,t:['Parking','Parking']}],
    people:[
      {id:'gawde',t:['Gawde','Gawde'],note:['saadi mein','in a sari']},
      {id:'tambe',t:['Tambe','Tambe'],note:['Datta pehchaanta hai','Datta knows his face']},
      {id:'shinde',t:['Shinde','Shinde'],note:['vardi mein','in uniform']}],
    right:{gawde:'bench',tambe:'terrace',shinde:'team-door'},
    no:{
      'gawde/terrace':['Gawde|Saadi mein terrace ki seedhi, madam? Rehne dijiye.','Gawde|The terrace stairs in a sari, madam? Please, no.'],
      'gawde/door':['Gawde|Saadi mein gate par khadi hui toh log mujhse raasta poochhenge.','Gawde|If I stand at a gate in a sari, people will ask me for directions.'],
      'tambe/bench':['Tambe|Saheb, mujhe dekhte hi woh ulte pair bhaagega.','Tambe|Saheb, one look at me and he’ll turn round and run.'],
      'tambe/door':['Tambe|Darwaaze par sabse pehle mera hi chehra dikhega, saheb.','Tambe|At a door, my face is the first thing he’ll see, saheb.'],
      'shinde/bench':['Shinde|Main vardi mein baitha toh ye bench nahi, thana lagega.','Shinde|If I sit there in uniform it won’t look like a bench. It’ll look like a police station.'],
      'shinde/terrace':['Shinde|Terrace se neeche aate aate main budhha ho jaaunga.','Shinde|By the time I get down from the terrace I’ll be an old man.'],
      'any/abhishek':['Yahaan Abhishek khada hoga. Teen hi constable hain, chauthi jagah ke liye koi nahi bacha.','Abhishek will be here. There are only three constables. Nobody’s left for the fourth spot.']},
    alone:['Abhishek yahaan akela hoga.','Abhishek will be alone here.'],
    lever:['Jaal lagao','Set the trap'],
    parkingFlag:'c8_parking'},
  hints:[['Datta kiska chehra pehchaanta hai? Use upar bhejo, jahaan se woh dekhe par dikhe nahi.','Whose face does Datta know? Send him up where he can see without being seen.'],['Dabbe ke paas wahi baithe jo police na lage. Vardi waala darwaaze par theek hai.','The one next to the box shouldn’t look like police. The one in uniform is fine at a door.']],
  win:A(['Apna andaaza likho','Write down your guess'],'shart',{learn:['Datta jis darwaaze par aayega, leak wahin se hai. Dabba bench se hilega nahi, ye sirf paanch log jaante hain.','Whichever door Datta comes to, that’s the leak. Only five people know the box won’t leave the bench.']})}),

S('shart',{time:'15:50', place:['Court · Record room','Court · Record room'], art:{art:'phoneVikrant',x:70,y:40,zoom:1.9,tint:'dawn'}, title:['Lifaafa','The envelope'], mood:'still',
  text:[
    ['Kadam|15:50. Apna andaaza likh kar band kijiye. Shaam ko kholenge.','Kadam|15:50. Write your guess and seal it. We open it this evening.'],
    ['Mysa|Aur galat nikla toh?','Mysa|And if I’m wrong?'],
    ['Kadam|Toh chai aapki taraf se.','Kadam|Then the tea’s on you.']],
  play:{type:'bet', key:'c8_leak', who:['shinde','tambe','gawde','c8team','c8office'], ask:['Datta ko khabar kaun deta hai?','Who is tipping Datta off?'], seal:['Kadam ne lifaafa jeb mein rakh liya.','Kadam puts the envelope in his pocket.']},
  win:A(['Dabba bench par rakho','Put the box on the bench'],'p3')}),

// ------------------------------------------------------------------ 3
S('p3',{part:3, at:2, time:'17:05', art:{art:'c08_f_bench',x:32,y:50,zoom:1.04,fx:'tv'}, mood:'tense', jump:['Kaun aaya?','Who came?'], title:['Jaal bichh gaya','The trap is set'],
  ask:['Datta kaunsa jhooth maanega?','Which lie will Datta believe?'],
  text:[
    ['Dabba corridor ki bench par hai. Gawde uske paas baithi hai.','The box is on the corridor bench. Gawde is sitting next to it.'],
    ['Kadam ki baaki team apna jhooth sun chuki hai. Ab office ki baari hai.','The rest of Kadam’s team has heard its lie. Now it’s your office’s turn.'],
    ['Office ko jhooth tabhi milega jab tum use Abhishek ko likhogi, usi khuli screen par.','Your office only gets its lie if you type it to Abhishek, on that open screen.']],
  actions:[A(['Purana phone uthao','Pick up the old phone'],'jhooth')]}),

S('jhooth',{time:'17:20', place:['Purana phone · office mein khula','Old phone · open at the office'], art:{art:'mysa',x:80,y:60,zoom:1.05}, title:['“Sirf tumse poochh raha hoon.”','“I’m only asking you.”'], mood:'tense',
  text:[
    ['Ira|Ma’am. Mat ne paanch baar seeti maari.','Ira|Ma’am. The mat squeaked five times.'],
    ['Office mein sab screen ke saamne hain. Aur Abhishek apne darwaaze par sach mein akela hai.','The whole office is at the screen. And Abhishek really is alone at his door.']],
  play:{type:'chat', with:'abhishek', head:['Abhishek · 5 log padh rahe hain','Abhishek · 5 people reading'], lines:[
    ['Abhishek|Main apni jagah pahunch gaya.','Abhishek|I’m in position.'],
    ['Abhishek|Tumne kaha tha khatra nahi hai.','Abhishek|You said it wasn’t dangerous.'],
    ['Abhishek|Phir yahaan aur koi kyun nahi dikh raha?','Abhishek|So why can’t I see anyone else here?'],
    ['Abhishek|Sirf tumse poochh raha hoon. Mere saath police hai na?','Abhishek|I’m only asking you. There’s police here with me, right?']]},
  variants:[{if:'c8_ishaara', play:{type:'chat', with:'abhishek', head:['Abhishek · 5 log padh rahe hain','Abhishek · 5 people reading'], lines:[
    ['Abhishek|Main apni jagah pahunch gaya.','Abhishek|I’m in position.'],
    ['Abhishek|Kadam ne mana kiya hai, pata hai. Phir bhi ek baat bata do.','Abhishek|I know, Kadam said not to tell me. Just tell me one thing.'],
    ['Abhishek|Yahaan aur koi nahi dikh raha.','Abhishek|I can’t see anyone else here.'],
    ['Abhishek|Sirf tumse poochh raha hoon. Mere saath police hai na?','Abhishek|I’m only asking you. There’s police here with me, right?']]}}],
  goal:['Office padh raha hai. Abhishek ko kya likhogi?','Your office is reading. What do you type to Abhishek?'],
  timer:{sec:30, say:['Abhishek jawaab ka intezaar kar raha hai','Abhishek is waiting for an answer'], goto:'camera'},
  actions:[
    A(['“Haan. Do constable hain. Register yahin se niklega.”','“Yes. Two constables. The register leaves by your door.”'],'camera',{set:'c8_jhooth',bond:{abhishek:-1}}),
    A(['Kuch mat likho. Use neela tick dikhne do.','Type nothing. Let him see the blue ticks.'],'camera')]}),

S('camera',{time:'17:29', threat:null, place:['Court · Record room','Court · Record room'], title:['Chaar camera, ek aadmi','Four cameras, one man'], mood:'tense',
  text:[['Kadam|17:29. Sab apni jagah. Koi hilega nahi.','Kadam|17:29. Everyone in place. Nobody moves.']],
  goal:['Chaaron camera par nazar rakho. Jo gadbad dikhe, us par tap karo.','Watch all four cameras. When something’s wrong, tap it.'],
  play:{type:'c08_camera', tall:true, secrets:1, start:'17:29:34', secs:64, wallWord:['Chaaron camera','All four cameras'],
    feeds:[
      {id:'gate',cam:'CAM 1',t:['Main gate','Main gate']},
      {id:'bench',cam:'CAM 2',t:['Corridor','Corridor'],box:{x:47,y:65,r:11}},
      {id:'parking',cam:'CAM 3',t:['Parking','Parking']},
      {id:'terrace',cam:'CAM 4',t:['Terrace','Terrace']}],
    poke:{
      shinde:['Shinde|Main bhi camera ko dekh raha hoon, madam.','Shinde|I’m looking at the camera too, madam.'],
      tambe:['Tambe|Kabootar mujhe ghoor rahe hain, saheb.','Tambe|The pigeons are staring at me, saheb.'],
      gawde:['Gawde|Dabba yahin hai, madam. Main bhi.','Gawde|The box is right here, madam. So am I.'],
      lied:['Abhishek baar baar peechhe dekhta hai. Do constable dhoondh raha hai.','Abhishek keeps looking behind him. He’s looking for two constables.'],
      silent:['Abhishek phone dekh raha hai. Tumhara jawaab ab bhi nahi aaya.','Abhishek is staring at his phone. There’s still no answer from you.']},
    events:[
      {at:5,feed:'gate',what:'man_scarf',until:15,tap:['Kadam|17:29. Canteen ka waiter. Dhakkan khol kar dekha. Samose.','Kadam|17:29. Canteen waiter. We looked under the lid. Samosas.']},
      {at:12,feed:'phone',line:['Tambe|Terrace par bas kabootar hain, saheb.','Tambe|Only pigeons on the terrace, saheb.']},
      {at:18,feed:'parking',what:'van',until:34,tap:['Shinde|Decorator ki van hai. Kursiyaan utaar raha hai.','Shinde|It’s a decorator’s van. He’s unloading chairs.'],
        tapAlone:['Kadam|17:30. Decorator ki van. Kursiyaan utar rahi hain.','Kadam|17:30. A decorator’s van. Unloading chairs.'],secret:true},
      {at:26,feed:'phone',line:['Kadam|17:30. Time ho gaya. Koi nahi.','Kadam|17:30. It’s time. Nobody.']},
      {at:30,feed:'bench',what:'gawde_phone',line:['Gawde|Sai ka phone hai, saheb. Ek minute.','Gawde|It’s Sai calling, saheb. One minute.'],tap:['Kadam|Jaane dijiye. Meri beti hai.','Kadam|Let her take it. It’s my daughter.']},
      {at:36,feed:'terrace',what:'pigeons_up',tap:['Tambe|Kabootar ude, saheb. Canteen ki taraf se. Pata nahi kyun.','Tambe|The pigeons went up, saheb. From the canteen side. Don’t know why.']},
      {at:39,feed:'bench',what:'flicker'},
      {at:40.4,feed:'phone',line:['Kadam|17:30. Camera 2 band. Koi hilega nahi.','Kadam|17:30. Camera 2’s down. Nobody moves.']},
      {at:45,feed:'bench',what:'box_gone',right:true},
      {at:55,feed:'phone',line:['Shinde|Idhar koi nahi aaya. Dabba theek hai na, madam?','Shinde|Nobody came this way. The box is all right, isn’t it, madam?']}],
    calm:['Yahaan sab theek hai.','All quiet here.'], early:['Kadam|Dabba apni jagah par hai.','Kadam|The box is right where it should be.'],
    caught:['DABBA GAYAB','BOX GONE'], fastFlag:'c8_tez', fastBefore:54},
  hints:[['Asli cheez ko mat bhoolo. Jaal kis cheez par laga hai?','Don’t lose sight of what matters. What is the trap built around?'],['Bench waala camera bada karo.','Open up the camera on the bench.']],
  win:A(['Corridor ki taraf bhaago','Run for the corridor'],'farq',{learn:['Dabba gayab hai. Par Datta main gate, parking aur terrace, kisi camera par nahi aaya.','The box is gone. But Datta never showed up at the main gate, the parking or the terrace.']})}),

S('farq',{time:'17:34', place:['Court · Lift ke paas','Court · By the lift'], title:['Phir woh andar kaise aaya?','Then how did he get in?'], mood:'tense', sfx:'sting',
  text:[
    ['Kadam|17:34. Camera chhe second band tha. Teen raaste, teeno par hamaare log.','Kadam|17:34. The camera was down six seconds. Three ways in, our people on all three.'],
    ['Lift ke paas deewaar par court ka purana plan laga hai.','There’s an old plan of the court on the wall by the lift.']],
  variants:[{if:'c8_plan', text:[
    ['Kadam|17:34. Camera chhe second band tha. Teen raaste, teeno par hamaare log.','Kadam|17:34. The camera was down six seconds. Three ways in, our people on all three.'],
    ['Mysa|Purane plan mein ek aur gate tha. Gawde ne kaha tha, barson se band hai.','Mysa|There was one more gate on that old plan. Gawde said it’s been locked for years.']]},
    {if:'c8_tez', timer:{sec:85, say:['Tumne jaldi dekh liya. Datta andar hi hai','You spotted it fast. Datta’s still inside'], goto:'kundi', set:'c8_der', note:'plan'}}],
  goal:['Purane plan mein aisa kya hai jisse koi andar aa sake?','What does the old plan show that could let someone in?'],
  timer:{sec:60, say:['Datta dabba le kar nikal raha hai','Datta is getting away with the box'], goto:'kundi', set:'c8_der', note:'plan'},
  play:{type:'spot', need:1, a:{art:'c08_naksha',label:['Gawde ka naksha','Gawde’s map']}, b:{art:'c08_plan',label:['Purana plan','The old plan']}, spots:[
    {x:70,y:89,r:8,ok:true},
    {x:22,y:83,r:7,why:['Purana kuan. Kab ka bhar diya gaya hai.','An old well. It was filled in long ago.']},
    {x:88,y:68,r:7,why:['Peepal ka ped. Kat chuka hai.','A peepal tree. They cut it down.']},
    {x:34,y:26,r:7,why:['Ye seedhi record room ke andar hi khatam ho jaati hai.','Those stairs start and end inside the record room.']}],
    miss:['Ye dono mein ek jaisa hai.','That’s the same in both.']},
  hints:[['Ped aur kuan se koi andar nahi aata. Baahar ki deewaar dekho.','Nobody gets in through a tree or a well. Look along the outer wall.'],['Canteen ke peechhe waali deewaar mein kuch khula hua hai.','There’s an opening in the wall behind the canteen.']],
  win:A(['Wahaan bhaago','Run there'],'kundi',{note:'plan',learn:['Canteen ke peechhe ek chhota gate hai. Gawde ke nakshe mein woh nahi hai.','There’s a small gate behind the canteen. It isn’t on Gawde’s map.']})}),

S('kundi',{time:'17:38', place:['Canteen ke peechhe','Behind the canteen'], art:{draw:'c08_jhoola'}, title:['Chhota gate','The small gate'], mood:'tense', sfx:'whoosh', shake:true,
  text:[['Khula taala latak raha hai. Datta dabba seene se laga kar nikal raha hai.','The padlock hangs open. Datta is on his way out, the box held to his chest.']],
  variants:[{if:'c8_der', text:[['Datta ka ek pair baahar ja chuka hai. Dabba uske seene se laga hai.','Datta already has one foot outside. The box is held to his chest.']]}],
  goal:['Gate jhool raha hai. Sahi pal par kundi pakdo.','The gate is swinging. Grab the latch at the right moment.'],
  play:{type:'beat', zone:[.42,.58], speed:1.15, label:['Kundi','Latch'], button:['Pakdo','Grab it'], miss:['Loha haath se phisla. Gate phir jhoola.','The iron slips out of your hand. The gate swings again.']},
  hints:[['Nishaan jab beech mein ho, tab dabaao.','Press when the marker is in the middle.'],['Jaldi mat karo. Gate wapas aata hai.','Don’t rush. The gate always swings back.']],
  win:A(['Gate ke paas jao','Go up to the gate'],'aamne',{note:'taala',learn:['Taala toota nahi hai. Kisi ne andar se chaabi laga kar khola hai.','The lock isn’t broken. Someone opened it from the inside, with a key.']})}),

S('aamne',{time:'17:39', place:['Chhota gate','The small gate'], art:{art:'c08_aamne',x:50,y:30,zoom:1.04}, title:['Gate ke us paar','Through the bars'], mood:'tense',
  text:[
    ['Datta|Haath hata lo, madam. Purana loha hai. Kat jaayega.','Datta|Take your hand away, madam. It’s old iron. It’ll cut you.'],
    ['Mysa|Dabba neeche rakhiye.','Mysa|Put the box down.'],
    ['Datta|Neeche nahi. Isko main zameen par nahi rakhunga.','Datta|Not on the ground. I’m not putting this on the ground.'],
    ['Uski jeb mein phone baja. Usne dekha bhi nahi.','A phone buzzes in his pocket. He doesn’t even look.']],
  goal:['Kadam ke aane tak gate pakde rakho.','Hold the gate until Kadam gets here.'],
  play:{type:'hold', sec:7, label:['Pakde rakho','Hold on'], slip:['Loha hatheli mein chubha. Gate thoda khul gaya.','The iron bites into your palm. The gate opens a little.']},
  win:A(['Dabbe ki taraf dekho','Look at the box'],'khula',{quiet:true,head:['Koi nahi aaya','Nobody comes'],learn:['Tumne akele roka. Abhishek ab bhi apne darwaaze par khada hai. Use tumhara jawaab nahi mila.','You held him alone. Abhishek is still at his door. He never got an answer from you.']}),
  variants:[{if:'c8_jhooth', goal:['Madad aane tak gate pakde rakho.','Hold the gate until help comes.'], win:A(['Peechhe dekho','Look behind you'],'akela',{learn:['Peechhe se kisi ke daudne ki awaaz aa rahi hai. Ek hi aadmi ki.','Someone’s running up behind you. Just one pair of feet.']})}]}),

S('akela',{time:'17:40', place:['Chhota gate','The small gate'], art:{art:'abhicall',x:53,y:20,zoom:1.05,tint:'dawn'}, title:['Abhishek pahunch gaya','Abhishek gets there'], mood:'tense', sfx:'step',
  text:[
    ['Abhishek|Pakde rakho! Do constable mere peechhe hi hain!','Abhishek|Hold on! There are two constables right behind me!'],
    ['Uske peechhe koi nahi hai.','There’s nobody behind him.'],
    ['Datta|Tumse jhooth bola hai, beta. Mujhe pata hai kaisa lagta hai.','Datta|You’ve been lied to, son. I know how that feels.']],
  goal:['Gate bhaari hai. Abhishek ko kya bologi?','The gate’s heavy. What do you tell Abhishek?'],
  actions:[
    A(['“Mere saath pakdo!”','“Grab it with me!”'],'khula',{set:'c8_chot'}),
    A(['“Peechhe raho. Main sambhaal lungi.”','“Stay back. I’ve got it.”'],'khula')]}),

S('khula',{time:'17:42', place:['Chhota gate','The small gate'], art:{art:'c08_dabba',x:50,y:55,zoom:1.7,tint:'cold'}, title:['Datta dabba kholta hai','Datta opens the box'], mood:'still',
  text:[
    ['Kadam|17:42. Thamba.','Kadam|17:42. Thamba.'],
    ['Datta ne dhakkan uthaaya. Andar kuch nahi hai.','Datta lifts the lid. There’s nothing inside.'],
    ['Datta|Khaali. Chaudah saal se yahi jawaab milta hai.','Datta|Blank. Fourteen years, and it’s always the same answer.']],
  variants:[{if:'c8_asli', title:['Bistar 4 ke saamne','Next to bed 4'], art:{paper:{style:'register', hand:true, head:['Bistar · Maa · Naam','Bed · Mother · Name'], lines:[
      ['3 · Farida · Imran','3 · Farida · Imran'],
      ['4 · Sunanda · G','4 · Sunanda · G'],
      ['5 · Meena · Rohan','5 · Meena · Rohan']], mark:[1]}},
    text:[
      ['Kadam|17:42. Thamba.','Kadam|17:42. Thamba.'],
      ['Datta ke haath mein register khula hai. Usne pencil se ek hi akshar likha hai.','The register is open in Datta’s hands. He has written just one letter, in pencil.'],
      ['Datta|Poora likhne ka time nahi mila.','Datta|I didn’t have time to write the rest.']]}],
  actions:[A(['“Aapko kaunsa darwaaza bataaya tha?”','“Which door did they tell you?”'],'sach')]}),

S('sach',{time:'17:43', place:['Chhota gate','The small gate'], title:['Do jhooth aur ek sach','Two lies and one truth'], mood:'still', sfx:'sting',
  text:[
    ['Datta|Darwaaza? Mujhe bola, dabba bench par hi rahega.','Datta|Door? I was told the box would stay on the bench.'],
    ['Mysa|Ye toh sach tha. Kisne bataaya?','Mysa|But that was the truth. Who told you?']],
  goal:['Jisne sirf jhooth suna, ya kuch nahi suna, use board se hataao.','Take everyone off the board who only heard a lie, or heard nothing.'],
  play:{type:'c08_ghata', tall:true, ask:['Kaun nahi bata sakta tha? Use hataao.','Who couldn’t have told him? Take them off.'], left:['Ab bache teen.','That leaves three.'],
    gate:['“Register main gate se.”','“Register, main gate.”'], parking:['“Register parking se.”','“Register, parking.”'], nothing:['Kuch nahi likha.','You typed nothing.'],
    team:['Kadam ki baaki team','The rest of Kadam’s team'], office:['Mera office','My office'],
    say:{
      team:['Baaki team ne sirf ek darwaaze ka naam suna tha. Bench ka nahi.','The rest of the team only heard a door. Nobody told them about the bench.'],
      office:['Office ne wahi padha jo tumne likha. Bench ka naam usmein nahi tha.','Your office read what you typed. There was nothing in it about the bench.'],
      silent:['Tumne kuch likha hi nahi. Office ko kuch nahi pata tha.','You typed nothing. Your office knew nothing.'],
      abhishek:['Abhishek ko tumne bas khade rehne ko bola tha. Aur kuch nahi.','All you told Abhishek was where to stand. Nothing else.']},
    no:{
      shinde:['Kadam|17:43. Shinde record room mein tha. Usne sach suna tha.','Kadam|17:43. Shinde was in the record room. He heard the truth.'],
      tambe:['Kadam|17:43. Tambe hamaare saath khada tha. Usse kuch nahi chhupaya.','Kadam|17:43. Tambe was standing with us. We hid nothing from him.'],
      gawde:['Kadam|17:43. Gawde ko toh bench par humne hi bithaya tha.','Kadam|17:43. We’re the ones who put Gawde on that bench.']}},
  hints:[['Laal dhaage yaad karo. Ek team ka tha, ek office ka.','Think of the red threads. One was the team’s, one was your office’s.'],['Dabba hilega nahi, ye baat record room mein hui thi. Wahaan kaun khada tha?','“The box won’t move” was said in the record room. Who was standing there?']],
  win:A(['Teeno ki taraf dekho','Look at the three of them'],'p4',{learn:['Dabba bench par rahega, ye sirf teen constable jaante the. Shinde. Tambe. Gawde.','Only three constables knew the box would stay on that bench. Shinde. Tambe. Gawde.']})}),

// ------------------------------------------------------------------ 4
S('p4',{part:4, at:3, time:'17:45', art:{art:'c08_saaye',x:3,y:0,zoom:1}, mood:'still', jump:['Do phone call','Two phone calls'], title:['Teen foot door','Three feet away'],
  ask:['Datta ko sach kisne bataaya?','Who told Datta the truth?'],
  text:[
    ['Chhote gate ka taala andar se khula tha. Chaabi se.','The small gate was unlocked from inside. With a key.'],
    ['Shinde, Tambe aur Gawde saamne khade hain. Kadam teeno se nazar nahi mila rahe.','Shinde, Tambe and Gawde are standing right here. Kadam won’t look any of them in the eye.'],
    ['Datta naam nahi lega. Par uska phone uski jeb mein hai.','Datta won’t give a name. But his phone is in his pocket.']],
  actions:[A(['Datta ka phone dekho','Look at Datta’s phone'],'phone')]}),

S('phone',{time:'17:46', place:['Chhota gate','The small gate'], title:['Datta apna phone de deta hai','Datta hands over his phone'], mood:'still', sfx:'click',
  text:[
    ['Datta|Naam main nahi lunga. Phone dekh lo.','Datta|I won’t say the name. Look at the phone.'],
    ['Kadam|17:46. Subah bhi kisi ne khabar di thi.','Kadam|17:46. Somebody warned him this morning too.']],
  goal:['Jis number ne dono baar khabar di, uski dono line par tap karo.','One number warned him both times. Tap both of its lines.'],
  play:phonePlay(['“Office se kuch nahi. Vakeel chup hai.”','“Nothing from the office. Lawyer’s quiet.”'],
    ['Ye tumhare office se kisi ne bheja hai. Par number chhupa hua hai, ••84 nahi.','Someone in your office sent that. But the number’s hidden. It isn’t ••84.']),
  variants:[
    {if:'c8_jhooth', play:phonePlay(['“Register main gate se. Office se pakka.”','“Register, main gate. Office confirms.”'],ownLie), win:twoLeaks('“Main gate” sirf tumhare office ne padha tha.','And only your office had read “main gate”.')},
    {if:['c8_jhooth','c8_parking'], play:phonePlay(['“Register parking se. Office se pakka.”','“Register, parking. Office confirms.”'],ownLie), win:twoLeaks('“Parking” sirf tumhare office ne padha tha.','And only your office had read “parking”.')}],
  hints:[['Subah Datta 09:41 se pehle bhaaga tha. Tab kiska phone aaya?','Datta ran before 09:41 this morning. Who had just called?'],['Har line ke aakhri do number dekho. Ek number do baar hai.','Look at the last two digits on each line. One number is there twice.']],
  win:twoLeaks('Aur 17:39 par tumhare office se bhi kisi ne likha.','And at 17:39 somebody in your office wrote to him too.')}),

S('ghanti',{time:'17:47', place:['Chhota gate','The small gate'], art:{art:'c08_vardi',x:10,y:15,zoom:1.12}, title:['••84','••84'], mood:'still',
  text:[
    ['Shinde, Tambe aur Gawde saamne khade hain. Teen foot door.','Shinde, Tambe and Gawde are standing in front of you. Three feet away.'],
    ['Kadam|17:47. Isi phone se lagaaiye.','Kadam|17:47. Call it from this phone.']],
  goal:['Call ka button dabaaye rakho. Aur suno.','Hold down the call button. And listen.'],
  play:{type:'hold', sec:6, label:['Call','Call'], slip:['Call kat gayi. Paas mein kuch chup ho gaya.','The call cuts off. Something close by goes quiet.']},
  win:A(['Awaaz ki taraf mudo','Turn towards the sound'],'purse',{head:['Ghun. Ghun.','Bzz. Bzz.'],learn:['Phone yahin baj raha hai. In teeno mein se ek ke paas.','It’s ringing right here. One of these three has it.']})}),

S('purse',{time:'17:48', place:['Chhota gate','The small gate'], art:'c08_purse', title:['“Saheb.”','“Saheb.”'], mood:'still', sfx:'buzz',
  text:[
    ['Gawde ne purse seene se laga liya. Andar phone ab bhi kaanp raha hai.','Gawde holds the purse to her chest. Inside it the phone is still shaking.'],
    ['Gawde|Saheb.','Gawde|Saheb.'],
    ['Kadam kuch nahi bolte. Woh tumhari taraf dekh rahe hain.','Kadam doesn’t say a word. He’s looking at you.']],
  reveal:{key:'c8_leak', right:'gawde', yes:['Tumne yahi naam likha tha. Kadam ne lifaafa mod kar wapas rakh liya.','That’s the name you wrote. Kadam folds the envelope and puts it back.'], no:['Tumne kisi aur ka naam likha tha. Chai tumhari taraf se thi. Kadam ne maangi nahi.','You wrote a different name. The tea was on you. Kadam doesn’t ask for it.']},
  goal:['Gawde se sawaal kaun poochhega?','Who’s going to ask her?'],
  spots:[H(45,60,['Phone ki screen','The phone screen'],null,{once:true,say:['Screen par naam chamak raha hai: “Ganesh ke papa”.','There’s a name lit up on the screen: “Ganesh’s papa”.']})],
  actions:[
    A(['Main poochhungi. Kadam se nahi hoga.','I’ll ask. Kadam can’t do this.'],'gawde',{set:'c8_poochha',bond:{kadam:1}}),
    A(['Kadam ko khud poochhne do.','Let Kadam ask her himself.'],'gawde')]}),

S('gawde',{time:'17:49', place:['Chhota gate','The small gate'], title:['“Haan, phone maine kiya.”','“Yes, I called him.”'], mood:'still',
  text:[['Kadam|17:49. Boliye, Sunita.','Kadam|17:49. Tell me, Sunita.']],
  variants:[{if:'c8_poochha', text:[['Mysa|Gawde. ••84 aapka number hai.','Mysa|Gawde. ••84 is your number.']]},
    {if:'c8_plan', play:gawdeSeen, hints:[['Teen baaton mein se do sach hain. Gate par tumne khud kya dekha tha?','Two of these are true. What did you see for yourself at the gate?'],['Gawde kehti hai taala laga tha. Datta ke aane par taala latak raha tha.','Gawde says it was locked. When Datta came, the padlock was hanging open.']]}],
  goal:['Gawde ek baat chhupa rahi hai. Zor do, phir saboot dikhao.','Gawde is hiding one thing. Press her, then show the proof.'],
  play:{type:'confront', who:'gawde', stamp:['CHAAR RAASTE','FOUR WAYS IN'], lines:[
    {t:['Haan, phone maine kiya tha. Subah bhi, 17:15 par bhi.','Yes, I called him. This morning, and at 17:15 too.'],press:['Gawde|Subah bola, nikal jao. Shaam ko bola, mat aana. Jaal hai.','Gawde|This morning I said, get out. This evening I said, don’t come. It’s a trap.']},
    {t:['Maine toh use aane se mana kiya tha.','I told him not to come.'],press:['Gawde|Atharah second ki call thi, madam. Aadhi mein toh woh chup tha.','Gawde|It was an eighteen-second call, madam. He was silent for half of it.']},
    {t:['Andar kaise aaya, mujhe nahi pata. Raaste toh teen hi hain.','I don’t know how he got in. There are only three ways.'],press:['Gawde|Maine khud chal kar dekha tha, madam. Teen hi hain.','Gawde|I walked it myself, madam. There are just the three.']}],
    lie:2, cards:['naksha','plan','log','arzi'], proof:'plan',
    wrong:{
      naksha:['Gawde|Wahi toh, madam. Aap khud gin lijiye. Teen.','Gawde|That’s what I’m saying, madam. Count them yourself. Three.'],
      log:['Gawde|Phone toh maine maan liya na, madam.','Gawde|I’ve owned up to the calls, madam.'],
      arzi:['Gawde|Ye maine padha hai, madam. Isi liye toh phone kiya.','Gawde|I’ve read that, madam. That’s why I called him.']},
    miss:['Gawde ne sir hilaaya. Aankh nahi milaayi.','Gawde shakes her head. She won’t look at you.'],
    win:[
      ['Gawde|Woh gate maine jaan kar chhoda. Socha, woh aa bhi gaya toh nikal toh paayega.','Gawde|I left that gate out on purpose. I thought, if he does come, at least he can get away.'],
      ['Gawde|Maine bola, mat aao. Usne bas itna poochha: “Kidhar se aaoon?”','Gawde|I said, don’t come. All he asked was, “Which way should I come?”'],
      ['Gawde|Andar uske bachche ka naam tha, saheb. Mujhse mana nahi hua.','Gawde|His child’s name was in there, saheb. I couldn’t say no.']]},
  hints:[['Teen baaton mein se do sach hain. Kaunsi baat tum apni aankh se galat dekh chuki ho?','Two of these are true. Which one have you already seen is wrong?'],['Gawde kehti hai raaste teen hain. Lift ke paas tumne chauth dekha tha.','Gawde says there are three ways in. By the lift, you saw a fourth.']],
  win:A(['Gate ki chaabi maango','Ask for the key to the gate'],'chaabi',{learn:['Gawde ne Datta ko chhota gate bataaya. Taala bhi usi ne khola.','Gawde told Datta about the small gate. She unlocked it too.']})}),

S('chaabi',{time:'17:51', place:['Chhota gate','The small gate'], art:'c08_chaabi', title:['Do chaabiyaan','Two keys'], mood:'still',
  text:[
    ['Gawde ne gate ki chaabi de di. Doosri par uska haath ruk gaya.','Gawde hands over the key to the gate. At the second one, her hand stops.'],
    ['Kadam|Ghar waali bhi, Sunita.','Kadam|The house key too, Sunita.'],
    ['Gawde|Bench se main Sai ke phone par hi uthi thi, saheb. Sach mein.','Gawde|It really was Sai calling when I left the bench, saheb.'],
    ['Kadam|Pata hai.','Kadam|I know.']],
  spots:[H(67,76,['Gulaabi sitaara','The pink star'],null,{secret:true,once:true,say:['Ghar ki chaabi par gulaabi sitaara. Sai ne khud lagaaya tha, taaki Maushi ki chaabi na khoye.','A pink star on the house key. Sai put it there herself, so Maushi’s key would never get lost.']})],
  actions:[A(['Kadam ka phone dekho','Look at Kadam’s phone'],'sai')]}),

S('sai',{time:'17:52', place:['Kadam ka phone','Kadam’s phone'], art:{art:'phoneVikrant',x:52,y:40,zoom:1.05,tint:'cold'}, title:['SAI','SAI'], mood:'quiet',
  text:[['Kadam ne phone tumhe pakda diya. “Aap dekhiye.”','Kadam puts the phone in your hand. “You take it.”']],
  play:{type:'chat', with:'sai', lines:[
    ['Sai|BABA MAUSHI KO PHONE DO','Sai|BABA GIVE MAUSHI THE PHONE'],
    ['Sai|MERI SCHOOL KI CHAABI NAHI MIL RAHI','Sai|I CAN’T FIND MY SCHOOL KEY'],
    ['Sai|SAARE DRAWER KHOLE. EK MOZA MILA. GULAABI.','Sai|OPENED ALL THE DRAWERS. FOUND ONE SOCK. PINK.'],
    ['Sai|MAUSHI KO PATA HOGA. USKO SAB PATA HOTA HAI','Sai|MAUSHI WILL KNOW. SHE KNOWS EVERYTHING']]},
  actions:[A(['Gawde se poochho','Ask Gawde'],'neela')]}),

S('neela',{time:'17:53', place:['Kadam ka phone','Kadam’s phone'], art:{screen:{head:['Sai','Sai'],sub:['likh rahi hai…','typing…'],lines:[['Sai|MIL GAYI!!','Sai|FOUND IT!!'],['Sai|MAUSHI AAJ KAB AAYENGI??','Sai|WHAT TIME IS MAUSHI COMING??']]}}, title:['Neela lifaafa','The blue envelope'], mood:'quiet',
  text:[
    ['Gawde|Sabse neeche waale drawer mein. Neele lifaafe mein. Kho deti hai, toh maine rakh di thi.','Gawde|Bottom drawer, in the blue envelope. She keeps losing it, so I put it away.'],
    ['Do policewaali Gawde ko gaadi ki taraf le gayin.','Two policewomen walk Gawde to a van.'],
    ['Kadam|Jawaab aap likh dijiye.','Kadam|You write the answer.']],
  goal:['Sai poochh rahi hai Maushi kab aayengi. Kya likhogi?','Sai wants to know when Maushi is coming. What do you write?'],
  actions:[
    A(['“Maushi aaj nahi aayengi.”','“Maushi isn’t coming tonight.”'],'p5'),
    A(['“Thodi der hogi. Tum so jaana.”','“She’ll be a bit late. You go to sleep.”'],'p5',{set:'c8_sai'})]}),

// ------------------------------------------------------------------ 5
S('p5',{part:5, at:4, time:'19:15', art:{art:'c08_datta',x:50,y:0,zoom:1.05}, mood:'tense', jump:['Datta bolega','Datta talks'], title:['Datta sab maan raha hai','Datta admits everything'],
  ask:['Datta kya chhupa raha hai?','What is Datta hiding?'],
  text:[
    ['List, jaal, sab kuch. Datta har sawaal par haan bol raha hai. Vakeel bhi nahi maanga.','The list, the traps, all of it. Datta says yes to every question. He hasn’t even asked for a lawyer.'],
    ['DCP khush hain. 20:00 par woh sign karenge. Case band, list waalon ki police khatam.','The DCP is happy. At 20:00 he signs. Case closed, no more police for anyone on the list.'],
    ['Par bhaagne se pehle Datta ne ek raseed ki ek line kaali ki thi. Aur 4 March teen din door hai.','But before he ran, Datta blacked out one line on a receipt. And 4 March is three days away.']],
  actions:[A(['Uske kamre ki raseed kholo','Get out the receipt from his room'],'syaahi')]}),

S('syaahi',{time:'19:20', threat:dcp, place:['Unit 9','Unit 9'], title:['Kaali ki hui line','The blacked-out line'], mood:'still', sfx:'paper',
  text:[['Kadam|19:20. Bhaagne se pehle usne ek hi line kaali ki. Chai chhod di, ye nahi chhodi.','Kadam|19:20. Before he ran he blacked out one line. He left his tea. He didn’t leave this.']],
  goal:['Syaahi ko ungli se ragdo.','Rub the ink away with your finger.'],
  play:{type:'redact', hide:[3], paper:raseed},
  hints:[['Poori line par ungli ghumao, ek sire se doosre tak.','Rub along the whole line, from one end to the other.'],['Zor se nahi, baar baar.','Not hard. Just keep going.']],
  win:A(['Datta ke paas chalo','Go in to Datta'],'datta',{note:'raseed',learn:['Har mahine chaar kursi. March mein paanch.','Four chairs every month. Five in March.']})}),

S('datta',{time:'19:32', threat:null, place:['Unit 9','Unit 9'], art:{art:'c08_mez',x:58,y:30,zoom:1.5}, title:['“Sab maine kiya.”','“I did all of it.”'], mood:'tense',
  text:[
    ['Kamre mein chaar kursi hain. Datta khada hai.','There are four chairs in the room. Datta is standing.'],
    ['Datta|Khaali dabba rakha tha aapne. Ab mujhse sach maangti ho?','Datta|You left me an empty box. Now you want the truth from me?']],
  variants:[{if:'c8_asli', text:[
    ['Kamre mein chaar kursi hain. Datta khada hai.','There are four chairs in the room. Datta is standing.'],
    ['Datta|Dabbe mein asli register tha. Isi liye aapse baat kar raha hoon.','Datta|The register in that box was real. That’s why I’m talking to you.']]}],
  goal:['Ek baat jhooth hai. 20:00 se pehle use pakdo.','One of these is a lie. Catch it before 20:00.'],
  timer:{sec:180, say:['DCP sign karne waale hain','The DCP is about to sign'], goto:'paanchvi', set:'c8_sign'},
  play:{type:'c08_mez', tall:true, ownTimer:true, secrets:1, from:32, late:38, until:60, pace:7, fine:3,
    clock:['DCP 20:00 par sign karenge','The DCP signs at 20:00'], costs:['Galat saboot. Teen minute gaye.','Wrong proof. That cost three minutes.'],
    signed:['Kadam|20:00. DCP ne sign kar diya. Recorder band.','Kadam|20:00. The DCP has signed. Recorder’s off.'],
    after:['Datta|Ab likhne waala koi nahi. Toh poochho, madam.','Datta|Nobody’s writing any more. So ask me, madam.'],
    stop:['DCP ko phone kar raha hoon.','I’m ringing the DCP.'],
    seat:[['Mysa|Baithiye.','Mysa|Have a seat.'],['Datta|Nahi, madam. Aadat nahi hai.','Datta|No, madam. I’m not used to it.']],
    seatLabel:['Khaali kursi','An empty chair'],
    buzz:['Tumhara phone baja. Court Room 6.','Your phone buzzes. Court Room 6.'],
    acts:[
      {who:'datta', quiet:true, art:{draw:'c08_khaali'}, lines:[
        {t:['Kunal ka switch, Matunga ka darwaaza. Dono mera kaam hai.','Kunal’s switch, the door at Matunga. Both of those are my work.'],press:['Datta|Likh lo. Mera kaam hai toh mera hai.','Datta|Write it down. My work’s my work.']},
        {t:['Daksh ko maine nahi maara. Meri bottle mein saada paani tha.','I didn’t kill Daksh. My bottle had plain water in it.'],press:['Datta|Raju ko paanch sau diye the, bottle rakhne ke. Woh wali kisne badli, main nahi jaanta.','Datta|I gave Raju five hundred to put a bottle there. Who switched it, I don’t know.']},
        {t:['~Khata bhi main hi hoon. Message main bhejta hoon.','I’m ~Khata as well. I send the messages.'],press:['Datta|Phone aapke paas hai. Ab koi message nahi aayega.','Datta|You’ve got my phone. There won’t be any more messages.']}],
        lie:2, cards:['log','raseed','arzi'], proof:'live',
        wrong:{
          log:['Datta|17:39 waala kisi ne mujhe bheja tha, madam. Maine nahi bheja.','Datta|Somebody sent me that one at 17:39, madam. I didn’t send it.'],
          raseed:['Datta|Kursi ka message se kya lena dena, madam?','Datta|What have chairs got to do with messages, madam?'],
          arzi:['Datta|Chaudah baar likha hai. Ismein jhooth kya hai?','Datta|I wrote that fourteen times. Where’s the lie in that?'],
          live:['Datta|Ismein mera naam hai. Isse meri kaunsi baat kati?','Datta|That’s got my name in it. Which of my words does it break?']},
        miss:['Datta ne kaagaz ki patti seedhi ki.','Datta straightens his strip of paper.'],
        win:[
          ['Mysa|Aap mere saamne khade hain. Toh ye kisne likha?','Mysa|You’re standing right in front of me. So who wrote this?'],
          ['Datta|Theek hai. Likhta koi aur hai. Faisla mera hota hai.','Datta|All right. Somebody else does the typing. I do the deciding.']]},
      {who:'datta', quiet:true, art:{draw:'c08_khaali'}, lines:[
        {t:['Naam main chunta hoon. Tareekh bhi main.','I pick the names. I pick the dates too.'],press:['Datta|Kisi se poochhna nahi padta. Ghar baith kar ho jaata hai.','Datta|I don’t have to ask anyone. I do it sitting at home.']},
        {t:['Kisi ke saath baithna nahi padta. Main akela hoon.','I don’t sit down with anybody. I’m on my own.'],press:['Datta|Chaudah saal se akela hoon, madam. Aadat ho gayi hai.','Datta|I’ve been alone for fourteen years, madam. I’m used to it.']},
        {t:['Aapne mere bachche ka naam chaare mein lagaaya.','You used my child’s name as bait.'],press:['Datta|Maine likha tha, kaagaz mat chhuna.','Datta|I did write to you. Don’t touch the paper.']}],
        lie:1, cards:['live','chai','raseed','log'], proof:'raseed',
        wrong:{
          live:['Datta|Woh toh maan liya na. Likhta koi aur hai.','Datta|I’ve owned up to that. Somebody else types.'],
          chai:['Datta|Akele hi pee raha tha. Do ghoont hi pi paaya.','Datta|I was drinking it alone. I only got two sips.'],
          log:['Datta|Gawde tai ne bas daya ki thi. Usko hum logon mein mat gino.','Datta|Gawde tai was only being kind. Don’t count her as one of us.']},
        miss:['Datta ne kaagaz ki patti phir se seedhi ki.','Datta straightens his strip of paper again.'],
        win:[
          ['Mysa|Akele aadmi ko har mahine chaar kursi kyun chahiye?','Mysa|Why does a man on his own need four chairs a month?'],
          ['Datta|Ek mez thi. Chaar kursi. Mujhe bola, aap baahar rukiye, hum tay karte hain.','Datta|One table. Four chairs. They told me, wait outside, we’ll decide.'],
          ['Mysa|Kya tay karna tha?','Mysa|Decide what?'],
          ['Datta|Ki mera bachcha kis din mara.','Datta|Which day my child died.']]}],
    hints2:[['Datta kehta hai woh kisi ke saath nahi baithta. Baithne ke liye kya chahiye?','Datta says he doesn’t sit down with anybody. What do you need for sitting down?'],['Raseed: har mahine chaar. Akela aadmi kitni par baithega?','The receipt says four a month. How many can one man sit on?']],
    goal2:['Ab bhi ek baat jhooth hai. Use pakdo.','One of these is still a lie. Catch it.'],
    goal3:['Kursi uthao. Ek ek karke darwaaze ke baahar rakho.','Pick up the chairs. Put them outside the door, one at a time.'],
    goal4:['Aakhri kursi tumhari hai. Utho.','The last chair is yours. Stand up.'],
    lift:['Datta|Main yahaan se hil nahi sakta, madam. Aap uthaaiye. Tab samajh aayega.','Datta|I’m not allowed to move, madam. You pick them up. Then you’ll see.'],
    stand:['Utho','Stand up'], count:['Kursiyaan gino','Count the chairs'],
    carry:[
      [['Datta|Pehle apni kursi le gaya.','Datta|I took my own chair out first.']],
      [['Datta|Phir wapas aaya. Doosri bhi le gaya.','Datta|Then I came back and took another one.']],
      [['Datta|Unhone bola, ye kya kar rahe ho. Maine teesri utha li.','Datta|They said, what are you doing. I picked up the third.'],['Datta|Ek baaki hai, madam. Jis par aap baithi hain.','Datta|There’s one left, madam. You’re sitting on it.']],
      [['Datta|Chaar chakkar, madam. Un teeno ko bhi khada hona pada.','Datta|Four trips, madam. The three of them had to stand up too.'],['Datta|Uske baad kisi ne mujhe baahar nahi bheja.','Datta|After that, nobody sent me outside again.']]]},
  hints:[['~Khata hone ka daawa pakdo. Zor do, aur phir apne phone par dhyaan do.','Go for the one about ~Khata. Press him, then watch your own phone.'],['Datta tumhare saamne khada hai. Phir bhi ~Khata ka message aa gaya.','Datta is standing in front of you. And ~Khata has just sent a message.']],
  win:A(['Uske phone ki photo dekho','Look at the photo on his phone'],'paanchvi',{quiet:true,learn:['Chaar kursi, chaar log. Teen abhi baahar hain.','Four chairs, four people. Three of them are still out there.']})}),

S('paanchvi',{time:'20:02', place:['Unit 9','Unit 9'], art:{art:'c08_kursi',x:50,y:64,zoom:1.04}, title:['Chaar log. Paanch kursi.','Four people. Five chairs.'], mood:'still', sfx:'sting',
  text:[
    ['Kadam|20:02. DCP ne pen rakh diya. Police rahegi.','Kadam|20:02. The DCP has put his pen down. The guards stay.'],
    ['Datta ke phone mein kal ki photo hai. Khaali kamra, paanch kursi.','There’s a photo on Datta’s phone, from yesterday. An empty room and five chairs.'],
    ['Mysa|Aap chaar ho. Toh ye kiski hai?','Mysa|There are four of you. So whose is this?']],
  variants:[{if:'c8_sign', text:[
    ['Kadam|20:02. Sign ho gaya. List waalon ki police gayi.','Kadam|20:02. It’s signed. The guards are gone, for everyone on the list.'],
    ['Datta ke phone mein kal ki photo hai. Khaali kamra, paanch kursi.','There’s a photo on Datta’s phone, from yesterday. An empty room and five chairs.'],
    ['Mysa|Aap chaar ho. Toh ye kiski hai?','Mysa|There are four of you. So whose is this?']]}],
  goal:['Paanchvi kursi kiske liye hai?','Who is the fifth chair for?'],
  play:{type:'pick', tall:false, need:1, button:['Iske liye','For this person'], cards:[
    {t:['Gawde','Gawde'],why:['Datta|Gawde tai ko kursi ka pata bhi nahi, madam.','Datta|Gawde tai doesn’t even know about the chairs, madam.']},
    {t:['Sunanda','Sunanda'],why:['Datta|Usko ismein mat laao. Usko kuch nahi pata.','Datta|Leave her out of this. She doesn’t know a thing.']},
    {t:['Main','Me'],ok:true},
    {t:['Inspector Kadam','Inspector Kadam'],why:['Datta|Police mujhe baahar rukne bolti hai, madam. Main unko kursi doon?','Datta|The police always tell me to wait outside, madam. And I should give them a chair?']}]},
  hints:[['Datta ne vakeel nahi maanga. Phir bhi ek vakeel uske saamne khadi hai.','Datta didn’t ask for a lawyer. There’s one standing in front of him anyway.'],['Sab sawaalon par usne haan bola. Lamba jawaab sirf ek insaan ko diya.','He said yes to everybody’s questions. He gave a long answer to just one person.']],
  win:A(['“Baaki teen ke naam bataiye.”','“Tell me the other three names.”'],'sawaal',{quiet:true,head:['Datta','Datta'],learn:['“Aapki. Chaaron ne haan bola hai. Khaali rakhi hai, aapke liye.”','“Yours. All four of us said yes. We’re keeping it free for you.”']})}),

S('sawaal',{time:'20:04', place:['Unit 9','Unit 9'], art:{draw:'c08_baad',at:'20:04'}, title:['Ab Datta poochhta hai','Now Datta asks'], mood:'still',
  text:[
    ['Datta|Naam nahi dunga. Aap ek baat bataao.','Datta|I won’t give you names. You tell me something.'],
    ['Datta|2014 mein Sunanda aapke office aayi thi. Aapne usko baithne ko bola tha?','Datta|In 2014 Sunanda came to your office. Did you ask her to sit down?'],
    ['Datta|Mujhe toh aaj bhi nahi bola. Koi baat nahi.','Datta|You didn’t ask me either, today. It’s all right.']],
  variants:[{if:'c8_baitho', text:[
    ['Datta|Naam nahi dunga. Aap ek baat bataao.','Datta|I won’t give you names. You tell me something.'],
    ['Datta|2014 mein Sunanda aapke office aayi thi. Aapne usko baithne ko bola tha?','Datta|In 2014 Sunanda came to your office. Did you ask her to sit down?'],
    ['Datta|Mujhe aaj bola. Isi liye poochh raha hoon.','Datta|You asked me, today. That’s why I’m asking.']]}],
  goal:['Datta ko jawaab do.','Answer Datta.'],
  actions:[
    A(['“Nahi. Nahi bola tha.”','“No. I didn’t.”'],'ban',{set:'c8_maana'}),
    A(['“Mujhe yaad nahi.”','“I don’t remember.”'],'ban')]}),

S('ban',{time:'20:07', place:['Unit 9','Unit 9'], title:['Application number 15','Request number 15'], mood:'still', sfx:'paper',
  text:[
    ['Datta|“Yaad nahi.” Court mein aapne Sister Lata se bhi yahi bulwaaya tha.','Datta|“I don’t remember.” That’s what you had Sister Lata say in court.'],
    ['Mysa|9 March ko mere saath kya hoga?','Mysa|What happens to me on 9 March?'],
    ['Datta|Woh cheez ban chuki hai. Register mein Ganesh likhwa do. Tab bataunga kya hai.','Datta|That one’s already built. Get Ganesh into that register. Then I’ll tell you what it is.']],
  variants:[{if:'c8_maana', text:[
    ['Datta|Pehli baar kisi ne seedha jawaab diya.','Datta|That’s the first straight answer anyone’s given me.'],
    ['Mysa|9 March ko mere saath kya hoga?','Mysa|What happens to me on 9 March?'],
    ['Datta|Woh cheez ban chuki hai. Register mein Ganesh likhwa do. Tab bataunga kya hai.','Datta|That one’s already built. Get Ganesh into that register. Then I’ll tell you what it is.']]}],
  goal:['Naam tum likho. Apne haath se.','You write the name. In your own hand.'],
  play:{type:'c08_likho', tall:true, word:'Ganesh', auto:['Mere liye likh do','Write it for me'], wipe:['Phir se','Start again'], tip:['Ungli se line par likho','Write on the line with your finger'],
    paper:{style:'form', head:['Matunga Nursing Home','Matunga Nursing Home'], lines:[
      ['Register · bistar 4 · 11 March 2014','Register · bed 4 · 11 March 2014'],
      ['Bachche ka naam:','Child’s name:'],
      [' ',' '],
      ['Application number 15','Request number 15']],
      foot:['Bhejne waala: ____________','Sent by: ____________']}},
  win:A(['Apna phone uthao','Pick up your phone'],'khata',{quiet:true,head:['20:10','20:10'],learn:['Datta ne kaagaz do baar padha. Kadam ne neeche apna naam likh diya.','Datta reads the form twice. Kadam signs his own name at the bottom.']})}),

S('khata',{time:'20:12', place:['Group · Court Room 6','Group · Court Room 6'], art:{art:'phoneMysa',x:48,y:40,zoom:1.05,tint:'red'}, title:['Khaali kursi','The empty chair'], mood:'tense', sfx:'buzz',
  play:{type:'chat', with:'khata', head:['Court Room 6','Court Room 6'], lines:[
    ['~Khata|Ginti mein chaar. Paanchvi kursi vakeel ki. Darj.','~Khata|Four counted. The fifth chair is the lawyer’s. Recorded.'],
    ['Mysa|Baith gayi toh?','Mysa|And if I sit in it?'],
    ['~Khata|Mysa Sahay, 9 March. Naam kat jaayega.','~Khata|Mysa Sahay, 9 March. The name will be struck.'],
    ['Mysa|Badle mein kya?','Mysa|In return for what?'],
    ['~Khata|Pandrah naye naam. Tareekh aap bhi tay karengi. Darj.','~Khata|Fifteen new names. You will help set the dates. Recorded.']]},
  goal:['Tumhari jaan ke badle pandrah naam. ~Khata ko jawaab do.','Fifteen names in exchange for your life. Answer ~Khata.'],
  actions:[
    A(['“Kursi khaali rahegi.”','“The chair stays empty.”'],'p6',{set:'c8_naa'}),
    A(['“Pehle un pandrah ke naam bhejo.”','“Send me the fifteen names first.”'],'p6')]}),


// ------------------------------------------------------------------ 6
S('p6',{part:6, at:5, time:'21:35', art:{art:'c08_seat',x:13,y:50,zoom:1.02}, mood:'night', jump:['Raaste mein','On the way'], title:['Lock-up tak ka raasta','The drive to the lock-up'],
  ask:['Baaki teen log kaun hain?','Who are the other three?'],
  text:[
    ['DCP ka order hai: 22:00 tak Datta bade lock-up mein hona chahiye.','DCP’s orders: Datta has to be in the main lock-up by 22:00.'],
    ['Kadam gaadi chala rahe hain. Bagal ki seat khaali hai. Wahaan Gawde baithti thi.','Kadam is driving. The seat next to him is empty. That was Gawde’s seat.'],
    ['Tum peechhe ho, Datta ke saamne. Raasta Dadar se jaata hai.','You’re in the back, across from Datta. The road goes through Dadar.']],
  actions:[A(['Gaadi mein baitho','Get in the van'],'gaadi')]}),

S('gaadi',{time:'21:40', threat:lockup, place:['Police ki gaadi · Dadar','Police van · Dadar'], art:{art:'c08_sadak',x:20,y:20,zoom:1.12}, title:['Agla mod','The next corner'], mood:'night', sfx:'engine',
  text:[
    ['Datta|Agle mod par mera beta hai. Ek minute de do. Diya jala kar aa jaaunga.','Datta|My son is round the next corner. Give me one minute. I’ll light a lamp and come back.'],
    ['Kadam|21:40. Parson raat ye ek minute mein gayab hua tha.','Kadam|21:40. The other night he vanished in under a minute.'],
    ['Kadam|Deri hui toh mere naam likhi jaayegi. Aap boliye.','Kadam|Any delay goes against my name. You decide.']],
  goal:['Kadam ko jawaab do.','Answer Kadam.'],
  actions:[
    A(['“Gaadi rokiye.”','“Stop the van.”'],'diya',{set:'DIYA'}),
    A(['“Seedha chaliye.”','“Keep driving.”'],'khidki')]}),

S('diya',{time:'21:43', threat:lockup, place:['Dadar · Bachchon ka kabristaan','Dadar · The children’s graveyard'], art:{art:'c08_diya',x:12,y:0,zoom:1.02}, title:['Ganesh','Ganesh'], mood:'still',
  text:[
    ['Chhota sa patthar. Naam haath se likha hua hai.','A small stone. The name is painted on by hand.'],
    ['Datta|Baarish mein rang utar jaata hai. Har saal phir likh deta hoon.','Datta|The rain takes the paint off. I do it again every year.'],
    ['Uske haath bandhe hain. Maachis usne tumhe di.','His hands are cuffed. He gives you the matches.']],
  actions:[A(['Diya jalao','Light the lamp'],'gyarah')]}),

S('gyarah',{time:'21:44', threat:lockup, place:['Dadar · Bachchon ka kabristaan','Dadar · The children’s graveyard'], title:['Hawa chal rahi hai','There’s a wind'], mood:'still',
  text:[
    ['Datta|Ho gaya, saheb.','Datta|I’m done, saheb.'],
    ['Kadam|Gyarah second baaki hain.','Kadam|You still have eleven seconds.']],
  goal:['Lau ke paas haath rakho, jidhar se hawa aa rahi hai.','Cup your hand by the flame, on the side the wind comes from.'],
  play:{type:'c08_lau', tall:true, sec:11, flame:{x:69.6,y:65.3}, label:['Dono haath','Both hands'], slip:['Lau jhuk gayi. Phir seedhi hui.','The flame bends. Then it stands up again.']},
  win:A(['Gaadi ki taraf chalo','Walk back to the van'],'wapas',{quiet:true,head:['Ek minute','One minute'],learn:['Datta khud uth kar gaadi mein baith gaya.','Datta got up by himself and climbed back into the van.']})}),

S('khidki',{time:'21:43', threat:lockup, place:['Police ki gaadi · Dadar','Police van · Dadar'], title:['Gaadi rukti nahi','The van doesn’t stop'], mood:'still',
  text:[
    ['Datta|Aapki taraf hai, madam. Naam padha jaata hai kya?','Datta|It’s on your side, madam. Can you still read the name?'],
    ['Deewaar ke us paar chhote chhote patthar hain. Andhera hai.','There are small stones beyond the wall. It’s dark.']],
  goal:['Headlight jis pal patthar par pade, naam padho.','Read the name at the moment the headlights cross the stone.'],
  play:{type:'c08_khidki', tall:true, button:['Padho','Read it'], miss:['Andhera. Gaadi aage badh rahi hai.','Dark. The van keeps moving.']},
  hints:[['Roshni jab us bade patthar par aaye, tab dabaao.','Press when the light is on the big stone.'],['Patthar ek hi hai jis par naam haath se likha hai.','Only one of the stones has a name painted by hand.']],
  win:A(['“Nahi. Rang pakka hai.”','“No. It’s as bright as ever.”'],'wapas',{head:['Patthar par','On the stone'],quiet:true,learn:['Tumne padh kar sunaaya: Ganesh. Datta ne poochha, “Rang utra toh nahi?”','You read it out: Ganesh. Datta asked, “The paint hasn’t come off, has it?”']})}),

S('wapas',{time:'22:20', place:['Dadar · Tumhare ghar ke neeche','Dadar · Outside your building'], art:{art:'vikrant',x:56,y:10,zoom:1.05,tint:'night'}, title:['Kadam ghar nahi ja rahe','Kadam isn’t going home'], mood:'night',
  text:night(false,false,false), variants:nights,
  actions:[A(['“Kahaani sunaiye. Buri bhi chalegi.”','“Tell her a story. Even a bad one.”'],'naya')]}),

S('naya',{time:'23:10', place:['Dadar · Naya number','Dadar · The new number'], art:'dadar', title:['Sirf hum dono','Just the two of us'], mood:'quiet',
  play:{type:'chat', with:'abhishek', head:['Naya number · 2 log','New number · 2 people'], lines:[...newNumber,
    ['Abhishek|17:20 par tumne padha tha. Jawaab nahi diya.','Abhishek|You read it at 17:20. You didn’t answer.'],
    ['Mysa|Paanch log aur padh rahe the.','Mysa|Five other people were reading.'],
    ['Abhishek|Pata hai. Par poochh main raha tha.','Abhishek|I know. But I was the one asking.'],
    ['Abhishek|Haath kaisa hai tumhara?','Abhishek|How’s your hand?']]},
  variants:[
    {if:['c8_jhooth','-c8_chot'], play:{type:'chat', with:'abhishek', head:['Naya number · 2 log','New number · 2 people'], lines:[...newNumber,...lied,['Abhishek|Haath kaisa hai tumhara?','Abhishek|How’s your hand?']]}},
    {if:['c8_jhooth','c8_chot'], play:{type:'chat', with:'abhishek', head:['Naya number · 2 log','New number · 2 people'], lines:[...newNumber,...lied,['Abhishek|Haath mein chaar taanke hain. Doctor ko teen star.','Abhishek|Four stitches in my hand. Three stars for the doctor.']]}}],
  goal:['Abhishek ko kya likhogi?','What do you write to Abhishek?'],
  actions:[
    A(['“Tumse dobara jhooth nahi bolungi.”','“I won’t lie to you again.”'],'darwaaza',{set:'c8_vaada',if:'c8_jhooth',bond:{abhishek:1}}),
    A(['“Agli baar jawaab dungi. Chahe koi bhi padhe.”','“Next time I’ll answer. No matter who’s reading.”'],'darwaaza',{set:'c8_vaada',unless:'c8_jhooth',bond:{abhishek:1}}),
    A(['“Datta pakda gaya. Phir se wahi karungi.”','“We got Datta. I’d do the same again.”'],'darwaaza')]}),

S('darwaaza',{time:'23:40', place:['Dadar · Tumhare darwaaze par','Dadar · At your front door'], title:['Ghanti ek hi baar baji','The bell rang once'], mood:'night', sfx:'bell',
  text:[
    ['Abhishek|Kam se kam sach bola. So jao.','Abhishek|Well, at least that’s honest. Get some sleep.'],
    ['Phir darwaaze ki ghanti baji. Baahar andhera hai.','Then the doorbell rings. It’s dark outside.']],
  goal:['Torch jalao. Dekho baahar kya rakha hai.','Turn on your torch. See what’s out there.'],
  play:chit(['“Pandrah naam baithne ke baad. Darj.”','“The fifteen names, after you sit. Recorded.”']),
  variants:[
    {if:'c8_vaada', text:[
      ['Abhishek|Ek baat main bhi batana chahta hoon. 9 March ke baad.','Abhishek|There’s something I want to tell you too. After 9 March.'],
      ['Phir darwaaze ki ghanti baji. Baahar andhera hai.','Then the doorbell rings. It’s dark outside.']]},
    {if:'c8_naa', play:chit(['“Aapne kaha, khaali rahegi. Rakh di hai. Darj.”','“You said it stays empty. It has been placed. Recorded.”'])}],
  hints:[['Theek apne darwaaze ke saamne dekho.','Look straight in front of your door.'],['Ek cheez kursi par hai, ek uske paas farsh par.','One thing is on the chair, one is on the floor beside it.']],
  win:A(['Neeche More ko phone karo','Call More, downstairs'],'end',{learn:['Datta lock-up mein hai. Paanchvi kursi phir bhi tumhare ghar aa gayi.','Datta is locked up. The fifth chair still came to your home.']})}),

S('end',{end:true, time:'23:42', place:['Dadar · Tumhare darwaaze par','Dadar · At your front door'], art:{art:'c08_pyaala',x:50,y:0,zoom:1}, title:['Chai abhi garam hai','The tea is still hot'], mood:'night', sfx:'heart',
  text:[
    ['Mysa|More, abhi upar kaun aaya tha?','Mysa|More, who just came up here?'],
    ['More|Baahar ka koi nahi aaya, madam. Main neeche hi khada hoon.','More|Nobody from outside, madam. I’ve been down here the whole time.']],
  variants:[{if:'c8_sign', text:[
    ['Mysa|More, abhi upar kaun aaya tha?','Mysa|More, who just came up here?'],
    ['More|Madam, main toh thaane mein hoon. Raat aath baje sabko hata liya.','More|Madam, I’m at the station. They pulled us all at eight.']]}],
  next:['Kal: Juhu ki do photo phir khulengi. Aur police ke kaagaz par tum apna pehla jhooth likhogi.','Tomorrow: two photos from Juhu get a second look. And you put your first lie on a police record.']})

]}
})
