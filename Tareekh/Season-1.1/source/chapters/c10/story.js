// Chapter 10 · Live · 3 and 4 March 2028
TAREEKH.chapter(10, ({S,A,H}) => {
  // ---- papers that come back
  const receipt = {style:'receipt',head:['BHATIA PICTURES · RASEED','BHATIA PICTURES · RECEIPT'],lines:[
    ['24 February 2016','24 February 2016'],
    ['Revaa · film 1: “Ghar ka Pata”','Revaa · film 1: “Ghar ka Pata”'],
    ['Advance diya: film 1, 2 aur 3','Advance paid: films 1, 2 and 3'],
    ['Film 2 sign hogi: 27 February','Film 2 to be signed: 27 February'],
    ['Film 3 sign hogi: 29 February','Film 3 to be signed: 29 February'],
    ['Film 1 ka pehla din: 29 February. Taali: Adv. M. Sahay','Film 1, day one: 29 February. Clapper: Adv. M. Sahay']
  ],foot:['Sign: Revaa · Ratan Bhatia','Signed: Revaa · Ratan Bhatia']}
  const testimony = {style:'court',head:['14 January 2016 · Court Room 6','14 January 2016 · Court Room 6'],lines:[
    ['Pehli witness: ██████','First witness: ██████'],
    ['Sawaal: Toh woh wahan kyun ruki thi?','Question: So why did she stay?'],
    ['Revaa: Woh apni marzi se ruki thi.','Revaa: She chose to stay.']
  ],mark:[2],foot:['Vakeel: M. Sahay','Counsel: M. Sahay']}
  const plan = {style:'form',head:['19:00 · KAMRE KA PLAN','19:00 · PLAN FOR THE ROOM'],lines:[
    ['Darwaaza: Kadam','Door: Kadam'],
    ['Chhat: Shinde','Roof: Shinde'],
    ['Paani: Tambe','Water: Tambe'],
    ['Light: Abhishek','Light: Abhishek'],
    ['Revaa ke saamne: Ira','Facing Revaa: Ira']
  ],foot:['Plan banaya:','Plan drawn up by:'],hand:true}
  const suspects = {...plan,head:['KAMRE MEIN KAUN THA','WHO WAS IN THE ROOM'],mark:[2,3,4],stamp:['DCP KE PAAS','WITH THE DCP']}
  const statement = {style:'note',head:['Mera bayaan · 4 March 2028','My statement · 4 March 2028'],lines:[
    ['Karjat, 2013. Maine driver ko khaali gaadi lekar bhej diya.','Karjat, 2013. I sent the driver off with an empty car.'],
    ['Behen ghar jaana chahti thi. Mujhe pata tha.','My sister wanted to go home. I knew that.'],
    ['Woh mujhe akela chhod kar nahi jaati. Isliye ruki.','She wouldn’t leave me there alone. So she stayed.'],
    ['2016, court mein maine kaha, “apni marzi se ruki thi.” Jhooth.','In court in 2016 I said she chose to stay. A lie.'],
    ['Ratan ne teen film di, taaki behen case waapas le.','Ratan gave me three films to make her drop the case.'],
    ['Behen ne mana kiya. Film maine rakh li.','She refused. I kept the films.'],
    ['Meri vakeel ne mujhse kabhi kuch poochha hi nahi.','My lawyer never asked me a thing.']
  ],foot:['Narmada Salunke (Revaa)','Narmada Salunke (Revaa)'],hand:true}
  const lie9 = {style:'court',head:['2 March · Inspector Kadam ko','2 March · To Inspector Kadam'],lines:[
    ['Maine Ira se poochha. Usne kaha, paani nahi chhua.','I asked Ira. She said she never touched the water.'],
    ['Sign: Mysa Sahay','Signed: Mysa Sahay']
  ],foot:['4 March: ________________','4 March: ________________']}
  const L1 = ['~Khata|4. Narmada Salunke. Niyam 2. Naam kata. Darj.','~Khata|4. Narmada Salunke. Rule 2. Name struck off. Recorded.']
  const L2 = ['~Khata|Badi Di ko koi haath nahi lagaayega. Darj.','~Khata|Nobody lays a hand on Badi Di. Recorded.']
  const L3 = ['~Khata|Unko koi haath nahi lagaayega. Darj. (badla gaya)','~Khata|Nobody lays a hand on her. Recorded. (edited)']
  const clock = {label:['Revaa','Revaa'],time:'19:00',day:1}, live = {label:['Live','Live'],time:'19:00',day:1}, dcp = {label:['DCP ka faisla','DCP decides'],time:'22:00',day:1}
  const worli = ['Worli, Kadam ka ghar','Worli, Kadam’s flat'], studio = ['Worli, studio ke bahar','Worli, outside the studio'], unit9 = ['Unit 9','Unit 9']
  // ---- the room at 21:10: who sipped, what Sai was told
  const bolt = ['Kadam|21:10. Kundi nahi tooti. Chhat par taala tha.','Kadam|21:10. Bolt not forced. Roof was locked.']
  const sai = {promise:['Sai|MERA DANCE KISI NE NAHI DEKHA. KURSI BHI NAHI AAYI. AAPNE BOLA THA','Sai|NOBODY SAW MY DANCE. NO CHAIR EITHER. YOU SAID'],place:['Sai|MERA DANCE CHHOOT GAYA. KOI BAAT NAHI. KURSI RAKH LO. USKI BEHEN KAHAN BAITHEGI','Sai|YOU MISSED MY DANCE. IT’S OK. KEEP THE CHAIR. WHERE WILL HER SISTER SIT']}
  const doctor = {stay:['Kadam|Doctor bole, Revaa ke peete hi der ho chuki thi. Main chaar kadam door khada tha.','Kadam|The doctor says once Revaa drank, it was too late. I was four steps away.'],go:['Kadam|Doctor bole, Revaa ke peete hi der ho chuki thi. Main darwaaze par hota, tab bhi.','Kadam|The doctor says once Revaa drank, it was too late. Even if I’d been on that door.']}
  const night = (k,b) => [bolt,doctor[k],sai[b]]
  // ---- through the bars at 22:12
  const frame = {gave:['Abhishek|Frame tumne bheja? Sharp hai. Chaar star.','Abhishek|You sent them the frame? It’s sharp. Four stars.'],kept:['Abhishek|Unhone frame khud dhoondh liya. Tumne phir jhooth bola. Is baar mere liye.','Abhishek|They found the frame themselves. You lied again. For me, this time.']}
  const known = {told:['Kadam|22:12. Aapka jhooth ise kal se pata tha. Chup raha.','Kadam|22:12. He’s known about your lie since yesterday. Kept quiet.'],hid:['Abhishek|Tumhara jhooth mujhe police se pata chala. Toh cheeni ka kasoor nahi tha.','Abhishek|I had to hear about your lie from the police. So it wasn’t the sugar.']}
  const guard = ['Kadam|Ek minute.','Kadam|One minute.']
  const bars = (a,b) => [guard,frame[a],known[b]]
  const arrested = ['Kadam|22:14. Giraftaar. Ira ka haath glass par sabne dekha. Iska humein dhoondhna pada.','Kadam|22:14. Under arrest. Everyone saw Ira’s hand on that glass. His, we had to find.']
  const whoput = ['Kadam|Light par ise kisne khada kiya?','Kadam|Who put him on that light?'], idid = ['Mysa|Maine.','Mysa|I did.']
  const register = x => ({draw:'c10_sheet',on:4,sheet:{style:'register',head:['UNIT 9 · 4 MARCH','UNIT 9 · 4 MARCH'],lines:[
    ['22:14 · Abhishek','22:14 · Abhishek'],['Light iske haath mein thi','The light was in his hands'],['Glass par iske nishaan','His prints on the glass'],x,['Light par kisne rakha:','Put on the light by:']
  ],mark:[4]}})
  const irasaid = x => ({type:'call',with:'ira',lines:[
    ['Mysa|Paani kisne diya?','Mysa|Who gave her the water?'],
    ['Ira|Maine, ma’am. Tambe light pakad rahe the. Unhone maanga, maine de diya.','Ira|I did, ma’am. Tambe was holding up the light. She asked, so I gave it to her.'],
    x,
    ['Ira|Saans chal rahi hai. Gaadi neeche hai, par sadak band hai. Jaldi kuch kijiye.','Ira|She’s breathing. The car’s downstairs but the road is blocked. Please do something.']
  ]})
  // ---- 23:38, his chat
  const wrote = {none:['Sameer ne tumhara message padh liya. Jawaab nahi aaya.','Sameer has read your message. He hasn’t answered.'],lie:['Sameer|Thank you. Ye sunkar woh so gayi.','Sameer|Thank you. She fell asleep once I told her.'],home:['Sameer|Toh aakhri baat ghar ki thi. Thank you.','Sameer|So the last thing she talked about was home. Thank you.']}
  const opened = {code:['Abhishek ka phone police ke paas hai. Phir bhi tumne uski chat khol li.','The police have Abhishek’s phone. You open his chat anyway.'],name:['Tumne dheere se bola: “Abhishek.” Is baar koi nahi muda. Uska phone police ke paas hai. Tumne chat khol li.','You say it quietly: “Abhishek.” This time nobody turns round. The police have his phone. You open his chat.']}
  const later = (a,b) => [wrote[a],opened[b]]

  return {
  title:['Live','Live'], date:['Shanivaar, 4 March','Saturday, 4 March'],
  cover:{art:'view10_1'},
  hook:['19:00 par ek actress Live jaakar apna jhooth waapas legi. List mein aaj usi ka naam hai.','At 19:00 an actress goes live to take back a lie. Today the list has her name on it.'],
  threat:clock,
  recap:[
    ['~Khata naam ka ek anjaan number chhe logon ki list chalaata hai. Har naam ke aage maut ki tareekh hai. Daksh mar chuka hai.','An unknown number called ~Khata runs a list of six people. Each name has a date to die. Daksh is already dead.'],
    ['Police ko likh kar sach de do, toh naam kat jaata hai. Revaa ki tareekh 4 March hai. 2016 ke case mein woh tumhari witness thi.','Give the police the truth in writing and your name comes off. Revaa’s date is 4 March. She was your witness in the 2016 case.'],
    ['2 March ko tumne apni junior Ira ko bachaane ke liye Kadam ko likh kar jhooth diya: “Maine Ira se poochha tha.”','On 2 March, to protect your junior Ira, you gave Kadam a signed lie: “I asked Ira.”']
  ],
  line:[
    ['06:30',['Friday: Revaa ki zid','Friday: Revaa insists']],
    ['06:20',['Saturday: ek kamra','Saturday: one room']],
    ['16:10',['Ratan ki mombatti','Ratan’s candles']],
    ['19:00',['Live','Live']],
    ['19:50',['Tumhara jhooth','Your own lie']],
    ['22:00',['DCP ka faisla','DCP decides']]
  ],
  defaults:{LIED9:true,KUNAL_SAFE:true},
  keep:['c10_told','c10_hid','c10_gave','c10_kept','c10_sail_true','c10_sail_lie','c10_lie2','c10_q_hand','c10_q_secret','c10_q_food','c10_q_none','c10_kadam_stay','c10_kadam_go','c10_heart','c10_sig'],
  people:[
    {id:'revaa',names:['Revaa','Narmada Salunke'],name:'Revaa',say:['actress, aaj list mein iska naam hai','actress, today is her date'],about:['Actress. Asli naam Narmada Salunke. 2016 mein tumhari witness thi. Kadam ne use apne ghar mein chhupaya hai.','An actress. Real name Narmada Salunke. Your witness in 2016. Kadam is hiding her in his own flat.']},
    {id:'sameer',names:['Sameer'],name:'Sameer',say:['Revaa ka pati','Revaa’s husband'],about:['Revaa ka pati. Beti ke liye gajar ki naav banaata hai.','Revaa’s husband. He carves carrot boats for their little girl.']}
  ],
  evidence:{
    raseed:{title:['Ratan ki raseed, 24 February 2016','Ratan’s receipt, 24 February 2016'],text:['Teen film ka advance ek hi din mila. Do film tab sign bhi nahi hui thin.','The advance for three films, paid on one day. Two of them hadn’t even been signed.'],art:{paper:receipt}},
    jhooth:{title:['Revaa ka court wala jhooth','Revaa’s lie in court'],text:['14 January 2016. “Woh apni marzi se ruki thi.” Pehli witness ka naam kaala kiya hua hai.','14 January 2016. “She chose to stay.” The first witness’s name is blacked out.'],art:{paper:testimony}},
    vaada:{title:['~Khata ka vaada','~Khata’s promise'],text:['“Naam kata toh koi haath nahi. Darj.” 3 March, 23:40.','“Name off, hands off. Recorded.” 3 March, 23:40.'],art:{screen:{head:['~Khata','~Khata'],sub:['23:40','23:40'],lines:[['~Khata|Naam kata toh koi haath nahi. Darj.','~Khata|Name off, hands off. Recorded.']]}}},
    plan:{title:['Kamre ka plan','The plan for the room'],text:['Darwaaza Kadam. Chhat Shinde. Paani Tambe. Light Abhishek. Tumne sign kiya.','Door: Kadam. Roof: Shinde. Water: Tambe. Light: Abhishek. You signed it.'],art:{draw:'c10_sheet',sheet:plan,on:'foot'}},
    bayaan:{title:['Revaa ka bayaan','Revaa’s statement'],text:['Behen “apni marzi se” nahi ruki thi. Woh Revaa ko akela nahi chhodna chahti thi.','Her sister didn’t “choose to stay”. She wouldn’t leave Revaa there alone.'],art:{paper:statement}},
    badidi:{title:['“Badi Di”','“Badi Di”'],text:['18:30. Do second ke liye ~Khata ne Revaa ko “Badi Di” likha. Phir badal diya.','18:30. For two seconds ~Khata called Revaa “Badi Di”, big sister. Then changed it.'],art:{screen:{head:['Court Room 6','Court Room 6'],sub:['18:30:41','18:30:41'],lines:[L2]}}},
    patta:{title:['18:46 ki call','The 18:46 call'],text:['“Haath jal raha tha, toh kalai par kapda baandh liya. Fashion: ek star.”','“It was burning my hand, so I’ve tied a cloth round my wrist. Fashion: one star.”'],art:{art:'c10_lamp',x:29,y:0,zoom:2.6}},
    haath:{title:['00:04 ka haath','The hand at 00:04'],text:['Live ke chauthe second mein ek haath khaali glass ko do ungli khiskaata hai.','Four seconds into the live, a hand slides the empty glass two fingers across.'],art:{art:'c10_hand'}}
  },
  questions:[
    {q:['Ratan ne Revaa ko teen film kis cheez ke badle di?','What did Ratan get for the three films?'],from:'papers',to:'worse',a:['Behen ki chup. Jo use mili nahi.','Her sister’s silence. He never got it.']},
    {q:['Abhishek tumse kya chhupa raha hai?','What is Abhishek hiding from you?'],from:'beach'},
    {q:['Revaa ka naam list se katega?','Will Revaa’s name come off the list?'],from:'list',to:'badi',a:['Haan. 18:30 par.','Yes. At 18:30.']},
    {q:['Kamre mein khatra kahan se aayega?','Where will the danger come from?'],from:'bet',to:'jug',a:['Bahar se nahi. Kamre ke andar se.','Not from outside. From inside the room.']},
    {q:['~Khata ne Revaa ko “Badi Di” kyun likha?','Why did ~Khata call Revaa “Badi Di”?'],from:'relief'},
    {q:['Court ne nahi, toh Revaa ko kisne maara?','If the court didn’t kill Revaa, who did?'],from:'p5'},
    {q:['00:04 par glass ko kisne chhua?','Who touched the glass at 00:04?'],from:'scrub',to:'give',a:['Abhishek ne.','Abhishek.']},
    {q:['Andhere mein glass ke saath kya hua?','What happened to the glass in the dark?'],from:'strike'}
  ],
  scenes:[

  // ======================= 1 · Friday
  S('p1',{part:1,at:0,art:{art:'view10_1',x:45,y:45},jump:['Friday, 3 March','Friday, 3 March'],title:['Kal saat baje','Seven o’clock tomorrow'],
    ask:['Revaa kal raat tak zinda rahegi?','Will Revaa live through tomorrow night?'],
    text:[
      ['List mein chautha naam: Revaa. Uski tareekh kal hai, 4 March.','Fourth on the list: Revaa. Her date is tomorrow, 4 March.'],
      ['Inspector Kadam ne use apne hi ghar mein chhupa rakha hai. Worli.','Inspector Kadam is hiding her in his own flat in Worli.'],
      ['Subah ke 06:30. Tumhara phone baj raha hai.','It’s 06:30 in the morning. Your phone is ringing.']
    ],actions:[A(['Phone uthao','Pick up'],'call')]}),

  S('call',{time:'06:30',place:['Dadar, tumhara ghar','Dadar, your flat'],art:'morning',mood:'quiet',title:['“Kal main Live jaungi”','“I’m going live tomorrow”'],
    play:{type:'call',with:'revaa',lines:[
      ['Revaa|Counsel. Kal 19:00 par main Live jaungi.','Revaa|Counsel. Tomorrow at 19:00 I’m going live.'],
      ['Mysa|Kal list mein tumhara naam hai.','Mysa|Tomorrow is your date on the list.'],
      ['Revaa|Isiliye kal. 2016 mein maine court mein jhooth bola. Sabke saamne bola tha, sabke saamne waapas lungi.','Revaa|That’s why tomorrow. I lied in court in 2016. I said it in front of everyone, I’ll take it back in front of everyone.'],
      ['Revaa|Aur Ira mere saamne baithegi. Ek usi ne poochha tha, “Ye jawaab aapka tha?”','Revaa|And I want Ira facing me. She’s the only one who ever asked, “Was that your own answer?”'],
      ['Kadam|06:31. Maine mana kiya. Do baar.','Kadam|06:31. I said no. Twice.'],
      ['Revaa|Teen baar. Ek baar chai ke saath.','Revaa|Three times. Once with tea.']
    ]},
    goal:['Revaa ko kya bologi?','What do you tell Revaa?'],
    actions:[
      A(['“Theek hai. Jhooth tumhara, plan mera.”','“Fine. Your lie, my plan.”'],'papers',{set:'c10_plan',bond:{revaa:1}}),
      A(['“Mat karo. Likh do, bas. Zinda raho.”','“Don’t. Just write it down and stay alive.”'],'papers',{set:'c10_stop',toast:['Revaa ko ye yaad rahega.','Revaa will remember this.']})
    ]}),

  S('papers',{time:'10:05',place:['Fort, tumhara office','Fort, your office'],title:['Teen film, ek raseed','Three films, one receipt'],
    text:[
      ['Revaa|Plan tumhara. Par pehle ye padho. Phir bhi mera saath dena ho, toh dena.','Revaa|Your plan, then. But read this first. See if you still want to help me.'],
      ['Court mein jhooth ke 41 din baad ki raseed.','A receipt from 41 days after she lied in court.']
    ],
    variants:[{if:'c10_stop',text:[
      ['Revaa|2016 mein bhi tumne hi bataya tha kya bolna hai. Ye padho. Phir roko.','Revaa|In 2016 you told me what to say too. Read this. Then try and stop me.'],
      ['Court mein jhooth ke 41 din baad ki raseed.','A receipt from 41 days after she lied in court.']
    ]}],
    goal:['Ek line us tareekh par honi hi nahi chahiye. Kaunsi?','One line has no business being there on that date. Which one?'],
    hints:[['Tareekhein milao. Paisa kab aaya, sign kab hue?','Compare the dates. When did the money come, and when were they signed?'],['24 February ko film 2 aur 3 ka kaagaz bana hi nahi tha.','On 24 February there was no contract yet for films 2 and 3.']],
    play:{type:'line',paper:receipt,ok:[2],why:{
      0:['Haan, court mein jhooth ke 41 din baad. Par us din mila kya?','Yes, 41 days after the lie. But what did she get that day?'],
      1:['Ye toh bas pehli film hai.','That’s only the first film.'],
      3:['Film 2 teen din baad sign hui. Toh uska paisa kab mila?','Film 2 was signed three days later. So when was it paid for?'],
      4:['Film 3 paanch din baad sign hui. Toh uska paisa kab mila?','Film 3 was signed five days later. So when was it paid for?'],
      5:['Haan, pehli taali tumne bajaayi thi. Tab tumne poochha bhi nahi, film mili kaise.','Yes, you held the clapper on day one. You never asked how she got the film.']
    },miss:['Isse kuch saabit nahi hota.','That doesn’t prove anything.']},
    win:A(['Raseed rakh lo','Keep the receipt'],'beach',{note:['jhooth','raseed'],learn:['24 February ko do film bani bhi nahi thin, aur unka paisa aa chuka tha. Ratan kya khareed raha tha?','On 24 February two of those films didn’t exist, and they were already paid for. What was Ratan buying?']})}),

  S('beach',{time:'15:24',place:['Dadar, samundar','Dadar, by the sea'],art:'view10_2',mood:'quiet',title:['Do dabbe, do raaz','Two lunches, two secrets'],
    text:[
      ['Abhishek|Mummy ne tumhare liye khaana bheja hai. Mere liye salaah.','Abhishek|Mummy sent you lunch. She sent me advice.'],
      ['Abhishek|Aaj tumne chai mein do baar cheeni daali. Kya chhupa rahi ho?','Abhishek|You sugared your tea twice today. What are you hiding?'],
      ['Mysa|Tum bhi toh chup ho.','Mysa|You’ve gone quiet too.'],
      ['Abhishek|Meri baat meri nahi hai. Kisi aur ki hai.','Abhishek|Mine isn’t mine to tell. It’s someone else’s.']
    ],
    goal:['Kadam ko tumne jhooth likh kar diya hai. Abhishek ko bataogi?','You gave Kadam a signed lie. Do you tell Abhishek?'],
    spots:[H(66,78,['Geeli ret','Wet sand'],null,{secret:true,once:true,say:['Do logon ke paanv ke nishaan. Ek jagah dono bahut paas the.','Two sets of footprints. In one spot they stood very close.']})],
    actions:[
      A(['“Maine Kadam ko jhooth likh kar diya. Ira se kabhi poochha hi nahi.”','“I gave Kadam a signed lie. I never asked Ira.”'],'code',{set:'c10_told',bond:{abhishek:1},toast:['Ab ye jhooth Abhishek ke paas bhi hai.','Now Abhishek is carrying your lie too.']}),
      A(['“Kuch nahi. Neend kam hai.”','“Nothing. I’m short on sleep.”'],'code',{set:'c10_hid',bond:{abhishek:-1}})
    ]}),

  S('code',{time:'15:31',place:['Dadar, samundar','Dadar, by the sea'],art:{art:'view10_2',x:80,y:78,zoom:1.9},mood:'quiet',title:['Ek chhota sa code','A small password'],
    text:[
      ['Abhishek|Achha. Toh cheeni ka kasoor hai.','Abhishek|Right. Blame the sugar.'],
      ['Abhishek|Kabhi musibat mein ho aur bol na sako, toh bas likhna: “Main neeche hoon.” Khaana chhod ke aaunga.','Abhishek|If you’re ever in trouble and can’t say so, just text “I’m downstairs.” I’ll leave my lunch and come.'],
      ['Woh teen kadam door, peeth karke achaar khol raha hai.','He’s three steps away with his back to you, opening the pickle.']
    ],
    variants:[{if:'c10_told',text:[
      ['Abhishek|Sign bhi kiya? Do star. Acting achhi, script kharaab.','Abhishek|You signed it? Two stars. Good acting, bad script.'],
      ['Abhishek|Kabhi musibat mein ho aur bol na sako, toh bas likhna: “Main neeche hoon.” Khaana chhod ke aaunga.','Abhishek|If you’re ever in trouble and can’t say so, just text “I’m downstairs.” I’ll leave my lunch and come.'],
      ['Woh teen kadam door, peeth karke achaar khol raha hai.','He’s three steps away with his back to you, opening the pickle.']
    ]}],
    goal:['Test kar lo. Aata hai ya nahi?','Test it. Does he really come?'],
    actions:[
      A(['“Main neeche hoon.”','“I’m downstairs.”'],null,{unless:{any:['c10_code','c10_name']},set:'c10_code',say:['Woh khuli pudiya haath mein liye saamne khada hai. Achaar uski shirt par hai.\nAbhishek|Akeli ho?','He’s standing in front of you with the open packet. There’s pickle on his shirt.\nAbhishek|Are you alone?']}),
      A(['“Abhishek.”','“Abhishek.”'],null,{unless:{any:['c10_code','c10_name']},set:'c10_name',say:['Woh pehle hi mud chuka hai.\nAbhishek|Naam se toh main waise bhi aa jaata hoon. Code barbaad mat karo.','He has already turned round.\nAbhishek|I come for my name anyway. Don’t waste the password.']}),
      A(['Baith kar khaao','Sit down and eat'],'list',{if:{any:['c10_code','c10_name']}})
    ]}),

  S('list',{time:'23:40',place:['Dadar, tumhara ghar','Dadar, your flat'],art:'dadar',mood:'night',title:['~Khata ka vaada','~Khata’s promise'],
    play:{type:'chat',with:'khata',lines:[
      ['~Khata|Kal. 4. Narmada Salunke. 4 March.','~Khata|Tomorrow. 4. Narmada Salunke. 4 March.'],
      ['Mysa|Agar woh kal police ko sab likh kar de de?','Mysa|What if she gives the police everything in writing tomorrow?'],
      ['~Khata|Niyam 2. Naam kat jaata hai.','~Khata|Rule 2. The name comes off.'],
      ['Mysa|Aur phir koi use haath nahi lagaayega?','Mysa|And after that nobody touches her?'],
      ['~Khata|Naam kata toh koi haath nahi. Darj.','~Khata|Name off, hands off. Recorded.']
    ]},
    goal:['Ye vaada pakka karo.','Pin that promise down.'],
    actions:[
      A(['“Ye main yaad rakhungi.”','“I’ll hold you to that.”'],'p2',{set:'c10_vow',note:'vaada'}),
      A(['“Aur agar koi tumhari na sune?”','“And if somebody doesn’t listen to you?”'],'p2',{set:'c10_doubt',note:'vaada',toast:['~Khata ne padh liya. Jawaab nahi aaya.','~Khata has read it. No answer.']})
    ]}),

  // ======================= 2 · the room
  S('p2',{part:2,at:1,art:{art:'view10_1',x:84,y:30,zoom:1.15},jump:['Saturday, subah: ek kamra','Saturday morning: one room'],title:['Ek kamra, ek darwaaza','One room, one door'],
    ask:['Khatra is kamre mein kis raaste se aa sakta hai?','How could danger get into this room?'],
    text:[
      ['4 March. Tumhare do kaam hain.','4 March. You have two jobs.'],
      ['Ek: 19:00 se pehle Revaa ka sach likh kar police ko do, taaki naam kate.','One: get Revaa’s truth to the police in writing before 19:00, so her name comes off.'],
      ['Do: Kadam ke ghar ka woh kamra band karo jahan se Live hoga.','Two: seal the room in Kadam’s flat where she’ll go live.']
    ],actions:[A(['Kamra dekho','See the room'],'window')]}),

  S('window',{time:'06:20',day:1,place:worli,mood:'quiet',title:['Andar kaise aa sakte hain?','How would you get in?'],
    text:[['Kadam|06:20. Darwaaza ek. Khidki ek. Baaki aap dekhiye.','Kadam|06:20. One door. One window. You check the rest.']],
    goal:['Torch ghumao. Andar aane ke teen raaste dhoondho.','Move the torch. Find three ways in.'],
    hints:[['Jo cheez band dikhti hai, zaroori nahi ki band ho.','Not everything that looks shut is shut.'],['Khidki ki kundi dekho, bahar girta paani dekho, aur baayein kinaare ka parda.','Look at the shutter’s bolt, the water falling outside, and the curtain on the left.']],
    play:{type:'search',art:{art:'view10_1'},finds:[
      {x:39,y:71,r:8,must:true,name:['Kundi','The bolt'],say:['Kundi dheeli hai. Ek dhakka aur khidki khul jaayegi.','The bolt is loose. One push and the window opens.']},
      {x:81,y:34,r:9,must:true,name:['Chhat','The roof'],say:['Upar koi kapde nichod raha hai. Matlab chhat par koi bhi jaa sakta hai.','Someone’s wringing out washing up there. So anybody can get onto the roof.']},
      {x:8,y:52,r:9,must:true,name:['Parda','The curtain'],say:['Iske peeche ek aadmi aaram se khada ho sakta hai.','A man could stand behind this and never be seen.']},
      {x:44.6,y:41.5,r:4,secret:true,name:['Ek jali hui khidki','One lit window'],say:['Saamne ek ladki akeli naach rahi hai.\nKadam|06:24. Sai. Aaj 19:00 par uska bhi dance hai.','Across the way a girl is dancing on her own.\nKadam|06:24. Sai. Her dance is at 19:00 today too.']}
    ],miss:['Yahan se koi nahi aa sakta.','Nobody’s getting in there.']},
    win:A(['Teeno band karwao','Get all three shut'],'sort',{learn:['Nayi kundi lagegi, chhat par taala, parda hatega. Bahar se aane ka ab ek hi raasta hai: darwaaza.','New bolt, padlock on the roof, curtain down. From outside there’s only one way in now: the door.']})}),

  S('sort',{time:'06:40',day:1,place:worli,art:{art:'phoneIra',x:6,y:16,zoom:2.5},mood:'quiet',title:['Kya andar, kya bahar?','What goes in?'],
    text:[['Tambe|Madam, fans ne phool bheje hain. Chaar tokri. Aur Maa ji ka dabba bhi aaya hai.','Tambe|Madam, the fans sent flowers. Four baskets. And your mother has sent food.']],
    goal:['Baayein andar, daayein bahar. Kamre mein kya jaayega?','Left is in, right is out. What goes into that room?'],
    hints:[['Jo cheez check nahi ho sakti, woh bahar.','If you can’t check it, it stays out.'],['Revaa ko bolne ke liye kya chahiye: phone, light, paani, glass. Baaki sab bahar.','What she needs to speak: phone, light, water, glass. Everything else stays out.']],
    play:{type:'sort',left:['Andar','In'],right:['Bahar','Out'],cards:[
      {t:['Fans ke phool, chaar tokri','Flowers from fans, four baskets'],side:'right',why:['Phoolon mein kya hai, kaun dekhega?','And who’s going to check what’s in them?']},
      {t:['Revaa ka phone, Live isi se hoga','Revaa’s phone, for the live'],side:'left',why:['Iske bina Live hoga kaise?','How does she go live without it?']},
      {t:['Maa ka bheja hua dabba','The food your mother sent'],side:'right',why:['Maa ka dabba bhi nahi. Unhe tum samjhaana.','Not even Maa’s food. You can explain that to her.']},
      {t:['Seal band dibbe se ek naya glass','One new glass from a sealed box'],side:'left',why:['Purane se behtar hai. Ise kisi ne chhua bhi nahi.','Better than an old one. Nobody has touched it.']},
      {t:['Ira ka bag, phone aur pen','Ira’s bag, phone and pen'],side:'right',why:['Niyam sab par. Ira ne khud bola, “Ma’am, pehle mera.”','Same rule for everybody. Ira said so herself: “Mine first, ma’am.”']},
      {t:['Kadam ki rasoi ka ubla paani, band jug mein','Boiled water from Kadam’s kitchen, in a closed jug'],side:'left',why:['Bolte bolte gala sookhega. Bahar ka paani mangwaogi?','Her throat will go dry. Would you rather send out for water?']},
      {t:['Stand wali badi light','The big light on a stand'],side:'left',why:['Andhere mein uska chehra kaun dekhega?','Who’s going to see her face in the dark?']}
    ]},
    win:A(['Kamre ka plan banao','Draw up the plan'],'room',{learn:['Kamre mein sirf chaar cheezein: phone, light, jug, ek naya glass. Bahar se ek pin bhi nahi.','Only four things in the room: phone, light, jug, one new glass. Not so much as a pin from outside.']})}),

  S('room',{time:'07:00',day:1,place:worli,mood:'quiet',title:['Kaun kahan khada hoga?','Who stands where?'],
    text:[['Kadam|07:00. Mere paas do aadmi hain. Main teesra. Jagah chaar hain.','Kadam|07:00. I have two men. I’m the third. There are four posts.']],
    goal:['Har jagah ek aadmi rakho, phir plan test karo. Ched kahan hai?','Put one person on each post, then test the plan. Where’s the hole?'],
    hints:[['Har aadmi apni baat mein bata raha hai ki woh kya achha karta hai.','Each of them tells you what he’s good at.'],['Teen jagah police. Light ka stand tedha hai: use dono haath chahiye. Police ka koi bacha nahi.','Three posts go to the police. The light needs two hands, and you’re out of policemen.']],
    play:{type:'c10_room',tall:true,
      tip:['Ek aadmi chuno, phir uski jagah chhuo','Pick a person, then tap a post'],test:['Plan test karo','Test the plan'],
      posts:[{id:'door',x:85,y:60,t:['Darwaaza','Door']},{id:'roof',x:42,y:10,t:['Chhat','Roof']},{id:'jug',x:28,y:42,t:['Paani','Water']},{id:'light',x:19,y:69,t:['Light, stand tedha','Light, bent stand']}],
      after:{from:'door',x:45,y:66,t:['19:00 · Ira','19:00 · Ira']},
      people:[
        {id:'tambe',post:'jug',line:['Tambe|Main toh din bhar sabko paani hi poochhta hoon.','Tambe|All I do is offer people water, all day long.']},
        {id:'kadam',post:'door',line:['Kadam|07:01. Aane wale ka chehra pehle main dekhunga.','Kadam|07:01. I see every face before it comes in.']},
        {id:'abhishek',post:'light',line:['Abhishek|Film school mein bas yahi sikhaaya tha: “Light pakad.”','Abhishek|All film school taught me was, “Hold the light.”']},
        {id:'shinde',post:'roof',line:['Shinde|Chhat 14 kadam lambi hai. Naap li.','Shinde|The roof is 14 steps long. I measured it.']}
      ],
      tests:[
        {post:'door',t:['Darwaaze se: Kadam ne rok liya.','By the door: Kadam stops them.'],bad:['Darwaaze se: seedha andar. Chehre sirf Kadam pehchaante hain.','By the door: straight in. Only Kadam knows who’s who.']},
        {post:'roof',t:['Chhat se: Shinde ne rok liya.','By the roof: Shinde stops them.'],bad:['Chhat se: khidki tak pahunch gaya. 14 kadam kisne naape the?','By the roof: down to the window. Who measured those 14 steps?']},
        {post:'jug',t:['Paani tak: Tambe beech mein hai.','For the water: Tambe’s in the way.'],bad:['Paani tak: kisi ne dekha hi nahi. Paani roz kaun deta hai?','For the water: nobody even noticed. Who hands out water every day?']},
        {post:'light',t:['Light: gir gayi, andhera. Abhishek ne pakad li.','The light: it falls, all dark. Abhishek catches it.'],bad:['Light: ek haath se nahi ruki. Do second poora andhera.','The light: one hand can’t hold it. Two seconds of pitch dark.']}
      ],fail:['Kadam|07:02. Plan mein ched hai. Phir se.','Kadam|07:02. There’s a hole in this plan. Again.'],
      sheet:plan,signsay:['Kadam|07:04. Plan aapka. Sign bhi aapka.','Kadam|07:04. Your plan. Your signature.'],signed:['Ye mera sign hai','That’s my signature'],again:['Phir se likho','Start again'],typed:['Bas mera naam likh do','Just write my name'],finger:['Ungli se sign karo','Sign with your finger']
    },
    win:A(['Plan Kadam ko do','Hand Kadam the plan'],'chair',{note:'plan',learn:['Darwaaze par Kadam, chhat par Shinde, paani par Tambe. Light par Abhishek: dono haath busy, toh woh kuch chhu hi nahi sakta.','Kadam on the door, Shinde on the roof, Tambe on the water. Abhishek on the light: both hands full, so he can’t touch a thing.']})}),

  S('chair',{time:'07:06',day:1,place:worli,art:'c10_chair',mood:'quiet',title:['Chhoti kursi','The little chair'],
    play:{type:'chat',with:'sai',head:['Sai · Kadam ke phone par','Sai · on Kadam’s phone'],lines:[
      ['Kadam|07:06. Revaa ko tumhari chhoti kursi chahiye.','Kadam|07:06. Revaa wants to borrow your little chair.'],
      ['Sai|MAT DO. KISKE LIYE CHAHIYE??','Sai|DON’T GIVE IT. WHO IS IT FOR??'],
      ['Revaa|Meri chhoti behen ke liye.','Revaa|My little sister.'],
      ['Sai|WOH AA RAHI HAI??','Sai|IS SHE COMING??'],
      ['Revaa|Nahi. Kursi khaali rahegi.','Revaa|No. The chair stays empty.'],
      ['Sai|KISI KE NA BAITHNE KE LIYE MERI KURSI CHAHIYE??','Sai|YOU WANT MY CHAIR FOR NOBODY TO SIT ON??']
    ]},
    goal:['Sai ko manao. Tum likho.','Talk Sai round. You type.'],
    actions:[
      A(['“Kisi ki jagah khaali rakhni ho, toh kursi chahiye.”','“To keep someone’s place, you need a chair.”'],'taste',{set:'c10_sai_place',bond:{sai:1}}),
      A(['“Bas aaj ke liye. Raat ko waapas. Vaada.”','“Just for today. Back tonight. Promise.”'],'taste',{set:'c10_sai_promise',toast:['Sai vaade ginti hai.','Sai keeps count of promises.']})
    ]}),

  S('taste',{time:'07:20',day:1,place:worli,art:'c10_jug',mood:'quiet',title:['Pehla ghoont','The first sip'],
    text:[
      ['Revaa|2016 ki pehli witness meri behen thi. Court mein maine use jhoothi bana diya.','Revaa|The first witness in 2016 was my sister. I made her the liar in that court.'],
      ['Revaa|Sameer meri beti ke liye gajar ki naav banaata hai. Kheere ka paal. Shaam ko poochhna, usne khaayi ya nahi.','Revaa|Sameer makes my girl boats out of carrots. Cucumber sails. Ask him tonight if she ate them.'],
      ['Kadam|07:20. Jug bhar gaya. Pehla ghoont kaun lega?','Kadam|07:20. Jug’s full. Who takes the first sip?']
    ],
    goal:['Is jug se sabse pehle kaun piyega?','Who drinks from this jug first?'],
    actions:[
      A(['Main. Sabke saamne.','Me. In front of everyone.'],'bet',{set:'c10_sip_me',bond:{revaa:1}}),
      A(['Tambe. Paani uski duty hai.','Tambe. The water is his job.'],'bet',{set:'c10_sip_tambe'})
    ]}),

  S('bet',{time:'07:30',day:1,place:worli,art:'c10_flat',mood:'quiet',title:['Ek band lifaafa','A sealed envelope'],
    text:[['Tambe|Paani theek hai. Biscuit hota toh aur theek hota.','Tambe|Water’s fine. With a biscuit it’d be finer.'],['Kadam|07:30. Lifaafe mein likhiye. Raat ko kholenge.','Kadam|07:30. Put it in an envelope. We open it tonight.']],
    variants:[{if:'c10_sip_me',text:[['Revaa|Counsel. Tumne ye mere liye piya.','Revaa|Counsel. You drank that for me.'],['Mysa|Thanda hai. Aur kuch nahi.','Mysa|It’s cold. That’s all it is.'],['Kadam|07:30. Lifaafe mein likhiye. Raat ko kholenge.','Kadam|07:30. Put it in an envelope. We open it tonight.']]}],
    play:{type:'bet',key:'C10_DANGER',options:[['Khidki ya chhat se','By the window or the roof'],['Paani ke jug mein','In the jug of water'],['Bahar ki bheed mein se','Out of the crowd outside'],['Jisko hum khud andar bhejenge','With someone we let in ourselves']],ask:['Sab band hai. Phir bhi khatra aaya, toh kaise aayega?','Everything is shut. If danger still gets in, how?'],seal:['Lifaafa band. Raat ko khulega.','Sealed. We open it tonight.']},
    win:A(['Lifaafa Kadam ko do','Give Kadam the envelope'],'p3')}),

  // ======================= 3 · three films, one stamp
  S('p3',{part:3,at:2,art:{art:'c10_stall',x:22,y:40},jump:['Saturday, 16:10: Ratan aur mohar','Saturday, 16:10: Ratan and the stamp'],title:['Mombatti pachaas ki','Candles, fifty rupees'],
    ask:['19:00 se pehle Revaa ka naam katega?','Will Revaa’s name come off before 19:00?'],
    text:[
      ['Revaa ke bayaan mein ek naam hai: producer Ratan Bhatia.','There’s a name in Revaa’s statement: the producer, Ratan Bhatia.'],
      ['Police poochhegi, teen film kis cheez ke badle di? Jawaab Ratan ke paas hai.','The police will ask what the three films were for. Ratan has the answer.'],
      ['Uske purane studio ke bahar Revaa ke hazaar fans jama hain. Ratan unhe mombatti bech raha hai.','A thousand of Revaa’s fans are outside his old studio. Ratan is selling them candles.']
    ],actions:[A(['Ratan ke paas jao','Go to Ratan'],'ratan')]}),

  S('ratan',{time:'16:10',day:1,place:studio,mood:'crowd',title:['“Teen film, teen alag sauda”','“Three films, three separate deals”'],
    text:[['Ratan|Aao beta. Mombatti pachaas ki. Tumhare liye chaalis.','Ratan|Come, beta. Candles are fifty. Forty for you.']],
    goal:['Ratan ki kaunsi baat jhooth hai? Zor do, phir saboot dikhao.','Which thing he says is a lie? Press him, then show the proof.'],
    hints:[['Woh paise ki baat kar raha hai. Tumhare paas paise ka kaagaz hai.','He’s talking about money. You have a piece of paper about money.'],['“Har film ka paisa uske sign par.” Raseed par kitni film ka paisa hai, aur kis din ka?','“Each one paid when she signed.” How many films does the receipt pay for, and on what day?']],
    play:{type:'confront',who:'ratan',art:{art:'c10_stall',x:100,y:50},lines:[
      {t:['Revaa achhi actress hai. Film mehnat se milti hai.','Revaa’s a fine actress. You get films by working hard.'],press:['Mysa|Audition kab hua tha?\nRatan|Stars ka audition nahi hota, beta. Nashta hota hai.','Mysa|When was the audition?\nRatan|Stars don’t audition, beta. They have breakfast.']},
      {t:['Teen film, teen alag sauda. Har film ka paisa uske sign par diya.','Three films, three separate deals. Each one paid when she signed it.'],press:['Mysa|Teeno ka alag alag?\nRatan|Alag din, alag cheque. Mera hisaab saaf hai.','Mysa|Each one separately?\nRatan|Different days, different cheques. I keep clean books.']},
      {t:['Us case se mera kya lena dena? Main film banaata hoon, beta.','What’s that court case to do with me? I make films, beta.'],press:['Mysa|Revaa ne us case mein jhooth bola tha.\nRatan|Actress hai. Line bolti hai.','Mysa|Revaa lied in that case.\nRatan|She’s an actress. She says lines.']},
      {t:['Purani baatein chhodo. Mombatti jalao, achha lagega.','Leave the old stories. Light a candle, you’ll feel better.'],press:['Mysa|Kiske liye?\nRatan|Jiske liye ye sab khareed rahe hain.','Mysa|Who for?\nRatan|Whoever they’re all buying them for.']}
    ],lie:1,cards:['jhooth','raseed','vaada','plan'],proof:'raseed',
    wrong:{
      jhooth:['Ratan|Ye toh usne court mein bola. Main us din court mein tha bhi nahi.','Ratan|She said that in court. I wasn’t even there that day.'],
      raseed:['Ratan|Raseed asli hai, beta. Par usse meri ye baat jhooth kaise hui?','Ratan|The receipt is real, beta. But how does it make that a lie?'],
      vaada:['Ratan|Anjaan number ki baaton mein mat aao. Mere naam ke aage bhi 9 March likha hai.','Ratan|Don’t listen to unknown numbers. It has me down for 9 March as well.'],
      plan:['Ratan|Ye kya, kamre ka naksha? Set achha hai. Kiska paisa laga hai?','Ratan|What’s this, a floor plan? Nice set. Who’s paying for it?']
    },
    miss:['Ratan|Isse kya hota hai, beta? Mombatti loge?','Ratan|And what does that prove, beta? Candle?'],
    win:[
      ['Mysa|Teeno film ka paisa 24 February ko. Do film tab sign bhi nahi hui thin.','Mysa|All three films, paid on 24 February. Two of them weren’t even signed.'],
      ['Ratan|Achha, ek saath diya. Uske kaam par bharosa tha.','Ratan|Fine, I paid it all at once. I believed in her work.']
    ]},
    win:A(['Phir se zor do','Press him again'],'ratan2',{head:['Ek jhooth gaya','One lie down'],learn:['Paisa ek hi din diya tha, ye usne maan liya. Kis cheez ke liye, ye abhi bhi chhupa raha hai.','He admits he paid it all in one day. What it was for, he’s still hiding.']})}),

  S('ratan2',{time:'16:19',day:1,place:studio,mood:'crowd',title:['Ek baat zyada','One word too many'],
    text:[['Ratan|Mombatti pighal rahi hai, beta. Jaldi bolo.','Ratan|My candles are melting, beta. Make it quick.']],
    goal:['Usne kuch aisa bola jo use pata nahi hona chahiye. Kaunsa kaagaz dikhaogi?','He’s said something he shouldn’t know. Which paper shows it?'],
    hints:[['Har line par zor do. Kis line mein woh kisi ke ghar waalon ki baat karta hai?','Press every line. In which one does he mention family?'],['Court ke kaagaz par pehli witness ka naam kaala hai. Toh use kaise pata woh kaun thi?','On the court paper the first witness’s name is blacked out. So how does he know who she was?']],
    play:{type:'confront',who:'ratan',art:{art:'c10_stall',x:58,y:92,zoom:1.9},lines:[
      {t:['Bharosa hai beta. Naye logon ko main hi toh mauka deta hoon.','It’s faith, beta. I’m the one who gives new faces a chance.'],press:['Mysa|Kitne naye logon ko teen film mili?\nRatan|Ek ko.','Mysa|How many new faces got three films?\nRatan|One.']},
      {t:['Court kachehri mera kaam nahi. Main wahan gaya bhi nahi.','Courts aren’t my line. I never even went.'],press:['Mysa|Kisi ne bataya toh hoga wahan kya hua.\nRatan|Akhbaar padhta hoon, beta.','Mysa|Somebody must have told you what happened.\nRatan|I read the papers, beta.']},
      {t:['Kisne kya bola, mujhe kya pata? Main uski behen ko jaanta bhi nahi.','How would I know who said what? I don’t even know her sister.'],press:['Mysa|Kaunsi behen?\nRatan|Wahi, jo pehle boli thi. Umar ho gayi hai, beta.','Mysa|What sister?\nRatan|The one who spoke first. I’m getting old, beta.']},
      {t:['Revaa khush hai, main khush hoon. Tum kyun pareshan ho?','Revaa’s happy, I’m happy. Why are you upset?'],press:['Mysa|Revaa khush nahi hai.\nRatan|Teen film ke baad koi khush nahi rehta.','Mysa|Revaa isn’t happy.\nRatan|Nobody is, after three films.']}
    ],lie:2,cards:['raseed','jhooth','plan','vaada'],proof:'jhooth',
    wrong:{
      raseed:['Ratan|Ye toh dikha chuki ho. Ek hi trick do baar?','Ratan|You’ve shown me that one. Same trick twice?'],
      vaada:['Ratan|Anjaan number ki baaton mein mat aao. Mere naam ke aage bhi 9 March likha hai.','Ratan|Don’t listen to unknown numbers. It has me down for 9 March as well.'],
      plan:['Ratan|Ye kya, kamre ka naksha? Set achha hai. Kiska paisa laga hai?','Ratan|What’s this, a floor plan? Nice set. Who’s paying for it?'],
      jhooth:['Ratan|Haan, ye usne court mein bola tha. Toh?','Ratan|Yes, that’s what she said in court. So?']
    },
    miss:['Ratan|Isse kya hota hai, beta? Mombatti loge?','Ratan|And what does that prove, beta? Candle?'],
    win:[
      ['Mysa|Yahan naam kaala hai. Woh Revaa ki behen thi, ye humein aaj subah pata chala.','Mysa|The name’s blacked out here. We only learned this morning that she was Revaa’s sister.'],
      ['Mysa|Tumhe 2016 se pata hai. Teen film kis cheez ki keemat thi?','Mysa|You’ve known since 2016. What were the three films for?'],
      ['Ratan|Jhooth toh usne muft mein bola tha, beta. Maine uski behen ki chup khareedi thi.','Ratan|The lie she told for free, beta. What I paid for was her sister’s silence.'],
      ['Ratan|Poora paisa diya. Maal aaj tak nahi aaya.','Ratan|Paid in full. Never got delivery.']
    ]},
    win:A(['Kaagaz samet lo','Gather up your papers'],'worse',{learn:['Ratan ne teen film di taaki Revaa apni behen se case waapas karwaaye. Behen ne mana kar diya tha.','Ratan gave her three films so she’d make her sister drop the case. The sister said no.']})}),

  S('worse',{time:'16:24',day:1,place:studio,mood:'tense',sfx:'sting',title:['“Taali kisne bajaayi thi, beta?”','“And who held the clapper, beta?”'],
    art:{screen:{head:['Ratan ka phone','Ratan’s phone'],sub:['24 February 2016','24 February 2016'],lines:[['Ratan|Revaa ne haan kar di. Bataun kis baat par?','Ratan|Revaa said yes. Shall I tell you to what?'],['Mysa|Mujhe mat batao.','Mysa|Don’t tell me.']]}},
    text:[
      ['Ratan|Main us din bata raha tha. Dekho, tumne kya likha.','Ratan|I was going to tell you that day. Look what you wrote.'],
      ['Ratan|Pehle din ki photo bhi hai. Taali tumhare haath mein.','Ratan|I have the photo from day one too. Your hand on the clapper.'],
      ['Ratan|Bayaan se mera naam hatwa do. Photo daraaz mein rahegi.','Ratan|Get my name out of that statement. The photo stays in my drawer.']
    ],
    goal:['Ye photo tumhara office chheen sakti hai. Kya bologi?','That photo could cost you your office. What do you say?'],
    actions:[
      A(['“Chhaap do. Haath mera hi hai.”','“Print it. That is my hand.”'],'ink',{set:'c10_print',bond:{revaa:1}}),
      A(['“Revaa se poochhungi.”','“I’ll ask Revaa.”'],'ink',{set:'c10_asked',bond:{revaa:-1},toast:['Ratan hansa. Aadhi haan woh door se pehchaan leta hai.','Ratan smiles. He knows half a yes when he hears one.']})
    ]}),

  S('ink',{time:'17:20',day:1,place:worli,mood:'quiet',title:['Kaali line tumhari hai','The black ink is yours'],
    text:[
      ['Revaa|Ratan ka phone aaya tha. Bola, tumne use mana kar diya. Pehli baar.','Revaa|Ratan rang. He says you turned him down. That’s a first.'],
      ['Revaa|Aur mere bayaan par ye kaala kisne kiya?','Revaa|And who blacked out my statement?'],
      ['Mysa|Maine. Aadat hai.','Mysa|I did. Habit.'],
      ['Revaa|Mujhe apne shabd waapas chahiye. Bewakoof waale bhi.','Revaa|I want my own words back. Even the stupid ones.']
    ],
    variants:[{if:'c10_asked',text:[
      ['Revaa|Usne kaha mujhse poochho, aur tum poochhne aa gayi. Uska naam rahega, Counsel.','Revaa|He told you to ask me, and here you are, asking. His name stays, Counsel.'],
      ['Revaa|Aur mere bayaan par ye kaala kisne kiya?','Revaa|And who blacked out my statement?'],
      ['Mysa|Maine. Aadat hai.','Mysa|I did. Habit.'],
      ['Revaa|Mujhe apne shabd waapas chahiye. Bewakoof waale bhi.','Revaa|I want my own words back. Even the stupid ones.']
    ]}],
    goal:['Ye teen line tumne mitaayi thin. Ragad kar waapas lao.','You blacked out these three lines. Rub the ink off.'],
    hints:[['Kaali patti par ungli aage peeche chalao.','Rub your finger back and forth over the black strips.'],['Teeno pattiyan saaf karni hain.','All three strips have to come clean.']],
    play:{type:'redact',paper:statement,hide:[1,2,6]},
    win:A(['Copy police ke liye rakho','Take the copy for the police'],'stamp',{note:'bayaan',learn:['Behen “apni marzi se” nahi ruki thi. Woh Revaa ko wahan akela nahi chhodna chahti thi.','Her sister didn’t “choose to stay”. She wouldn’t leave Revaa there alone.']})}),

  S('stamp',{time:'18:29',day:1,place:['Unit 9, khidki 2','Unit 9, window 2'],mood:'tense',title:['Ek mohar','One stamp'],
    art:{paper:{style:'form',head:['UNIT 9 · JAMA','UNIT 9 · RECEIVED'],lines:[['Narmada Salunke ka bayaan','Statement of Narmada Salunke'],['Saath mein: Ratan ki raseed','Attached: Ratan’s receipt'],['Laayi: M. Sahay','Brought in by: M. Sahay'],['Waqt: 18:30','Time: 18:30']]}},
    text:[['Clerk|Madam, mohar aap maar do. Chhe baje ke baad mera haath kaanpta hai.','Clerk|Madam, you stamp it. My hand shakes after six o’clock.'],['Yahi mohar uska naam kaategi.','This is the stamp that takes her name off.']],
    goal:['Mohar theek 18:30 par giraao.','Bring the stamp down at exactly 18:30.'],
    hints:[['Nishaan beech ki patti mein aaye, tab dabao.','Press when the marker is inside the band.'],['Har galti par patti thodi chaudi hoti hai.','The band gets a little wider each time you miss.']],
    play:{type:'beat',zone:[.42,.58],speed:1.15,label:['18:30','18:30'],button:['Mohar maaro','Stamp it'],miss:['Clerk|Tirchhi lagi, madam. Mere jaisi.','Clerk|Crooked, madam. Just like mine.']},
    win:A(['Raseed group mein bhejo','Send the receipt to the group'],'struck',{learn:['18:30. Uska poora sach police ke paas hai. Niyam 2 poora hua.','18:30. The police have the whole truth from her. Rule 2 is met.']})}),

  S('struck',{time:'18:30',day:1,threat:null,place:['Court Room 6','Court Room 6'],mood:'quiet',slam:['NAAM KATA','NAME STRUCK OFF'],title:['Naam kat gaya','Her name is off'],
    art:{paper:{style:'register',head:['~KHATA · LIST','~KHATA · LIST'],lines:[['3. Lata Pawar','3. Lata Pawar'],['4. Narmada Salunke · 4 March','4. Narmada Salunke · 4 March'],['5. Ratan Bhatia · 9 March','5. Ratan Bhatia · 9 March'],['6. Mysa Sahay · 9 March, 21:00','6. Mysa Sahay · 9 March, 21:00']],strike:[0,1]}},
    play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[['Mysa|Police ki raseed. 18:30. Usne sab likh kar de diya.','Mysa|Police receipt. 18:30. She’s given them everything in writing.'],L1,L2]},
    variants:[{if:'KUNAL_WROTE',play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[['Mysa|Police ki raseed. 18:30. Usne sab likh kar de diya.','Mysa|Police receipt. 18:30. She’s given them everything in writing.'],L1,['Kunal|mera bhi aise hi kata tha. main abhi bhi zinda hoon 😂','Kunal|that’s how mine came off. still alive over here 😂'],L2]}}],
    actions:[A(['Screenshot lo. Message badal raha hai.','Screenshot. The message is changing.'],'badi')]}),

  S('badi',{time:'18:31',day:1,threat:null,place:['Court Room 6','Court Room 6'],mood:'quiet',title:['Do second ka farq','Two seconds apart'],
    text:[['Mysa|~Khata kabhi kuch badalta nahi. Aaj kyun?','Mysa|~Khata never edits anything. Why now?']],
    goal:['Dono screenshot dekho. Kya badla? Us par ungli rakho.','Look at both screenshots. What changed? Tap it.'],
    hints:[['Naam kaatne waali line wahi hai. Uske neeche dekho.','The line striking the name is the same. Look below it.'],['Pehle Revaa ko kya kaha tha? Baad mein kya?','What did it call Revaa first? And afterwards?']],
    play:{type:'spot',a:{label:['18:30:41','18:30:41'],art:{screen:{head:['Court Room 6','Court Room 6'],sub:['18:30:41','18:30:41'],lines:[L1,L2]}}},b:{label:['18:30:43','18:30:43'],art:{screen:{head:['Court Room 6','Court Room 6'],sub:['18:30:43','18:30:43'],lines:[L1,L3]}}},
      spots:[{x:63,y:9,r:8,why:['Sirf do second guzre. Waqt nahi, shabd dekho.','Only two seconds went by. Read the words, not the clock.']},{x:46,y:46,r:8,why:['Ye line dono mein ek jaisi hai.','That line is the same in both.']},{x:46,y:83,r:14,ok:true}],need:1,miss:['Yahan kuch nahi badla.','Nothing changed there.']},
    win:A(['Dono screenshot Kadam ko bhejo','Send both to Kadam'],'relief',{note:'badidi',learn:['Do second ke liye ~Khata ne Revaa ko “Badi Di” likha, phir mita diya. Koi court kisi ko didi nahi bolta.','For two seconds ~Khata called Revaa “Badi Di”: big sister. Then wiped it. Courts don’t have big sisters.']})}),

  S('relief',{time:'18:32',day:1,threat:null,place:['Unit 9 ke bahar','Outside Unit 9'],art:'c10_boat',mood:'quiet',title:['Kheere ka paal','A cucumber sail'],
    text:[['Sameer|Gajar ki naav khaa li. Paal nahi chhua. Bolti hai, Mummy ke liye hai.','Sameer|She ate the boats. Won’t touch the sails. Says they’re for Mummy.']],
    play:{type:'chat',with:'revaa',lines:[
      ['Mysa|Naam kat gaya. Tum azaad ho. Live chhod dein?','Mysa|Your name’s off. You’re free. Shall we drop the live?'],
      ['Revaa|Naam list se kata hai. Jhooth ab bhi court mein pada hai.','Revaa|It’s off the list. The lie is still sitting in that court.'],
      ['Revaa|Sameer ne kuch bola? Usne paal khaaya?','Revaa|Did Sameer say anything? Did she eat the sails?']
    ]},
    variants:[{if:'c10_stop',play:{type:'chat',with:'revaa',lines:[
      ['Mysa|Naam kat gaya. Tum azaad ho. Live chhod dein?','Mysa|Your name’s off. You’re free. Shall we drop the live?'],
      ['Revaa|Kal bhi yahi bola tha, “mat karo.” Camera doosra take deta hai, Counsel. Behen nahi degi.','Revaa|You said “don’t” yesterday too. A camera gives you another take, Counsel. My sister won’t.'],
      ['Revaa|Sameer ne kuch bola? Usne paal khaaya?','Revaa|Did Sameer say anything? Did she eat the sails?']
    ]}}],
    goal:['Beti ne paal Mummy ke liye bacha kar rakhe hain. Kya bologi?','Her girl is saving the sails for her. What do you say?'],
    actions:[
      A(['“Nahi. Tumhare liye rakhe hain.”','“No. She’s saving them for you.”'],'p4',{set:'c10_sail_true',bond:{revaa:1}}),
      A(['“Haan. Sabse pehle.”','“Yes. First thing.”'],'p4',{set:'c10_sail_lie'})
    ]}),

  // ======================= 4 · live
  S('p4',{part:4,at:3,art:{art:'view10_1',x:44.6,y:41.6,zoom:2.6,tint:'night'},jump:['Saturday, 18:40: Live','Saturday, 18:40: live'],title:['Bees minute','Twenty minutes'],
    ask:['19:00 tak us kamre mein kaun jaa sakta hai?','Who can get into that room before 19:00?'],
    text:[
      ['Revaa|Thank you. Bas yahi sunna tha. Ab tum sabko silent par daal rahi hoon.','Revaa|Thank you. That’s all I wanted to hear. I’m putting you all on silent now.'],
      ['Naam kat chuka hai. Kamra band hai. Paani par pehra hai.','Her name is off. The room is shut. The water is guarded.'],
      ['Tum taxi mein ho. Bas studio tak jaogi, kamre mein nahi. Revaa ne kaha: “Tum saamne rahi toh main tumhare liye bolungi.”','You’re in a taxi. You’ll go as far as the studio, not the room. Revaa’s one rule: “If you’re in front of me, I’ll be saying it for you.”']
    ],
    variants:[{if:'c10_sail_true',text:[
      ['Revaa|Toh mujhe ghar jaana padega. Usse bolna, paal fridge mein rakhe.','Revaa|Then I’ll have to go home. Tell her to put them in the fridge.'],
      ['Naam kat chuka hai. Kamra band hai. Paani par pehra hai.','Her name is off. The room is shut. The water is guarded.'],
      ['Tum taxi mein ho. Bas studio tak jaogi, kamre mein nahi. Revaa ne kaha: “Tum saamne rahi toh main tumhare liye bolungi.”','You’re in a taxi. You’ll go as far as the studio, not the room. Revaa’s one rule: “If you’re in front of me, I’ll be saying it for you.”']
    ]}],
    actions:[A(['Kamre mein call karo','Call the room'],'lamp')]}),

  S('lamp',{time:'18:46',day:1,threat:live,place:['Taxi, Worli ke raaste','Taxi, on the way to Worli'],art:'c10_lamp',mood:'crowd',title:['“Ab stand main hoon”','“I’m the stand now”'],
    play:{type:'call',with:'abhishek',lines:[
      ['Abhishek|Light do baar gir chuki hai. Ab iska stand main hoon.','Abhishek|The light’s fallen over twice. I’m the stand now.'],
      ['Abhishek|Haath jal raha tha, toh kalai par kapda baandh liya. Fashion: ek star.','Abhishek|It was burning my hand, so I’ve tied a cloth round my wrist. Fashion: one star.'],
      ['Abhishek|Revaa ji ko ek baat bataani thi. Boli, “Baad mein.”','Abhishek|I had something to tell Revaa. She said, “After.”'],
      ['Kadam|18:48. DCP ka order. Studio par bheed control mein nahi hai. Mujhe wahan bulaya hai.','Kadam|18:48. DCP’s order. The studio crowd is out of hand. He wants me there.'],
      ['Kadam|Andar Tambe hai. Seedhi par Shinde.','Kadam|Tambe stays inside. Shinde’s on the stairs.']
    ]},
    goal:['Kadam darwaaza chhod rahe hain. Rokogi?','Kadam is leaving the door. Do you stop him?'],
    actions:[
      A(['“Order todiye. Darwaaze par rahiye.”','“Break the order. Stay on that door.”'],'sound',{set:'c10_kadam_stay',note:'patta',bond:{kadam:-1},toast:['Kadam aaj pehli baar DCP ki nahi sunenge.','Kadam has never disobeyed the DCP before.']}),
      A(['“Jaaiye. Naam kat chuka hai.”','“Go. Her name is off the list.”'],'sound',{set:'c10_kadam_go',note:'patta',bond:{kadam:1}})
    ]}),

  S('sound',{time:'18:52',day:1,threat:live,place:studio,art:{art:'view10_1',x:88,y:6,zoom:2.4,tint:'night'},mood:'tense',title:['Kamre ki awaazein','Listening to the room'],
    text:[['Kadam|18:50. Studio par hoon. Aap mujhe dikh rahi hain.','Kadam|18:50. At the studio. I can see you.'],['Tambe ne kamre mein ek phone chalu chhod diya hai. Tum sab sun sakti ho.','Tambe has left a phone on in the room. You can hear everything.']],
    variants:[{if:'c10_kadam_stay',text:[['Kadam|18:50. Darwaaze par hoon. Order kal dekhunga.','Kadam|18:50. I’m on the door. I’ll deal with the order tomorrow.'],['Tambe ne kamre mein ek phone chalu chhod diya hai. Tum sab sun sakti ho.','Tambe has left a phone on in the room. You can hear everything.']]}],
    goal:['Ek awaaz wahan nahi honi chahiye. Kaunsi?','One sound shouldn’t be there. Which one?'],
    hints:[['Subah tumne kya kya band karwaya tha?','What did you have shut this morning?'],['Chhat par taala hai. Toh upar se koi awaaz aani hi nahi chahiye.','The roof is padlocked. So nothing should be coming from above.']],
    play:{type:'listen',len:14,marks:[
      {at:1.6,kind:'door',t:['Andar ka darwaaza band hua','The inside door shutting']},
      {at:4.1,kind:'click',t:['Tambe ne khaali glass mez par rakha','Tambe putting the empty glass on the table']},
      {at:6.7,kind:'step',loud:.45,t:['Dhap, dhap. Upar kahin.','Thud, thud. Somewhere above.']},
      {at:9.2,kind:'voice',t:['Revaa hansi. Abhishek ne kuch bola hoga.','Revaa laughing. Abhishek must have said something.']},
      {at:11.8,kind:'water',t:['Khidki ke bahar paani tapak raha hai','Water dripping outside the window']}
    ],ok:[2],why:{
      0:['Shinde ne darwaaza teen baar check kiya hai.','Shinde has checked that door three times.'],
      1:['Ye wahi naya glass hai. Khaali. Tambe ke haath se.','That’s the new glass. Empty. Straight from Tambe’s hand.'],
      3:['Use hansne do.','Let her laugh.'],
      4:['Woh toh subah se tapak raha hai.','That’s been dripping since morning.']
    },miss:['Ye awaaz theek hai.','That sound belongs there.']},
    win:A(['Saans lo','Breathe out'],'ira',{learn:['Chhat par do ladke the. Revaa ko dekhne taala kood kar aaye the. Shinde ne utaar diya. Aur kuch nahi.','Two boys on the roof. They’d climbed past the padlock to see Revaa. Shinde got them down. Nothing else.']})}),

  S('ira',{time:'18:57',day:1,threat:live,place:studio,art:{face:'ira'},mood:'tense',title:['Khaali haath','Empty hands'],
    play:{type:'chat',with:'ira',lines:[
      ['Ira|Ma’am','Ira|Ma’am'],
      ['Ira|Bag, pen, sab jama kar diya. Ab phone doongi. Haath khaali hain.','Ira|Bag, pen, all handed in. Phone’s next. My hands are empty.'],
      ['Ira|Neeche ke captions Mugdha type kar rahi hai. Aapki taraf se thank you bol diya.','Ira|Mugdha is typing the captions. I’ve thanked her from you.'],
      ['Ira|Bheed mein do log behosh ho rahe the. Sabko paani bhijwa diya hai.','Ira|Two people nearly fainted in the crowd. I’ve had water sent round to everyone.'],
      ['Ira|Aapne subah se kuch nahi khaaya. Aapke bag ki bahar wali jeb mein biscuit hai.','Ira|You haven’t eaten since morning. There are biscuits in the outside pocket of your bag.']
    ]},
    goal:['Teen minute hain. Usse kya kahogi?','Three minutes left. What do you say to her?'],
    actions:[
      A(['“Darr lag raha hai?”','“Are you scared?”'],'live',{set:'c10_ira_scared'}),
      A(['“Uske paas rehna.”','“Stay close to her.”'],'live',{set:'c10_ira_stay'})
    ]}),

  S('live',{time:'19:00',day:1,threat:null,place:studio,mood:'still',title:['Live','Live'],
    goal:['Phone dabaye rakho, network kamzor hai. Kamre par nazar rakho.','Keep your thumb on the phone, the signal is weak. Watch the room.'],
    play:{type:'c10_live',tall:true,sec:31,
      start:['Revaa Live aa rahi hai…','Revaa is going live…'],press:['Dabaye rakho','Keep holding'],lost:['Network gaya. Phir se dabao.','Signal lost. Press again.'],love:['Dil bhejo','Send a heart'],
      call:['Kadam ko call karo','Call Kadam'],ringing:['Ghanti jaa rahi hai…','Ringing…'],answer:['Kadam|Boliye.','Kadam|Go ahead.'],ended:['Live ended','Live ended'],
      speech:[
        {at:0,to:3.6,t:['Maine kaha tha, woh apni marzi se ruki thi.','I said she chose to stay.']},
        {at:5,to:7.4,t:['Maine jhooth bola.','I lied.']},
        {at:8,to:9.4,t:['Paani.','Water.']},
        {at:23,to:24.6,t:['Tu?','You?']}
      ],
      viewers:[[0,41208],[5,58900],[8,77041],[11,90312],[16,112006],[23,131450],[27,164200],[31,201778]],
      comments:[
        {at:0,who:'neha_w',t:['aa gayi aa gayi aa gayi','she’s here she’s here']},
        {at:.8,who:'worli_boy',t:['mombatti 50 ki thi yaar','candles were 50 rupees man']},
        {at:1.6,who:'anu.k',t:['❤️❤️❤️','❤️❤️❤️']},
        {at:2.4,who:'dadarwali',t:['kaun ruki thi?','who stayed?']},
        {at:3.2,who:'film_keeda',t:['light aankh mein lag rahi hai unki','that light’s right in her eyes']},
        {at:4.2,who:'neha_w',t:['ab theek hai','that’s better']},
        {at:5.3,who:'sunny_t',t:['KYA','WHAT']},
        {at:5.8,who:'lawgirl22',t:['court mein??','in COURT??']},
        {at:6.4,who:'anu.k',t:['2016 wala case hai ye','it’s the 2016 case']},
        {at:7,who:'mrs.pinto',t:['himmat chahiye iske liye','that takes guts']},
        {at:8.4,who:'tiffin_time',t:['paani do unko','give her water']},
        {at:8.9,who:'worli_boy',t:['PAANI DO KOI','SOMEBODY GET HER WATER']},
        {at:9.5,who:'film_keeda',t:['arre paani','water!!']},
        {at:10.3,who:'neha_w',t:['aa raha hai','it’s coming']},
        {at:11.3,who:'sunny_t',t:['light gayi','light’s gone']},
        {at:12,who:'dadarwali',t:['mera hi network hai kya','is it just my network']},
        {at:12.9,who:'anu.k',t:['hello??','hello??']},
        {at:14.2,who:'neha_w',t:['aa gayi','she’s back']},
        {at:16.6,who:'tiffin_time',t:['jisne paani diya usko ❤️','❤️ to whoever got the water']},
        {at:18.6,who:'mrs.pinto',t:['aaram se beta','take your time dear']},
        {at:20.2,who:'lawgirl22',t:['bolo na, aage?','go on, and then?']},
        {at:22,who:'worli_boy',t:['kise dekh rahi hai','who’s she looking at']},
        {at:25.4,who:'sunny_t',t:['???','???']},
        {at:26.2,who:'dadarwali',t:['acting hai na ye','she’s acting right']},
        {at:27.4,who:'anu.k',t:['koi hai wahan','is anyone there']},
        {at:28.6,who:'film_keeda',t:['ye acting nahi hai','this isn’t acting']}
      ]},
    win:A(['Kamre mein call karo','Call the room'],'after',{quiet:true,head:['Live ended','Live ended'],learn:['00:31. Usne apni line poori bol di thi.','00:31. She had finished her line.']})}),

  S('after',{time:'19:01',day:1,place:studio,art:{draw:'c10_frame',at:31},mood:'tense',title:['Ek minute baad','One minute later'],
    text:[['Kadam|19:01. Bheed mein se nikal raha hoon. Teen minute.','Kadam|19:01. Getting through the crowd. Three minutes.']],
    variants:[
      {if:'c10_kadam_stay',text:[['Kadam|19:01. Main darwaaze par tha. Chaar kadam door. Doctor andar hai.','Kadam|19:01. I was on the door. Four steps away. Doctor’s with her.']]},
      {if:'c10_ira_stay',play:irasaid(['Ira|Aapne kaha tha paas rehna. Main paas hi hoon. Unka haath pakda hai.','Ira|You told me to stay close. I’m right here. I’m holding her hand.'])}
    ],
    play:irasaid(['Ira|Aapne poochha tha, darr lag raha hai kya. Ab lag raha hai.','Ira|You asked if I was scared. I am now.']),
    goal:['Kahan jaogi?','Where do you go?'],
    actions:[
      A(['Sadak khulwao, gaadi nikaalo','Clear the road for the car'],'route',{set:'c10_road'}),
      A(['Upar, Revaa ke paas','Up the stairs, to Revaa'],'stairs',{set:'c10_up'})
    ]}),

  S('route',{time:'19:04',day:1,place:['Worli','Worli'],art:{art:'view04_1',x:18,y:64,zoom:1.7,tint:'cold'},mood:'tense',sfx:'siren',title:['Aspataal tak','To the hospital'],
    text:[['Ira|Studio gate par hazaar log hain, wahan se nahi.','Ira|There are a thousand people at the studio gate. Not that way.'],['Kadam|19:04. Naake par barricade. Pul par jaam.','Kadam|19:04. Barricade at the checkpost. The bridge is jammed.']],
    goal:['Gaadi ko aspataal tak pahunchao. Ek hi raasta khula hai.','Get the car to the hospital. Only one way is open.'],
    hints:[['Teen jagah band hain: studio gate, naaka, pul.','Three places are shut: the studio gate, the checkpost, the bridge.'],['Peeche ki gali se samundar wali sadak par niklo.','Take the back lane and come out on the sea road.']],
    play:{type:'route',nodes:[
      {id:'ghar',x:9,y:52,t:['Kadam ka ghar','Kadam’s flat']},{id:'gate',x:28,y:24,t:['Studio gate','Studio gate']},{id:'gali',x:27,y:78,t:['Peeche ki gali','Back lane']},
      {id:'naaka',x:47,y:52,t:['Naaka','Checkpost']},{id:'samundar',x:52,y:86,t:['Samundar wali sadak','Sea road']},{id:'pul',x:66,y:26,t:['Pul','Bridge']},{id:'mod',x:76,y:72,t:['Mandir ka mod','Temple corner']},{id:'aspataal',x:91,y:44,t:['Aspataal','Hospital']}
    ],edges:[['ghar','gate'],['ghar','gali'],['gate','naaka'],['gate','pul'],['gali','naaka'],['gali','samundar'],['naaka','pul'],['naaka','mod'],['samundar','mod'],['pul','aspataal'],['mod','aspataal']],
    path:['ghar','gali','samundar','mod','aspataal'],wrong:['Kadam|Wahan band hai. Doosra raasta.','Kadam|It’s shut that way. Try another.']},
    win:A(['Studio ke bahar ruko','Wait outside the studio'],'candle',{learn:['Gaadi 19:16 par aspataal pahunch gayi. Isse jaldi koi nahi pahuncha sakta tha.','The car reached the hospital at 19:16. Nobody could have got her there faster.']})}),

  S('stairs',{time:'19:05',day:1,place:worli,art:{art:'c10_landing',tint:'night',fx:'grain'},mood:'tense',title:['Darwaaze ke bahar','Outside the door'],
    text:[['Shinde|Andar nahi, madam. Unhe neeche le ja rahe hain.','Shinde|You can’t go in, madam. They’re taking her down.'],['Shinde|Sadak Ira madam ne khulwa di. Mere phone se. Chaar call mein.','Shinde|Ira madam got the road cleared. On my phone. Four calls.']],
    goal:['Yahan jo reh gaya hai, use dekho.','Look at what’s been left out here.'],
    spots:[
      H(23,72,['Chhoti kursi','The little chair'],null,{once:true,say:['Sai ki kursi. Live se do minute pehle Revaa ne bahar bhijwa di thi. Neeche kaagaz muda hai: “SA”.','Sai’s chair. Revaa had it sent out two minutes before the live. There’s a folded paper under one leg: “SA”.']}),
      H(55,83,['Jama kiya saamaan','Things handed in'],null,{once:true,say:['Ira ka bag, pen, phone. Har cheez par tag. Woh sach mein khaali haath andar gayi thi.','Ira’s bag, pen and phone, all tagged. She really did go in with empty hands.']}),
      H(78,13,['Chhat ka darwaaza','The roof door'],null,{once:true,secret:true,say:['Naya taala. Tumne subah jo jo kaha tha, sab kiya gaya tha.','A new padlock. Every single thing you asked for this morning was done.']})
    ],
    actions:[A(['Neeche sadak par jao','Go down to the road'],'candle')]}),

  S('candle',{time:'19:19',day:1,place:studio,art:{draw:'c10_flame'},mood:'still',title:['Ek mombatti','One candle'],
    text:[['Ek ladki ne apni mombatti tumhe pakda di. “Didi, ek minute.” Woh phone par apni maa ko dhoondh rahi hai.','A girl hands you her candle. “Hold this a minute?” She’s on the phone, looking for her mother.'],['Hawa samundar se aa rahi hai.','The wind is coming in off the sea.']],
    goal:['Lau bujhne mat do.','Don’t let the flame go out.'],
    play:{type:'hold',sec:11,label:['Haath se hawa roko','Shield it with your hand'],slip:['Lau kaanp gayi. Phir se.','The flame shook. Again.']},
    win:A(['Phone uthao','Answer the phone'],'news',{quiet:true,head:['19:43','19:43'],learn:['Ladki laut aayi. Usne Live ek jagah rok rakha hai. “Didi, ye haath kiska hai?” Tabhi tumhara phone baja.','The girl is back. She has the live paused on one frame. “Didi, whose hand is that?” Then your phone rings.']})}),

  S('news',{time:'19:43',day:1,place:studio,art:{draw:'c10_gate'},mood:'still',title:['19:43','19:43'],
    text:[['Kadam|19:43. Aspataal se phone tha.','Kadam|19:43. The hospital rang.'],['Kadam|Nahi rahin.','Kadam|She’s gone.'],['Tumhare peeche kisi ne apni mombatti bujha di. Phir ek aur ne.','Behind you someone blew out a candle. Then someone else did.']],
    spots:[H(82,80,['Bag ki bahar wali jeb','The outside pocket of your bag'],null,{secret:true,once:true,say:['Biscuit ka packet. Us par Ira ne pen se likha hai: “Khaa lijiyega.”','A packet of biscuits. Ira has written on it in pen: “Please eat these.”']})],
    actions:[A(['Group kholo','Open the group'],'p5')]}),

  // ======================= 5 · your own lie
  S('p5',{part:5,at:4,art:{art:'c10_carpet',x:46,y:40},
    jump:['Saturday, 19:46: tumhara jhooth','Saturday, 19:46: your own lie'],title:['Court ne nahi maara','The court didn’t do it'],ask:['Court ne nahi, toh phir kisne?','If not the court, then who?'],
    text:[
      ['Mysa|Tumne vaada kiya tha. “Naam kata toh koi haath nahi.”','Mysa|You promised. “Name off, hands off.”'],
      ['~Khata|Is court ne haath nahi lagaaya. Kisi aur ne lagaaya. Darj.','~Khata|This court did not touch her. Somebody else did. Recorded.'],
      ['Kamre ke teen log police ke paas hain: Tambe, Ira, Abhishek. 22:00 par DCP ek ko pakdenge.','The police are holding the three people from that room: Tambe, Ira, Abhishek. At 22:00 the DCP arrests one.']
    ],
    variants:[{if:'c10_doubt',text:[
      ['Mysa|Kal poochha tha maine. Agar koi tumhari na sune.','Mysa|I asked you yesterday. What if somebody doesn’t listen to you.'],
      ['~Khata|Kisi ne nahi suna. Darj.','~Khata|Somebody did not listen. Recorded.'],
      ['Kamre ke teen log police ke paas hain: Tambe, Ira, Abhishek. 22:00 par DCP ek ko pakdenge.','The police are holding the three people from that room: Tambe, Ira, Abhishek. At 22:00 the DCP arrests one.']
    ]}],
    actions:[A(['Ira ka message kholo','Open Ira’s message'],'asks')]}),

  S('asks',{time:'19:50',day:1,threat:dcp,place:studio,mood:'quiet',title:['Ek khaali jagah','A blank space'],
    art:{paper:{style:'form',head:['IRA DESHMUKH · SAWAAL','IRA DESHMUKH · QUESTIONS'],lines:[
      ['Aaj Revaa ko paani kisne diya? Maine.','Who gave Revaa the water today? I did.'],
      ['Kya Mysa Sahay ne 22 February ke paani ke baare mein aapse poochha tha?','Did Mysa Sahay ever ask you about the water on 22 February?'],
      ['________________','________________']
    ],mark:[2]}},
    text:[
      ['Ira|Is baar unhone mujhe dekha, ma’am. Boli, “Tu?” Bas itna.','Ira|She looked at me this time, ma’am. She said, “You?” That’s all.'],
      ['Ira|Aapne police ko likh kar diya hai ki poochha tha.','Ira|You’ve told the police in writing that you did ask.'],
      ['Ira|Maine jagah khaali chhodi hai. Aap jo bolengi, wahi likhungi.','Ira|I’ve left it blank. I’ll write whatever you tell me to.']
    ],
    goal:['Ira tumhare jhooth par sign karne ko taiyaar hai. Kya bologi?','Ira is ready to sign your lie. What do you tell her?'],
    timer:{sec:25,say:['Police pen waapas maang rahi hai','The police want their pen back'],goto:'retract',set:'c10_silent'},
    actions:[
      A(['“Sach likho. Maine nahi poochha tha.”','“Write the truth. I never asked.”'],'retract',{set:'c10_truth',bond:{ira:1}}),
      A(['“Likh do, poochha tha.”','“Write that I asked.”'],'retract',{set:'c10_askedlie',bond:{ira:-1}})
    ]}),

  S('retract',{time:'19:58',day:1,threat:dcp,place:['Worli, police van','Worli, police van'],mood:'tense',title:['Ab tumhari baari','Your turn'],
    text:[['Kadam|19:58. Ira ne likha: “Ma’am ne nahi poochha tha.” Ab aap.','Kadam|19:58. Ira wrote: “Ma’am never asked me.” Now you.']],
    variants:[{if:'c10_askedlie',text:[['Ira|Sorry, ma’am. Main nahi likh paayi. Revaa ji ne aaj hi toh apna jhooth waapas liya tha.','Ira|I’m sorry, ma’am. I couldn’t write it. Revaa took hers back only today.'],['Kadam|19:58. Usne sach likha. Ab aap.','Kadam|19:58. She wrote the truth. Now you.']]},
      {if:'c10_silent',text:[['Ira|Aap chup rahin, ma’am. Toh maine sach likh diya.','Ira|You didn’t say anything, ma’am. So I wrote the truth.'],['Kadam|19:58. Ab aap.','Kadam|19:58. Now you.']]}],
    goal:['Apna jhooth waapas lo. Kaunsi line police legi?','Take back your lie. Which line will the police accept?'],
    hints:[['Revaa ne kitne shabdon mein bola tha?','How many words did Revaa use?'],['Bahaana mat do. Wajah bhi mat do. Bas kya kiya, woh likho.','No excuse. No reason. Just what you did.']],
    play:{type:'lock',pad:'words',paper:lie9,label:['4 March. Neeche kya likhogi?','4 March. What do you write underneath?'],words:[
      ['“Shaayad poochhna reh gaya tha.”','“I may have forgotten to ask.”'],
      ['“Maine Ira ko bachaane ke liye likha tha.”','“I wrote it to protect Ira.”'],
      ['“Maine nahi poochha tha. Maine jhooth bola.”','“I never asked. I lied.”'],
      ['“Us raat main bahut thaki hui thi.”','“I was very tired that night.”']
    ],answer:2,why:{
      0:['Kadam|“Shaayad” vakeel ka shabd hai. Phir se.','Kadam|“May have” is a lawyer’s phrase. Again.'],
      1:['Kadam|Ye wajah hai. Maine baat poochhi hai.','Kadam|That’s a reason. I asked for a fact.'],
      3:['Kadam|Neend ka case nahi hai. Phir se.','Kadam|Nobody’s charging you with sleep. Again.']
    },wrong:['Kadam|Phir se.','Kadam|Again.']},
    win:A(['Sign karo','Sign it'],'sameer',{quiet:true,head:['Waapas liya','Taken back'],learn:['Tumne apna jhooth apne haath se kaat diya. ~Khata ne bhi likha: “Niyam 3. 6. Mysa Sahay, 9 March. Naam rahega. Darj.”','You’ve struck out your own lie in your own hand. ~Khata wrote too: “Rule 3. 6. Mysa Sahay, 9 March. The name stays. Recorded.”']})}),

  S('sameer',{time:'20:05',day:1,threat:dcp,place:['Worli, sadak ke kinaare','Worli, by the side of the road'],art:'c10_sails',mood:'still',title:['Fridge mein teen paal','Three sails in the fridge'],
    play:{type:'chat',with:'sameer',lines:[
      ['Sameer|Woh soyi nahi. Paal fridge mein rakhwa diye hain.','Sameer|She won’t sleep. She made me put the sails in the fridge.'],
      ['Sameer|Revaa ko aapne bata diya tha na, uske liye rakhe hain?','Sameer|You did tell Revaa they were for her, didn’t you?']
    ]},
    goal:['Tumne Revaa se kaha tha, “Haan. Sabse pehle.” Sameer ko kya bologi?','You told Revaa, “Yes. First thing.” What do you tell Sameer?'],
    actions:[
      A(['“Haan. Bata diya tha.”','“Yes. I told her.”'],'office',{set:'c10_lie2'}),
      A(['“Nahi. Maine kaha tha ki khaa liye.”','“No. I told her they’d been eaten.”'],'office',{set:'c10_true2'})
    ],
    variants:[{if:'c10_sail_true',goal:['Tumne use sach bataya tha. Sameer ko kya likhogi?','You told her the truth. What do you write to Sameer?'],actions:[
      A(['“Haan. Boli, toh mujhe ghar jaana padega.”','“Yes. She said, then I’ll have to go home.”'],'office',{set:'c10_gohome'}),
      A(['“Haan.”','“Yes.”'],'office')
    ]}]}),

  S('office',{time:'20:11',day:1,threat:dcp,place:['Fort, Philo ki photo','Fort, a photo from Philo'],art:{art:'fort',tint:'night'},mood:'quiet',title:['Teen haath, ek haath','Three hands to one'],
    text:[
      ['Philo|Madam, meeting khatam ho gayi. Teen haath aapke khilaaf uthe. Zarine madam ka nahi utha. Office ab aapka nahi raha.','Philo|Madam, the meeting is over. Three hands went up against you. Zarine madam’s did not. The office is no longer yours.'],
      ['Philo|Ratan ji ki photo mez par thi. Unhone kaha, aapne khud ijaazat di hai.','Philo|Mr Bhatia’s photograph was on the table. He says you gave him permission yourself.']
    ],
    variants:[{if:'c10_asked',text:[
      ['Philo|Madam, meeting khatam ho gayi. Teen haath aapke khilaaf uthe. Zarine madam ka nahi utha. Office ab aapka nahi raha.','Philo|Madam, the meeting is over. Three hands went up against you. Zarine madam’s did not. The office is no longer yours.'],
      ['Philo|Ratan ji ki photo mez par thi. Unhone kaha tha, daraaz mein rahegi.','Philo|Mr Bhatia’s photograph was on the table. He had said it would stay in his drawer.']
    ]}],
    goal:['Philo ko batao, mez se kya bhejein. Kursi ka kya karein?','Tell Philo what to send on. And what about the chair?'],
    spots:[
      H(47,82,['Papa ka pen','Papa’s pen'],null,{once:true,say:['Philo|Ye main khud laaungi, madam. Kisi aur ke haath nahi.','Philo|I shall bring this myself, madam. Nobody else will carry it.']}),
      H(80,73,['Aadha sandwich','Half a sandwich'],null,{once:true,say:['Philo|Ira subah rakh gayi thi. Kehti hai, dikhega toh aap khaa lengi.','Philo|Ira left it this morning. She says that if you see it, you will eat it.']}),
      H(77,52,['Kursi','The chair'],null,{once:true,secret:true,say:['Kursi mez ki taraf mudi hui hai. Jaise koi yahan baitha tha aur jaldi mein utha.','The chair is turned to the desk. As if someone had been sitting there and got up in a hurry.']})
    ],
    actions:[
      A(['“Naam ki patti utaar dijiye.”','“Please take my nameplate down.”'],'jug',{set:'c10_plate',toast:['Philo: “Patti main apne paas rakhungi.”','Philo: “I shall keep the plate myself.”']}),
      A(['“Meri kursi par aap baithiye. Bas thodi hilti hai.”','“You take my chair. It wobbles a bit.”'],'jug',{set:'c10_seat',toast:['Philo: “Madam, mujhe pata hai.”','Philo: “I know, madam.”']})
    ]}),

  S('jug',{time:'21:10',day:1,threat:dcp,place:worli,art:{draw:'c10_sheet',sheet:suspects,on:'foot'},mood:'tense',title:['Subah wala hi kaagaz','The same sheet of paper'],
    text:night('go','place'),
    variants:['stay','go'].flatMap(k => ['place','promise'].map(b => ({if:['c10_kadam_'+k,'c10_sai_'+b],text:night(k,b)}))),
    reveal:{key:'C10_DANGER',right:'3',
      yes:['Tumne subah hi likh diya tha. Aur phir bhi unhe tumne hi andar bheja.','You wrote it this morning. And you still sent them in yourself.'],
      no:['Na khidki se, na jug se, na bheed se. Khatra us plan mein tha jo tumne banaya.','Not the window, not the jug, not the crowd. It was in the plan you drew up.'],
      none:['Khatra bahar se nahi aaya. Woh us plan mein tha jo tumne banaya.','It never came from outside. It was in the plan you drew up.']},
    actions:[A(['Pen uthao','Pick up the pen'],'strike')]}),

  S('strike',{time:'21:11',day:1,threat:dcp,place:worli,mood:'tense',title:['Teen naam','Three names'],
    text:[['Kadam|21:11. DCP ko 22:00 tak ek naam chahiye.','Kadam|21:11. The DCP wants one name by 22:00.']],
    goal:['Jise bacha sakti ho, uska naam kaato. Har naam ke liye saboot chahiye.','Strike off everyone you can clear. Each name needs a proof.'],
    hints:[['Tambe ne jug se paani daala tha. Us jug ke baare mein kya pata hai?','Tambe poured from the jug. What do we know about that jug?'],['Ira kamre mein kaise gayi thi? Uske haath mein kya tha?','How did Ira go into that room? What was in her hands?']],
    play:{type:'c10_strike',tall:true,head:['KAMRE MEIN KAUN THA','WHO WAS IN THE ROOM'],foot:['Plan banaya:','Plan drawn up by:'],stamp:['DCP KE PAAS','WITH THE DCP'],
      tip:['Saboot uthao, phir naam par ungli pher kar kaato','Pick a proof, then swipe through a name to strike it off'],first:['Pehle ek saboot uthao.','Pick a proof first.'],last:['Ek naam bacha hai.','One name left.'],
      early:['Kadam|Pehle baaki do dekhiye.','Kadam|Do the other two first.'],next:['Dikhaungi','I will'],
      names:[
        {id:'tambe',role:['Paani','Water'],okIf:{if:'c10_sip_me',ok:['Kadam|Jug se subah aapne khud piya tha. Jug saaf hai.','Kadam|You drank from that jug yourself this morning. It’s clean.']},ok:['Kadam|Jug se subah Tambe ne khud piya tha. Jug saaf hai.','Kadam|Tambe drank from that jug himself this morning. It’s clean.']},
        {id:'abhishek',role:['Light','Light'],stays:['Kadam|21:14. 00:11 par light giri. Paanch second glass kisi ko nahi dikha. Light iske haath mein thi.\nMysa|Uske haath light se hate hi nahi.\nKadam|Dikhaiye.','Kadam|21:14. At 00:11 the light fell. For five seconds nobody could see the glass. He was the one holding that light.\nMysa|His hands never left it.\nKadam|Show me.']},
        {id:'ira',role:['Revaa ke saamne','Facing Revaa'],ok:['Tambe|Glass dena mera kaam tha, madam. Main light pakad raha tha, toh bechari ne de diya.\nKadam|Aur sabse pehle usi ne bataya.','Tambe|Handing her the glass was my job, madam. I was propping up the light, so the poor girl handed it over.\nKadam|And she was the first to tell us.']}
      ],
      slips:[
        {at:'07:20',t:['Jug saaf hai','The jug is clean'],clears:0,why:{1:['Kadam|Baat jug ki nahi hai. Glass ki hai.','Kadam|It isn’t about the jug. It’s about the glass.'],2:['Kadam|Jug uske paas tha hi nahi. Glass tha.','Kadam|She never had the jug. She had the glass.']}},
        {at:'18:59',t:['Talaashi: haath khaali','Searched: empty hands'],clears:2,why:{0:['Kadam|Police ki talaashi kisi ne nahi li.','Kadam|Nobody searched the police.'],1:['Kadam|Talaashi Ira ki hui thi. Iski nahi.','Kadam|It was Ira they searched. Not him.']}},
        {at:'07:04',t:['Light par dono haath','Both hands on the light'],clears:1,why:{0:['Kadam|Tambe paani par tha. Light par nahi.','Kadam|Tambe was on the water. Not the light.'],2:['Kadam|Ira light ke paas gayi hi nahi.','Kadam|Ira never went near the light.']}},
        {at:'18:48',t:['DCP ka order','The DCP’s order'],clears:-1,why:{all:['Kadam|Ye mere baare mein hai. Inke nahi.','Kadam|That one’s about me. Not them.']}}
      ]},
    win:A(['Live phir se chalao','Run the live again'],'scrub',{quiet:true,head:['Ek naam','One name'],learn:['Tambe aur Ira kat gaye. Tumhare plan mein ab ek naam bacha hai. Use bachana hai toh dikhao ki uske haath light par hi the.','Tambe and Ira are off. One name is left from your plan. To clear him, show that his hands stayed on the light.']})}),

  S('scrub',{time:'21:20',day:1,threat:dcp,place:worli,mood:'tense',title:['Kiska haath?','Whose hand?'],
    text:[['Kadam|21:20. Us waqt aapka phone nahi aaya.','Kadam|21:20. You didn’t ring me while it was happening.'],['Mysa|Main dekh rahi thi.','Mysa|I was watching.']],
    variants:[{if:'c10_heart',text:[['Kadam|21:20. Comments mein aapka naam bhi hai. 00:16 par ek dil.','Kadam|21:20. Your name’s in the comments too. A heart, at 00:16.'],['Mysa|Sab bhej rahe the.','Mysa|Everybody was sending them.']]},{if:'c10_called',text:[['Kadam|21:20. 19:00 par aapka phone aaya tha. Maine uthaya, tab tak ho chuka tha.','Kadam|21:20. You rang me at 19:00. By the time I picked up it was over.'],['Mysa|Toh maine kuch dekha bhi nahi.','Mysa|So I didn’t even see it.']]}],
    goal:['Abhishek ko bachana hai. Khaali glass ko kisne chhua? Us frame par ruko.','Clear Abhishek. Who touched the empty glass? Stop on that frame.'],
    hints:[['Glass jab khaali tha, tab ki baat hai. Paani maangne se pehle.','It’s while the glass is still empty. Before she asks for water.'],['Pehle uski aankhon mein chamak thi, phir nahi thi. Beech ka frame dekho.','There’s a glare in her eyes, and then there isn’t. Look at the frame in between.']],
    play:{type:'scrub',frames:[
      {at:'00:02',art:{draw:'c10_frame',at:2},t:['“Woh apni marzi se ruki thi.”','“She chose to stay.”']},
      {at:'00:04',art:{draw:'c10_frame',at:4.12},t:['neha_w: “ab theek hai”','neha_w: “that’s better”']},
      {at:'00:05',art:{draw:'c10_frame',at:5},t:['“Maine jhooth bola.”','“I lied.”']},
      {at:'00:08',art:{draw:'c10_frame',at:8},t:['“Paani.”','“Water.”']},
      {at:'00:10',art:{draw:'c10_frame',at:10.4},t:['neha_w: “aa raha hai”','neha_w: “it’s coming”']},
      {at:'00:12',art:{draw:'c10_frame',at:12},t:['Andhera','Dark']},
      {at:'00:14',art:{draw:'c10_frame',at:14.6},t:['Light waapas. Glass mez par nahi hai.','The light is back. No glass on the table.']},
      {at:'00:16',art:{draw:'c10_frame',at:16.6},t:['tiffin_time: “jisne paani diya usko ❤️”','tiffin_time: “❤️ to whoever got the water”']},
      {at:'00:18',art:{draw:'c10_frame',at:18.7},t:['Revaa ne glass liya','Revaa takes it']},
      {at:'00:23',art:{draw:'c10_frame',at:23.5},t:['“Tu?”','“You?”']}
    ],ok:[1],button:['Yahi frame','This frame'],why:{
      2:['Chamak jaa chuki hai. Haath isse zara pehle aaya tha.','The glare has already gone. The hand came just before this.'],
      4:['Ye Tambe ka haath hai, jug par. Glass ko nahi chhua.','That’s Tambe’s hand, on the jug. It never touches the glass.'],
      5:['Yahan kuch dikhta hi nahi. Pehle woh haath dhoondho jo dikhta hai.','You can’t see a thing here. First find the hand you can see.'],
      7:['Ye Ira ka haath hai, aur glass bhara hua. Khaali glass isse pehle hila tha.','That’s Ira’s hand, and this glass is full. The empty one moved earlier.'],
      8:['Yahan toh glass Revaa ke haath mein hai.','By now Revaa is holding it.']
    },miss:['Yahan khaali glass ko koi nahi chhoo raha.','Nobody’s touching the empty glass here.']},
    win:A(['Frame rakh lo','Keep the frame'],'link',{note:'haath',quiet:true,head:['00:04','00:04'],learn:['Ek haath khaali glass ko do ungli khiskaata hai. Aasteen khaki nahi hai, toh Tambe nahi. Ira tab glass ke paas aayi bhi nahi thi.','A hand slides the empty glass two fingers across. The sleeve isn’t khaki, so it isn’t Tambe. And Ira hasn’t come near the glass yet.']})}),

  S('link',{time:'21:40',day:1,threat:dcp,place:worli,mood:'tense',title:['Kalai','The wrist'],
    text:[['Mysa|00:04 par jo haath hai, use main jaanti hoon.','Mysa|That hand at 00:04. I know it.']],
    goal:['Do suraag jodo jo us haath ka naam batate hain.','Join the two clues that put a name to that hand.'],
    hints:[['Us kalai par kya bandha hai?','What’s tied round that wrist?'],['18:46 par kisne kaha tha ki haath jal raha hai?','Who told you at 18:46 that his hand was burning?']],
    play:{type:'link',cards:['haath','badidi','patta','plan'],pair:['haath','patta'],wrong:['In dono se haath ka naam nahi milta.','Those two don’t name the hand.'],say:['Wahi kapda. Wahi gaanth.','The same cloth. The same knot.']},
    win:A(['Frame dekhti raho','Keep looking at the frame'],'give',{quiet:true,learn:['Tum kisi aur ka haath dhoondh rahi thi. Mila Abhishek ka. Usne chamak hatane ke liye khaali glass sarkaya, aur ab uske nishaan us par hain.','You were looking for somebody else’s hand. You found Abhishek’s. He moved the empty glass to kill the glare, and now his prints are on it.']})}),

  S('give',{time:'21:46',day:1,threat:dcp,place:worli,art:{draw:'c10_frame',at:4.2,big:true},mood:'tense',title:['“Kuch mila?”','“Found anything?”'],
    text:[['Kadam|21:46. DCP pooch rahe hain, glass ko kisne chhua. Kuch mila?','Kadam|21:46. DCP wants to know who touched that glass. Found anything?'],['Do ghante pehle tumne likha tha: “Maine jhooth bola.”','Two hours ago you wrote: “I lied.”']],
    goal:['Frame dogi, ya chup rahogi?','Hand him the frame, or keep quiet?'],
    timer:{sec:25,say:['Kadam jawaab ka wait kar rahe hain','Kadam is waiting'],goto:'minute',set:'c10_kept'},
    spots:[H(90,30,['Comments ke peeche','Behind the comments'],null,{secret:true,once:true,say:['Daayein kinaare par, comments ke peeche, kuch chamak raha hai. Naam itne hain ki dikhta nahi.','On the right edge, behind the comments, something is shining. Too many names to see what.']})],
    actions:[
      A(['“00:04. Haath Abhishek ka hai.”','“00:04. The hand is Abhishek’s.”'],'minute',{set:'c10_gave',bond:{kadam:1}}),
      A(['“Kuch nahi mila.”','“I found nothing.”'],'minute',{set:'c10_kept',bond:{kadam:-1},toast:['Kadam ne kuch nahi kaha. Bas ghadi dekhi.','Kadam says nothing. He just looks at his watch.']})
    ]}),

  S('minute',{time:'22:12',day:1,place:unit9,art:{draw:'c10_bars'},mood:'tense',title:['Ek minute','One minute'],
    text:bars('gave','told'),
    variants:[
      {if:['c10_gave','c10_hid'],text:bars('gave','hid')},
      {if:['c10_kept','c10_told'],text:bars('kept','told')},
      {if:['c10_kept','c10_hid'],text:bars('kept','hid')}
    ],
    goal:['Ek hi sawaal ka waqt hai. Kya poochhogi?','There’s time for one question. What do you ask?'],
    timer:{sec:30,say:['Ek minute','One minute'],goto:'arrest',set:'c10_q_none'},
    actions:[
      A(['“Andhere mein tumhara haath phir gaya tha?”','“In the dark, did your hand go out again?”'],'arrest',{set:'c10_q_hand'}),
      A(['“Tum kya chhupa rahe ho?”','“What are you hiding?”'],'arrest',{set:'c10_q_secret'}),
      A(['“Tumne khaaya?”','“Have you eaten?”'],'arrest',{set:'c10_q_food',bond:{abhishek:1}})
    ]}),

  S('arrest',{time:'22:14',day:1,place:unit9,art:register(['Vakeel ka jhooth kal se jaanta tha','Knew about the lawyer’s lie since yesterday']),mood:'tense',sfx:'door',slam:['22:14','22:14'],title:['Giraftaar','Under arrest'],
    text:[['Darwaaza band ho gaya. Usne kuch kaha. Sunaayi nahi diya.','The door shut. He said something. You couldn’t hear it.'],arrested,whoput,idid],
    variants:[
      {if:'c10_hid',art:register(['Kuch chhupa raha hai','Is hiding something'])},
      {if:'c10_q_hand',text:[['Abhishek|Nahi. 00:04 par ek baar. Uske baad dono haath light par the.','Abhishek|No. Once, at 00:04. After that both hands were on the light.'],arrested,whoput,idid]},
      {if:'c10_q_secret',text:[['Abhishek|Kisi ki purani baat. Uski marzi ke bina nahi bolunga. Tumse bhi nahi.','Abhishek|Something from someone’s past. Not without their say-so. Not even to you.'],arrested,whoput,idid]},
      {if:'c10_q_food',text:[['Abhishek|Ye toh meri line hai, Vakeel sahiba.','Abhishek|That’s my line, Vakeel sahiba.'],arrested,whoput,idid]}
    ],
    actions:[A(['Bahar jao','Go outside'],'tick')]}),

  S('tick',{time:'23:38',day:1,place:['Unit 9 ke bahar','Outside Unit 9'],art:{art:'view11_1',x:30,y:40,zoom:1.35,tint:'night'},mood:'night',title:['Uska phone band hai','His phone is off'],
    text:later('none','code'),
    variants:[
      {if:'c10_name',text:later('none','name')},
      {if:'c10_lie2',text:later('lie','code')},{if:['c10_lie2','c10_name'],text:later('lie','name')},
      {if:'c10_gohome',text:later('home','code')},{if:['c10_gohome','c10_name'],text:later('home','name')}
    ],
    goal:['Kya likhogi?','What do you type?'],
    actions:[
      A(['“Main neeche hoon.”','“I’m downstairs.”'],'end',{set:'c10_sent'}),
      A(['“Tumne khaaya?”','“Have you eaten?”'],'end',{set:'c10_ate'})
    ]}),

  S('end',{end:true,time:'23:40',day:1,place:['Unit 9 ke bahar','Outside Unit 9'],mood:'night',sfx:'buzz',title:['“Main neeche hoon”','“I’m downstairs”'],
    art:{screen:{head:['Ira','Ira'],sub:['23:40','23:40'],lines:[['Ira|Main neeche hoon.','Ira|I’m downstairs.']]}},
    text:[
      ['Abhishek ko tumhara message: ek tick. Phir phone baja.','Your message to Abhishek: one tick. Then your phone buzzes.'],
      ['Ira|Subah tak chhoda hai, ma’am. Garam khaana laayi hoon. Ghar chaliye.','Ira|They’ve let me go till morning, ma’am. I’ve brought you something hot. Let’s go home.']
    ],
    next:['Kal 22:00 tak saabit karna hai ki Abhishek ke dono haath light par the. Us kamre mein ek cheez aur thi jo sab dekh rahi thi.','You have until 22:00 tomorrow to prove that both of Abhishek’s hands were on the light. One other thing in that room was watching.']})

  ]}
})
