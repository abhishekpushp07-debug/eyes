// Chapter 4 · Sawa nau. One man, one clock, two hands.
// Trust: bond_kunal comes from rail, line, card. Two marks open a second chance in "finger".
// What is still on the stage at 21:14: c4_brass = the brass was found, c4_box = the box was stopped.
// The answer at 21:14 is Kunal's own advice from 00:11: when a hand goes by itself, give it your other hand.
TAREEKH.chapter(4, ({S,A,H}) => {
  const both = ['c4_brass','c4_box']
  const trust = {flag:'bond_kunal',min:2}
  const noTrust = {not:trust}
  const place = {
    mahim:['Mahim ka pul','The bridge at Mahim'], dadar:['Dadar, tumhara ghar','Dadar, your home'], bandra:['Bandra, Kunal ka ghar','Bandra, Kunal’s house'],
    parel:['Lower Parel','Lower Parel'], hall:['Lower Parel, hall','Lower Parel, the hall'], green:['Green room','The green room'], wing:['Stage ke peechhe','Behind the stage'], stage:['Stage','The stage']
  }
  const hiraChat = {screen:{head:['Hira','Hira'],sub:['Abhi, 23:44','Now, 23:44'],lines:[
    ['Hira|Chhe show. Pehli baar kisi ne poochha.','Hira|Six shows. You’re the first to ask.'],
    ['Hira|Naam nahi aata, madam. Bas ek akshar.','Hira|There’s never a name, madam. Just one letter.'],
    ['Mysa|Kaunsa?','Mysa|Which letter?'],
    ['Hira|Grahak ka raaz hai.','Hira|That’s the customer’s business.']
  ]}}
  const night = ['Kunal (raat ko uthana)','Kunal (pick up at night)']   // he is saved under a new name since 00:11
  const ticketPaper = {style:'receipt',head:['SoberUp Live · Row 3 · Seat 9','SoberUp Live · Row 3 · Seat 9'],lines:[
    ['Naam: Ashok Sawant','Name: Ashok Sawant'],
    ['Show: 2023, 24, 25, 26, 27, 28','Shows: 2023, 24, 25, 26, 27, 28'],
    ['Paise: cash, pehle se','Paid: cash, in advance'],
    ['Khareedne waali: Hira Mhatre','Bought by: Hira Mhatre']
  ],hand:true}
  const blankPaper = {style:'note',hand:true,head:['Mahim, 3 June 2011','Mahim, 3 June 2011'],lines:[
    ['………… gaadi chala raha tha.','………… was driving the car.'],
    ['Ek aadmi ko lag gayi.','A man got hit.'],
    ['Ghar pe bata diya gaya.','People at home were told.'],
    ['Uske ghar paise bhi de diye gaye.','His family was given money too.']
  ]}

  return {
  title:['Sawa nau','Quarter past nine'], date:['Shukravaar, 25 February','Friday, 25 February'],
  cover:{art:'view04_1'},
  hook:['Aaj 21:15 par Kunal ka naam hai. Is baar tum use bacha sakti ho.','Tonight at 21:15 it is Kunal’s turn. This time you can save him.'],
  threat:{label:['Kunal','Kunal'],time:'21:15'},
  recap:[
    ['“Court Room 6” naam ke group mein chhe naam aaye, chhe tareekhon ke saath. Pehla naam Daksh tha. Woh apni tareekh ko mar gaya.','A group called “Court Room 6” posted six names with six dates. Daksh was first. He died on his.'],
    ['Doosra naam Kunal Sethi hai. Naam sirf do cheezon se katta hai: police ko likha hua sach, ya begunahi ka saboot.','Second is Kunal Sethi. Only two things strike a name: the truth in writing to the police, or proof of innocence.'],
    ['Aadhi raat ko Kunal ne Mahim ke pul se apni location bheji. Saath mein likha: “aa ja. akeli.”','At midnight Kunal sent his location from the bridge at Mahim. With it: “come. alone.”']
  ],
  line:[
    ['00:02',['Mahim ka pul','The bridge at Mahim']],
    ['08:21',['Band lifaafa','The sealed envelope']],
    ['17:40',['Lower Parel, stage','The stage, Lower Parel']],
    ['20:35',['Chaar sheeshe','Four mirrors']],
    ['21:15',['Pehli taal','The first beat']],
    ['22:36',['Ghar ka raasta','The way home']]
  ],
  sets:['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'], keep:['c4_owned','c4_crop'],
  defaults:{RIG:true,went:true,sleep:true},

  people:[
    {id:'tanvi',names:['Tanvi'],name:'Tanvi',say:['show chalati hai','runs the show'],about:['Kunal ka show yahi chalati hai. Uske haath mein hamesha ek list hoti hai.','She runs Kunal’s show. There’s always a list in her hand.']},
    {id:'chacha',names:['Chacha'],name:['Chacha','Chacha'],say:['Kunal ke Chacha','Kunal’s uncle'],about:['Mahesh Sethi. 2011 se Kunal ke paise aur musibatein yahi sambhaalte hain.','Mahesh Sethi. He has handled Kunal’s money and Kunal’s trouble since 2011.']},
    {id:'koiaur',link:false,names:['Koi aur','Somebody else'],name:['Koi aur','Somebody else'],about:['Koi jiska naam abhi tumhare paas nahi hai.','Someone whose name you don’t have yet.']}
  ],

  evidence:{
    steps:{title:['Sattaais kadam','Twenty-seven steps'],text:['Gaadi jahaan ruki thi, wahaan se us jagah tak jahaan Ashok gira tha: 27 kadam. Constable Tambe ne naape. Kal raat Kunal 17 tak gaya aur laut aaya.','From where the car stopped to where Ashok fell: 27 steps. Constable Tambe measured it. Last night Kunal got to 17 and turned back.'],art:{art:'view04_1',x:22,y:92,zoom:2.4}},
    conductor:{title:['Bus conductor ka bayaan','The bus conductor’s statement'],text:['3 June 2011, 21:15, Mahim. Ambulance ko phone bus ke conductor ne kiya. Gaadi khaali khadi thi.','3 June 2011, 21:15, Mahim. It was the bus conductor who called the ambulance. The car stood empty.'],art:{paper:{style:'form',head:['Mahim, 3 June 2011','Mahim, 3 June 2011'],lines:[['21:15. Pul ke chadhaav par takkar.','21:15. Collision on the slope of the bridge.'],['Maut: Ashok Sawant','Dead: Ashok Sawant'],['Ambulance bulaayi: bus ke conductor ne','Ambulance called by: the bus conductor'],['Gaadi khaali khadi mili.','Car found standing empty.']]}}},
    envelope:{title:['Band lifaafa','The sealed envelope'],text:['Kunal ke Chacha ne Ashok ki patni ko teen laakh bheje the. Lifaafa waapas aa gaya. Usne khola tak nahi.','Kunal’s uncle sent Ashok’s wife three lakh. The envelope came back. She hadn’t even opened it.'],art:{draw:'c04_envelope'}},
    slip:{title:['Tumhari chit','Your slip'],text:['2012. Ashok ki patni court ke darwaaze par khadi thi. Chit par likha hai: “Ghar bhej do.” Neeche tumhari sahi.','2012. Ashok’s wife was standing at the courtroom door. The slip says: “Send her home.” Your signature is under it.'],art:{draw:'c04_envelope',slip:true}},
    blank:{title:['Bina “main” ka panna','A page without an “I”'],text:['Subah Kunal ne poora panna likha. Ek baar bhi “main” nahi likha.','Kunal filled a whole page this morning and never once wrote “I”.'],art:{paper:blankPaper}},
    legend:{title:['Kunal ki kahani','Kunal’s story'],text:['Poster par chhapi hai: “Us raat maine uska haath pakda. Ambulance aane tak wahin baitha raha.” 2012 mein court ne bhi yahi maana tha.','It’s printed on the poster: “That night I held his hand. I sat there until the ambulance came.” In 2012 the court believed it too.'],art:{draw:'c04_poster'}},
    brass:{title:['Peetal ka switch','The brass switch'],text:['Kunal ke pehle show ka switch. 18 February ko Kale Light se theek hokar aaya. Daksh ki shaadi mein bhi Kale ki hi light thi. Kinaare par ek safed taanka hai. Doosra switch sirf photo ke liye hai.','The switch from Kunal’s first show. It came back from repair at Kale Light on 18 February. Kale did the lights at Daksh’s wedding too. One white stitch at the edge. The other switch is only for photos.'],art:{draw:'c04_tables',when:'close'}},
    box:{title:['Laal dhaage waala dibba','The box with the red thread'],text:['Andar kaanch ki ek bottle, Kunal ke liye tohfa. 18 February ko aaya. Bhejne waale ka pata: tumhara office. Tumne kuch nahi bheja tha.','A glass bottle inside, a present for Kunal. It came on 18 February. The sender’s address is your office. You never sent anything.'],art:{draw:'c04_box'}},
    invite:{title:['Ek L kam','One L short'],text:['Seema ka card nakli hai. Kisi ne use chuna, kyunki Kunal uske haath se mana nahi karega.','Seema’s card is a fake. Somebody chose her because Kunal would never refuse anything from her hands.'],art:{paper:{style:'card',head:['SoberUp Live · Invitation','SoberUp Live · Invitation'],lines:[['Bheja: soBerUp Hal','From: soBerUp Hal'],['Guest: Seema','Guest: Seema'],['Dibba Sir ko tum dogi','You give sir the box']],mark:[0]}}},
    ticket:{title:['Row 3, seat 9','Row 3, seat 9'],text:['Chhe show se ye ticket Ashok Sawant ke naam par kat raha hai. Har baar Hira ne khareeda. Kunal ne ek baar bhi nahi.','For six shows this ticket has been sold in Ashok Sawant’s name. Hira bought it every time. Kunal never did.'],art:{paper:ticketPaper}}
  },

  questions:[
    {q:['Us raat Kunal Ashok ke paas gaya tha?','Did Kunal go to Ashok that night?'],from:'car',to:'photo',a:['Nahi. Gaadi 27 kadam aage ruki. Usne do phone kiye, dono Chacha ko, aur chala gaya.','No. The car stopped 27 steps on. He made two calls, both to his uncle, and left.']},
    {q:['Teen laakh ka lifaafa waapas kyun aaya?','Why did the three lakh come back?'],from:'p2',to:'ink',a:['Ashok ki patni ne liya hi nahi. Woh court mein bolna chahti thi. Tumne use ghar bhej diya.','Ashok’s wife wouldn’t take it. She wanted to speak in court. You sent her home.']},
    {q:['Naye stage par purani cheez kaunsi reh gayi?','What’s still old on that new stage?'],from:'p3',to:'film',a:['Do cheezein: peetal ka switch, aur laal dhaage waala dibba.','Two things: the brass switch and the box with the red thread.']},
    {q:['Ashok ke ticket par andar kaun aaya?','Who came in on Ashok’s ticket?'],from:'hello',to:'ticket',a:['Koi nahi. Darwaaze waala har show mein ticket khud phaadta hai.','Nobody. The doorman tears it himself at every show.']},
    {q:['Ashok ki patni ka naam kya hai?','What is Ashok’s wife’s name?'],from:'ink'},
    {q:['Tumhare office ke naam se dibba kisne bheja?','Who sent that box in your office’s name?'],from:'register'},
    {q:['Film mein “aaj haath rokna” kisne bola?','In the video, who said “keep your hand off it today”?'],from:'film'},
    {q:['Hira ko ticket ke paise kaun deta hai?','Who gives Hira the money for the ticket?'],from:'buyer'}
  ],

  scenes:[
  // ───────────── 1 · Mahim
  S('p1',{part:1,at:0,time:'00:02',place:place.mahim,art:{art:'view04_1',x:36,y:36,zoom:1.12},mood:'night',sfx:'train',
    title:['Aadhi raat','Midnight'],jump:['00:02 · Mahim ka pul','00:02 · The bridge at Mahim'],ask:['Kunal wahaan khada kyun hai?','What is Kunal doing out there?'],
    text:[
      ['Tum Mysa ho, vakeel. 2012 mein tumne singer Kunal Sethi ko chhudwaya tha.','You are Mysa, a lawyer. In 2012 you got the singer Kunal Sethi off.'],
      ['Ek list mein chhe naam hain. Pehla apni tareekh ko mar gaya. Doosra Kunal hai: aaj, 21:15.','There’s a list with six names. The first man died on his date. Kunal is second: tonight, 21:15.'],
      ['Abhi aadhi raat hai. Woh sadak par khada hai aur gaadiyaan ruk nahi rahin.','Right now it’s midnight. He is standing in the road and the traffic isn’t stopping.']
    ],actions:[A(['Taxi ki khidki se dekho','Look out of the taxi window'],'rail')]}),

  S('rail',{time:'00:02',place:place.mahim,art:{art:'view04_1',x:8,y:78,zoom:1.9},mood:'night',shake:true,sfx:'whoosh',
    title:['Truck usse ek haath door se nikla.','A truck just missed him by an arm’s length.'],
    text:[['Kunal safed lakeer ke us paar khada hai. Tumhara phone bajta hai.','Kunal is standing on the wrong side of the white line. Your phone rings.']],
    goal:['Use baaton mein lagao. Dheere se gaadi tak laana hai.','Keep him talking. You need him back at the car.'],
    play:{type:'call',with:'kunal',lines:[
      ['Kunal|laal taxi teri hai na','Kunal|the red taxi’s you, right'],
      ['Mysa|Kunal, tu sadak pe khada hai.','Mysa|Kunal, you’re standing in the road.'],
      ['Kunal|darr mat. kuch karne nahi aaya. bas ek jagah tak chalna tha','Kunal|don’t panic. i’m not here to do anything. i just wanted to walk to one spot'],
      ['Kunal|jahaan woh gira tha','Kunal|where he fell'],
      ['Kunal|sattaais kadam hain. aadhe mein pair jam gaye yaar','Kunal|it’s twenty-seven steps. my feet froze halfway, yaar']
    ]},
    actions:[
      A(['“Phone mat rakh. Main aa rahi hoon.”','“Stay on the phone. I’m coming.”'],'line',{set:'c4_stay',bond:{kunal:1}}),
      A(['“Toh kuch ga. Main sun rahi hoon.”','“Then sing me something. I’m listening.”'],'line',{set:'c4_sing',bond:{kunal:1}}),
      A(['“Kunal. Gaadi mein baith. Abhi.”','“Kunal. Get in the car. Now.”'],'line',{set:'c4_order'})
    ]}),

  S('line',{time:'00:03',place:place.mahim,art:{art:'view04_1',x:92,y:54,zoom:2.4,tint:'red'},mood:'night',sfx:'siren',
    title:['Constable Shinde ne haath aage kar diya.','Constable Shinde puts out his arm.'],
    text:[
      ['Kunal|phone nahi rakh raha. tu bhi mat rakhna','Kunal|not hanging up. don’t you either'],
      ['Shinde|Ruk jaiye, madam. Kadam saheb ne aage jaane se mana kiya hai.','Shinde|Stop there, madam. Kadam saheb says nobody goes further.'],
      ['Kunal ne likha tha: “akeli.”','Kunal had written: “alone.”']
    ],
    variants:[
      {if:'c4_sing',text:[
        ['Kunal|gaana? abhi? log iske paise dete hain','Kunal|sing? now? people pay me for that'],
        ['Shinde|Ruk jaiye, madam. Kadam saheb ne aage jaane se mana kiya hai.','Shinde|Stop there, madam. Kadam saheb says nobody goes further.'],
        ['Kunal ne likha tha: “akeli.”','Kunal had written: “alone.”']]},
      {if:'c4_order',text:[
        ['Kunal|court waali awaaz mat nikaal. pair aur jam gaye','Kunal|don’t use your court voice. now they’re really stuck'],
        ['Shinde|Ruk jaiye, madam. Kadam saheb ne aage jaane se mana kiya hai.','Shinde|Stop there, madam. Kadam saheb says nobody goes further.'],
        ['Kunal ne likha tha: “akeli.”','Kunal had written: “alone.”']]}
    ],
    goal:['Kiski sunogi? Kunal ki, ya police ki?','Who do you listen to? Kunal, or the police?'],
    timer:{sec:20,say:['Mod par truck ka horn','A truck’s horn at the bend'],goto:'truck',set:'c4_police'},
    actions:[
      A(['Shinde ke haath ke neeche se nikal jao','Duck under Shinde’s arm'],'truck',{set:'c4_alone',bond:{kunal:1}}),
      A(['“Aap bhi chaliye. Do kadam peechhe.”','“Come with me. Two steps behind.”'],'truck',{set:'c4_police',bond:{kadam:1},toast:['Kadam ko ye yaad rahega.','Kadam will remember this.']})
    ]}),

  S('truck',{time:'00:04',place:place.mahim,art:{draw:'c04_truck'},mood:'night',sfx:'engine',
    title:['Beech mein sirf ek safed lakeer hai.','There’s only a white line between you.'],
    text:[
      ['Kunal|akeli aayi. achha. mera haath thanda hai, hansna mat','Kunal|you came alone. good. my hand’s freezing, don’t laugh'],
      ['Mysa|Haath de.','Mysa|Give me your hand.'],
      ['Truck ki roshni mod par aa gayi.','The truck’s lights come round the bend.']
    ],
    variants:[{if:'c4_police',text:[
      ['Kunal|tu police leke aayi','Kunal|you brought the police'],
      ['Mysa|Do kadam peechhe hain. Haath de.','Mysa|They’re two steps back. Give me your hand.'],
      ['Truck ki roshni mod par aa gayi.','The truck’s lights come round the bend.']]}],
    goal:['Uska haath pakde raho jab tak truck nikal na jaaye.','Hold on to his hand until the truck has gone by.'],
    play:{type:'hold',sec:8,label:['Haath pakdo','Hold his hand'],slip:['Kunal|abhi nahi. chhod mat','Kunal|not yet. don’t let go']},
    win:A(['Use gaadi tak le aao','Walk him back to the car'],'car',{learn:['Truck nikal gaya. Kunal ne haath nahi chhoda.\nKunal|gaadi shinde laaya. main solah saal se us seat pe nahi baitha','The truck’s gone. Kunal hasn’t let go.\nKunal|shinde drove. i haven’t sat in that seat for sixteen years']})}),

  S('car',{time:'00:08',place:place.mahim,art:{art:'view04_1',x:80,y:98,zoom:2.1,tint:'cold'},mood:'still',sfx:'door',
    title:['“Tere aane se pehle koshish ki thi.”','“I tried before you got here.”'],
    text:[
      ['Kunal|chalte waqt phone recording pe tha. sun','Kunal|i had my phone recording while i walked. listen'],
      ['Mysa|Ismein kya sunna hai?','Mysa|What am I listening for?'],
      ['Kunal|yahi ki main kitna bada darpok hoon','Kunal|how big a coward i am']
    ],
    goal:['Recording mein woh jagah dhoondho jahaan Kunal ke pair ruk gaye.','Find the place in the recording where Kunal’s feet stopped.'],
    hints:[
      ['Awaaz mat dhoondho. Dekho kaunsi awaaz gaayab ho jaati hai.','Don’t look for a sound. Look for the one that goes missing.'],
      ['Kadam jaate hain, phir waapas aate hain. Dono ke beech mein kya bachta hai?','The steps go away and come back. What’s left in between?']
    ],
    play:{type:'listen',len:72,marks:[
      {at:2,kind:'voice',t:['“ek, do, teen, chaar, paanch”','“one, two, three, four, five”']},
      {at:11,kind:'door',t:['Gaadi ka darwaaza','The car door']},
      {at:20,kind:'step',t:['Joote, door jaate hue','Shoes, getting further away']},
      {at:40,kind:'tick',t:['Indicator. Tik. Tik.','The indicator. Tick. Tick.']},
      {at:58,kind:'step',t:['Joote phir se, ab tez','Shoes again, faster now']},
      {at:70,kind:'ring',t:['Gaadi ki chhat par angoothi, do baar','A ring on the car roof, twice']}
    ],ok:[3],
      why:{0:['Ye toh gaadi ke andar hai. Abhi chala bhi nahi.','He’s still in the car. He hasn’t set off yet.'],1:['Abhi toh utra hai.','He’s only just got out.'],2:['Yahaan woh chal raha hai.','He’s walking here.'],4:['Yahaan woh laut raha hai. Ruka isse pehle tha.','He’s on his way back here. He stopped before this.'],5:['Yahaan woh gaadi tak pahunch chuka hai.','He’s already back at the car.']},
      miss:['Yahaan nahi ruka.','He didn’t stop here.']},
    win:A(['Phone waapas do','Give the phone back'],'ring',{note:['steps','conductor'],learn:['Kunal satrah kadam gaya, khada raha, aur laut aaya. Sattaais kadam mein se das reh gaye.','Kunal went seventeen steps, stood there, and came back. He was ten short of twenty-seven.']})}),

  // He is kind before we know anything else good about him. Everything here comes back: the third call at 21:38, the other hand at 21:14, row 3.
  S('ring',{time:'00:11',place:place.mahim,mood:'still',
    title:['Aadhi raat ko Kunal ka phone bajta hai.','Midnight, and Kunal’s phone is ringing.'],
    text:[['Kunal|mera haath abhi bhi kaanp raha hai. tu uthaa','Kunal|my hand’s still shaking. you get it']],
    goal:['Phone uthao.','Answer the phone.'],
    play:{type:'c04_ring',tall:true,at:'00:11',who:['Anjaan number','Unknown number'],coming:['Phone aa raha hai','Incoming call'],gone:['Call kat gaya','They hung up'],label:['Uthao','Pick up'],again:['Phir uthao','Pick up again'],third:['Teesri baar uthao','Pick up the third time'],
      one:[['Koi bolta nahi. Kat gaya.','Nobody speaks. The line goes dead.'],['Kunal|ruk. phir aayega','Kunal|wait. it’ll ring again']],
      two:[['Mysa|Block kar doon?','Mysa|Shall I block it?'],['Kunal|pagal hai? do baar koi bina bole kaat de na, teesri baar zaroor uthaana','Kunal|are you mad? if someone hangs up on you twice, always pick up the third time'],['Kunal|main bhi teesri baar hi bol paaya tha','Kunal|took me three calls to get a word out']],
      three:[
        ['Awaaz|Kunal bhai? Glass bhar ke saamne rakha hai.','Voice|Kunal bhai? I’ve poured a glass. It’s in front of me.'],
        ['Kunal|piya?','Kunal|have you touched it?'],
        ['Awaaz|Nahi. Par haath apne aap wahin jaa raha hai.','Voice|No. But my hand keeps going there by itself.'],
        ['Kunal|toh us haath ko doosra haath pakda de. abhi. main sun raha hoon','Kunal|so give it your other hand to hold. go on. i’m listening'],
        ['Awaaz|Pakda diya.','Voice|Okay. They’re holding.'],
        ['Kunal|dono haath bhar gaye na. ab glass kis se uthaayega 😂','Kunal|that’s both hands full. now what’ll you pick it up with 😂'],
        ['Kunal|aaj raat mere show pe aa. row 3','Kunal|come to my show tonight. row three']],
      clasp:4,mine:['Tumhara phone','Your phone'],pre:['Kunal (raat ko ','Kunal ('],cut:['mat','don’t'],post:['uthana)','pick up at night)'],rub:['“Mat” mita do','Rub out “don’t”'],task:['Ek shabd zyada hai. Use chhuo.','There’s one word too many. Touch it.'],
      ask:['Tumhare phone mein Kunal ka naam ye hai. Tumne hi rakha tha.','This is how Kunal is saved in your phone. You typed it.']},
    win:A(['Taxi ka meter dekho','Look at the taxi meter'],'fare',{quiet:true,head:['Naya naam','New name'],learn:['Kunal (raat ko uthana)','Kunal (pick up at night)']})}),

  S('fare',{time:'00:16',place:place.mahim,art:{art:'view04_1',x:98,y:88,zoom:1.7,tint:'night'},mood:'still',
    title:['Taxi ka meter ab bhi chal raha hai.','The taxi meter is still running.'],
    text:[
      ['Mysa|Us raat jo hua, subah likh dena.','Mysa|What happened that night. Write it down in the morning.'],
      ['Kunal|pen tu laana','Kunal|you bring the pen']
    ],
    goal:['Meter par do sau bees. Kaun dega?','Two hundred and twenty on the meter. Who pays?'],
    spots:[H(62,30,['Khidki ke bahar uski gaadi','His car, out of the window'],null,{secret:true,once:true,say:['Uski gaadi. Driver waali seat khaali hai.\nKunal|dekh. meri jagah ab bhi koi nahi baitha','His car. The driver’s seat is empty.\nKunal|look. still nobody in my seat']})],
    actions:[
      A(['“Tu de. Aadhi raat ko tune bulaaya hai.”','“You pay. You’re the one who called me at midnight.”'],'p2',{set:'c4_fare',toast:['Usne paanch sau diye. Chhutta tum par udhaar.','He hands you five hundred. You owe him the change.']}),
      A(['“Main de doongi. Tu jaake so.”','“I’ll pay. You go and sleep.”'],'p2',{set:'c4_nofare'})
    ]}),

  // ───────────── 2 · Band lifaafa
  S('p2',{part:2,at:1,time:'08:21',place:place.dadar,art:{art:'dadar',x:45,y:75,zoom:1.35,tint:'dawn'},mood:'quiet',
    title:['Band lifaafa','The sealed envelope'],jump:['08:21 · Dadar','08:21 · Dadar'],ask:['Teen laakh waapas kyun aaye the?','Why did three lakh come back?'],
    text:[
      ['Kunal|(00:19) tere jaane ke baad se driver waali seat pe baitha hoon. chaabi shinde ke paas hai','Kunal|(00:19) been sitting in the driver’s seat since you left. shinde has the key'],
      ['2012 mein uske Chacha ne marne waale ki patni ko teen laakh bheje the. Marne waala Ashok Sawant, court ke gate ka typist.','In 2012 his uncle sent three lakh to the dead man’s wife. The dead man was Ashok Sawant, a typist at the court gate.'],
      ['Sawa nau mein terah ghante hain. Pehla kaam: us case ki file.','Thirteen hours to quarter past nine. First job: the file on that case.']
    ],actions:[A(['File ke liye Hira ko message karo','Message Hira for the file'],'hira')]}),

  S('hira',{time:'08:21',place:place.dadar,art:{art:'morning',x:90,y:72,zoom:1.9},mood:'quiet',
    title:['Hira kuch bhi nahi phenkti.','Hira never throws anything away.'],
    text:[['Judge Sahab|Suprabhat. Din ki shuruaat taaliyon se karein. Haathon mein jaan aati hai. 🌺','Judge Sahab|Good morning. Begin the day with a round of applause. It wakes up the hands. 🌺'],['Philo|2012 ki file mere aane se pehle ki hai, madam. Hira ke paas hogi. Chai thermos mein rakhi hai.','Philo|The 2012 file is from before my time, madam. Hira will have it. There is tea in the flask.']],
    goal:['Hira se 2012 ka kaagaz lo.','Get the 2012 paper from Hira.'],
    play:{type:'chat',with:'hira',lines:[
      ['Hira|Mil gaya. Aapki likhaayi hai.','Hira|Found it. It’s your handwriting.'],
      ['Hira|Rakh loon ya phenk doon?','Hira|Shall I keep it or throw it away?'],
      ['Mysa|Kisne phenkne ko kaha?','Mysa|Who told you to throw it away?'],
      ['Hira|Aapne. Solah saal pehle.','Hira|You did. Sixteen years ago.']
    ]},
    actions:[
      A(['“Rakhiye. Photo bhejiye.”','“Keep it. Send me a photo.”'],'ink'),
      A(['“Maine aisa kab kaha tha?”','“When did I ever say that?”'],'ink',{set:'c4_denied'})
    ]}),

  S('ink',{time:'08:23',place:place.dadar,mood:'still',sfx:'paper',
    title:['Kisi ne isme se teen line kaali kar di thin.','Somebody blacked out three lines.'],
    text:[['Hira|Syaahi puraani hai. Ragadne se utar jaati hai.','Hira|It’s old ink. It comes off if you rub it.']],
    variants:[{if:'c4_denied',text:[['Hira|Aapko yaad nahi. Kaagaz ko yaad hai.','Hira|You don’t remember. The paper does.']]}],
    goal:['Ungli se syaahi hatao. Neeche kiska naam hai?','Rub the ink off with your finger. Whose name is under it?'],
    hints:[['Kaali line par ungli idhar se udhar chalao.','Run your finger back and forth along the black line.'],['Teenon kaali lines saaf karni hain, poori lambaai mein.','Clear all three black lines, end to end.']],
    play:{type:'redact',paper:{style:'court',head:['Court Room 6 · 2012','Court Room 6 · 2012'],lines:[
      ['Waapas aaya: 3,00,000. Lifaafa band.','Returned: 3,00,000. Envelope sealed.'],
      ['Bheja gaya tha: Ashok Sawant ki patni ko','Sent to: Ashok Sawant’s wife'],
      ['Woh darwaaze par hai. Kuch bolna chahti hai.','She’s at the door. She wants to speak.'],
      ['Ghar bhej do.','Send her home.'],
      ['M. Sahay','M. Sahay']
    ]},hide:[2,3,4]},
    win:A(['Photo phone mein rakh lo','Keep the photo on your phone'],'blank',{note:['envelope','slip'],head:['Ye tumhari sahi hai','That is your signature'],learn:['Ashok ki patni ne paise khole bina lautaaye. Woh court mein bolne aayi thi. Use tumne ghar bheja tha, aur uska naam tak nahi likha.','Ashok’s wife sent the money back unopened. She came to court to speak. You sent her home, and never even wrote down her name.']})}),

  S('blank',{time:'08:31',place:place.bandra,mood:'quiet',sfx:'bell',
    title:['“Likh diya. Padh le.”','“There. Wrote it. Read it.”'],
    text:[
      ['Shinde|Darwaaze pe paanch jodi joote hain, madam. Sab aath number. Mera ek kisi aur ke pair mein hai.','Shinde|Five pairs of shoes at the door, madam. All size eight. Somebody’s walking around in one of mine.'],
      ['Kunal|poora panna bhar diya. khush?','Kunal|filled the whole page. happy?'],
      ['Mysa|Ungli hata.','Mysa|Move your finger.']
    ],
    goal:['Uski ungli ke neeche kaunsa shabd hona chahiye?','Which word belongs under his finger?'],
    hints:[['Panna phir se padho. Kiska zikr kahin nahi hai?','Read the page again. Who isn’t mentioned anywhere?'],['Jisne panna likha hai, wahi gaayab hai.','The missing person is the one who wrote it.']],
    play:{type:'lock',pad:'words',paper:blankPaper,answer:2,
      words:[['Driver','The driver'],['Koi','Someone'],['Main','I'],['Chacha','Chacha']],
      why:{0:['Kunal|driver ki us din chhutti thi','Kunal|the driver had the day off'],1:['Kunal|haan. “koi” achha hai. “koi” likh de','Kunal|yeah. “someone” is nice. put “someone”'],3:['Kunal|unhone kaha tha unka naam kabhi mat lena','Kunal|he said never to bring his name into it']},
      wrong:['Kunal|tujhe pata hai kya aana chahiye','Kunal|you know what goes there']},
    win:A(['Panna waapas karo','Hand the page back'],'card',{note:'blank',learn:['Kunal ne poore panne mein ek baar bhi “main” nahi likha. Aise kaagaz se naam nahi katega.','Kunal filled a page without once writing “I”. A paper like that won’t get his name struck.']})}),

  S('card',{time:'10:25',place:place.bandra,mood:'quiet',
    art:{paper:{style:'card',head:['SoberUp Live','SoberUp Live'],lines:[['20:00  Ek saal ke sikke','20:00  One-year coins'],['21:00  Hall mein andhera','21:00  Lights out in the hall'],['21:15  Kunal Sethi','21:15  Kunal Sethi'],['21:16  Ek saal waale','21:16  The one-year people']],mark:[2]}},
    title:['21:15 Kunal ne khud chuna tha.','Kunal picked 21:15 himself.'],
    text:[['Card teen mahine pehle chhapa tha. List aane se bahut pehle.','The card was printed three months ago. Long before any list.']],
    goal:['Show rokogi, ya use karne dogi?','Do you stop the show, or let him do it?'],
    play:{type:'chat',with:'kunal',lines:[
      ['Mysa|Aaj stage pe mat jaa.','Mysa|Don’t go on tonight.'],
      ['Kunal|gaadi rokni thi yaar. show nahi','Kunal|it’s the car i should’ve stopped, yaar. not the show'],
      ['Kunal|21:15 pe mahim waali kahani sunaata hoon. sab rote hain','Kunal|at 21:15 i tell them the mahim story. everybody cries'],
      ['Mysa|Aaj mat rula.','Mysa|Skip the crying for one night.'],
      ['Kunal|pichhle saal ek ladki ne bhi do baar kaata tha. teesri baar boli, pehli raat bina piye kat gayi, doosri ke liye kuch nahi hai mere paas','Kunal|last year a girl hung up on me twice too. third time she said she’d got through one night without a drink and had nothing left for the second'],
      ['Mysa|Tune kya kaha?','Mysa|What did you say?'],
      ['Kunal|kuch nahi. phone leke baitha raha. subah doodh waala aaya toh boli, ab rakh doon?','Kunal|nothing. sat there holding the phone. in the morning the milkman came and she said, shall i hang up now?'],
      ['Kunal|seema. aaj uska ek saal hai 😂 main kaise na jaaun','Kunal|seema. today makes it a year 😂 how do i not go']
    ]},
    actions:[
      A(['“Main show band karwa rahi hoon.”','“I’m having the show stopped.”'],'p3',{set:'c4_ban'}),
      A(['“Theek hai. Main stage ke paas rahoongi.”','“All right. I’ll be next to that stage.”'],'p3',{set:'c4_with',bond:{kunal:1}})
    ]}),

  // ───────────── 3 · Stage
  S('p3',{part:3,at:2,time:'17:40',place:place.parel,art:{art:'lighton',x:33,y:66,zoom:1.25,tint:'cold'},mood:'crowd',
    title:['Naya stage, purana khatra','New stage, old danger'],jump:['17:40 · Lower Parel','17:40 · Lower Parel'],ask:['Us stage par kya hai jo nahi hona chahiye?','What’s on that stage that shouldn’t be?'],
    text:[
      ['Kunal nahi maana. Show hoga.','Kunal wouldn’t listen. The show is on.'],
      ['Kadam ne kal raat poora stage badalwa diya. Nayi company, nayi light, naye taar.','Kadam had the whole stage replaced last night. New company, new lights, new wiring.'],
      ['Phir bhi use lagta hai kuch reh gaya hai. Sawa nau se pehle dhoondhna hai.','He still thinks something got missed. Find it before quarter past nine.']
    ],
    variants:[{if:'c4_ban',text:[
      ['Tumne show rokne ki koshish ki. Chaar sau ticket bik chuke the. Show hoga.','You tried to stop the show. Four hundred tickets were already sold. It’s on.'],
      ['Kadam ne kal raat poora stage badalwa diya. Nayi company, nayi light, naye taar.','Kadam had the whole stage replaced last night. New company, new lights, new wiring.'],
      ['Phir bhi use lagta hai kuch reh gaya hai. Sawa nau se pehle dhoondhna hai.','He still thinks something got missed. Find it before quarter past nine.']]}],
    actions:[A(['Taxi se utro','Get out of the taxi'],'poster')]}),

  S('poster',{time:'17:41',place:place.parel,art:{draw:'c04_poster'},mood:'crowd',
    title:['Kunal ka haath teen manzil ooncha hai.','Kunal’s hand is three storeys tall.'],
    text:[
      ['Driver|Pehle bhi baithe the ye meri taxi mein. Tab itne bade nahi the.','Driver|He’s been in my taxi before. Wasn’t this big then.'],
      ['Mysa|Haan. Tab meri fees bhi chhoti thi.','Mysa|No. Neither was my fee.'],
      ['Abhishek|Tumne khaya, Vakeel sahiba? Raat ko gaadi main laata hoon.','Abhishek|Have you eaten, Vakeel sahiba? I’ll bring the car tonight.']
    ],
    goal:['Poster par kya likha hai? Chhoo kar padho.','What does the poster say? Touch it and read.'],
    spots:[
      H(33,44,['Do haath','Two hands'],null,{once:true,note:'legend',say:['“Us raat maine uska haath pakda. Ambulance aane tak wahin baitha raha.” Kunal ye har show mein 21:15 par bolta hai.','“That night I held his hand. I sat there until the ambulance came.” Kunal says it at 21:15 at every show.']}),
      H(36,86,['Chhoti line','The small line'],null,{once:true,say:['“Har show mein ek seat Ashok ke naam. Row 3, seat 9.”','“One seat at every show is for Ashok. Row 3, seat 9.”']}),
      H(25,19,['Kone mein pen se kuch likha hai','Something in pen in the corner'],null,{secret:true,once:true,say:['Kone mein kisi ne pen se likha hai: “Ambulance kisne bulaayi?”','Somebody has written in the corner in pen: “Who called the ambulance?”']})
    ],
    actions:[A(['Artist gate se andar jao','Go in through the artists’ gate'],'seat',{note:'legend'})]}),

  S('seat',{time:'17:52',place:place.hall,art:{draw:'c04_seat',slip:false},mood:'still',
    title:['Row 3, seat 9','Row 3, seat 9'],
    text:[
      ['Tanvi|Ye seat har show mein khaali rehti hai. Kunal sir ki sabse achhi baat yahi hai.','Tanvi|This one stays empty at every show. It’s the nicest thing about Kunal sir.'],
      ['Mysa|Ticket kaun leta hai?','Mysa|Who buys the ticket?'],
      ['Tanvi|Pata nahi, ma’am. Bas aa jaata hai.','Tanvi|No idea, ma’am. It just turns up.']
    ],
    variants:[{if:'c4_pin',art:{draw:'c04_seat',slip:true}},{if:'c4_ban',text:[
      ['Tanvi|Aap hi mera show band karwa rahi thin? Us seat pe mat baithiye.','Tanvi|You’re the one who tried to stop my show? Don’t sit on that seat.'],
      ['Tanvi|Woh har show mein khaali rehti hai. Kunal sir ki sabse achhi baat yahi hai.','Tanvi|It stays empty at every show. It’s the nicest thing about Kunal sir.'],
      ['Mysa|Ticket kaun leta hai?','Mysa|Who buys the ticket?']]}],
    spots:[H(50,84,['Giri hui parchi','A slip on the floor'],null,{once:true,set:'c4_pin',say:['“A. Sawant.” Tum parchi waapas kursi par laga deti ho.','“A. Sawant.” You pin the slip back on the chair.']})],
    goal:['Parchi uthao. Phir andaaza lagao: ticket kaun khareedta hai?','Pick up the slip. Then guess: who buys that ticket?'],
    play:{type:'bet',key:'c4_seat',who:['kunal','tanvi','chacha','koiaur'],ask:['Har show mein Ashok ka ticket kaun khareedta hai?','Who buys Ashok’s ticket at every show?'],seal:['Band. Raat ko kholenge.','Sealed. We’ll open it tonight.']},
    win:A(['Green room mein jao','Go to the green room'],'mirrors')}),

  S('mirrors',{time:'18:05',place:place.green,mood:'crowd',
    title:['Aaj Seema Kunal ke gaane par naachegi.','Seema is dancing to Kunal’s song tonight.'],
    text:[
      ['Seema|Madam, aap ginogi? Main ginti hoon toh pair darr jaate hain.','Seema|Madam, will you count? When I do it my feet panic.'],
      ['Mysa|Mujhe naachna nahi aata.','Mysa|I can’t dance.'],
      ['Seema|Ginna toh aata hoga. Vakeel ho, fees ginti hogi.','Seema|You can count, though. You’re a lawyer. You count your fees.']
    ],
    goal:['Ek, do, taali. Teesre sheeshe par taali bajao.','One, two, clap. Clap on the third mirror.'],
    hints:[['Pehla sheesha ek. Doosra do. Teesre ki baari par dabao.','First mirror, one. Second, two. Press when it’s the third one’s turn.'],['Teenon ke beech barabar waqt hai. Aakhri baar sheeshe nahi jalenge, par ginti wahi hai.','The gaps are all the same. On the last go the mirrors stay dark, but the count doesn’t change.']],
    play:{type:'c04_taal',tall:false,count:[['ek','one'],['do','two']],button:['Taali!','Clap!'],
      good:[['Seema|Ek aur. Thoda tez.','Seema|Once more. A bit faster.'],['Seema|Ab batti nahi jalegi. Man mein gino.','Seema|No lights this time. Count in your head.']],
      miss:['Seema|Aap bhi darr gayi, madam. Phir se.','Seema|Now you’re panicking, madam. Again.']},
    win:A(['Seema ke paas baitho','Sit down next to Seema'],'why',{learn:['Seema ne aankh band ki. Ek, do, taali. Pair nahi darre.','Seema shut her eyes. One, two, clap. Her feet didn’t panic.']})}),

  S('why',{time:'18:20',place:place.green,art:{art:'view04_2',x:12,y:38,zoom:1.8,tint:'cold'},mood:'quiet',
    title:['Seema bagal mein baith kar message karti hai.','Seema is right next to you, texting.'],
    text:[['Mic check chal raha hai. Kuch sunaayi nahi deta.','They’re testing the mics. You can’t hear a thing.']],
    goal:['Seema ko jawaab do.','Answer Seema.'],
    play:{type:'chat',with:'seema',lines:[
      ['Seema|pehli meeting mein sir bole jo pehli baar aaya hai khada ho jaaye','Seema|at my first meeting sir said if it’s your first time please stand up'],
      ['Seema|meri mummy khadi ho gayi','Seema|my mummy stood up'],
      ['Seema|main unko bithaane ke liye khadi hui thi','Seema|i only got up to make her sit down'],
      ['Mysa|Phir?','Mysa|And then?'],
      ['Seema|phir sir ne mahim waali baat bataayi. ki unhone us aadmi ka haath aakhir tak nahi chhoda','Seema|then sir told us about mahim. how he never let go of that man’s hand'],
      ['Seema|tab se jab bhi peene ka mann karta hai main kisi ka haath pakad leti hoon','Seema|so now whenever i want a drink i grab somebody’s hand']
    ]},
    actions:[
      A(['“Aaj raat mera pakad lena.”','“Grab mine tonight.”'],'register',{set:'c4_hand'}),
      A(['“Ye kahani unhone kitni baar sunaayi hai?”','“How many times has he told that story?”'],'register',{set:'c4_asked'})
    ]}),

  S('register',{time:'19:08',place:place.wing,art:{art:'view04_2',x:55,y:98,zoom:1.9,tint:'night'},mood:'tense',
    title:['Stage naya hai. Sab kuch nahi.','The stage is new. Not everything on it is.'],
    text:[
      ['Kadam|19.08. Raat ko aapne meri nahi suni. Ab suniye.','Kadam|19.08. You didn’t listen to me last night. Listen now.'],
      ['Kadam|Stage badla hai. Tohfe nahi badle.','Kadam|We changed the stage. Nobody changed the presents.']
    ],
    variants:[{if:'c4_police',text:[
      ['Kadam|19.08. Raat ko aap Shinde ko saath le gayin. Achha kiya.','Kadam|19.08. You took Shinde with you last night. Good.'],
      ['Kadam|Stage badla hai. Tohfe nahi badle.','Kadam|We changed the stage. Nobody changed the presents.']]}],
    goal:['Stage ka saamaan chhaanto: kya aaj aaya, kya pehle se yahaan tha?','Sort what’s on the stage: new today, or here already?'],
    hints:[['Nayi cheez par plastic, seal ya bill hota hai. Purani par kya hota hai?','New things come with plastic, a seal or a bill. What do old things have?'],['Do cheezein purani hain. Ek par Kale ka tag hai, ek par dhool.','Two things are old. One has Kale’s tag on it. One has dust.']],
    play:{type:'sort',left:['Naya','New'],right:['Pehle se','Already here'],cards:[
      {t:['Stage ki light. Plastic ab tak chadha hua hai.','Stage lights. The plastic’s still on them.'],side:'left',why:['Plastic tak nahi utra. Aaj hi aayi hai.','Nobody’s peeled the plastic off yet. They came today.']},
      {t:['Peetal ka switch. Neeche tag: Kale Light. Kinaare par ek safed taanka.','Brass switch. A tag underneath: Kale Light. One white stitch at the edge.'],side:'right',why:['Light ka saara saamaan kal nayi company se aaya. Kale ka tag yahaan kyun hai?','Everything electrical came from the new company. So why has this got Kale’s tag?']},
      {t:['Parda. Tah ke nishaan ab tak dikh rahe hain.','The curtain. You can still see the fold lines.'],side:'left',why:['Tah ke nishaan naye kapde par hote hain.','Fold lines mean new cloth.']},
      {t:['Kunal ka mic. Police ne seal abhi kholi.','Kunal’s mic. The police have just broken the seal.'],side:'left',why:['Seal band thi. Kisi ne chhua nahi.','It was sealed. Nobody had touched it.']},
      {t:['Kaanch ki bottle, laal dhaage waala dibba. Neeche dhool ka nishaan.','Glass bottle, box with a red thread. A ring of dust under it.'],side:'right',why:['Dhool ek raat mein nahi jamti. Ye yahaan kai din se hai.','Dust doesn’t settle in one night. This has been here for days.']},
      {t:['Ek saal ke sikke. Tanvi ke haath mein bill hai.','One-year coins. Tanvi’s still holding the bill.'],side:'left',why:['Bill aaj dopahar ka hai.','The bill is from noon today.']}
    ]},
    win:A(['Kadam ko dono cheezein batao','Tell Kadam about both'],'film',{note:['brass','box'],learn:['Dono 18 February se yahin hain. Switch Kale Light se aaya, Daksh ki shaadi waali company. Dibba tumhare office ke naam se. Tumne kuch nahi bheja tha.','Both have been here since 18 February. The switch is from Kale Light, the firm from Daksh’s wedding. The box came in your office’s name. You never sent it.']})}),

  S('film',{time:'19:16',place:place.wing,mood:'tense',
    title:['Seema ki film mein, uske peechhe','In Seema’s video, behind her'],
    text:[
      ['Seema|Main bolne ki practice kar rahi thi, madam. Peechhe rehearsal bhi aa gayi.','Seema|I was filming my speech for practice, madam. The rehearsal got into it.'],
      ['Kunal ki jagah light waala ladka khada tha.','A boy from the lighting crew was standing in for Kunal.']
    ],
    goal:['Peechhe waala haath jis pal ruk jaata hai, film wahin roko.','Freeze the video at the moment the hand behind her stops.'],
    hints:[['Seema ko mat dekho. Uske kandhe ke peechhe dekho.','Don’t watch Seema. Watch behind her shoulder.'],['Haath neeche aata hai aur switch ke theek upar ruk jaata hai. Woh frame chahiye.','The hand comes down and stops just above the switch. That’s the frame.']],
    play:{type:'scrub',button:['Yahaan roko','Freeze here'],ok:[3],frames:[
      {at:'00:03',art:{draw:'c04_tables',when:'film',hand:0},t:['Seema: “Sir, ek saal.”','Seema: “Sir, one year.”']},
      {at:'00:07',art:{draw:'c04_tables',when:'film',hand:1},t:['Seema: “Aage nahi aa raha.”','Seema: “I can’t get past that.”']},
      {at:'00:10',art:{draw:'c04_tables',when:'film',hand:2},t:['Koi awaaz: “Aaj haath rokna. Asli haath raat ko aayega.”','A voice: “Keep your hand off it today. The real hand comes tonight.”']},
      {at:'00:13',art:{draw:'c04_tables',when:'film',hand:3},t:['Seema: “Sir.”','Seema: “Sir.”']},
      {at:'00:16',art:{draw:'c04_tables',when:'film',hand:4},t:['Seema chaunk gayi. Peechhe gaana chalu ho gaya.','Seema jumps. Behind her, the music has come on.']},
      {at:'00:19',art:{draw:'c04_tables',when:'film',hand:0},t:['Film khatam','End of video']}
    ],
      why:{1:['Haath abhi uske paas hi hai.','His hand’s still by his side.'],2:['Haath abhi neeche aa raha hai.','The hand is still coming down.'],4:['Yahaan toh haath upar hain. Ruka isse pehle tha.','His hands are up here. It stopped before this.']},
      miss:['Yahaan haath kisi cheez ke upar nahi hai.','The hand isn’t over anything here.']},
    win:A(['Kadam ko frame bhejo','Send Kadam the frame'],'invite',{learn:['21:15 par Kunal ka haath is switch par aayega. Rehearsal mein kisi ne ladke ko chhoone nahi diya. Gaana phir bhi chala.','At 21:15 Kunal’s hand comes down on this switch. At rehearsal somebody told the boy not to touch it. The song still played.']})}),

  S('invite',{time:'19:20',place:place.wing,mood:'tense',sfx:'paper',
    title:['Tohfa Seema hi kyun de?','Why must Seema be the one to give it?'],
    text:[
      ['Seema|Do card aaye the, madam. Ek mein likha hai dibba main hi doon.','Seema|I got two cards, madam. One says I have to give him the box.'],
      ['Tanvi|Maine toh ek hi bheja tha, ma’am.','Tanvi|I only sent one, ma’am.']
    ],
    goal:['Dono card palto. Nakli waale mein ek akshar kam hai. Dhoondho.','Flip the two cards. The fake is one letter short. Find it.'],
    hints:[['Neeche ki line alag hai, par usse kuch saabit nahi hota. Naam dekho.','The bottom line is different, but that proves nothing. Look at the names.'],['Bhejne waale ka naam. Hall mein kitne L hain?','The sender’s name. How many Ls are there in Hall?']],
    play:{type:'spot',need:1,
      a:{art:{paper:{style:'card',head:['SoberUp Live · Invitation','SoberUp Live · Invitation'],lines:[['Bheja: soBerUp Hall','From: soBerUp Hall'],['Guest: Seema','Guest: Seema'],['Sikka: raat 8 baje','Coin: 8 pm'],['Stage par milte hain','See you on stage']]}},label:['Pehla card','First card']},
      b:{art:{paper:{style:'card',head:['SoberUp Live · Invitation','SoberUp Live · Invitation'],lines:[['Bheja: soBerUp Hal','From: soBerUp Hal'],['Guest: Seema','Guest: Seema'],['Sikka: raat 8 baje','Coin: 8 pm'],['Dibba Sir ko tum dogi','You give sir the box']]}},label:['Doosra card','Second card']},
      spots:[
        {x:56,y:41,r:15,ok:true},
        {x:50,y:79,r:14,why:['Line alag hai, par har mehmaan ka card alag ho sakta hai. Upar dekho.','That line is different. But one guest’s card could be. Look higher up.']}
      ],miss:['Ye dono card mein same hai.','That’s the same on both cards.']},
    win:A(['Card Kadam ko do','Give the card to Kadam'],'p4',{note:'invite',learn:['Card nakli hai. Kisi ne Seema ko chuna, kyunki Kunal uske haath se kabhi mana nahi karega.','The card is fake. Somebody picked Seema because Kunal would never refuse anything from her.']})}),

  // ───────────── 4 · Chaar sheeshe
  S('p4',{part:4,at:3,time:'20:35',place:place.green,art:'view04_2',mood:'still',
    title:['Chaar sheeshe','Four mirrors'],jump:['20:35 · Green room','20:35 · The green room'],ask:['Chaalis minute. Kunal sach likhega ya nahi?','Forty minutes. Will Kunal write the truth?'],
    text:[
      ['Kadam ne Kale waala switch kinaare rakhwa diya hai, Shinde ke saamne. Jisne rakha tha, woh shaayad lene aaye. Beech mein sirf photo waala hai.','Kadam has put Kale’s switch over at the side, with Shinde watching it. Whoever left it may come back for it. Only the photo one is in the middle.'],
      ['19:24 par ~Khata ne likha: “Dono mil gaye. Waqt wahi hai. Darj.” Tumne ye sirf Kadam ko likha tha.','At 19:24 ~Khata wrote: “Both found. The time has not changed. Recorded.” You had only written it to Kadam.'],
      ['Do raaste hain. Kunal poora sach likh kar police ko de. Ya 21:15 par uske haath switch aur dibbe, dono se door rahein.','There are two ways. Kunal gives the police the whole truth in writing. Or at 21:15 you keep his hands off the switch and off the box.']
    ],actions:[A(['Kunal ka message kholo','Open Kunal’s message'],'hello')]}),

  S('hello',{time:'20:36',place:place.green,art:{art:'phoneMysa',x:62,y:48,zoom:1.5,tint:'night'},mood:'still',
    title:['Woh deewaar ke us paar se likh raha hai.','He’s texting from the other side of the wall.'],
    text:[['Kadam|20.36. Seat 9 ka ticket darwaaze par phat chuka hai. Seat khaali hai.','Kadam|20.36. The ticket for seat 9 has been torn at the door. The seat is empty.']],
    goal:['Kunal se baat karo, phir uske paas jao.','Talk to Kunal, then go to him.'],
    play:{type:'chat',with:'kunal',head:night,lines:[
      ['Kunal|tu wahin hai na','Kunal|you’re there, right'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Kunal|taxi ke paise de doon ab','Kunal|shall i pay you back for the taxi now'],
      ['Mysa|Agli baar dena.','Mysa|Next time.'],
      ['Kunal|tu toh aise bol rahi hai jaise agle hafte phir milna hai','Kunal|you say that like we’re meeting again next week'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Kunal|achha hai','Kunal|good']
    ]},
    variants:[{if:'c4_fare',play:{type:'chat',with:'kunal',head:night,lines:[
      ['Kunal|tu wahin hai na','Kunal|you’re there, right'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Kunal|taxi ka chhutta tu rakh lena','Kunal|keep the change from the taxi'],
      ['Mysa|Agli baar tujhe de doongi.','Mysa|I’ll give it to you next time.'],
      ['Kunal|tu toh aise bol rahi hai jaise agle hafte phir milna hai','Kunal|you say that like we’re meeting again next week'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Kunal|achha hai','Kunal|good']
    ]}}],
    actions:[
      A(['“Darr lag raha hai?”','“Are you scared?”'],'story',{set:'c4_scared'}),
      A(['“Darwaaza khol. Andar aa rahi hoon.”','“Open the door. I’m coming in.”'],'story')
    ]}),

  S('story',{time:'20:42',place:place.green,mood:'tense',
    title:['Kunal chaar sheeshon ko kahani suna raha hai.','Kunal is telling his story to four mirrors.'],
    text:[
      ['Kunal|baith. 21:15 waali kahani bol ke dekh raha hoon','Kunal|sit. i’m running through the 21:15 story'],
      ['Mysa|Suna.','Mysa|Go on, then.']
    ],
    variants:[
      {if:'c4_asked',text:[
        ['Kunal|seema bol rahi thi tu meri kahaniyaan gin rahi hai','Kunal|seema says you’ve been counting my stories'],
        ['Mysa|Suna.','Mysa|Go on, then.']]},
      {if:'c4_scared',text:[
        ['Kunal|darr toh roz lagta hai. aaj bas sunaayi de raha hai','Kunal|i’m scared every day. today i can just hear it'],
        ['Kunal|baith. 21:15 waali kahani bol ke dekh raha hoon','Kunal|sit. i’m running through the 21:15 story'],
        ['Mysa|Suna.','Mysa|Go on, then.']]}
    ],
    goal:['Uski kahani mein ek jhooth hai. Us line par saboot rakho.','There’s one lie in his story. Put the proof on that line.'],
    hints:[
      ['Har line par zor do. Ek jawaab mein woh haath ke baare mein atak jaata hai.','Press him on every line. On one of them he trips over a hand.'],
      ['Woh “do kadam” bol raha hai. Kal raat pul par kitne kadam the?','He says “two steps”. How many were there on the bridge last night?']
    ],
    play:{type:'confront',who:'kunal',quiet:true,art:{draw:'c04_sheeshe'},
      lines:[
        {t:['solah saal pehle, theek isi waqt, mahim pe meri gaadi se ek aadmi ko takkar lagi.','sixteen years ago, at this exact minute, my car hit a man at mahim.'],press:['Mysa|Chala kaun raha tha?\nKunal|meri gaadi thi yaar. main hi hounga','Mysa|Who was driving?\nKunal|it was my car, yaar. must’ve been me']},
        {t:['log bhaag jaate hain. maine gaadi rok di.','people drive off. i stopped the car.'],press:['Mysa|Kahaan roki?\nKunal|thoda aage. brake lagne mein time lagta hai','Mysa|Where?\nKunal|a bit further on. brakes take time']},
        {t:['woh do kadam door tha. main utra, uska haath pakda, aur ambulance aane tak wahin baitha raha.','he was two steps away. i got out, held his hand, and sat there till the ambulance came.'],press:['Mysa|Uska haath kaisa tha?\nKunal|haath... haath jaisa haath yaar. andhera tha','Mysa|What was his hand like?\nKunal|like... a hand, yaar. it was dark']},
        {t:['us raat ke baad main badal gaya. isiliye ye show hai.','that night changed me. that’s why there’s a show.'],press:['Mysa|Kab badla?\nKunal|usi raat thodi. dheere dheere','Mysa|When, exactly?\nKunal|not that same night. slowly']}
      ],lie:2,cards:['conductor','blank','steps','envelope'],proof:'steps',
      wrong:{
        conductor:['Kunal|haan, phone usne kiya. mere haath mein toh uska haath tha','Kunal|sure, he made the call. my hands were holding his'],
        blank:['Kunal|woh subah jaldi mein likha tha yaar','Kunal|i was in a rush this morning, yaar'],
        envelope:['Kunal|ye paison ki baat hai. main us raat ki baat kar raha hoon','Kunal|that’s about money. i’m talking about that night'],
        steps:['Kunal|haan, gaadi sattaais kadam aage ruki. par ruki toh thi na','Kunal|yeah, the car stopped twenty-seven steps on. but it stopped']
      },
      miss:['Kunal|ye line sach hai yaar. har show mein bolta hoon','Kunal|that line’s true, yaar. i say it at every show'],
      win:[
        ['Mysa|Do kadam? Sattaais hain. Tambe ne naape.','Mysa|Two steps? It’s twenty-seven. Tambe measured it.'],
        ['Mysa|Kal raat tu satrah pe laut aaya. Jo ek baar jaa chuka ho, use ginna nahi padta.','Mysa|Last night you turned back at seventeen. If you’d walked it once, you wouldn’t need to count.'],
        ['Kunal|har show mein uska haath pakadta hoon yaar','Kunal|i hold his hand at every show, yaar'],
        ['Kunal|us raat maine uska chehra bhi nahi dekha','Kunal|that night i never even saw his face'],
        ['Kunal|kal socha ek baar sattaais chal loon. phir jhooth nahi rahega','Kunal|last night i thought, walk it once and it won’t be a lie any more']
      ]},
    win:A(['“Toh kya kiya us raat?”','“Then what did you do that night?”'],'photo',{quiet:true,head:['Kahani toot gayi','The story breaks'],learn:['Kunal Ashok ke paas kabhi gaya hi nahi. Woh haath usne kabhi pakda hi nahi.','Kunal never went to Ashok. He never held that hand.']})}),

  S('photo',{time:'20:55',place:place.green,art:{draw:'c04_envelope',slip:true},mood:'tense',sfx:'heart',
    title:['Us photo mein tumhari sahi bhi hai.','Your signature is in that photo too.'],
    text:[
      ['Kunal|us din pehla gaana record hua tha. sabne pilaayi','Kunal|we recorded my first song that day. drinks all round'],
      ['Kunal|phone tha haath mein. do call kiye. dono chacha ko','Kunal|i had my phone. two calls. both to my uncle'],
      ['Kunal|par uski biwi ne paise rakh liye. thoda toh maaf kiya na','Kunal|but his wife kept the money. so she forgave me a bit, right'],
      ['Lifaafe ki photo tumhare phone mein hai. Kone mein tumhari chit.','The envelope photo is on your phone. Your slip’s in the corner.']
    ],
    timer:{sec:40,say:['Tanvi darwaaza baja rahi hai','Tanvi is knocking'],goto:'finger',set:'c4_thumb'},
    goal:['Use photo dikhao. Poori, ya apni chit chhupa kar?','Show him the photo. All of it, or with your slip hidden?'],
    spots:[H(40,44,['Mohar','The seal'],null,{secret:true,once:true,say:['Mohar par haath se bana ek phool hai. Ek pankhdi bhi nahi tooti.','There’s a flower drawn by hand across the seal. Not one petal is torn.']})],
    actions:[
      A(['Poori photo dikhao, apni chit ke saath','Show him everything, your slip too'],'pen',{set:'c4_owned',bond:{kunal:1}}),
      A(['Chit par angootha rakh kar dikhao','Show it with your thumb over the slip'],'finger',{set:'c4_thumb'})
    ]}),

  S('finger',{time:'20:57',place:place.green,art:{draw:'c04_envelope',slip:true,thumb:true},mood:'tense',sfx:'sting',shake:true,slam:['UNGLI HATA','MOVE YOUR FINGER'],
    title:['Kunal tumhara angootha dekh raha hai.','Kunal is looking at your thumb.'],
    text:[
      ['Kunal|khola bhi nahi usne','Kunal|she never even opened it'],
      ['Kunal|aur subah tune mujhe kya bola tha?','Kunal|and what did you say to me this morning?']
    ],
    goal:['Angootha hataogi, ya baat ghumaogi?','Do you lift your thumb, or change the subject?'],
    timer:{sec:20,say:['Woh uth raha hai.','He’s getting up.'],goto:'walk',set:'c4_hid'},
    actions:[
      A(['Angootha hata do','Lift your thumb'],'pen',{if:trust,set:['c4_owned','c4_late']}),
      A(['Angootha hata do','Lift your thumb'],'walk',{if:noTrust,set:'c4_late'}),
      A(['“Kuch nahi hai. Tu likh.”','“It’s nothing. You just write.”'],'walk',{set:'c4_hid'})
    ]}),

  S('pen',{time:'21:00',place:place.green,mood:'still',
    title:['Hall mein andhera ho gaya. Woh likh raha hai.','The hall goes dark. He is writing.'],
    text:[
      ['Kunal|khola bhi nahi usne. aur ye “ghar bhej do”... tune likha tha?','Kunal|she never even opened it. and this “send her home”... you wrote that?'],
      ['Mysa|Haan. Aaj ye bhi police ko jaayega.','Mysa|Yes. Tonight that goes to the police too.'],
      ['Kunal|toh kaagaz pakad. haath nahi ruk raha mera','Kunal|then hold the page. my hand won’t keep still']
    ],
    variants:[{if:'c4_late',text:[
      ['Kunal|mujhse likhwa rahi thi, aur khud chhupa rahi thi','Kunal|you wanted me to write, and you were hiding yours'],
      ['Mysa|Haan. Aaj ye bhi police ko jaayega.','Mysa|Yes. Tonight mine goes to the police too.'],
      ['Kunal|kal raat tu aayi thi. isliye. kaagaz pakad','Kunal|you came out for me last night. that’s the only reason. hold the page']]}],
    goal:['Kaagaz dabaye rakho jab tak woh poora likh na le.','Hold the page still until he has written all of it.'],
    hints:[['Kaagaz par ungli rakho aur uthao mat.','Put your finger on the page and don’t lift it.'],['Kaagaz khisakta hai. Ungli uske saath halke se chalao.','The page slides. Let your finger move with it a little.']],
    play:{type:'c04_likho',tall:true,sec:13,label:['Kaagaz pakdo','Hold the page'],slip:['Kunal|chhod mat. “main” pe hi ruk gaya','Kunal|don’t let go. i’m stuck on “i”'],lines:[
      ['Main gaadi chala raha tha. Nashe mein.','I was driving the car. I was drunk.'],
      ['Meri gaadi se Ashok Sawant ki maut hui.','My car killed Ashok Sawant.'],
      ['Main uske paas nahi gaya. Bhaag gaya.','I didn’t go to him. I ran.'],
      ['Do phone kiye. Dono Chacha ko.','I made two calls. Both to my uncle.']
    ],sign:['Kunal Sethi','Kunal Sethi']},
    win:A(['Dono kaagaz Kadam ko do','Give both papers to Kadam'],'sent',{learn:['Solah saal mein pehli baar Kunal ne “main” likha. Ab ye kaagaz police ke haath mein hona chahiye.','For the first time in sixteen years Kunal has written “I”. Now the police need to be holding it.']})}),

  S('sent',{time:'21:04',place:place.green,mood:'tense',
    art:{paper:{style:'receipt',head:['Unit 9 · Raseed · 21.04','Unit 9 · Receipt · 21.04'],lines:[
      ['Kunal Sethi ne khud likh kar diya.','Written and handed over by Kunal Sethi himself.'],
      ['“Main gaadi chala raha tha. Nashe mein.”','“I was driving the car. I was drunk.”'],
      ['Saath mein: M. Sahay ki chit, “Ghar bhej do.”','Attached: M. Sahay’s slip, “Send her home.”']
    ],mark:[2],foot:['V. Kadam','V. Kadam']}},
    title:['Raseed ki teesri line tumhari hai.','The third line on the receipt is yours.'],
    text:[
      ['Kadam|21.04. Mil gaya. Raseed mein aapki chit bhi hai.','Kadam|21.04. Received. Your slip is on the receipt too.'],
      ['Kadam|Bhejne se pehle padh lijiye.','Kadam|Read it before you send it.']
    ],
    goal:['~Khata ko raseed bhejni hai. Poori, ya apni line kaat kar?','~Khata needs the receipt. All of it, or with your line cut off?'],
    actions:[
      A(['Poori raseed bhejo','Send the whole receipt'],'struck',{set:['KUNAL_WROTE','c4_full']}),
      A(['Apni line kaat kar bhejo','Cut your line off and send it'],'struck',{set:['KUNAL_WROTE','c4_crop'],bond:{kadam:-1}})
    ]}),

  S('struck',{time:'21:10',threat:{label:['Seema','Seema'],time:'21:15'},place:['Hall ka gate','The hall gate'],mood:'tense',sfx:'sting',slam:['NAAM KATA','NAME STRUCK'],
    art:{paper:{style:'register',head:['Court Room 6 · list','Court Room 6 · the list'],lines:[
      ['1. Daksh Raizada, 22 Feb','1. Daksh Raizada, 22 Feb'],['2. Kunal Sethi, 25 Feb, 21:15','2. Kunal Sethi, 25 Feb, 21:15'],['3. Lata Pawar, 29 Feb','3. Lata Pawar, 29 Feb'],['4. Narmada Salunke, 4 March','4. Narmada Salunke, 4 March'],['5. Ratan Bhatia, 9 March','5. Ratan Bhatia, 9 March'],['6. Mysa Sahay, 9 March','6. Mysa Sahay, 9 March']
    ],strike:[1]}},
    title:['Naam kat gaya. Switch nahi hata.','The name is gone. The switch isn’t.'],
    text:[
      ['~Khata|Kunal Sethi. Likha hua sach mila. Naam kata.','~Khata|Kunal Sethi. Written truth received. Name struck.'],
      ['Kunal|kat gaya? sach mein?','Kunal|it’s gone? really?'],
      ['Tanvi|Tohfa cancel. Kunal sir ki jagah pehla switch Seema dabaayegi!','Tanvi|No presents tonight. And in Kunal sir’s place, Seema will press the first switch!']
    ],
    variants:[{if:'c4_crop',text:[
      ['~Khata|Kunal Sethi. Naam kata. M. Sahay ne raseed se ek line kaati. Darj.','~Khata|Kunal Sethi. Name struck. M. Sahay cut one line off the receipt. Recorded.'],
      ['Kunal|kat gaya? sach mein?','Kunal|it’s gone? really?'],
      ['Tanvi|Tohfa cancel. Kunal sir ki jagah pehla switch Seema dabaayegi!','Tanvi|No presents tonight. And in Kunal sir’s place, Seema will press the first switch!']]}],
    spots:[H(28,86,['Aakhri naam','The last name'],null,{secret:true,once:true,say:['Chhata naam tumhara hai. Uske liye aaj kisi ne kuch nahi likha.','The sixth name is yours. Nobody wrote anything for you tonight.']})],
    actions:[A(['Stage ki taraf bhaago','Run for the stage'],'brass')]}),

  S('walk',{time:'21:05',place:place.green,art:{art:'c04_gaya',fx:'flicker'},mood:'tense',sfx:'door',
    title:['Kunal uth kar chala gaya. Kaagaz kora hai.','Kunal walks out. The page is blank.'],
    text:[
      ['Kunal|mera naam jaayega, tera nahi? wah','Kunal|so my name goes in and yours doesn’t? nice'],
      ['Kunal|aaj sach stage pe bol doonga','Kunal|i’ll tell the truth on stage tonight'],
      ['Mysa|Bolne se naam nahi katta. Likhna padta hai.','Mysa|Saying it won’t strike your name. It has to be in writing.'],
      ['Kadam|21.05. Ek raasta gaya. Ab stage.','Kadam|21.05. That’s one way gone. Now the stage.']
    ],
    variants:[{if:'c4_late',text:[
      ['Kunal|mujhse likhwa rahi thi, aur khud ungli rakh ke baithi thi','Kunal|you wanted me to write, and there you sat with your thumb on it'],
      ['Kunal|aaj sach stage pe bol doonga','Kunal|i’ll tell the truth on stage tonight'],
      ['Mysa|Bolne se naam nahi katta.','Mysa|Saying it won’t strike your name.'],
      ['Kadam|21.05. Ek raasta gaya. Ab stage.','Kadam|21.05. That’s one way gone. Now the stage.']]}],
    spots:[H(41,85,['Mez par kuch chamak raha hai','Something shining on the table'],null,{secret:true,once:true,say:['Kunal ki teen angoothiyaan. Aaj woh khaali haath stage par gaya hai.','Kunal’s three rings. He’s gone on with bare hands tonight.']})],
    actions:[A(['Stage ke peechhe bhaago','Run behind the stage'],'brass')]}),

  S('brass',{time:'21:06',place:place.wing,mood:'tense',sfx:'heart',
    title:['Dono mez ek jaisi hain.','The two tables look the same.'],
    text:[
      ['Shinde|Main ek minute gate par gaya, madam. Kisi ne bola farsh ponchhna hai. Dono mez hila di.','Shinde|I went to the gate for one minute, madam. Somebody said the floor needed mopping. They’ve moved both tables.'],
      ['Shinde|Main ek hi tak pahunch sakta hoon.','Shinde|I can only get to one of them.']
    ],
    goal:['Dono photo palto. Kale waala switch ab kis mez par hai? Uspe ungli rakho.','Flip the two photos. Which table is Kale’s switch on now? Tap it.'],
    hints:[['Farsh par likhe “mat chhuo” par bharosa mat karo. Patti chipki hai, mez nahi.','Don’t trust the “don’t touch” on the floor. The label is stuck down. The table isn’t.'],['Kale waale switch ke kinaare par safed taanka hai.','Kale’s switch has one white stitch at its edge.']],
    timer:{sec:60,say:['Press ke ladke mez uthaane aa rahe hain','The press boys are coming for a table'],goto:'box',set:'c4_wrongtable'},
    play:{type:'spot',need:1,
      a:{art:{draw:'c04_tables',when:'set'},label:['20:10 par','At 20:10']},
      b:{art:{draw:'c04_tables',when:'now'},label:['Abhi','Now']},
      spots:[
        {x:59.5,y:47,r:12,ok:true},
        {x:28.3,y:47,r:12,why:['Iska kinaara seedha hai. Ye photo waala hai.','The edge on this one is straight. It’s the one for photos.']},
        {x:28,y:91,r:11,why:['Patti wahin hai jahaan thi. Upar jo rakha hai woh badla hai.','The label hasn’t moved. What’s standing above it has.']},
        {x:60,y:91,r:10,why:['Patti wahin hai jahaan thi. Upar jo rakha hai woh badla hai.','The label hasn’t moved. What’s standing above it has.']},
        {x:13,y:56,r:6,why:['Kursi sirf thodi sarki hai.','The chair has only shifted a little.']},
        {x:85,y:40,r:8,why:['Mic stand nayi company ka hai.','The mic stand belongs to the new company.']}
      ],miss:['Yahaan kuch nahi badla.','Nothing’s changed here.']},
    win:A(['“Shinde, beech waali mez hatao!”','“Shinde, get the middle table off!”'],'box',{set:'c4_brass',learn:['“Mat chhuo” ab galat mez ke neeche hai. Kale waala switch beech mein aa gaya, theek wahaan jahaan Kunal khada hoga.','“Don’t touch” is under the wrong table now. Kale’s switch has ended up in the middle, right where Kunal will stand.']}),
    variants:[
      {if:'c4_police',timer:{sec:80,say:['Press ke ladke mez uthaane aa rahe hain','The press boys are coming for a table'],goto:'box',set:'c4_wrongtable'}},
      {if:'KUNAL_WROTE',time:'21:12',threat:{label:['Seema','Seema'],time:'21:15'},
        text:[
          ['Shinde|Main ek minute gate par gaya, madam. Kisi ne bola farsh ponchhna hai. Dono mez hila di.','Shinde|I went to the gate for one minute, madam. Somebody said the floor needed mopping. They’ve moved both tables.'],
          ['Kunal|seema kaunsi pe jaa rahi hai?','Kunal|which one is seema going to?']
        ],
        timer:{sec:60,say:['Seema stage par chadh rahi hai','Seema is walking on'],goto:'stage',set:'c4_wrongtable'},
        win:A(['“Beech waali! Seema wahin jaa rahi hai!”','“The middle one! That’s where Seema’s going!”'],'stage',{set:'c4_brass',learn:['“Mat chhuo” ab galat mez ke neeche hai. Kale waala switch beech mein aa gaya, theek wahaan jahaan Seema khadi hogi.','“Don’t touch” is under the wrong table now. Kale’s switch has ended up in the middle, right where Seema will stand.']})}
    ]}),

  S('box',{time:'21:10',place:['Stage gate','The stage gate'],art:{draw:'c04_box'},mood:'tense',sfx:'bell',
    title:['Kunal ne Seema ko stage par bula liya.','Kunal has called Seema up on stage.'],
    text:[
      ['Seema|Ek saal se soch rahi hoon sir ko kya doongi. Khaali haath gayi toh mera saal ginoge?','Seema|I’ve spent a year thinking what to give sir. If I go on with nothing, will my year still count?'],
      ['Gawde|Dhaaga aur card check hua hai, madam. Andar kisi ne nahi dekha.','Gawde|They checked the thread and the card, madam. Nobody’s looked inside.'],
      ['Gawde|Main saath chalti hoon. Mere haath mein rahega.','Gawde|I’ll walk on with her. It stays in my hands.']
    ],
    goal:['Dibba stage par jaayega ya nahi? Jaldi bolo.','Does the box go on or not? Quickly.'],
    timer:{sec:25,say:['Parda uth raha hai','The curtain is going up'],goto:'stage',set:'c4_gawde'},
    actions:[
      A(['“Theek hai. Gawde stage tak le jaaye.”','“All right. Let Gawde carry it on.”'],'stage',{set:'c4_gawde'}),
      A(['“Saal tumhara hai, dibbe ka nahi. Khaali haath jao.”','“The year’s yours, not the box’s. Go on with nothing.”'],'stage',{set:'c4_box'})
    ]}),

  S('stage',{time:'21:14',place:place.stage,mood:'tense',sfx:'heart',slam:['21:14','21:14'],
    title:['Do haath. Ek switch. Ek minute.','Two hands. One switch. One minute.'],
    text:[
      ['Tumhari awaaz Kunal ke kaan mein hai. Switch saamne hai. Gawde dibba leke aa rahi hai.','You’re in Kunal’s ear. The switch is right there. And Gawde is walking on with the box.'],
      ['Kunal|haath apne aap wahin jaa raha hai. switch nahi toh gaana shuru kaise karoon?','Kunal|my hand keeps going there by itself. if not the switch, how do i start the song?']
    ],
    goal:['Dono haath khatre se door rakho. 21:15 se pehle gaana shuru karwao.','Keep both hands clear. Get the song started before 21:15.'],
    hints:[
      ['Ek haath hatao toh doosra khisak jaata hai. Alag alag mat sambhaalo.','Move one hand and the other creeps back. Stop handling them one at a time.'],
      ['Haath apne aap jaa raha hai. Raat ko phone par Kunal ne us aadmi se kya kaha tha?','The hand is going by itself. What did Kunal tell that man on the phone last night?'],
      ['Ek haath ko doosra haath pakda do.','Give one hand the other one to hold.']
    ],
    play:{type:'c04_stage',tall:true,who:'kunal',claps:3,ownTimer:true,clock:['21:14:00','21:15:00'],
      near:['Itne paas nahi. Pehle khatre se door, phir paas laao.','Not that close. Get clear of the danger first, then bring them in.'],
      nudge:[['Seema|(parde ke peechhe se) ek… do…','Seema|(from the wings) one… two…'],['Poora hall ruk gaya hai. Woh agli ka intezaar kar raha hai.','The whole hall has stopped. They’re waiting for the next one.']],
      last:['Mysa|Kunal. Raat ko us aadmi ko tune kya bola tha?','Mysa|Kunal. What did you tell that man last night?'],
      left:['‹ Baayan haath hatao','‹ Pull back the left'],right:['Daayan haath hatao ›','Pull back the right ›'],
      touch:['Peetal mat chhoona.','Don’t touch the brass.'],touchBox:['Dibba mat pakadna.','Don’t take the box.'],one:['Ek taali. Hall chup hai. Phir se.','One clap. The hall is silent. Again.'],two:['Teesri row bhi bajaane lagi. Phir se!','Row three joins in. Again!'],three:['TAALI','CLAP'],
      takes:['Kunal|arre, ye kya laaye ho 😂','Kunal|hey, what have you brought me 😂']},
    timer:{sec:42,say:['21:15 hone waala hai','It’s almost 21:15'],goto:'dark',set:'c4_slow'},
    win:A(['Kunal ke paas bhaago','Run to Kunal'],'h_fall',{set:['c4_clap','KUNAL_HURT'],quiet:true,head:['Gaana shuru hua. Phir','The song started. Then'],learn:['Poora hall khada ho gaya. Kunal hans raha tha. Usne Gawde ke haath se dibba le liya.','The whole hall got up. Kunal was laughing. He took the box out of Gawde’s hands.']}),
    variants:[
      {if:['c4_brass',{not:'c4_box'}],text:[
        ['Tumhari awaaz Kunal ke kaan mein hai. Shinde ne mez hata di. Par Gawde dibba leke stage par aa gayi hai.','You’re in Kunal’s ear. Shinde got the table off. But Gawde has walked on with the box.'],
        ['Kunal|haath apne aap udhar jaa raha hai. gaana kaise shuru karoon?','Kunal|my hand keeps going to it by itself. how do i start the song?']]},
      {if:'c4_box',win:A(['Hall ki taraf dekho','Look up at the hall'],'s_safe',{set:['c4_clap','KUNAL_SAFE'],head:['Taali','A clap'],learn:['Gaane ko switch chahiye hi nahi tha. Do khaali haath kaafi the.','The song never needed the switch. Two empty hands were enough.']})},
      {if:['c4_box',{not:'c4_brass'}],text:[
        ['Tumhari awaaz Kunal ke kaan mein hai. Dibba ruk gaya, par switch ab bhi saamne hai.','You’re in Kunal’s ear. The box has been stopped, but the switch is still in front of him.'],
        ['Kunal|haath apne aap wahin jaa raha hai. gaana kaise shuru karoon?','Kunal|my hand keeps going there by itself. how do i start the song?']]},
      {if:both,timer:{sec:50,say:['Mez waapas aa rahi hai','The table is coming back'],goto:'dark',set:'c4_slow'},text:[
        ['Mez hat gayi. Dibba ruk gaya. Hall chup hai aur press waale mez waapas la rahe hain.','The table’s gone. The box is stopped. The hall is silent, and the press boys are bringing the table back.'],
        ['Kunal|switch toh hai hi nahi. gaana shuru kaise karoon?','Kunal|there’s no switch. how do i start the song?']]},
      {if:'KUNAL_WROTE',threat:{label:['Seema','Seema'],time:'21:15'},text:[
        ['Tumhari awaaz Seema ke kaan mein hai. Kunal gate se stage ki taraf bhaag raha hai.','You’re in Seema’s ear. Kunal is running for the stage from the gate.'],
        ['Seema|Madam, haath apne aap udhar jaa raha hai. Switch nahi toh gaana shuru kaise karoon?','Seema|Madam, my hand keeps going there by itself. If not the switch, how do I start the song?']],
        play:{type:'c04_stage',tall:true,who:'seema',claps:3,ownTimer:true,clock:['21:14:00','21:15:00'],
          near:['Itne paas nahi. Pehle khatre se door, phir paas laao.','Not that close. Get clear of the danger first, then bring them in.'],
          nudge:[['Kunal|(bhaagte hue) seema! ek… do…','Kunal|(running) seema! one… two…'],['Poora hall ruk gaya hai. Woh agli ka intezaar kar raha hai.','The whole hall has stopped. They’re waiting for the next one.']],
          last:['Kunal|(bhaagte hue) seema! us haath ko doosra haath pakda de!','Kunal|(running) seema! give that hand your other hand!'],
          left:['‹ Baayan haath hatao','‹ Pull back the left'],right:['Daayan haath hatao ›','Pull back the right ›'],
          touch:['Peetal mat chhoona.','Don’t touch the brass.'],one:['Ek taali. Hall chup hai. Phir se.','One clap. The hall is silent. Again.'],two:['Teesri row bhi bajaane lagi. Phir se!','Row three joins in. Again!'],three:['TAALI','CLAP']},
        win:A(['Stage par chadho','Get up on the stage'],'w_run',{set:'c4_clap',head:['Taali','A clap'],learn:['Gaane ko switch chahiye hi nahi tha. Seema ke do khaali haath kaafi the.','The song never needed the switch. Seema’s two empty hands were enough.']})},
      {if:['KUNAL_WROTE','c4_brass'],timer:{sec:50,say:['21:15 hone waala hai','It’s almost 21:15'],goto:'dark',set:'c4_slow'},text:[
        ['Seema beech waali mez par pahunch chuki hai. Shinde door hai. Kunal bhaag raha hai. Tum uske kaan mein ho.','Seema has reached the middle table. Shinde’s too far off. Kunal is running. You’re in her ear.'],
        ['Seema|Madam, haath apne aap udhar jaa raha hai. Switch nahi toh gaana shuru kaise karoon?','Seema|Madam, my hand keeps going there by itself. If not the switch, how do I start the song?']]}
    ]}),

  S('dark',{time:'21:15',place:place.stage,art:{art:'blackout',x:50,y:62,zoom:1.8,tint:'night'},mood:'still',sfx:'thunder',shake:true,
    title:['21:15. Saari batti ek saath gayi.','21:15. Every light goes out at once.'],
    text:[['Andhere mein kisi ke daudne ki awaaz. Phir kuch nahi.','In the dark, somebody running. Then nothing.']],
    goal:['Saans roko. Batti aane tak ungli mat uthao.','Hold your breath. Don’t lift your finger until the lights come back.'],
    play:{type:'hold',sec:7,label:['Saans roko','Hold your breath'],slip:['Abhi andhera hai.','It’s still dark.']},
    win:A(['Kunal ke paas bhaago','Run to Kunal'],'h_fall',{set:'KUNAL_HURT',quiet:true,head:['Der ho gayi','Too late'],learn:['Switch stage par reh gaya tha. Kunal ka haath usi par gaya.','The switch was still on that stage. That’s where his hand went.']}),
    variants:[
      {if:['c4_brass',{not:'c4_box'}],win:A(['Kunal ke paas bhaago','Run to Kunal'],'h_fall',{set:'KUNAL_HURT',quiet:true,head:['Der ho gayi','Too late'],learn:['Dibba stage tak pahunch gaya tha. Kunal ne use haath mein le liya.','The box had made it to the stage. Kunal took it in his hands.']})},
      {if:both,win:A(['Stage ki taraf dekho','Look at the stage'],'s_safe',{set:['KUNAL_SAFE','c4_shinde'],head:['Bach gaya','He made it'],learn:['Dono purani cheezein tumne pakad li thin. Isliye andhere mein bhi Kunal ke haath khaali the.','You had caught both the old things. So even in the dark, Kunal’s hands were empty.']})},
      {if:'KUNAL_WROTE',threat:{label:['Seema','Seema'],time:'21:15'},win:A(['Stage ki taraf dekho','Look at the stage'],'w_run',{set:'c4_ran',head:['Koi bhaaga tha','Somebody ran'],learn:['Stage tak sabse pehle police nahi, Kunal pahuncha. Seema ka haath switch se ek ungli door tha.','It wasn’t the police who got there first. It was Kunal. Seema’s hand was an inch from the switch.']})}
    ]}),

  // ───────────── 5 · Kunal ne likha
  S('w_run',{time:'21:15',threat:null,place:place.stage,art:'c04_saath',mood:'crowd',sfx:'clap',
    title:['Kunal stage par hai. Haanf raha hai.','Kunal is on the stage, out of breath.'],
    text:[
      ['Seema ke dono haath uske haathon mein hain. Hall khada hokar taali baja raha hai.','He has both of Seema’s hands in his. The whole hall is on its feet.'],
      ['Mysa|Gate se yahaan tak kitne kadam the?','Mysa|How many steps from the gate?'],
      ['Kunal|gine nahi','Kunal|didn’t count']
    ],
    variants:[
      {if:'c4_hand',text:[
        ['Seema ka ek haath Kunal ke haath mein hai, doosra tumhare. Hall khada hokar taali baja raha hai.','Seema has one hand in Kunal’s and one in yours. The whole hall is on its feet.'],
        ['Mysa|Gate se yahaan tak kitne kadam the?','Mysa|How many steps from the gate?'],
        ['Kunal|gine nahi','Kunal|didn’t count']]},
      {if:'c4_ran',sfx:'heart',text:[
        ['Usne Seema ke dono haath hawa mein pakad liye. Switch ek ungli door hai.','He caught both of Seema’s hands in mid-air. The switch is an inch away.'],
        ['Mysa|Gate se yahaan tak kitne kadam the?','Mysa|How many steps from the gate?'],
        ['Kunal|gine nahi','Kunal|didn’t count']]}
    ],
    goal:['Seema ab bhi uski kahani ko sach maanti hai. Ab kya?','Seema still believes his story. What now?'],
    spots:[H(66,90,['Farsh par kuch chamka','Something shining on the floor'],null,{secret:true,once:true,say:['Seema ka ek saal waala sikka. Aisa hi ek Daksh ke sheeshe mein khonsa tha.','Seema’s one-year coin. There was one just like it tucked into Daksh’s mirror.']}),
      H(7,70,['Row 3 mein ek aadmi','A man in row three'],null,{secret:true,once:true,say:['Ek aadmi akela khada hai. Uske dono haath ek doosre ko pakde hue hain. Raat waali awaaz.','A man on his own. His two hands are holding on to each other. The voice from last night.']})],
    actions:[
      A(['Mic Kunal ke haath mein do','Put the mic in Kunal’s hand'],'w_tell',{set:'c4_mic'}),
      A(['Use chupchaap jeep tak le jao','Walk him quietly to the jeep'],'w_tell',{set:'c4_quiet'})
    ]}),

  S('w_tell',{time:'21:24',place:place.stage,art:{art:'prologue7',x:50,y:42,zoom:1.5,tint:'cold'},mood:'still',
    title:['Chaar sau log. Ek bhi awaaz nahi.','Four hundred people. Not a sound.'],
    text:[
      ['Kunal|maine uska haath nahi pakda tha. main bhaag gaya tha','Kunal|i never held his hand. i ran'],
      ['Seema|Us raat aap nahi gaye. Meri raat ko toh aaye the.','Seema|You didn’t go that night. But you came on mine.'],
      ['Kunal|mysa. list mein naam na hota toh main likhta kya?','Kunal|mysa. if my name wasn’t on that list, would i have written it?']
    ],
    variants:[{if:'c4_quiet',place:['Hall ka gate','The hall gate'],art:{art:'tiffin',x:98,y:28,zoom:2.1,tint:'night'},
      title:['Jeep ke darwaaze par Seema aa gayi.','Seema catches up at the jeep door.'],
      text:[
        ['Kunal|maine uska haath nahi pakda tha','Kunal|i never held his hand'],
        ['Seema|Pata tha, sir. Us line pe aap har baar aankh band kar lete ho.','Seema|I knew, sir. You shut your eyes at that line every time.'],
        ['Kunal|mysa. list mein naam na hota toh main likhta kya?','Kunal|mysa. if my name wasn’t on that list, would i have written it?']]}],
    goal:['Kunal ko sach bolo.','Give Kunal an honest answer.'],
    actions:[
      A(['“Nahi. Aur main bhi apni chit nahi deti.”','“No. And I wouldn’t have handed in my slip either.”'],'p5',{set:'c4_even'}),
      A(['“Ye sawaal bhi likh de.”','“Write that question down too.”'],'p5',{set:'c4_doubt'})
    ]}),

  // ───────────── 5 · Kunal bach gaya
  S('s_safe',{time:'21:15',threat:null,place:place.stage,art:{art:'c04_safe',fx:'dust'},mood:'crowd',sfx:'clap',
    title:['Pehli taali uski thi. Doosri sabki.','The first clap was his. The second was everyone’s.'],
    text:[
      ['Teesri taali par poori row 3 khadi ho gayi. Speaker par uska gaana.','On the third, all of row three stands up. His song fills the speakers.'],
      ['Seema|Sir, ek saal. Khaali haath aayi hoon.','Seema|Sir, one year. I came empty-handed.'],
      ['Kunal|main bhi. haath de','Kunal|me too. give me your hand'],
      ['Kunal|aaj kahani nahi hai. aaj sirf gaana','Kunal|no story tonight. just the song']
    ],
    variants:[{if:'c4_sing',text:[
      ['Teesri taali par poori row 3 khadi ho gayi. Speaker par uska gaana.','On the third, all of row three stands up. His song fills the speakers.'],
      ['Seema|Sir, ek saal. Khaali haath aayi hoon.','Seema|Sir, one year. I came empty-handed.'],
      ['Kunal|main bhi. haath de','Kunal|me too. give me your hand'],
      ['Kunal|mysa. raat ko tune bola tha, kuch ga. ye le','Kunal|mysa. last night you said sing me something. here']]},
    {if:'c4_shinde',title:['Batti aayi. Shinde mez ke upar leta hai.','The lights come up. Shinde is lying on the table.'],text:[
      ['Shinde|Saheb, switch jama kar liya.','Shinde|The switch is in custody, saheb.'],
      ['Seema taali bajaati hai. Phir row 3. Phir poora hall.','Seema claps. Then row three. Then the whole hall.'],
      ['Seema|Sir, ek saal. Khaali haath aayi hoon.','Seema|Sir, one year. I came empty-handed.'],
      ['Kunal|main bhi. haath de','Kunal|me too. give me your hand']]}],
    spots:[H(56,92,['Row 3 mein ek aadmi','A man in row three'],null,{secret:true,once:true,say:['Ek aadmi akela khada hai. Uske dono haath ek doosre ko pakde hue hain. Raat waali awaaz.','A man on his own. His two hands are holding on to each other. The voice from last night.']})],
    actions:[A(['Kunal se stage ke peechhe milo','Meet Kunal behind the stage'],'s_tom')]}),

  S('s_tom',{time:'21:32',place:place.wing,mood:'still',
    art:{screen:{head:['Court Room 6','Court Room 6'],sub:['21:16','21:16'],lines:[['~Khata|Kunal Sethi. Waqt nikal gaya.','~Khata|Kunal Sethi. The time has passed.'],['~Khata|Jawaab baaki. Darj.','~Khata|Answer still owed. Recorded.']]}},
    title:['Zinda hai. Par sach ab bhi kisi ne nahi likha.','He’s alive. But nobody has written the truth.'],
    text:[
      ['Kunal|“jawaab baaki” matlab? main bach gaya ya nahi?','Kunal|“answer still owed”? so am i safe or not?'],
      ['Kadam|21.32. Switch aur dibba jama. Kal subah nau baje, police station. Pen laaiye.','Kadam|21.32. Switch and box are in custody. Nine tomorrow, police station. Bring a pen.']
    ],
    goal:['Kunal ke paas kal subah tak ka waqt hai. Tum use kya kahogi?','He has until the morning. What do you tell him?'],
    actions:[
      A(['“Main bhi aaungi. Apni chit leke.”','“I’ll be there too. With my slip.”'],'p5',{set:'c4_promise'}),
      A(['“Akele jaana. Is baar poore sattaais kadam.”','“Go alone. All twenty-seven steps this time.”'],'p5',{set:'c4_solo'})
    ]}),

  // ───────────── 5 · Kunal hospital mein. He is badly hurt and he lives, on every road.
  S('h_fall',{time:'21:15',threat:null,place:place.stage,art:{draw:'c04_floor'},mood:'still',sfx:'glass',
    title:['Kunal neeche hai. Gaana ab bhi chal raha hai.','Kunal is down. The song is still playing.'],
    text:[
      ['Speaker par usi ki awaaz. Neeche uska khaali haath.','His voice in the speakers. His empty hand on the boards.'],
      ['Kadam|21.15. Thamba. Koi kuch na chhue. Ambulance.','Kadam|21.15. Thamba. Nobody touch anything. Ambulance.'],
      ['Seema|Saans chal rahi hai. Madam, saans chal rahi hai!','Seema|He’s breathing. Madam, he’s breathing!']
    ],
    variants:[{if:{not:'c4_clap'},title:['Kunal neeche hai. Gaana shuru hi nahi hua.','Kunal is down. The song never started.'],text:[
      ['Chaar sau log chup. Farsh par uska khaali haath.','Four hundred people, not a sound. His empty hand on the boards.'],
      ['Kadam|21.15. Thamba. Koi kuch na chhue. Ambulance.','Kadam|21.15. Thamba. Nobody touch anything. Ambulance.'],
      ['Seema|Saans chal rahi hai. Madam, saans chal rahi hai!','Seema|He’s breathing. Madam, he’s breathing!']]}],
    goal:['Ambulance gate dhoondh rahi hai. Tum ek hi jagah ho sakti ho.','The ambulance can’t find the gate. You can only be in one place.'],
    actions:[
      A(['Uska haath pakdo, ambulance aane tak','Hold his hand until the ambulance comes'],'h_phone',{set:'c4_haath'}),
      A(['Gate tak bhaago, ambulance ko raasta dikhao','Run to the gate and bring the ambulance in'],'h_phone',{set:'c4_gate'})
    ]}),

  S('h_phone',{time:'21:38',place:['Hospital','The hospital'],art:{art:'cooper',x:4,y:34,zoom:1.7,tint:'cold'},mood:'still',
    title:['“Bach jaayega. Par waqt lagega.”','“He’ll live. But it will take time.”'],
    text:[
      ['Seema|Gaayega kab, doctor?','Seema|When can he sing, doctor?'],
      ['Doctor|Abhi bol bhi nahi sakta. Gaane ki baat mahino baad.','Doctor|He can’t even talk yet. Ask me about singing in a few months.'],
      ['Kunal ka phone do baar baj kar kat gaya. Teesri baar Seema utha leti hai.','Kunal’s phone rings and stops. Twice. The third time, Seema picks up.']
    ],
    goal:['Seema phone par hai. Tum kya karogi?','Seema is on the phone. What do you do?'],
    play:{type:'call',with:'seema',lines:[
      ['Awaaz|Kunal sir? Aaj meri pehli raat hai.','Voice|Kunal sir? It’s my first night.'],
      ['Seema|Sir aaj bol nahi sakte. Main Seema hoon. Mera aaj ek saal hua.','Seema|Sir can’t talk tonight. I’m Seema. I made a year today.'],
      ['Awaaz|Toh main phone rakh doon?','Voice|Shall I hang up, then?'],
      ['Seema|Nahi. Doodh waala aane tak main baithi hoon.','Seema|No. I’ll sit here till the milkman comes.']
    ]},
    variants:[
      {if:'c4_haath',text:[
        ['Doctor|Haath kisne pakda tha? Usi se jaaga raha.','Doctor|Who was holding his hand? That kept him awake.'],
        ['Kadam|Ambulance chaar minute galat gate par khadi rahi.','Kadam|The ambulance sat at the wrong gate for four minutes.'],
        ['Doctor|Abhi bol nahi sakta. Gaane ki baat mahino baad.','Doctor|He can’t talk yet. Ask me about singing in a few months.'],
        ['Kunal ka phone do baar baj kar kat gaya. Teesri baar Seema utha leti hai.','Kunal’s phone rings and stops. Twice. The third time, Seema picks up.']]},
      {if:'c4_gate',text:[
        ['Doctor|Ambulance chaar minute pehle aayi. Isliye bacha.','Doctor|The ambulance got here four minutes sooner. That’s why he made it.'],
        ['Seema|Stage par aankh kholi thi unhone. Aapko dhoondh rahe the.','Seema|He opened his eyes on the stage. He was looking for you.'],
        ['Doctor|Abhi bol nahi sakta. Gaana toh mahino baad.','Doctor|He can’t talk yet. Singing is months away.'],
        ['Kunal ka phone do baar baj kar kat gaya. Teesri baar Seema utha leti hai.','Kunal’s phone rings and stops. Twice. The third time, Seema picks up.']]}],
    actions:[
      A(['Uska doosra haath pakad lo. Tumne kaha tha.','Take her other hand. You said she could.'],'p5',{if:'c4_hand',set:'c4_held'}),
      A(['Uska doosra haath pakad lo','Take her other hand'],'p5',{unless:'c4_hand',set:'c4_held'}),
      A(['Bahar jaakar Kadam ke paas khadi raho','Go out and stand with Kadam'],'p5',{set:'c4_outside'})
    ]}),

  // ───────────── 5 · Raat
  S('p5',{part:5,at:5,time:'22:36',place:['Mahim se pehle','Just before Mahim'],art:{art:'wait',x:36,y:34,zoom:1.5},mood:'night',
    title:['Nau minute','Nine minutes'],jump:['22:36 · Ghar ka raasta','22:36 · The way home'],ask:['Woh khaali seat kisne rakhi thi?','Who was keeping that empty seat?'],
    text:[
      ['Kunal zinda hai. Uska naam ab bhi list par hai.','Kunal is alive. His name is still on the list.'],
      ['Tumhari chit ab bhi sirf tumhare phone mein hai.','Your slip is still only on your phone.'],
      ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']
    ],
    variants:[
      {if:'c4_promise',text:[
        ['Kunal zinda hai. Uska naam ab bhi list par hai.','Kunal is alive. His name is still on the list.'],
        ['Kal subah tumhe apni chit leke police station jaana hai. Tumne haan bol diya hai.','Tomorrow morning you take your slip to the police. You’ve said yes now.'],
        ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']]},
      {if:['KUNAL_WROTE','c4_even'],text:[
        ['Kunal Kadam ki jeep mein hai. Raat waala phone usne Seema ko de diya: “teesri baar zaroor uthaana.”','Kunal is in Kadam’s jeep. He has left the night phone with Seema: “always pick up the third time.”'],
        ['Tumhari chit usi file mein hai. Kunal ne apna kaagaz uske upar rakha, taaki pehle woh dikhe.','Your slip is in the same file. Kunal laid his page on top, so his would be seen first.'],
        ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']]},
      {if:['KUNAL_WROTE','c4_doubt'],text:[
        ['Kunal Kadam ki jeep mein hai. Usne woh sawaal sach mein likh diya. Raat waala phone ab Seema ke paas hai.','Kunal is in Kadam’s jeep. He really did write that question down. Seema has the night phone now.'],
        ['Tumhari chit usi file mein hai. Kal uska case phir khulega.','Your slip is in the same file. His case opens again tomorrow.'],
        ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']]},
      {if:['KUNAL_HURT','c4_held'],text:[
        ['Kunal zinda hai. Bol nahi sakta. Kadam ne report mein likha: “23 minute late. Zimmedaar: V. Kadam.”','Kunal is alive. He can’t speak. Kadam’s report says: “23 minutes late. Responsible: V. Kadam.”'],
        ['Seema ab bhi uske phone par hai. Uski mummy aayi, tab usne tumhara haath chhoda.','Seema is still on his phone. She let go of your hand when her mummy came.'],
        ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']]},
      {if:['KUNAL_HURT','c4_outside'],text:[
        ['Kunal zinda hai. Teesri manzil, machine ke saath. Bol nahi sakta.','Kunal is alive. Third floor, on a machine. He can’t speak.'],
        ['Kadam ne report mein likha: “23 minute late. Zimmedaar: V. Kadam.”','Kadam’s report says: “23 minutes late. Responsible: V. Kadam.”'],
        ['Abhishek gaadi leke aaya. Usne kuch nahi poochha.','Abhishek brought the car. He hasn’t asked you anything.']]}
    ],
    actions:[A(['Aankhein band karo','Close your eyes'],'home')]}),

  S('home',{time:'22:36',place:['Mahim se pehle','Just before Mahim'],mood:'still',
    art:{draw:'c04_lids',hear:[['Khidki ka sheesha. Ek ungli neeche.','The window. Down by one finger.'],['Pen chal raha hai.','A pen, moving.'],['Dheere se, kaagaz phaadne ki awaaz.','Paper, torn off very quietly.']]},
    title:['Woh samajh raha hai tum so gayi ho.','He thinks you’ve fallen asleep.'],
    text:[
      ['Abhishek|So gayi?','Abhishek|Asleep?'],
      ['Tum soyi nahi ho. Bas aankhein kholne ka mann nahi hai.','You aren’t. You just don’t feel like opening your eyes.']
    ],
    goal:['Sone ka natak karo. Ungli mat uthao.','Pretend to be asleep. Don’t lift your finger.'],
    play:{type:'hold',sec:9,label:['Aankhein band rakho','Keep your eyes shut'],slip:['Abhishek|Palak hili. So jao, so jao.','Abhishek|That eyelid moved. Go on, sleep.']},
    win:A(['Ghar chalo','Go on home'],'ticket',{head:['Bill','The bill'],learn:['Tumhare baal khidki mein phanse the. Usne sheesha ek ungli neeche kiya. Phir bill par likha: “Nau minute neend. Paanch star. Koi charge nahi.”','Your hair was caught in the window. He lowered the glass by one finger. Then he wrote the bill: “Nine minutes’ sleep. Five stars. No charge.”']}),
    variants:[
      {if:'KUNAL_HURT',art:{draw:'c04_lids',hear:[['Engine band hai.','The engine is off.'],['Tumhare phone par ek hi tik. Phir kuch nahi.','One tick from your phone. Then nothing.'],['Woh abhi bhi baitha hai.','He’s still sitting there.']]},title:['Kunal ke naam ke neeche likha hai: online.','Under Kunal’s name it says: online.'],
        text:[['Woh Seema hai. Woh ab bhi us call par baithi hai.','It’s Seema. She’s still sitting on that call.'],['Abhishek|Kuch bolna zaroori nahi hai.','Abhishek|You don’t have to say anything.']],
        goal:['Aankhein band karo. Ungli mat uthao.','Close your eyes. Don’t lift your finger.'],
        play:{type:'hold',sec:9,label:['Aankhein band rakho','Keep your eyes shut'],slip:['Abhishek|Main yahin hoon. Aur thodi der.','Abhishek|I’m right here. A little longer.']},
        win:A(['Ghar chalo','Go on home'],'ticket',{head:['Nau minute','Nine minutes'],learn:['Nau minute tak usne gaadi chalu nahi ki. Bill par sirf itna likha: “Jab tum kaho, tab chalenge.”','For nine minutes he didn’t start the car. On the bill he wrote only: “We’ll go when you say.”']})},
      {if:['KUNAL_HURT','c4_fare'],text:[['Woh Seema hai. Kunal ka taxi waala chhutta ab bhi tumhare purse mein hai. Tumne kaha tha, agli baar.','It’s Seema. Kunal’s change from the taxi is still in your purse. You said you’d give it to him next time.'],['Abhishek|Kuch bolna zaroori nahi hai.','Abhishek|You don’t have to say anything.']]}
    ]}),

  S('ticket',{time:'23:41',place:place.dadar,mood:'still',sfx:'paper',
    title:['Tambe seat 9 ka ticket utha laaya hai.','Tambe has brought you the ticket for seat 9.'],
    text:[
      ['Kadam|23.41. Koi andar nahi aaya tha. Darwaaze waala har show mein ye ticket khud phaadta hai.','Kadam|23.41. Nobody came in on it. The doorman tears that ticket himself, every show.'],
      ['Kadam|Bolta hai, ticket aaya toh aadmi bhi aa gaya.','Kadam|He says if the ticket came, the man came.']
    ],
    goal:['Phate hue ticket ko jodo. Kunal ne kab se khareeda hai?','Put the ticket back together. How long has Kunal been buying it?'],
    hints:[['Pehle upar ki line banao: Row 3, Seat 9.','Start with the top line: Row 3, Seat 9.'],['Do tukde chhuo, woh jagah badal lenge.','Tap two pieces and they swap places.']],
    play:{type:'tear',cols:3,rows:2,paper:ticketPaper},
    win:A(['Tanvi se poochho','Ask Tanvi'],'buyer',{note:'ticket',head:['Kunal ka naam kahin nahi hai','Kunal’s name isn’t on it'],learn:['Chhe show, chhe ticket. Kunal ne ek bhi nahi khareeda. Har baar Hira Mhatre. Court ke gate waali Hira.','Six shows, six tickets. Kunal didn’t buy a single one. Every time it was Hira Mhatre. Hira from the court gate.']})}),

  S('buyer',{time:'23:43',place:place.dadar,art:{draw:'c04_seat',slip:true,tickets:6},mood:'still',
    title:['Sabko laga koi aur rakhta hai.','Everyone thought it was someone else.'],
    text:[['Kadam|23.43. Paise Hira ke nahi hain. Koi aur deta hai.','Kadam|23.43. It isn’t Hira’s money. Somebody else pays.']],
    reveal:{key:'c4_seat',right:['koiaur'],yes:['Sahi pakda. Seat Kunal ne kabhi nahi rakhi.','You called it. Kunal never kept that seat.'],no:['Sabko yahi laga tha. Seat Kunal ne kabhi nahi rakhi.','That’s what everyone thought. Kunal never kept that seat.']},
    goal:['Tanvi se baat karo, phir seedha Hira se poochho.','Hear Tanvi out, then ask Hira herself.'],
    play:{type:'chat',with:'tanvi',lines:[
      ['Tanvi|Ma’am, humein laga seat Kunal sir rakhte hain.','Tanvi|Ma’am, we thought Kunal sir kept that seat.'],
      ['Tanvi|Unhe laga hum rakhte hain.','Tanvi|He thought we did.'],
      ['Mysa|Itne saal mein kisi ne poochha nahi?','Mysa|And in all these years nobody asked?'],
      ['Tanvi|Itni achhi baat thi, ma’am. Kaun poochhta?','Tanvi|It was such a nice thing, ma’am. Who’d ask?']
    ]},
    actions:[
      A(['Hira se poochho: paise kaun deta hai?','Ask Hira who pays'],'end_w',{if:'KUNAL_WROTE'}),
      A(['Hira se poochho: paise kaun deta hai?','Ask Hira who pays'],'end_s',{if:'KUNAL_SAFE'}),
      A(['Hira se poochho: paise kaun deta hai?','Ask Hira who pays'],'end_h',{if:'KUNAL_HURT'})
    ]}),

  S('end_w',{end:true,again:{goto:'photo',label:['Photo waale pal par wapas jao','Go back to the photo']},time:'23:44',place:place.dadar,art:hiraChat,mood:'night',sfx:'sting',
    title:['Bas ek akshar.','Just one letter.'],
    text:[
      ['Woh seat Ashok ke liye thi hi nahi. Kunal ke liye thi. Har show mein, theek uski aankhon ke saamne.','That seat was never for Ashok. Somebody kept it for Kunal to look at, every single show.'],
      ['Kunal ka naam kat gaya. Chaar naam baaki hain, aur aakhri tumhara hai.','Kunal’s name is struck. Four are left, and the last one is yours.'],
      ['Is raat ke teen ant the. Tumne ek dekha. Agar tum chit par angootha rakh deti?','This night had three endings. You’ve seen one. What if you’d put your thumb over that slip?']
    ],
    variants:[{if:'c4_late',text:[
      ['Woh seat Ashok ke liye thi hi nahi. Kunal ke liye thi. Har show mein, theek uski aankhon ke saamne.','That seat was never for Ashok. Somebody kept it for Kunal to look at, every single show.'],
      ['Kunal ka naam kat gaya. Chaar naam baaki hain, aur aakhri tumhara hai.','Kunal’s name is struck. Four are left, and the last one is yours.'],
      ['Is raat ke teen ant the. Tumne ek dekha. Agar pul par tumne uska haath na pakda hota?','This night had three endings. You’ve seen one. What if you hadn’t gone to him on the bridge?']]}],
    next:['Daksh ki yaad mein sab milenge. Aur Lata kehti hai us raat usne doctor ko chhe baar phone kiya tha.','Everyone meets to remember Daksh. And Lata says she called the doctor six times that night.']}),

  S('end_s',{end:true,again:{goto:'photo',label:['Photo waale pal par wapas jao','Go back to the photo']},time:'23:44',place:place.dadar,art:hiraChat,mood:'night',sfx:'sting',
    title:['Bas ek akshar.','Just one letter.'],
    text:[
      ['Woh seat Ashok ke liye thi hi nahi. Kunal ke liye thi. Har show mein, theek uski aankhon ke saamne.','That seat was never for Ashok. Somebody kept it for Kunal to look at, every single show.'],
      ['Kunal ka naam ab bhi list par hai. Aage likha hai: jawaab baaki.','Kunal’s name is still on the list. Next to it: answer owed.'],
      ['Is raat ke teen ant the. Tumne ek dekha. Agar tumne apni chit bhi dikha di hoti?','This night had three endings. You’ve seen one. What if you’d shown him your slip as well?']
    ],
    next:['Daksh ki yaad mein sab milenge. Aur Lata kehti hai us raat usne doctor ko chhe baar phone kiya tha.','Everyone meets to remember Daksh. And Lata says she called the doctor six times that night.']}),

  S('end_h',{end:true,again:{goto:'box',label:['Dibbe waale pal par wapas jao','Go back to the box']},time:'23:44',place:place.dadar,art:hiraChat,mood:'night',sfx:'sting',
    title:['Bas ek akshar.','Just one letter.'],
    text:[
      ['~Khata|Kunal Sethi. Zinda. Jawaab baaki. Darj.','~Khata|Kunal Sethi. Alive. Answer still owed. Recorded.'],
      ['Woh seat Ashok ke liye thi hi nahi. Kunal ke liye thi. Har show mein, theek uski aankhon ke saamne.','That seat was never for Ashok. Somebody kept it for Kunal to look at, every single show.'],
      ['Is raat ke teen ant the. Baaki do mein Kunal apne pairon par stage se utarta hai.','This night had three endings. In the other two, Kunal walks off that stage.']
    ],
    next:['Daksh ki yaad mein sab milenge. Aur Lata kehti hai us raat usne doctor ko chhe baar phone kiya tha.','Everyone meets to remember Daksh. And Lata says she called the doctor six times that night.']})
  ]}
})
