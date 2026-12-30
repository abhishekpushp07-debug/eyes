// Chapter 13 · Rahi · 7 and 8 March 2028
TAREEKH.chapter(13, ({S,A,H}) => {
  // A crop whose middle is (cx,cy) of the picture; on() turns a point of the picture into a point of the crop.
  const clamp = v => Math.max(0,Math.min(100,v))
  const shot = (art,cx,cy,zoom,more = {}) => ({art,x:Math.round(clamp((cx-50/zoom)/(1-1/zoom))),y:Math.round(clamp((cy-50/zoom)/(1-1/zoom))),zoom,...more})
  const on = (s,px,py) => [Math.round(s.x+s.zoom*(px-s.x)),Math.round(s.y+s.zoom*(py-s.y))]
  // The same for scenes where the picture fills an upright phone: (cx,cy) lands in the free part above the words.
  const tall = (art,cx,cy,zoom,more = {},w = .36,top = 33) => ({art,x:Math.round(clamp((cx-50*w/zoom)/(1-w/zoom))),y:Math.round(clamp((zoom*cy-top)/(zoom-1))),zoom,...more})
  // One scene, several pasts. Each group is [line number, [condition, line], ...] and at most one of its conditions holds.
  const cross = (text,...groups) => groups.reduce((all,[i,...opts]) => all.flatMap(v => [v,...opts.map(([on,line]) => ({if:[...v.if,...[].concat(on)],text:v.text.map((x,k) => k === i ? line : x)}))]),[{if:[],text}]).filter(v => v.if.length).sort((a,b) => a.if.length-b.if.length)
  const gone = 'LEFT12', here = {not:'LEFT12'}, silent = {not:'HUM13'}
  const me = {label:['Tum','You'],time:'21:00',day:2}                      // after midnight the clock is Mysa's own
  const night = o => ({day:1,threat:me,place:['Call · Court Room 6','On the call · Court Room 6'],...o})

  // ---- Sound shapes for c13_awaaz and c13_milaan. Seconds. See review/c13/custom-plays.md
  const tap7 = at => [{at,k:'type',n:7,step:.2},{at:+(at+2.1).toFixed(2),k:'type',n:1}]
  const cards = {
    mugdha:{name:['Mugdha','Mugdha'],tell:['7 tap, ruk, 1 tap','7 taps, stop, 1 tap'],shape:tap7(.3)},
    zarine:{name:['Zarine','Zarine'],tell:['Moti, bina ruke','Pearls, non-stop'],shape:[{at:.2,k:'pearl',n:9,step:.33}]},
    hira:{name:['Hira','Hira'],tell:['2 sikke','2 coins'],shape:[{at:.9,k:'coin',n:2,step:.6}]},
    judge:{name:['Judge Sahab','Judge Sahab'],tell:['7 second chup','7 silent seconds'],shape:[{at:0,k:'ask'},{at:.1,k:'gap',len:7},{at:7.1,k:'voice',len:1.2}]},
    bhave:{name:['Nandini Bhave','Nandini Bhave'],tell:['Glass, 2 baar','A glass, 2 times'],shape:[{at:1,k:'glass',n:2,step:.35}]}
  }
  const track1 = [...tap7(.4),...tap7(4),{at:8.2,k:'paper',len:1.1},...tap7(10),{at:13.6,k:'type',n:1}]
  // Both lines are asked something, both go quiet, both have a glass. Only the count tells them apart.
  const track2 = [{at:.2,k:'voice',len:1.2,t:['“Padhiye.”','“Read it.”']},{at:2,k:'ask',t:['Line 3 poochhti hai: “Shuru karein?”','Line 3 asks: “Shall we begin?”']},{at:2,k:'gap',len:7},{at:9.1,k:'voice',len:1.3,t:['“Haan.”','“Yes.”']},{at:12,k:'glass',n:1,t:['Tan.','Clink.']},{at:13.2,k:'paper',len:1.6}]
  const track3 = [{at:.4,k:'glass',n:2,step:.35,t:['Tan. Tan.','Clink. Clink.']},{at:2.1,k:'voice',len:1.5,t:['“Shuru karein?”','“Shall we begin?”']},{at:4,k:'ask',t:['Line 2 poochhti hai: “Kaagaz hai?”','Line 2 asks: “Do you have it in writing?”']},{at:4,k:'gap',len:3},{at:7.1,k:'voice',len:2.4,t:['“Ilzaam mere paas likha hua hai.”','“I have the charge in writing.”']},{at:10.2,k:'glass',n:2,step:.35,t:['Tan. Tan.','Clink. Clink.']},{at:12.4,k:'voice',len:1.7,t:['“Dobara nahi padhungi.”','“I won’t read it twice.”']},{at:14.9,k:'paper',len:.8}]
  const ladder = [{at:0,k:'ladder',amp:1},{at:.75,k:'ladder',amp:.42},{at:1.25,k:'ladder',amp:.3},{at:1.6,k:'ladder',amp:.2}]
  const move = (list,by) => list.map(e => ({...e,at:+(e.at+by).toFixed(2)}))

  const spotLock = shot('view07_1',32,58,1.9), lane = tall('wait',32,34,1.12,{tint:'night'},.36,36)
  const bench = [
    {at:'00:31:05',art:{draw:'c13_bench',step:'empty'},t:['Bench khaali hai.','The bench is empty.']},
    {at:'00:34:20',art:{draw:'c13_bench',step:'mugdha_in'},t:['Mugdha. Haath mein ••001 waala phone. Khud lekar aayi hai.','Mugdha. She’s holding the ••001 phone. She brought it in herself.']},
    {at:'00:41:48',art:{draw:'c13_bench',step:'mugdha_sits'},t:['Mugdha bench par. Akeli.','Mugdha on the bench. Alone.']}
  ]
  // Ira's call at 00:25 answers what you told Mugdha at 00:20.
  const iraSays = (mine,last) => ({type:'call',with:'ira',lines:[
    ['Ira|Akeli hain, ma’am?','Ira|Are you alone, ma’am?'],
    ['Ira|Meri pehli salary ke din aapne poocha tha, paas baith jaaoon?','Ira|The day I got my first salary, you asked if you could sit with me.'],
    ['Mysa|Tumne kya kaha tha?','Mysa|What did you say?'],
    ['Ira|Main khadi ho gayi thi.','Ira|I stood up.'],
    mine,
    ['Ira|Ab Unit 9 jaa rahi hoon. Jo aapko bataya, wahi unko bataungi.','Ira|I’m going to Unit 9 now. I’ll tell them what I told you.'],
    last
  ]})
  const usise = ['Ira|Chhutki ko aapne nahi bataya. Thank you. Woh main bataungi.','Ira|You didn’t tell Chhutki. Thank you. I’ll do that.'], sachdi = ['Ira|Aaj phir mera jawaab aapne de diya, ma’am.','Ira|You’ve answered for me again, ma’am.'], jhoothdi = ['Ira|Aur teesra jhooth? Woh mere liye tha, ma’am?','Ira|And the third lie? Was that one for me, ma’am?']
  const bina = ['Ira|Aapne koi shart nahi rakhi thi. Phir bhi pehle bola.','Ira|You never set any conditions. And you still went first.'], shart = ['Ira|Aapki shart ke liye nahi. Aapne pehle bola, isliye.','Ira|Not because of your condition. Because you went first.']

  return {
  title:['Rahi','She stayed'],date:['Mangalvaar, 7 March','Tuesday, 7 March'],
  cover:tall('fort',14,28,1.25,{tint:'night'}),
  hook:['Aaj raat 00:00 par ek mare hue aadmi ke number se call aayega.','At 00:00 tonight, a dead man’s number is going to call you.'],
  threat:{label:['Hearing','Hearing'],time:'00:00',day:1},
  recap:[
    ['Ira tumhari junior hai. Kal raat usne maana: Daksh ko usi ne maara, aur apni badi behen Revaa ko bhi.','Ira is your junior. Last night she told you she killed Daksh, and her own big sister, Revaa.'],
    ['~Khata ki list mein Ira saatvan naam hai. Hearing usne khud maangi hai.','Ira is the seventh name on ~Khata’s list. She asked for a hearing herself.'],
    ['List chaar log chalate hain. Datta pakda gaya. Teen baaki hain, aur ek jo unke message type karta hai.','Four people run the list. Datta has been caught. Three are left, and someone who types their messages.']
  ],
  line:[
    ['06:40',['Saatvan naam','The seventh name']],['16:20',['Awaaz ki aadat','What a voice gives away']],['00:00',['Call','The call']],
    ['00:12',['Line 4','Line 4']],['00:52',['Unit 9','Unit 9']],['01:05',['Fort ki gali','The lane in Fort']]
  ],
  sets:['HUM13'],defaults:{STAY12:true},
  keep:['c13_sachdi','c13_jhoothdi','c13_usise','c13_turant','c13_ruko','c13_khud','c13_zbhej','c13_zarine','c13_naram','c13_zor','c13_band','c13_khuli'],
  people:[
    {id:'rege',names:['Judge Sahab','V. S. Rege','Rege'],name:'Judge V. S. Rege',say:['Court Room 6 ke judge','judge of Court Room 6'],about:['V. S. Rege. Court Room 6 ke judge. Roz subah chhe baje tumhe ek phool ki photo bhejte hain.','V. S. Rege, the judge of Court Room 6. He sends you a picture of a flower at six every morning.']},
    {id:'c13l2',link:false,names:['Line 2'],name:'Line 2',say:['naam nahi pata','name unknown'],about:['Call par ek badli hui awaaz.','An altered voice on the call.']},
    {id:'c13l3',link:false,names:['Line 3'],name:'Line 3',say:['naam nahi pata','name unknown'],about:['Call par ek badli hui awaaz.','An altered voice on the call.']}
  ],
  evidence:{
    ilzaam:{title:['Ira par ilzaam','The charge against Ira'],text:['“Jaanti thi. Chup rahi.”\nIra ko pata tha ki Daksh police ko sab likh ke dega. Usne court ko nahi bataya.','“She knew. She kept quiet.”\nIra knew Daksh was going to confess in writing. She didn’t tell the court.'],art:{paper:{style:'court',head:['Court Room 6','Court Room 6'],lines:[['7. Ira Deshmukh','7. Ira Deshmukh'],['Jaanti thi. Chup rahi.','She knew. She kept quiet.'],['Hearing: 8 March, 00:00','Hearing: 8 March, 00:00']]}}},
    card001:{title:['Ashok Sawant ka card','Ashok Sawant’s card'],text:['Court gate ka typist, jagah 19. Uska number ••001 aaj ~Khata ke paas hai.\nAshok 3 June 2011 ko Mahim mein maara gaya.','A typist at the court gate, spot 19. His number, ••001, is the one ~Khata uses now.\nAshok was killed at Mahim on 3 June 2011.'],art:spotLock},
    fortwali:{title:['Number kisko gaya?','Who got the number back?'],text:['Hira ne number us insaan ko lautaya jo Ashok ke baad akela reh gaya. Woh aaj bhi Fort mein kaam karta hai.','Hira gave the number back to the person Ashok left behind. That person still works in Fort.']},
    tape:{title:['21:31 ki recording','The 21:31 recording'],text:['22 February, 21:31. Zarine ne Nandini Bhave ko bataya ki Daksh sab likh ke dega. Bhave kuch nahi boli. Uska glass do baar baja.\n21:41 par khabar aayi ki Daksh gir gaya.','22 February, 21:31. Zarine told Nandini Bhave that Daksh would put it all in writing. Bhave said nothing. Her glass clinked twice.\nAt 21:41 came the news that Daksh had fallen.'],art:shot('twinphones',80,50,2.4)},
    tak:{title:['Mugdha ki typing: “Didi bolti hai…”','Mugdha’s typing: “My sister says…”'],text:['Saat tap. Ruk. Ek tap.\n“Didi bolti hai, meri ungliyaan mujhse zyaada bolti hain.”','Seven taps. A stop. One tap.\n“My sister says my fingers talk more than I do.”'],art:shot('fort',14,72,2.2)},
    badidi:{title:['~Khata ki galti: “Badi Di”','~Khata’s slip: “Badi Di”'],text:['4 March. ~Khata ne Revaa ko do second ke liye “Badi Di” likha, yaani badi behen. Phir badal diya.','4 March. For two seconds ~Khata called Revaa “Badi Di”, big sister. Then changed it.'],art:{paper:{style:'register',head:['4 March','4 March'],lines:[['Badi Di ka naam kata. Darj.','Badi Di struck off. Recorded.'],['(badla hua) Unka naam kata. Darj.','(edited) Her name struck off. Recorded.']],mark:[0]}}},
    saat:{title:['Judge Sahab ke saat second','Judge Sahab’s seven seconds'],text:['Har jawaab se pehle saat second ki chuppi. Court mein bhi, phone par bhi.','Seven seconds of silence before every answer. In court and on the phone.'],art:shot('view07_2',42,86,2.2)},
    clip:{title:['Baalon ka clip','A hair clip'],text:['Fort ke peechhe waale kamre mein, cutter ke neeche mila. Wahan paanch daftar ka kaam hota hai.','Found under the paper cutter in the back room at Fort. Five offices share that room.'],art:shot('view13_1',38,76,2)},
    seedhi:{title:['00:12 ki seedhi','The ladder at 00:12'],text:['Fort ki gali mein lohe ki seedhi giri. Wahi awaaz usi second Line 4 par bhi aayi.','An iron ladder fell in the lane at Fort. In the same second, the same sound came through on Line 4.'],art:shot('c13_zameen',20,58,2.3)}
  },
  questions:[
    {q:['~Khata ke liye type kaun karta hai?','Who types for ~Khata?'],from:'notice',to:'mugdha2',a:['Mugdha. Ira ki chhoti behen.','Mugdha. Ira’s younger sister.']},
    {q:['Line 2 aur Line 3 par kaun hai?','Who is on Line 2 and Line 3?'],from:'line23',to:'rege',a:['Judge V. S. Rege aur sarkari vakeel Nandini Bhave.','The judge, V. S. Rege, and the prosecutor, Nandini Bhave.']},
    {q:['Line 4 par kaun tha?','Who was on Line 4?'],from:'uchhli'},
    {q:['Badi Di ko court ne nahi maara. Mugdha ko sach kaun batayega?','The court didn’t kill Badi Di. Who tells Mugdha the truth?'],from:'chhutki',to:'p4',a:['Uska jawaab 00:20 par tumhare paas tha.','At 00:20 that answer was yours to give.']},
    {q:['9 March ko tumhare liye kya rakha hai?','What is waiting for you on 9 March?'],from:'nau'},
    {q:['Hira ne ••001 number kisko lautaya?','Who did Hira give the ••001 number back to?'],from:'jagah'}
  ],
  scenes:[
  // ============================================================ 1
  S('p1',{part:1,at:0,jump:['Saatvan naam','The seventh name'],title:['Aadhi raat ko court lagegi','Court sits at midnight'],art:{draw:'c13_lines',open:[]},mood:'night',
    text:[
      ['Kal raat Ira ne maana. Daksh ko usne maara. Apni badi behen Revaa ko bhi.','Last night Ira owned up. She killed Daksh. And Revaa, her own big sister.'],
      ['Aaj raat 00:00 par phone par uski hearing hai. Uski vakeel tum ho.','Tonight at 00:00 she has a hearing, by phone. You are her lawyer.'],
      ['Teen log sunenge. Ek likhega. Naam koi nahi batayega.','Three people will listen. One will type. Nobody will give a name.']
    ],
    ask:['Jinhe dekh nahi sakti, unhe pakdogi kaise?','How do you catch people you can’t see?'],
    actions:[A(['Phone dekho','Look at your phone'],'notice')]}),

  S('notice',{time:'06:40',place:['Dadar, ghar','Dadar, home'],title:['~Khata ka message','A message from ~Khata'],art:tall('dadar',46,80,1.4,{},.69,45),mood:'tense',sfx:'buzz',
    goal:['Padho aur jawaab do.','Read it and answer.'],
    play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[
      ['~Khata|Saat. Ira Deshmukh. Hearing aaj raat 00:00. Phone par. Darj.','~Khata|Seven. Ira Deshmukh. Hearing tonight, 00:00. By phone. Recorded.'],
      ['~Khata|Ilzaam: Jaanti thi. Chup rahi. Darj.','~Khata|Charge: She knew. She kept quiet. Recorded.'],
      ['~Khata|Saabit hua toh uski tareekh 8 March. Darj.','~Khata|If proved, her date is 8 March. Recorded.'],
      ['~Khata|Teen sunne waale. Ek likhne waala. Chaar line, awaaz badli hui. Darj.','~Khata|Three to listen. One to type. Four lines, voices altered. Recorded.'],
      ['~Khata|Naam sahi liya, toh jawaab milega. Galat liya, toh sawaal humara. Darj.','~Khata|Name one right and you get an answer. Get it wrong and the question is ours. Recorded.']
    ]},
    actions:[
      A(['“Ira ki taraf se main bolungi.”','“I’ll speak for Ira.”'],'ira1',{note:'ilzaam'}),
      A(['“Pehle chaaron ke naam do.”','“Give me the four names first.”'],'ira1',{note:'ilzaam',set:'c13_maange',toast:['~Khata: “Awaaz sun lena. Darj.”','~Khata: “You will have their voices. Recorded.”']})
    ]}),

  S('ira1',{time:'07:05',place:['Call · Ira apne ghar par','On the phone · Ira at home'],title:['“Woh maine kiya hai”','“That one I did”'],art:{face:'ira'},mood:'quiet',
    text:[['Police ne raat bhar poocha. Ira kuch nahi boli. Ab uske ghar ke bahar constable khada hai.','The police questioned her all night. Ira said nothing. Now there’s a constable outside her flat.']],
    goal:['Ek khooni ke liye bologi? Kis shart par?','Will you speak for a killer? On what terms?'],
    play:{type:'call',with:'ira',lines:[
      ['Ira|Ma’am. Message dekha?','Ira|Ma’am. Did you see the message?'],
      ['Mysa|Tumne Daksh ko maara hai, Ira. Main kya bachaun?','Mysa|You killed Daksh, Ira. What am I supposed to defend?'],
      ['Ira|Woh nahi. Woh maine kiya hai.','Ira|Not that. That one I did.'],
      ['Ira|Bas itna boliyega ki maine jhooth nahi bola.','Ira|Just tell them I didn’t lie.'],
      ['Mysa|Aur police ko sach kab bologi?','Mysa|And when do you tell the police the truth?'],
      ['Ira|Jis din aap apna bolengi, ma’am.','Ira|The day you tell yours, ma’am.']
    ]},
    actions:[
      A(['“Main bolungi. Koi shart nahi.”','“I’ll do it. No conditions.”'],'bag',{set:'c13_bina',bond:{ira:1}}),
      A(['“Bolungi. Phir tum khud police ke paas jaogi.”','“I’ll do it. Then you go to the police yourself.”'],'bag',{set:'c13_shart'})
    ],
    variants:[{if:'LEFT12',place:['Call · Ira kahin bahar hai','On the phone · Ira is out somewhere'],text:[['Kal raat Ira nikal gayi thi. Police use dhoondh rahi hai. Phone usne sirf tumhara uthaya.','Ira walked out last night. The police are looking for her. Yours is the only call she’s answered.']]}]}),

  S('bag',{time:'10:10',place:['Fort, tumhara office','Fort, your office'],title:['Philo ne ek thaila rakha hai','Philo has left you a bag'],art:shot('fort',50,60,1.3),sfx:'paper',
    text:[
      ['Tumhara office khaali ho raha hai.','Your office is being cleared out.'],
      ['Philo|Madam, safaai mein jo neeche gira tha, sab is thaile mein hai. P.','Philo|Madam, everything that fell during the cleaning is in this bag. P.']
    ],
    goal:['Thaile mein ek phata hua card hai. Tukde jodo.','There’s a torn card in the bag. Put it together.'],
    hints:[['Do tukde chhuo, woh aapas mein jagah badal lenge.','Tap two pieces and they swap places.'],['“Typing” waali line sabse upar aati hai, number neeche.','The “Typing” line goes at the top, the number near the bottom.']],
    play:{type:'tear',cols:3,rows:2,paper:{style:'card',head:['Typing · English, Marathi, Hindi','Typing · English, Marathi, Hindi'],lines:[['A. SAWANT','A. SAWANT'],['Court ka bada gate, jagah 19','Main court gate, spot 19'],['Phone: ••••• ••001','Phone: ••••• ••001']],foot:['Ek panna, ek rupaya','One rupee a page']}},
    win:A(['Court ke gate par jao','Go to the court gate'],'jagah',{note:'card001',learn:['••001 wahi number hai jisse ~Khata likhta hai. Ye Ashok Sawant ka tha, jo 2011 mein Mahim mein maara gaya.','••001 is the number ~Khata writes from. It belonged to Ashok Sawant, who was killed at Mahim in 2011.']})}),

  S('jagah',{time:'10:50',place:['Court ka bada gate','The main court gate'],title:['Jagah 19','Spot 19'],art:spotLock,mood:'crowd',
    text:[
      ['Hira|Ashok bhau? 2011 mein gaye. Jagah maine li, number lauta diya.','Hira|Ashok bhau? Gone in 2011. I took his spot and gave the number back.'],
      ['Mysa|Kisko?','Mysa|To who?'],
      ['Hira ki ungliyon mein do sikke bajte hain. Khan. Khan.','Two coins knock together in Hira’s fingers. Chink. Chink.'],
      ['Hira|Jo peeche akela reh gaya, usko. Naam nahi bolte, madam.','Hira|To the one he left behind. We don’t say the name, madam.']
    ],
    goal:['Hira ek hi baat batayegi. Kaise poochhogi?','Hira will tell you one thing. How do you ask?'],
    spots:[H(...on(spotLock,31,64),['Purana box','The old box'],null,{once:true,secret:true,say:['Dhakkan par abhi bhi likha hai: A. SAWANT. Kisi ne mitaya nahi.','The lid still says A. SAWANT. Nobody has rubbed it out.']})],
    actions:[
      A(['“Naam boliye. Aaj raat ek jaan jaa sakti hai.”','“I need the name. Someone could die tonight.”'],'p2',{set:'c13_zor',toast:['Hira: “Police ko likh ke dungi. Aapko nahi.”','Hira: “The police can have it in writing. Not you.”']}),
      A(['“Naam rehne dijiye. Woh theek hai?”','“Keep the name. Is that person all right?”'],'p2',{set:'c13_naram',note:'fortwali',toast:['Hira: “Theek. Aaj bhi Fort mein hi kaam hai.”','Hira: “Fine. Still works right here in Fort.”']})
    ]}),

  // ============================================================ 2
  S('p2',{part:2,at:1,jump:['Awaaz ki aadat','What a voice gives away'],title:['Awaaz badal sakti hai. Aadat nahi.','You can change a voice. Not a habit.'],art:tall('abEdit',47,36,1.5,{},.26,28),
    text:[
      ['Raat ko sabki awaaz badli hui hogi. Chehra koi nahi dikhega.','Tonight every voice will be altered. You won’t see a single face.'],
      ['Par bolte waqt har insaan kuch karta hai, bina soche.','But everybody does something when they talk, without thinking.'],
      ['Aaj jo bhi tumse baat kare, dhyaan se suno.','Whoever talks to you today, listen closely.']
    ],
    ask:['Kiski aadat raat ko use pakdwayegi?','Whose habit will give them away tonight?'],
    actions:[A(['Zarine se milo','See Zarine'],'tape')]}),

  S('tape',{time:'11:30',place:['Fort, Zarine ka cabin','Fort, Zarine’s room'],title:['Zarine ne ek call chhupayi thi','Zarine kept a call from you'],art:shot('twinphones',80,50,2.4),mood:'still',
    text:[
      ['Zarine|Daksh ki raat, 21:31. Maine gaadi se Nandini Bhave ko phone kiya.','Zarine|The night Daksh died, 21:31. I rang Nandini Bhave from my car.'],
      ['Zarine|Main bolti rahi. Usne ek word nahi kaha.','Zarine|I talked. She never said a word.'],
      ['Mysa|Call lagi bhi thi?','Mysa|Did it even connect?']
    ],
    goal:['Doosri taraf koi tha? Woh awaaz dhoondo jo gaadi ki nahi hai.','Was anyone there? Find the sound that didn’t come from the car.'],
    hints:[['Zarine gaadi mein thi. Kaunsi cheez gaadi mein nahi bajti?','Zarine was in her car. What wouldn’t you hear in a car?'],['Beech waali awaaz phir se suno. Patli hai. Do baar.','Play the one in the middle again. It’s thin. It comes twice.']],
    play:{type:'listen',len:22,ok:[3],marks:[
      {at:1.5,kind:'tick',t:['Tick. Tick. Tick.','Tick. Tick. Tick.']},
      {at:4.6,kind:'voice',t:['“Nandini, pehli March ko Daksh tumhare paas aa raha hai.”','“Nandini, Daksh is coming to see you on the first of March.”']},
      {at:8.4,kind:'voice',t:['“Woh sab likh ke dega.”','“He’s going to put it all in writing.”']},
      {at:11.4,kind:'glass',t:['Tan. Tan.','Clink. Clink.']},
      {at:14.4,kind:'voice',t:['“Please, woh appointment cancel karo.”','“Please, cancel that appointment.”']},
      {at:17.4,kind:'click',t:['Moti. Tik tik tik tik. Bina ruke.','Pearls. Click click click click. Never stopping.']},
      {at:20,kind:'door',t:['Khat.','Clunk.']}
    ],why:{0:['Ye gaadi ka indicator hai.','That’s the car’s indicator.'],1:['Ye Zarine khud hai.','That’s Zarine herself.'],2:['Ye Zarine khud hai.','That’s Zarine herself.'],4:['Ye Zarine khud hai.','That’s Zarine herself.'],5:['Zarine ke gale ke moti. Woh gaadi mein thi.','Zarine’s pearls. She was in the car.'],6:['Zarine gaadi se utri. Ye uska darwaaza hai.','That’s Zarine getting out. Her own car door.']},
      miss:['Ye gaadi ke andar ki awaaz hai.','That came from inside the car.']},
    win:A(['Recording rakh lo','Keep the recording'],'mugdha',{note:'tape',learn:['Call lagi thi. Bhave ne 21:31 par sab suna. Uska glass do baar baja, woh kuch nahi boli. 21:41 par Daksh ke girne ki khabar aayi.','It connected. At 21:31 Bhave heard it all. Her glass clinked twice and she said nothing. At 21:41 came the news that Daksh had fallen.']})}),

  S('mugdha',{time:'12:15',place:['Fort, tumhara office','Fort, your office'],title:['Mugdha, captions waali','Mugdha, who writes the captions'],art:tall('fort',16,74,1.7,{},.69,45),mood:'quiet',
    text:[['Mugdha caption likhti hai. Jo sunti hai, sab. Revaa ke Live ke bhi usi ne likhe the.','Mugdha writes captions. Every sound she hears. She did the ones for Revaa’s Live, too.']],
    goal:['Zarine ki recording Mugdha ko dogi?','Do you give Mugdha the recording?'],
    play:{type:'call',with:'mugdha',lines:[
      ['Mugdha|Ma’am! Aaj bhi aapki peechhe waali kursi roki thi. Aap aayi nahi.','Mugdha|Ma’am! I saved your seat at the back again. You didn’t come.'],
      ['Mysa|Ye tak-tak kya hai?','Mysa|What’s that tapping?'],
      ['Mugdha|Sorry. Main baat karte karte type karti hoon.','Mugdha|Sorry. I type while I talk.'],
      ['Tak tak tak tak tak tak tak. Ruk. Tak.','Tap tap tap tap tap tap tap. Stop. Tap.'],
      ['Mugdha|Didi bolti hai, meri ungliyaan mujhse zyaada bolti hain.','Mugdha|My sister says my fingers talk more than I do.']
    ]},
    actions:[
      A(['“Ek recording hai. Har awaaz likh dogi?”','“I’ve got a recording. Will you write down every sound?”'],'judge',{note:'tak',set:'c13_bheja'}),
      A(['“Kuch nahi. Kursi ke liye thank you.”','“It’s nothing. Thanks for saving the seat.”'],'judge',{note:'tak'})
    ]}),

  S('judge',{time:'13:10',place:['Call · Judge Sahab','On the phone · Judge Sahab'],title:['Phool bhejne waale Judge Sahab','The judge who sends you flowers'],art:shot('view07_2',42,86,2.2),mood:'still',
    text:[
      ['Roz subah chhe baje ek phool. Tumhare teeno case bhi inhone hi sune the.','A flower at six every morning. He also heard all three of your cases.'],
      ['Mysa|Judge Sahab, Ira ne naam badla tab witness aap the?','Mysa|Judge Sahab, when Ira changed her name, were you the witness?']
    ],
    goal:['Woh soch rahe hain. Button dabaye rakho, beech mein mat bolo.','He’s thinking. Hold the button down and don’t speak over him.'],
    hints:[['Ungli button par rakho aur hilao mat.','Keep your finger on the button and don’t move it.'],['Jab tak gola poora na bhare, chhodna mat.','Don’t let go until the ring is full.']],
    play:{type:'hold',sec:7,label:['Chup raho','Stay quiet'],slip:['Judge Sahab|Aap phir beech mein bol padi, Miss Sahay.','Judge Sahab|You’ve spoken over me again, Miss Sahay.']},
    win:A(['Unka jawaab suno','Hear his answer'],'judge2',{note:'saat',learn:['Poore saat second. Court mein bhi itne hi lagte the. Judge Sahab har jawaab se pehle saat second lete hain.','Seven seconds exactly. It was the same in court. Judge Sahab takes seven seconds before every answer.']})}),

  S('judge2',{time:'13:11',place:['Call · Judge Sahab','On the phone · Judge Sahab'],title:['“Haan. Main tha.”','“Yes. It was me.”'],
    art:{draw:'c13_form',form:{style:'form',head:['Naam badalne ka form','Change of name'],lines:[['Naya naam: Ira Deshmukh','New name: Ira Deshmukh'],['Tareekh: 6 March 2017','Date: 6 March 2017'],['Witness: V. S. Rege','Witness: V. S. Rege']],foot:['Aaj ki call: 13:11','Today’s call: 13:11']}},
    text:[
      ['Judge Sahab|Haan. Main tha. Achhi ladki hai. Kam bolti hai.','Judge Sahab|Yes. It was me. A good girl. Doesn’t say much.'],
      ['Judge Sahab|Aaj aap bhi kam boliyega. Aadhi raat ke baad dimaag galat faisle karta hai.','Judge Sahab|Say less yourself tonight. After midnight the mind makes poor decisions.']
    ],
    goal:['Form ko dekho. Phir phone rakho.','Look at the form. Then hang up.'],
    spots:[
      H(80,63,['Unki sahi','His signature'],null,{once:true,say:['Seedhi sahi. Haath zara bhi nahi kaanpa.','A straight signature. His hand didn’t shake at all.']}),
      H(40,75,['Call ka waqt','Time of the call'],null,{once:true,secret:true,set:'c13_slip',say:['Mysa|Aadhi raat? Maine toh waqt bataya hi nahi tha.','Mysa|Midnight? I never told him what time it was.']})
    ],
    actions:[A(['“Thank you, Judge Sahab.”','“Thank you, Judge Sahab.”'],'abhi')]}),

  S('abhi',{time:'14:00',place:['Abhishek ka message','A message from Abhishek'],title:['Abhishek ki naukri gayi','Abhishek has lost his job'],art:'objP1302',mood:'quiet',
    text:[['2016 mein usne beeme waalon ko kaati hui photo di thi. Aaj poori de aaya.','In 2016 he gave the insurance company a cropped photo. Today he handed in the whole one.']],
    goal:['Tumne subah se kuch nahi khaya. Kya likhogi?','You haven’t eaten since morning. What do you type?'],
    play:{type:'chat',with:'abhishek',lines:[
      ['Abhishek|Naukri gayi. Do card le liye, teesra lauta diya.','Abhishek|Fired. They took two of my cards and gave the third one back.'],
      ['Mysa|Teesra kyun?','Mysa|Why the third?'],
      ['Abhishek|Woh mera bus pass tha.','Abhishek|It was my bus pass.'],
      ['Abhishek|Lunch review. Bhurji paav, saadhe chaar star.','Abhishek|Lunch review. Egg bhurji and pav, four and a half stars.'],
      ['Abhishek|Baaki aadha star Kadam sahab ko diya. Unhe bhookh lagi thi.','Abhishek|Gave the other half star to Kadam sahab. He was hungry.'],
      ['Abhishek|Tumne khaya, Vakeel sahiba?','Abhishek|Have you eaten, Vakeel sahiba?']
    ]},
    actions:[
      A(['“Haan.”','“Yes.”'],'waves',{set:'c13_jhooth'}),
      A(['“Nahi.”','“No.”'],'waves',{set:'c13_bhookhi',bond:{abhishek:1}})
    ]}),

  S('waves',{time:'16:20',place:['Abhishek ka edit room','Abhishek’s edit room'],title:['Awaaz dikhti bhi hai','You can see a voice, too'],art:shot('abEdit',66,46,1.4),mood:'quiet',
    text:[
      ['Abhishek|App se awaaz badal jaati hai. Aadat nahi badalti.','Abhishek|An app can change your voice. It can’t change your habits.'],
      ['Kadam|16.20. Dikhao.','Kadam|16.20. Show me.'],
      ['Abhishek|Pehle aapki awaaz, Kadam sahab.','Abhishek|We’ll start with your voice, Kadam sahab.']
    ],
    variants:cross([
      ['Abhishek|App se awaaz badal jaati hai. Aadat nahi badalti.','Abhishek|An app can change your voice. It can’t change your habits.'],
      ['Kadam|16.20. Dikhao.','Kadam|16.20. Show me.'],
      ['Abhishek|Pehle aapki awaaz, Kadam sahab.','Abhishek|We’ll start with your voice, Kadam sahab.']
    ],
      [0,['c13_bhookhi',['Abhishek|Ye paav khao. App se awaaz badalti hai, aadat nahi.','Abhishek|Eat this pav. An app changes your voice, not your habits.']]],
      [2,['c13_bheja',['Mugdha ke caption aa gaye. Ek line hai: [glass, do baar].','Mugdha’s captions are in. One line says: [glass, twice].']]]),
    goal:['Dono patti mein wahi aadat dhoondo aur us par ungli rakho.','Find the habit that shows up in both strips and put your finger on it.'],
    hints:[['Upar aaj ki awaaz hai, neeche purani. Jo dono mein hai, wahi aadat hai.','Today’s sound is on top, an old one below. Whatever is in both is the habit.'],['Judge Sahab: lambi khaali jagah. Bhave: do patli lakeerein. Kadam: aakhri word.','Judge Sahab: a long empty stretch. Bhave: two thin spikes. Kadam: his last word.']],
    play:{type:'c13_awaaz',tall:true,mode:'aadat',len:16,
      words:{type:['Tak tak tak tak tak tak tak','Tap tap tap tap tap tap tap'],type1:['Tak','Tap'],paper:['[kaagaz]','[paper]'],cough:['[khaansi]','[cough]'],tick:['[gaadi ka indicator]','[car indicator]']},
      talk:['Abhishek|Bolte toh sab hain. Bolne ke beech mein dekho.','Abhishek|Everybody talks. Look at what happens in between.'],rounds:[
      {who:'kadam',name:['Kadam','Kadam'],old:['Kal ka phone','Yesterday’s call'],now:['Is waqt','Right now'],
        a:[{at:.6,k:'voice',len:1.1,t:['“16.20.”','“16.20.”']},{at:2.4,k:'voice',len:1.2,t:['“Laptop dekha.”','“Seen the laptop.”']},{at:4.4,k:'voice',len:1.2,t:['“Samjha nahi.”','“Don’t get it.”']},{at:7.4,k:'thamba',len:.8,t:['“Thamba.”','“Thamba.”']}],
        b:[{at:1.2,k:'voice',len:1.1,t:['“09.15.”','“09.15.”']},{at:3.1,k:'voice',len:1.3,t:['“Gaadi mili.”','“Found the car.”']},{at:5.2,k:'voice',len:1.1,t:['“Khaali thi.”','“It was empty.”']},{at:9.2,k:'thamba',len:.8,t:['“Thamba.”','“Thamba.”']}],
        ok:['thamba'],yes:['Abhishek|Waqt, do baat, “Thamba.” Har baar. Paanch star.','Abhishek|The time, two facts, “Thamba.” Every time. Five stars.'],no:['Kadam|Woh toh sab bolte hain.','Kadam|Everybody says that.']},
      {who:'judge',name:['Judge Sahab','Judge Sahab'],old:['Court, 2014','In court, 2014'],now:['Aaj, 13:10','Today, 13:10'],
        a:[{at:.4,k:'ask',t:['“Witness aap the?”','“Were you the witness?”']},{at:.5,k:'gap',len:7},{at:7.5,k:'voice',len:1.6,t:['“Haan. Main tha.”','“Yes. It was me.”']},{at:10.6,k:'tick',n:3,step:.6,t:['[ghadi]','[a clock]']},{at:13,k:'gap',len:2}],
        b:[{at:.6,k:'paper',len:1.4},{at:3.2,k:'ask',t:['“Objection, my lord.”','“Objection, my lord.”']},{at:3.3,k:'gap',len:7},{at:10.3,k:'voice',len:1.8,t:['“Overruled.”','“Overruled.”']},{at:13.4,k:'cough'}],
        ok:['gap'],min:6,yes:['Mysa|2014 mein bhi saat. Aaj bhi saat.','Mysa|Seven in 2014. Seven today.'],no:['Abhishek|Ye ek hi patti mein hai. Aadat dono mein hogi.','Abhishek|That’s only in one strip. A habit will be in both.']},
      {who:'bhave',name:['Nandini Bhave','Nandini Bhave'],old:['Court, 2012','In court, 2012'],now:['22 Feb, 21:31','22 Feb, 21:31'],
        a:[{at:.8,k:'tick',n:3,step:.5},{at:4.6,k:'voice',len:2,t:['“Woh sab likh ke dega.”','“He’s going to put it all in writing.”']},{at:7.6,k:'glass',n:2,step:.35,t:['Tan. Tan.','Clink. Clink.']},{at:10.4,k:'voice',len:1.6,t:['“Cancel karo.”','“Cancel it.”']},{at:13.2,k:'tick',n:2,step:.5}],
        b:[{at:.5,k:'voice',len:2.2,t:['“Iska jawaab hai aapke paas?”','“Do you have an answer to that?”']},{at:3.6,k:'paper',len:1.6},{at:6.4,k:'glass',n:2,step:.35,t:['Tan. Tan.','Clink. Clink.']},{at:9,k:'voice',len:1.8,t:['“Koi sawaal nahi.”','“No further questions.”']}],
        ok:['glass'],yes:['Mysa|Jab jawaab nahi hota, tab uska glass bajta hai.','Mysa|Her glass clinks when she doesn’t have an answer.'],no:['Abhishek|Ye ek hi patti mein hai. Aadat dono mein hogi.','Abhishek|That’s only in one strip. A habit will be in both.']}
    ],keep:cards,done:['Mugdha ke tap, Zarine ke moti, Hira ke sikke. Kul paanch card.','Mugdha’s taps, Zarine’s pearls, Hira’s coins. Five cards.']},
    win:A(['Card saath le lo','Take the cards with you'],'bet13',{learn:['Aadat saalon baad bhi wahi rehti hai. Paanch logon ke card tumhare paas hain. Raat ko inhi se naam nikalega.','A habit stays the same for years. You have cards for five people. Tonight you’ll use them to put names to voices.']})}),

  S('bet13',{time:'18:30',place:['Fort, tumhara office','Fort, your office'],title:['Raat se pehle ek naam','One name before tonight'],art:shot('envelopes',72,52,1.6),mood:'still',
    text:[['Kadam|18.30. Andaaza likh ke band karo. Baad mein mat badalna.','Kadam|18.30. Write your guess and seal it. No changing it later.']],
    play:{type:'bet',key:'KHATA13',ask:['~Khata ke liye type kaun karta hai?','Who types for ~Khata?'],who:['hira','rege','philo','mugdha'],seal:['Lifaafa band. Aadhi raat ko khulega.','Sealed. It opens at midnight.']},
    win:A(['Lifaafa rakh do','Put the envelope away'],'p3')}),

  // ============================================================ 3
  S('p3',{part:3,at:2,jump:['Baarah baje','Midnight'],title:['Awaazon ka court','A court made of sound'],art:tall('phoneMysa',42,46,1.1,{},.26,30),mood:'night',
    text:[
      ['Tumhari taraf tum aur Ira. Saamne chaar line. Zarine darwaaze ke bahar.','On your side, you and Ira. Facing you, four lines. Zarine is outside the door.'],
      ['Abhishek ka laptop har line alag record karega.','Abhishek’s laptop will record every line separately.'],
      ['Naam sahi, toh sawaal tumhara. Naam galat, toh sawaal unka.','Get a name right and you ask. Get it wrong and they do.']
    ],
    ask:['Chaar line par kaun hai?','Who is on the four lines?'],
    actions:[A(['Lamp jalao','Switch on the lamp'],'philo')]}),

  S('philo',{time:'23:40',place:['Fort, tumhara office','Fort, your office'],title:['Philo ghar jaa rahi hai','Philo is going home'],art:tall('fort',24,34,1.5,{tint:'night'},.69,45),mood:'night',
    text:[['Peechhe ke kamre mein koi type kar raha hai. Ek jaisa, bina ruke. Paanch daftar ka kaam wahin hota hai.','Someone is typing in the back room. Steady, never stopping. Five offices share it.']],
    goal:['Khidki ka kya karogi?','What do you do about the window?'],
    play:{type:'chat',with:'philo',lines:[
      ['Philo|Madam, main nikal rahi hoon. Aapka khaana dabbe mein hai.','Philo|Madam, I am leaving now. Your dinner is in the tiffin.'],
      ['Philo|Neeche ladke Women’s Day ke phool laga rahe hain. Bahut shor hoga.','Philo|The boys are putting up the Women’s Day flowers downstairs. It will be very noisy.'],
      ['Philo|Aap khidki band rakhiyega, madam.','Philo|Please keep the window shut, madam.']
    ]},
    actions:[
      A(['Khidki band karo','Shut the window'],'pichla',{set:'c13_band'}),
      A(['Khuli rehne do, hawa chahiye','Leave it open, you need the air'],'pichla',{set:'c13_khuli'})
    ]}),

  S('pichla',{time:'23:51',place:['Fort, peechhe ka kamra','Fort, the back room'],title:['Typing achanak ruk gayi','The typing stops dead'],mood:'still',sfx:'door',
    text:[['Mysa|Kaun hai?','Mysa|Who’s there?'],['Koi jawaab nahi.','No answer.']],
    goal:['Kamre mein torch ghumao. Teen cheezein dhoondo.','Sweep the torch round the room. Find three things.'],
    hints:[['Torch dheere ghumao. Jahan kuch chamke, wahan ungli uthao.','Move the torch slowly. Lift your finger where something glints.'],['Kaagaz ka dher, daayin taraf ki gaddi, aur baayin taraf khidki.','The stack of paper, the cushion on the right, and the window on the left.']],
    play:{type:'search',art:'view13_1',dark:true,finds:[
      {x:76,y:82,r:11,must:true,name:['Kaagaz','Paper'],say:['Kaagaz abhi garam hai. Kisi ne abhi abhi chhaapa hai.','The paper’s still warm. Someone has only just printed it.']},
      {x:84,y:54,r:10,must:true,name:['Gaddi','Cushion'],say:['Gaddi dabi hui hai. Koi abhi yahan se utha hai.','The cushion is dented. Someone just got up from here.']},
      {x:19,y:42,r:14,must:true,name:['Khidki','Window'],say:['Band dukaanon ke paas do aadmi khade hain. Tumhari khidki dekh rahe hain.','Two men are standing by the closed shops. They’re watching your window.']},
      {x:38,y:77,r:10,secret:true,note:'clip',name:['Baalon ka clip','Hair clip'],say:['Cutter ke neeche baalon ka clip. Din mein yahan das log kaam karte hain.','A hair clip under the cutter. Ten people work in here during the day.']}
    ],miss:['Yahan kuch nahi hai.','Nothing here.']},
    win:A(['Khidki se jhaanko','Lean out of the window'],'joote',{learn:['Jo type kar raha tha, abhi abhi gaya hai. Is kamre ki khidki bhi tumhari waali gali par khulti hai.','Whoever was typing has only just left. This room looks onto the same lane as yours.']})}),

  S('joote',{time:'23:54',place:['Fort ki gali, khidki se','The lane, from your window'],title:['Gali mein do aadmi','Two men in the lane'],art:{draw:'c13_foto',id:'c13_parda',live:'phone',at:[27.5,40],pos:'50% 88%'},mood:'night',
    text:[
      ['Abhishek|Hum chhupe hue the.','Abhishek|We were hiding.'],
      ['Kadam|23.54. Main khada tha. Ye chhupa hua tha.','Kadam|23.54. I was standing. He was hiding.'],
      ['Abhishek|Phoolon ka video bana raha hoon. Naukri nahi hai, overtime hai.','Abhishek|I’m filming the flowers. No job, still doing overtime.'],
      ['Kadam|Naam milte hi uthaoon, ya ruk jaaoon?','Kadam|You get a name. Do I go in or wait?']
    ],
    goal:['Abhi gaye toh kaagaz bachenge, call shaayad nahi. Ruke toh ulta.','Go now and you save the papers, maybe not the call. Wait, and it’s the other way round.'],
    spots:[H(27,41,['Phoolon ke peechhe roshni','A light behind the flowers'],null,{secret:true,say:['Abhishek|Main phool hoon. Mujhe mat dekho.','Abhishek|I’m a flower. Don’t look at me.']})],
    actions:[
      A(['“Naam milte hi jaana.”','“Go the second I name them.”'],'ring',{set:'c13_turant'}),
      A(['“Call khatm hone tak rukna.”','“Wait till the call is over.”'],'ring',{set:'c13_ruko'})
    ]}),

  S('ring',night({time:'00:00',place:['Fort, tumhara office','Fort, your office'],title:['Mare hue aadmi ka number','The dead man’s number'],art:{draw:'c13_ring',name:['••001','••001'],room:['Court Room 6','Court Room 6'],sub:['Ira tumhare saath hai','Ira is on your side']},mood:'tense',sfx:'ring',slam:['00:00','00:00'],
    text:[
      ['Ashok Sawant ka phone. Woh 2011 se zinda nahi hai.','Ashok Sawant’s phone. He’s been dead since 2011.'],
      ['Ira|Main sun rahi hoon, ma’am.','Ira|I’m listening, ma’am.']
    ],
    actions:[A(['Phone uthao','Answer it'],'line1')]})),

  S('line1',night({time:'00:01',title:['Line 1 bolti nahi','Line 1 never speaks'],art:shot('phoneMysa',50,45,1.7,{tint:'night'}),mood:'still',
    text:[
      ['Line 2 aur Line 3 abhi bahar hain. Line 4 andar hai, par chup.','Line 2 and Line 3 are still outside. Line 4 is in, but silent.'],
      ['~Khata|Naam lijiye, ya chup rahiye. Darj.','~Khata|Give a name or stay silent. Recorded.']
    ],
    variants:[{if:'c13_maange',text:[
      ['Line 2 aur Line 3 abhi bahar hain. Line 4 andar hai, par chup.','Line 2 and Line 3 are still outside. Line 4 is in, but silent.'],
      ['~Khata|Subah naam maange the. Ab khud lijiye. Darj.','~Khata|You asked for names this morning. Find them yourself. Recorded.']
    ]}],
    goal:['Line 1 ko dabake suno. Phir jiska card mile, us par daalo.','Press Line 1 to listen. Then drop the card that matches.'],
    hints:[['Tap gino. Kitne ke baad ungli rukti hai?','Count the taps. How many before the finger stops?'],['Zarine ke moti kabhi nahi rukte. Hira ke sikke do hi bajte hain. Saat par kaun rukta hai?','Zarine’s pearls never stop. Hira’s coins only sound twice. Who stops at seven?']],
    play:{type:'c13_awaaz',tall:true,mode:'court',len:16,cards,
      cost:'c13_galat',bad:['Galat naam','Wrong name'],toll:['~Khata|Galat naam. Ab sawaal humara. Darj.','~Khata|Wrong name. The question is ours now. Recorded.'],lines:[{n:1,cue:3.4,track:track1,answer:'mugdha',yes:['Mysa|Saat, ruk, ek. Mugdha.','Mysa|Seven, stop, one. Mugdha.'],wrong:{
        zarine:['Zarine ke moti bina ruke bajte hain. Ye rukti hai.','Zarine’s pearls never stop. This one does.'],hira:['Hira ke sikke do baar bajte hain. Ye saat baar.','Hira’s coins sound twice. This goes seven times.'],
        judge:['Judge Sahab chup rehte hain. Ye mushkil se rukti hai.','Judge Sahab goes silent. This hardly ever does.'],bhave:['Ye kaanch nahi hai. Ungliyaan hain.','That isn’t glass. It’s fingers.']}},
        {n:2,wait:true},{n:3,wait:true},{n:4,track:[]}],
      empty:['Line 4 par kuch hai hi nahi. Kis cheez se milaogi?','There’s nothing on Line 4. What would you match it with?']},
    win:A(['“Mugdha.”','“Mugdha.”'],'mugdha2',{note:'badidi',learn:['Line 1 Mugdha hai. Jo tumhare liye kursi rokti hai, wahi ~Khata ke message type karti hai.','Line 1 is Mugdha. The girl who saves your seat is the one typing ~Khata’s messages.']})})),

  S('mugdha2',night({time:'00:02',title:['“Ji, ma’am.”','“Yes, ma’am.”'],mood:'still',slam:['MUGDHA','MUGDHA'],
    text:[
      ['Typing ruk gayi.','The typing stops.'],
      ['Mugdha|Ji, ma’am. Kursi aaj bhi khaali hai.','Mugdha|Yes, ma’am. Your seat’s still empty.'],
      ['Mysa|Ye sab kiske liye, Mugdha?','Mysa|Who are you doing this for, Mugdha?']
    ],
    variants:[{if:'c13_bheja',text:[
      ['Typing ruk gayi.','The typing stops.'],
      ['Mugdha|Ji, ma’am. Glass bhi likha tha maine. Chhupaya nahi.','Mugdha|Yes, ma’am. I wrote down the glass too. I didn’t hide it.'],
      ['Mysa|Ye sab kiske liye, Mugdha?','Mysa|Who are you doing this for, Mugdha?']
    ]}],
    reveal:{key:'KHATA13',right:'mugdha',yes:['Shaam ko hi tumne sahi naam likha tha.','You had the right name this evening.'],no:['Tumne kisi aur par shak kiya. Mugdha tumhari kursi rok rahi thi.','You suspected someone else. Mugdha was busy saving your seat.']},
    goal:['Dopahar ko Mugdha ne kiska naam liya tha? Do cheezein jodo.','Who did Mugdha talk about this afternoon? Join two things.'],
    hints:[['Mugdha ki typing waala card phir padho. Poora.','Read the card about Mugdha’s typing again. All of it.'],['Ek jagah “Didi” likha hai. Doosri jagah “Badi Di”.','One card says “sister”. Another says “big sister”.']],
    play:{type:'link',cards:['card001','tak','ilzaam','badidi'],pair:['tak','badidi'],wrong:['In dono mein koi rishta nahi. “Didi” kisne kaha tha?','Nothing ties those two. Who said “my sister” today?'],say:['“Didi bolti hai…” “Badi Di.”','“My sister says…” “Badi Di.”']},
    win:A(['“Badi Di?”','“Badi Di?”'],'chhutki',{learn:['Badi Di yaani Revaa. Uski do behnein hain. Ira ko tum jaanti thi. Mugdha doosri hai.','Badi Di was Revaa. She had two sisters. Ira you knew about. Mugdha is the other one.']})})),

  S('chhutki',night({time:'00:03',title:['Teen behnein','Three sisters'],art:{draw:'c13_lines',view:'behnein',names:[['Badi Di','Badi Di'],['Ira','Ira'],['Chhutki','Chhutki']]},mood:'still',
    text:[
      ['Mugdha|Badi Di ko maine list se hataya tha. Phir bhi nahi bachi.','Mugdha|I got Badi Di off the list. She died anyway.'],
      ['Ira|Chhutki. Teri ungliyaan kaanp rahi hain.','Ira|Chhutki. Your fingers are shaking.'],
      ['Mugdha|Maine kisi ko nahi maara, ma’am. Main sirf likhti thi.','Mugdha|I never killed anyone, ma’am. I only typed.'],
      ['Mysa|Main bhi sirf bolti thi.','Mysa|And I only talked.']
    ],
    goal:['Mugdha ruki hui hai. Usse kya kahogi?','Mugdha is waiting. What do you tell her?'],
    spots:[H(50,21,['Badi Di ka dhaaga','Badi Di’s thread'],null,{secret:true,say:['Mysa|Ira ne mujhse kaha tha: “Di ko bhi maine maara.” Mugdha ko nahi pata.','Mysa|Ira told me: “I killed Di too.” Mugdha doesn’t know.']})],
    actions:[
      A(['“Phone rakho, Mugdha. Ghar jao.”','“Put the phone down, Mugdha. Go home.”'],'line23',{set:'c13_ghar',toast:['Mugdha: “Aaj ka poora karke, ma’am.”','Mugdha: “When tonight is done, ma’am.”']}),
      A(['“Likhti raho. Har awaaz likhna.”','“Keep typing. Write down every sound.”'],'line23',{set:'c13_likho',toast:['Mugdha: “Ji, ma’am. Har awaaz.”','Mugdha: “Yes, ma’am. Every sound.”']})
    ]})),

  S('line23',night({time:'00:04',title:['Do aur andar aate hain','Two more come in'],art:shot('phoneMysa',42,60,2.1,{tint:'cold'}),mood:'tense',sfx:'bell',
    text:[
      ['Do baar ghanti. Do nayi line. Machine jaisi awaazein.','Two chimes. Two new lines. Voices like machines.'],
      ['Line 3|Shuru karein?','Line 3|Shall we begin?'],
      ['Line 2 kuch nahi bolti.','Line 2 says nothing.']
    ],
    goal:['Line 2 aur Line 3 ko pehchano. Suno, gino, card daalo.','Work out Line 2 and Line 3. Listen, count, drop a card.'],
    hints:[['Dono line chup hoti hain, dono par glass hai. Kitni der? Kitni baar? Gino.','Both lines go quiet and both have a glass. For how long? How many times? Count.'],['Ek line teen second chup rehti hai. Doosri usse bahut zyaada.','One line is quiet for three seconds. The other for a lot longer.']],
    play:{type:'c13_awaaz',tall:true,mode:'court',len:16,cards,
      cost:'c13_galat',bad:['Galat naam','Wrong name'],toll:['~Khata|Galat naam. Ab sawaal humara. Darj.','~Khata|Wrong name. The question is ours now. Recorded.'],
      lines:[{n:1,named:'mugdha',track:track1},
        {n:2,cue:1.2,track:track2,answer:'judge',yes:['Mysa|Saat second. Judge Sahab.','Mysa|Seven seconds. Judge Sahab.'],wrong:{
          bhave:['Glass hai, par ek hi baar baja. Bhave ka do baar bajta hai.','There’s a glass, but it only clinked once. Bhave’s goes twice.'],hira:['Sikke? Is line par ek bhi nahi baja.','Coins? There isn’t one on this line.'],zarine:['Zarine ke moti kabhi chup nahi hote. Ye line chup rehti hai.','Zarine’s pearls are never quiet. This line is.']}},
        {n:3,cue:0,track:track3,answer:'bhave',yes:['Mysa|Do baar kaanch. Nandini Bhave.','Mysa|Glass, twice. Nandini Bhave.'],wrong:{
          judge:['Chuppi hai, par teen hi second ki. Judge Sahab saat lete hain.','It goes quiet, but only for three seconds. Judge Sahab takes seven.'],hira:['Sikke mote bajte hain. Ye patla hai.','Coins sound thick. This is thin.'],zarine:['Moti lagaataar bajte hain. Ye do baar baja aur ruk gaya.','Pearls go on and on. This went twice and stopped.']}},
        {n:4,track:[]}],
      empty:['Line 4 par kuch hai hi nahi. Kis cheez se milaogi?','There’s nothing on Line 4. What would you match it with?']},
    win:A(['Dono ka naam lo','Say both names'],'rege',{learn:['Jo roz subah phool bhejte hain, woh Line 2 hain. Jo tumse teen case haari, woh Line 3. Line 4 abhi tak chup hai.','The man who sends you flowers is Line 2. The woman who lost three cases to you is Line 3. Line 4 is still silent.']})})),

  S('rege',night({time:'00:05',title:['Judge, vakeel, aur tum','The judge, the prosecutor and you'],art:tall('mysa',71,38,1.2,{tint:'night'}),mood:'tense',slam:['COURT ROOM 6','COURT ROOM 6'],shake:true,
    text:[
      ['Machine band. Wahi awaaz jo dopahar ko thi. Judge V. S. Rege.','The machine cuts out. The voice from this afternoon. Judge V. S. Rege.'],
      ['Rege|Maathe par itni shikan kyun, Miss Sahay?','Rege|Why the frown, Miss Sahay?'],
      ['Mysa|Aap mujhe dekh nahi sakte.','Mysa|You can’t see me.'],
      ['Rege|Bolne se pehle hamesha hoti thi.','Rege|You always frowned just before you spoke.']
    ],
    goal:['Naam sahi tha. Rege ek sawaal ka sach bolenge. Sirf ek.','You named him, so Rege owes you one true answer. Only one.'],
    actions:[
      A(['“Roz phool kyun bhejte the?”','“Why the flower every morning?”'],'jawab',{set:'c13_phool'}),
      A(['“Aap ye kyun kar rahe hain?”','“Why are you doing this?”'],'jawab',{set:'c13_kyun'}),
      A(['“Aapko dopahar se pata tha ki hearing aadhi raat ko hai.”','“You knew this afternoon it would be at midnight.”'],'jawab',{if:'c13_slip',set:'c13_pakda'})
    ],
    variants:[{if:'c13_galat',goal:['Pehle tumne ek galat naam liya tha. Isliye sawaal Rege chunenge.','You got a name wrong first. So Rege chooses the question.'],
      actions:[A(['“Toh aap hi poochhiye.”','“Then you ask it.”'],'jawab',{set:'c13_kyun',toast:['Rege: “Poochhiye ki main ye kyun kar raha hoon.”','Rege: “Ask me why I am doing this.”']})]}]})),

  S('jawab',night({time:'00:06',title:['Saat second baad','Seven seconds later'],art:{draw:'c13_phool',items:[{t:['5 March','5 March'],art:shot('gate',92,5,5.2)},{t:['6 March','6 March'],art:shot('phoneIra',15,18,2.6)},{t:['7 March','7 March'],art:shot('view07_2',42,83,4)}]},mood:'still',
    text:[
      ['Rege|Do neele tick aate the. Matlab aap zinda hain.','Rege|Two blue ticks would come back. It meant you were alive.'],
      ['Rege|List mein aapka naam aane ke baad bhi maine phool nahi roka.','Rege|Even with your name on the list, I never missed a morning.'],
      ['Bhave|Ab ilzaam padhoon?','Bhave|May I read the charge now?']
    ],
    actions:[A(['“Padhiye.”','“Go ahead.”'],'bhave')],
    variants:[
      {if:'c13_kyun',text:[
        ['Rege|Teen baar maine galat insaan ko ghar bheja. Teeno baar aapki baat maan kar.','Rege|Three times I sent the wrong person home. Three times because I believed you.'],
        ['Rege|Ab main apni galti khud theek karta hoon.','Rege|Now I correct my own mistakes.'],
        ['Bhave|Ab ilzaam padhoon?','Bhave|May I read the charge now?']
      ]},
      {if:'c13_pakda',text:[
        ['Rege|Haan. Aur dopahar ko aap chup rahi.','Rege|Yes. And this afternoon you said nothing.'],
        ['Rege|Main chahta tha ki aap mujhe pakad lein, Miss Sahay.','Rege|I was hoping you would catch me, Miss Sahay.'],
        ['Bhave|Ab ilzaam padhoon?','Bhave|May I read the charge now?']
      ]}
    ]})),

  S('bhave',night({time:'00:08',title:['Nandini Bhave ka ilzaam','Nandini Bhave reads the charge'],mood:'tense',
    text:[['Bhave|Ira jaanti thi. Chup rahi. Isliye Daksh nahi bacha.','Bhave|Ira knew. She kept quiet. That is why Daksh wasn’t saved.']],
    goal:['Bhave ki ek baat jhooth hai. Zor do, phir saboot dikhao.','One of Bhave’s statements is a lie. Press her, then show proof.'],
    hints:[['Kis baat par uska glass do baar bajta hai?','Which statement makes her glass clink twice?'],['Bhave kehti hai use Daksh ke girne ke baad pata chala. Us raat 21:31 par kya hua tha?','Bhave says she found out after Daksh fell. What happened at 21:31 that night?']],
    play:{type:'confront',who:'bhave',art:{draw:'c13_glass'},
      lines:[
        {t:['21 February ko Daksh ne Ira ko bataya ki woh sab likh ke dega.','On 21 February Daksh told Ira he would put it all in writing.'],press:['Bhave|Ira khud maan chuki hai. Ismein jhooth kahan hai?','Bhave|Ira has admitted that herself. Where is the lie in it?']},
        {t:['Ira ne ye baat humse chhupayi.','Ira hid that from us.'],press:['Bhave|Judge sahab ko sirf itna bola: “Woh bolega.” Aage kuch nahi.','Bhave|All she told the judge was: “He’s going to talk.” Nothing more.']},
        {t:['Mujhe toh Daksh ke girne ke baad pata chala.','I only found out after Daksh fell.'],press:['Bhave|Usse pehle mujhe kisi ne nahi bataya. Kisi ne nahi.\nTan. Tan.','Bhave|Nobody told me before that. Nobody.\nClink. Clink.']},
        {t:['Ira ka ek message Daksh ko bacha sakta tha.','One message from Ira could have saved Daksh.'],press:['Bhave|Ek message. Bas. Usne woh bhi nahi kiya.','Bhave|One message. That is all. She did not even do that.']}
      ],
      lie:2,cards:['ilzaam','saat','tape','tak','card001'],proof:'tape',
      wrong:{tape:['Bhave|Zarine ka phone? Meri kaunsi baat isse jhooth hoti hai, Miss Sahay?','Bhave|Zarine’s call? Which of my words does it make a lie, Miss Sahay?'],ilzaam:['Bhave|Ye toh maine khud likha hai. Ek ek lafz sach hai.','Bhave|I wrote that myself. Every word of it is true.'],saat:['Bhave|Judge sahab ki aadat mera jurm nahi hai.','Bhave|The judge’s habits are not my crime.'],tak:['Bhave|Mugdha ka naam aap le chuki hain. Mera kya hai ismein?','Bhave|You have already named Mugdha. What does this have to do with me?'],card001:['Bhave|Is card ka jawaab mere paas nahi hai. Aage badhiye.','Bhave|I am not the one who can answer for that card. Move on.']},
      miss:['Bhave|Is baat se uska kya lena dena, Miss Sahay?','Bhave|What does that have to do with it, Miss Sahay?'],
      win:[
        ['Mysa|21:31 par Zarine ne aapko sab bata diya tha. Daksh ki khabar 21:41 par aayi.','Mysa|Zarine told you everything at 21:31. The news about Daksh came at 21:41.'],
        ['Tan. Tan. Recording mein bhi. Line 3 par bhi.','Clink. Clink. On the recording. And on Line 3.'],
        ['Bhave|Mere paas das minute the.','Bhave|I had ten minutes.'],
        ['Bhave|Maine paani piya.','Bhave|I drank a glass of water.']
      ]},
    win:A(['Ilzaam phir se padho','Read the charge again'],'khaali',{learn:['21:31 par Bhave ko sab pata tha. Das minute tak usne kisi ko nahi bataya.','At 21:31 Bhave knew everything. For ten minutes she told nobody.']})})),

  S('khaali',night({time:'00:09',title:['Sirf naam badlo','Change only the name'],mood:'tense',
    text:[['Mysa|Aapka hi ilzaam hai. Main ek bhi lafz nahi badal rahi.','Mysa|It’s your own charge. I’m not changing a word.']],
    goal:['Bhave ne abhi kya maana? Khaali jagah mein naam bharo.','What did Bhave just admit? Put a name in the blank.'],
    hints:[['21:31 par phone kisne uthaya tha?','Who picked up the phone at 21:31?'],['Das minute. Ek glass paani. Kaun?','Ten minutes. A glass of water. Who?']],
    play:{type:'c13_ilzaam',tall:true,blank:0,paper:{style:'court',head:['Court Room 6 · Ilzaam','Court Room 6 · The charge'],lines:[['_______ jaanti thi.','_______ knew.'],['Chup rahi.','She kept quiet.']]},
      names:[{t:['Zarine Engineer','Zarine Engineer'],why:['Zarine ne toh phone kiya tha. Woh chup nahi rahi.','Zarine made the call. She didn’t keep quiet.']},{t:['Nandini Bhave','Nandini Bhave'],ok:true},{t:['Mugdha Kamble','Mugdha Kamble'],why:['Mugdha ne jo suna, sab likha. Chhupaya nahi.','Mugdha typed whatever she heard. She hid nothing.']}],
      tip:['Naam pakdo aur khaali jagah par chhodo','Drag a name onto the blank'],stamp:['DARJ','RECORDED']},
    win:A(['Faisla maango','Ask for a decision'],'faisla',{learn:['Ira ka ilzaam Nandini Bhave par bhi poora baithta hai. Sirf naam badla, aur kuch nahi.','Ira’s charge fits Nandini Bhave perfectly. Only the name has changed.']})})),

  S('faisla',night({time:'00:10',title:['Rege ka faisla','Rege decides'],art:{draw:'c13_lines',open:[1,2,3,4],names:{1:'Mugdha',2:'Rege',3:'Bhave'},flat:true},mood:'still',sfx:'heart',
    text:[
      ['Mysa|Chup rehna jhooth nahi hai. Hai, toh ilzaam aap sab par hai.','Mysa|Keeping quiet isn’t lying. If it is, you’re all charged.'],
      ['Saari line seedhi. Koi saans bhi nahi leta.','Every line goes flat. Nobody even breathes.']
    ],
    goal:['Saat second, tumhe pata hai. Dabaye rakho. Ek lafz nahi.','Seven seconds, you know that. Hold on. Not a word.'],
    hints:[['Woh saat par bhi na bolein, toh bhi ungli mat uthao.','Even if he hasn’t spoken at seven, don’t lift your finger.'],['Gola poora bharne do.','Let the ring fill all the way.']],
    play:{type:'hold',sec:11,label:['Chup raho','Stay quiet'],slip:['Rege|Rukiye, Miss Sahay.','Rege|Not yet, Miss Sahay.']},
    win:A(['Faisla suno','Hear it'],'chautha',{learn:['Gyaarah second. Pehli baar Rege ki aadat tooti. Ira ka ilzaam kat gaya.','Eleven seconds. For the first time, Rege has broken his habit. The charge against Ira is dropped.']})})),

  S('chautha',night({time:'00:11',title:['Ek line baaki hai','One line left'],art:{draw:'c13_lines',open:[1,2,3,4],names:{1:'Mugdha',2:'Rege',3:'Bhave'},view:'paas'},mood:'tense',slam:['ILZAAM KATA','CHARGE DROPPED'],
    text:[
      ['Rege|Ira Deshmukh ka naam list se kata.','Rege|Ira Deshmukh is off the list.'],
      ['Call band hone waali hai. Line 4 ek baar bhi nahi hili.','The call is about to end. Line 4 hasn’t moved once.']
    ],
    goal:['Line 4 par ek naam bolo. Ek hi mauka hai.','Say a name to Line 4. You only get one try.'],
    timer:{sec:20,say:['Line kat rahi hai','The line is closing'],goto:'uchhli',set:'c13_kuchnahi'},
    actions:[
      A(['“Hira.”','“Hira.”'],'uchhli',{set:'c13_hira'}),
      A(['“Zarine.”','“Zarine.”'],'uchhli',{set:'c13_zarine',bond:{zarine:-1}}),
      A(['“Ashok Sawant ki patni.”','“Ashok Sawant’s wife.”'],'uchhli',{set:'c13_patni'})
    ]})),

  S('uchhli',night({time:'00:12',title:['Line 4 uchhli','Line 4 jumps'],art:{draw:'c13_lines',open:[1,2,3,4],names:{1:'Mugdha',2:'Rege',3:'Bhave'},view:'uchhli'},mood:'tense',sfx:'sting',shake:true,slam:['LINE 4','LINE 4'],
    text:[
      ['Tumne muh khola hi tha.','You’d only just opened your mouth.'],
      ['Ek bada jhatka. Phir teen chhote. Phir line hi kat gayi.','One big jump. Three small ones. Then the line goes dead.'],
      ['Rege|Us line ka jawaab aapko saamne milega. 9 March, 21:00.','Rege|That line will answer you in person. 9 March, 21:00.'],
      ['Mugdha|Mahim waale ki patni ka naam, ma’am. Aapko abhi bhi batana hai.','Mugdha|The Mahim man’s wife, ma’am. You still owe them her name.']
    ],
    spots:[H(88,20,['Khidki','The window'],null,{if:'c13_khuli',once:true,secret:true,say:['Khidki ke bahar lohe jaisi awaaz. Phir koi hansa.','Something metal crashed outside the window. Then somebody laughed.']})],
    actions:[A(['“Kaun hai woh?”','“Who is that?”'],'ulta')],
    variants:[['c13_hira','Hira'],['c13_zarine','Zarine'],['c13_patni','Ashok Sawant ki patni','Ashok Sawant’s wife']].map(([flag,hi,en = hi]) => ({if:flag,text:[
      ['Mysa|'+hi+'.','Mysa|'+en+'.'],
      ['Ek bada jhatka. Phir teen chhote. Phir line hi kat gayi.','One big jump. Three small ones. Then the line goes dead.'],
      ['Rege|Us line ka jawaab aapko saamne milega. 9 March, 21:00.','Rege|That line will answer you in person. 9 March, 21:00.'],
      ['Mugdha|Mahim waale ki patni ka naam, ma’am. Aapko abhi bhi batana hai.','Mugdha|The Mahim man’s wife, ma’am. You still owe them her name.']
    ]}))})),

  S('ulta',night({time:'00:15',title:['“Ab apna likhiye”','“Now write your own”'],art:tall('mysa',73,59,1.9,{tint:'night'},.36,36),mood:'tense',sfx:'heart',
    text:[
      ['Bhave|Mera naam likh diya. Ab apna likhiye.','Bhave|You wrote down my name. Now write yours.'],
      ['Bhave|2016. Revaa ka jawaab kisne likha tha?','Bhave|2016. Who wrote Revaa’s answer for her?'],
      ['Rege|“Chup rehna jhooth nahi hai.” Aap hi ke lafz hain, Miss Sahay.','Rege|“Keeping quiet isn’t lying.” Your own words, Miss Sahay.'],
      ['Ira|Ma’am. Aapki marzi.','Ira|It’s up to you, ma’am.']
    ],
    goal:['Bologi toh licence jaa sakta hai. Chup rahogi toh Ira sun legi.','Speak and you may lose your licence. Stay silent and Ira will hear it.'],
    timer:{sec:25,say:['Sab sun rahe hain','They’re all listening'],goto:'mute',set:'c13_chup'},
    actions:[
      A(['“Maine jhooth bola hai. Do baar.”','“I lied. Twice.”'],'maine',{set:'HUM13',bond:{ira:2}}),
      A(['“Is par main chup rahungi.”','“I’ll stay silent on that.”'],'mute',{set:'c13_chup',bond:{ira:-2}})
    ]})),

  // ---- She says it
  S('maine',night({time:'00:17',title:['Dono jhooth','Both lies'],mood:'still',
    text:[['Tumhari apni diary. Ye do line tumne khud kaali ki thi.','Your own diary. You blacked out these two lines yourself.']],
    goal:['Syaahi hatao, aur jo likha hai sabko sunao.','Rub off the ink and read it out to all of them.'],
    hints:[['Kaali patti par ungli aage peechhe ghiso.','Rub your finger back and forth on the black strip.'],['Do patti hain. Dono poori saaf karo.','There are two strips. Clear both of them.']],
    play:{type:'redact',hide:[1,3],paper:{style:'diary',hand:true,head:['Meri diary','My diary'],lines:[
      ['7 January 2016. Revaa ki taiyaari.','7 January 2016. Preparing Revaa.'],
      ['Jawaab maine likha. Usne sirf yaad kiya.','I wrote the answer. She just learnt it.'],
      ['2 March 2028. Kadam ko kaha: “Ira se poocha.”','2 March 2028. Told Kadam: “I asked Ira.”'],
      ['Maine Ira se kabhi poocha hi nahi.','I never asked Ira at all.']
    ]}},
    win:A(['Kaagaz neeche rakho','Put the paper down'],'likho',{learn:['Dono jhooth ab sabke saamne hain. Zarine darwaaze ke bahar hai, aur usne bhi suna.','Both lies are out in the open. Zarine is outside the door, and she heard them too.']})})),

  S('likho',night({time:'00:19',title:['Aaj Ira ne baat poori nahi ki','Ira doesn’t finish it for you'],art:tall('fort',45,64,1.6,{tint:'night'}),mood:'still',
    text:[
      ['Mysa|Ira chup rahi thi. Main…','Mysa|Ira kept quiet. I…'],
      ['Ira hamesha tumhari baat poori karti thi. Aaj nahi.','Ira always finished your sentences. Not tonight.'],
      ['Mysa|Maine jhooth bola tha.','Mysa|I lied.'],
      ['Ira|Likh, Chhutki. Poora.','Ira|Write it down, Chhutki. All of it.']
    ],
    actions:[A(['“Ab mera ek sawaal hai.”','“Now I have a question.”'],'nau')]})),

  // ---- She stays silent
  S('mute',night({time:'00:17',title:['Ungli mute par','Your finger on mute'],art:{draw:'c13_lines',view:'ira'},mood:'still',
    text:[
      ['Ira|Ma’am? Aap hain wahan?','Ira|Ma’am? Are you there?'],
      ['Ira|Mujhe laga aap kuch bol rahi thi.','Ira|I thought you were saying something.']
    ],
    goal:['Mute dabaye rakho, jab tak Ira poochhna band na kare.','Hold mute until Ira stops asking.'],
    hints:[['Ungli uthi toh sab sun lenge.','Lift your finger and they’ll all hear you.'],['Gola poora bharne do.','Let the ring fill all the way.']],
    play:{type:'hold',sec:8,label:['Mute','Mute'],slip:['Rege|Kuch kaha, Miss Sahay?','Rege|Did you say something, Miss Sahay?']},
    win:A(['Mute hatao','Come off mute'],'nau',{learn:['Tum par koi ilzaam nahi laga. Licence bach gaya. Ira line chhod kar chali gayi.','Nobody has charged you with anything. Your licence is safe. Ira has left the call.']})})),

  S('nau',night({time:'00:20',title:['Typing ruk gayi hai','The typing has stopped'],art:{draw:'c13_lines',view:'akeli'},mood:'still',sfx:'heart',
    text:[
      ['Mysa|9 March ko mere liye kya hai?','Mysa|What’s waiting for me on 9 March?'],
      ['Rege|Jo Datta ke paas tha, police ke paas hai.','Rege|What Datta had, the police have.'],
      ['“Sab?” Koi haan nahi bolta. Do line kat jaati hain.','“All of it?” Nobody says yes. Two lines go dead.'],
      ['Mugdha|Badi Di ka naam maine kaat diya tha. Phir unhe kisne maara, ma’am?','Mugdha|I’d taken Badi Di off the list. So who killed her, ma’am?']
    ],
    goal:['Tumhe pata hai. Aur Ira jaa chuki hai.','You know. And Ira has gone.'],
    timer:{sec:25,say:['Mugdha jawaab ka wait kar rahi hai','Mugdha is waiting for an answer'],goto:'zarine_c',set:'c13_usise'},
    actions:[
      A(['“Ira ne.”','“Ira did.”'],'zarine_c',{set:'c13_sachdi',toast:['Mugdha: “…Theek hai, ma’am.”','Mugdha: “…All right, ma’am.”']}),
      A(['“Mujhe nahi pata.”','“I don’t know.”'],'zarine_c',{set:'c13_jhoothdi',toast:['Mugdha: “Ye bhi likhoon, ma’am?”','Mugdha: “Shall I type that too, ma’am?”']}),
      A(['“Ye tumhe Ira batayegi.”','“That’s for Ira to tell you.”'],'zarine_c',{set:'c13_usise',toast:['Mugdha: “Matlab aapko pata hai.”','Mugdha: “So you do know.”']})
    ],
    variants:[
      {if:'c13_turant',text:[
        ['Mysa|9 March ko mere liye kya hai?','Mysa|What’s waiting for me on 9 March?'],
        ['Rege|Darwaaze par Kadam ke log hain. Jawaab nau ke baad milega.','Rege|Kadam’s men are at my door. You’ll have your answer after the ninth.'],
        ['Do line kat jaati hain. Sirf Mugdha ruki hai.','Two lines go dead. Only Mugdha is still there.'],
        ['Mugdha|Badi Di ka naam maine kaat diya tha. Phir unhe kisne maara, ma’am?','Mugdha|I’d taken Badi Di off the list. So who killed her, ma’am?']
      ]},
      {if:'HUM13',art:{draw:'c13_lines',view:'akeli',ira:true},goal:['Tumhe pata hai. Aur Ira bhi sun rahi hai.','You know. And Ira is listening.'],
        timer:{sec:25,say:['Mugdha jawaab ka wait kar rahi hai','Mugdha is waiting for an answer'],goto:'zarine_h',set:'c13_usise'},
        actions:[
      A(['“Ira ne.”','“Ira did.”'],'zarine_h',{set:'c13_sachdi',toast:['Mugdha: “…Theek hai, ma’am.”','Mugdha: “…All right, ma’am.”']}),
      A(['“Mujhe nahi pata.”','“I don’t know.”'],'zarine_h',{set:'c13_jhoothdi',toast:['Mugdha: “Ye bhi likhoon, ma’am?”','Mugdha: “Shall I type that too, ma’am?”']}),
      A(['“Ye tumhe Ira batayegi.”','“That’s for Ira to tell you.”'],'zarine_h',{set:'c13_usise',toast:['Mugdha: “Matlab aapko pata hai.”','Mugdha: “So you do know.”']})
        ]}
    ]})),

  // ---- 00:22 to 00:52, two different nights
  S('zarine_h',night({time:'00:22',place:['Tumhare darwaaze ke bahar','Outside your door'],title:['Zarine ne sab suna','Zarine heard everything'],art:tall('chai',32,68,1.7),mood:'quiet',
    text:[
      ['Zarine|Tumhe pata hai, ye mujhe report karna padega.','Zarine|You know I have to report this.'],
      ['Mysa|Pata hai.','Mysa|I know.'],
      ['Zarine|Bar Council. Enquiry. Shaayad licence bhi.','Zarine|The Bar Council. An enquiry. Your licence, maybe.']
    ],
    variants:[{if:'c13_zarine',text:[
      ['Zarine|Ye mujhe report karna padega.','Zarine|I have to report this.'],
      ['Mysa|Pata hai.','Mysa|I know.'],
      ['Zarine|Bar Council. Enquiry. Shaayad licence bhi.','Zarine|The Bar Council. An enquiry. Your licence, maybe.'],
      ['Zarine|Aur 00:12 par tumne mera naam liya. Main tumhari chai bana rahi thi.','Zarine|And at 00:12 you said my name. I was making your tea.']
    ]}],
    goal:['Tumhare khilaaf shikaayat kaun bhejega?','Who sends in the complaint against you?'],
    actions:[
      A(['“Tum bhejo. Tum meri partner ho.”','“You send it. You’re my partner.”'],'ira_h',{set:'c13_zbhej'}),
      A(['“Main khud bhejungi. Aaj hi.”','“I’ll send it myself. Tonight.”'],'ira_h',{set:'c13_khud'})
    ]})),

  S('ira_h',night({time:'00:25',place:['Call · Ira apne ghar se','On the phone · Ira at home'],title:['Ira ka phone','Ira calls'],art:tall('phoneIra',60,54,1.5,{tint:'night'},.69,42),mood:'still',
    text:[['Peechhe uske ghar ka pankha chal raha hai.','You can hear the fan in her flat.']],
    goal:['Ira khud police ke paas jaa rahi hai. Kya kahogi?','Ira is going to the police herself. What do you say?'],
    play:iraSays(usise,bina),
    actions:[
      A(['“Main saath chalti hoon.”','“I’ll come with you.”'],'cctv_h',{set:'c13_saath',toast:['Ira: “Nahi, ma’am. Ye mera hai.”','Ira: “No, ma’am. This one’s mine.”']}),
      A(['“Jao. Phone chalu rakhna.”','“Go. Leave your phone on.”'],'cctv_h',{set:'c13_phone',toast:['Ira ne phone jeb mein rakha. Chalu.','Ira puts the phone in her pocket. Still on.']})
    ],
    variants:[
      {if:'LEFT12',place:['Call · Ira kisi station par','On the phone · Ira at a station'],art:tall('line',60,80,1.5,{tint:'night'},.69,45),text:[['Peechhe train ruk rahi hai. Woh kisi station par hai.','A train is pulling in behind her. She’s at a station somewhere.']]},
      {if:'c13_shart',play:iraSays(usise,shart)},
      {if:'c13_sachdi',play:iraSays(sachdi,bina)},{if:'c13_jhoothdi',play:iraSays(jhoothdi,bina)},
      {if:['c13_sachdi','c13_shart'],play:iraSays(sachdi,shart)},{if:['c13_jhoothdi','c13_shart'],play:iraSays(jhoothdi,shart)}
    ]})),

  S('cctv_h',night({time:'00:59',place:['Unit 9 ka camera','The camera at Unit 9'],title:['Unit 9 ki bench','The bench at Unit 9'],mood:'still',
    text:[['Kadam ne camera ka link bheja hai. Tum office mein baithi ho.','Kadam has sent you the camera link. You’re watching from the office.']],
    goal:['Chhutki ko sach kab pata chala? Us frame par ruko.','When does Chhutki find out? Stop on that frame.'],
    hints:[['Kaun baitha hai, kaun khada, aur kitna door? Bas ye dekho.','Who is sitting, who is standing, and how far apart? Only look at that.'],['Dono saath baithi thi. Phir ek uth gayi.','They were sitting together. Then one of them got up.']],
    play:{type:'scrub',ok:[4],button:['Yahan ruko','Stop here'],frames:[...bench.slice(1),
      {at:'00:52:07',art:{draw:'c13_bench',step:'ira_in'},t:['Ira khud chal kar aayi. Kandhe par jhola.','Ira walks in by herself. A cloth bag on her shoulder.']},
      {at:'00:53:30',art:{draw:'c13_bench',step:'both'},t:['Do behnein. Ek bench.','Two sisters. One bench.']},
      {at:'00:58:46',art:{draw:'c13_bench',step:'alag'},t:['Mugdha deewar ke paas khadi hai. Ira akeli baithi hai.','Mugdha is standing by the wall. Ira is sitting alone.']}],
      why:{2:['Ira abhi andar aayi hai. Usne kuch kaha nahi.','Ira has only just come in. She hasn’t said anything.'],3:['Dono saath baithi hain. Matlab abhi nahi pata.','They’re sitting together. So she doesn’t know yet.']},miss:['Ira abhi aayi hi nahi.','Ira isn’t even here yet.']},
    win:A(['Gali mein jao','Go down to the lane'],'p4',{quiet:true,learn:['Ira ne police ko Daksh ka sach diya, aur Chhutki ko Badi Di ka. Khud. Tumne pehle bola tha, isliye.','Ira told the police about Daksh, and Chhutki about Badi Di. Herself. Because you had gone first.']}),
    variants:[
      {if:'c13_phone',text:[['Phone par Ira ke kadam sunai de rahe the. Ab ruk gaye.','You could hear Ira’s footsteps over the phone. Now they’ve stopped.']]},
      {if:'c13_sachdi',goal:['Mugdha ko pehle se pata hai. Kis frame mein dikhta hai?','Mugdha already knows. Which frame shows it?'],
        hints:[['Mugdha sabke liye jagah rokti hai. Bench dekho.','Mugdha saves a seat for everyone. Look at the bench.'],['Ira aa chuki hai. Phir bhi khadi hai. Kyun?','Ira is inside. She’s still on her feet. Why?']],
        play:{type:'scrub',ok:[4],button:['Yahan ruko','Stop here'],frames:[...bench,
          {at:'00:52:07',art:{draw:'c13_bench',step:'ira_thandi'},t:['Ira khud chal kar aayi. Kandhe par jhola.','Ira walks in by herself. A cloth bag on her shoulder.']},
          {at:'00:53:30',art:{draw:'c13_bench',step:'jagah_nahi'},t:['Bagal ki jagah par Mugdha ka bag hai. Ira khadi hai.','Mugdha’s bag is on the seat beside her. Ira is standing.']}],
          why:{2:['Mugdha akeli hai. Abhi kis se rootegi?','She’s alone. Who would she be angry with?'],3:['Ira abhi darwaaze par hai. Thoda aage dekho.','Ira’s only at the door. Look a little further on.']},miss:['Ira abhi aayi hi nahi.','Ira isn’t even here yet.']},
        win:A(['Gali mein jao','Go down to the lane'],'p4',{quiet:true,learn:['Mugdha sabke liye jagah rokti hai. Aaj Ira ke liye nahi roki. Use sach Ira se nahi, tumse mila tha.','Mugdha saves a seat for everyone. Not for Ira, not tonight. She got the truth from you, not from her.']})},
      {if:gone,goal:['Ira kahan tak aayi? Us frame par ruko.','How far did Ira get? Stop on that frame.'],
        hints:[['Mugdha pehle se bench par hai. Uske baad kaun aata hai?','Mugdha is already on the bench. Who comes in after her?'],['Bench ko chhodo. Darwaaze ko dekho.','Forget the bench. Watch the doorway.']],
        play:{type:'scrub',ok:[3],button:['Yahan tak','This far'],frames:[...bench,
          {at:'00:52:07',art:{draw:'c13_bench',step:'dehleez'},t:['Darwaaze par koi ruka hai. Kandhe par jhola.','Somebody has stopped at the door. A cloth bag on her shoulder.']},
          {at:'00:53:30',art:{draw:'c13_bench',step:'mugdha_sits'},t:['Darwaaza khaali. Constable gali mein bhaaga.','The doorway is empty. A constable runs out into the lane.']}],
          why:{1:['Ye Mugdha hai. Phone jama karne aayi hai.','That’s Mugdha, handing in the phone.'],2:['Mugdha akeli hai abhi.','It’s only Mugdha so far.'],4:['Ab darwaaza khaali hai. Thoda peechhe.','The doorway is empty now. Go back a little.']},miss:['Yahan koi nahi hai.','There’s nobody here.']},
        win:A(['Gali mein jao','Go down to the lane'],'p4',{quiet:true,learn:['Ira darwaaze tak aayi, Chhutki ko dekha aur laut gayi. Darr police ka nahi tha. Behen ka tha.','Ira got as far as the door, saw Chhutki, and turned back. It wasn’t the police she was afraid of.']})}
    ]})),

  S('zarine_c',night({time:'00:26',place:['Tumhare darwaaze ke bahar','Outside your door'],title:['“Ho gaya?”','“All done?”'],art:tall('chai',74,46,1.3,{tint:'cold'}),mood:'quiet',
    text:[
      ['Zarine|Ho gaya?','Zarine|All done?'],
      ['Mysa|Jo usne maanga tha, kar diya.','Mysa|I did what she asked for.'],
      ['Zarine|Usse bolti, koi achhi vakeel dhoondh le.','Zarine|You should have told her to find a better lawyer.'],
      ['Mysa|Mujhse achhi?','Mysa|Better than me?'],
      ['Zarine|Ira bhi yahi bolti.','Zarine|That’s what Ira would have said.']
    ],
    variants:[{if:'c13_zarine',text:[
      ['Zarine|Ho gaya?','Zarine|All done?'],
      ['Mysa|Jo usne maanga tha, kar diya.','Mysa|I did what she asked for.'],
      ['Zarine|00:12 par tumne mera naam liya. Main tumhari chai bana rahi thi.','Zarine|At 00:12 you said my name. I was making your tea.'],
      ['Woh cup rakh kar chali gayi.','She puts the cup down and leaves.']
    ]}],
    actions:[A(['00:25 ki missed call. Ira ko phone lagao.','A missed call from Ira, 00:25. Ring her back.'],'cctv_c',{toast:['Ira ka phone band hai.','Ira’s phone is switched off.']})]})),

  S('cctv_c',night({time:'00:59',place:['Unit 9 ka camera','The camera at Unit 9'],title:['Unit 9 ka darwaaza','The door at Unit 9'],mood:'still',
    text:[['Mugdha khud Unit 9 pahunch gayi hai. Baar baar darwaaza dekh rahi hai.','Mugdha has turned herself in at Unit 9. She keeps looking at the door.']],
    variants:[
      {if:'c13_ghar',text:[['Tumne Mugdha ko ghar bheja tha. Woh Unit 9 chali gayi. Baar baar darwaaza dekh rahi hai.','You told Mugdha to go home. She went to Unit 9 instead. She keeps looking at the door.']]},
      ...[
        ['c13_sachdi','Mugdha ko usse ek hi baat poochhni hai.','Mugdha has one question for her.'],
        ['c13_jhoothdi','Mugdha ko ab bhi lagta hai Ira use lene aayegi.','Mugdha still thinks Ira is coming to fetch her.'],
        ['c13_usise','Mugdha apna jawaab lene baithi hai.','Mugdha is sitting there for her answer.']
      ].flatMap(([on,hi,en]) => [[[on],'Ira ghar par hai, chup.','Ira is at home, saying nothing.'],[[on,gone],'Ira ka phone band hai, police dhoondh rahi hai.','Ira’s phone is off and the police are looking for her.']].map(([on,h2,e2]) => ({if:on,win:A(['Gali mein jao','Go down to the lane'],'p4',{quiet:true,learn:['Woh Ira nahi thi. '+h2+' '+hi,'It wasn’t Ira. '+e2+' '+en]})})))
    ],
    goal:['Mugdha kab kisi ke liye khadi hoti hai? Us frame par ruko.','When does Mugdha stand up for someone? Stop on that frame.'],
    hints:[['Jab darwaaza khulta hai, tab Mugdha ko dekho.','Watch Mugdha when the door opens.'],['Jis frame mein do log hain aur koi baitha nahi.','The frame with two people and nobody sitting down.']],
    play:{type:'scrub',ok:[3],button:['Yahan ruko','Stop here'],frames:[...bench,
      {at:'00:52:07',art:{draw:'c13_bench',step:'stranger'},t:['Darwaaza khula. Mugdha khadi ho gayi. Koi aur tha.','The door opens. Mugdha stands up. It’s someone else.']},
      {at:'00:53:30',art:{draw:'c13_bench',step:'mugdha_sits'},t:['Mugdha phir baith gayi.','Mugdha sits down again.']}],
      why:{1:['Yahan toh woh phone jama kar rahi hai.','She’s only handing in the phone here.']},miss:['Yahan darwaaza band hai.','The door is shut here.']},
    win:A(['Gali mein jao','Go down to the lane'],'p4',{learn:['Woh Ira nahi thi. Ira ghar par hai, constable ke saamne, chup. Daksh ka sach kisi ne nahi likha.','It wasn’t Ira. She’s at home, a constable outside, saying nothing. Nobody has written down the truth about Daksh.']})})),

  // ============================================================ 4
  S('p4',{part:4,at:5,jump:['Chauthi line','The fourth line'],title:['Ek naam baaki hai','One name is missing'],art:{draw:'c13_lines',view:'kata'},mood:'night',
    text:[
      ['Datta, Rege, Bhave. Teen mil gaye. Rege ke kaagaz raakh ho chuke the.','Datta, Rege, Bhave. That’s three. Rege had already burnt his papers.'],
      ['Ira ne phone band kar diya hai.','Ira has switched off her phone.'],
      ['Line 4 poori raat mein ek hi baar hili. 00:12 par.','Line 4 moved only once all night. At 00:12.']
    ],
    variants:cross([
      ['Datta, Rege, Bhave. Teen mil gaye. Rege ke kaagaz raakh ho chuke the.','Datta, Rege, Bhave. That’s three. Rege had already burnt his papers.'],
      ['Ira ne phone band kar diya hai.','Ira has switched off her phone.'],
      ['Line 4 poori raat mein ek hi baar hili. 00:12 par.','Line 4 moved only once all night. At 00:12.']
    ],
      [0,['c13_turant',['Datta, Rege, Bhave. Teen mil gaye. Rege ke kaagaz bhi bach gaye.','Datta, Rege, Bhave. That’s three. And Rege’s papers are safe.']]],
      [1,[['HUM13',here],['Ira Unit 9 mein hai. Apni marzi se.','Ira is at Unit 9. By her own choice.']],[['HUM13',gone],['Ira Unit 9 ke darwaaze tak aayi. Phir gayab.','Ira got as far as the door of Unit 9. Then she was gone.']]]),
    ask:['00:12 par Line 4 kyun uchhli?','Why did Line 4 jump at 00:12?'],
    actions:[A(['Neeche jao','Go downstairs'],'gali')]}),

  S('gali',night({time:'01:05',place:['Fort ki gali','The lane in Fort'],title:['“Tum dono ne khaya?”','“Have you two eaten?”'],art:lane,mood:'night',
    text:[
      ['Philo ka message: “Ghar pahunch gayi, madam. Khaana garam kar lijiyega.”','Philo texts: “I have reached home, madam. Please warm your dinner.”'],
      ['Mysa|Oye. Tum dono ne khaya?','Mysa|Oye. Have you two eaten?'],
      ['Abhishek|Aaj pehli baar tumne poocha. Paanch star.','Abhishek|First time you’ve ever asked me. Five stars.'],
      ['Abhishek|Main marte marte bacha. Upar se lohe ki seedhi giri.','Abhishek|I nearly died. An iron ladder fell on us.'],
      ['Kadam|00.12. Collar se kheencha.','Kadam|00.12. Pulled him out by the collar.']
    ],
    variants:cross([
      ['Philo ka message: “Ghar pahunch gayi, madam. Khaana garam kar lijiyega.”','Philo texts: “I have reached home, madam. Please warm your dinner.”'],
      ['Mysa|Oye. Tum dono ne khaya?','Mysa|Oye. Have you two eaten?'],
      ['Abhishek|Aaj pehli baar tumne poocha. Paanch star.','Abhishek|First time you’ve ever asked me. Five stars.'],
      ['Abhishek|Main marte marte bacha. Upar se lohe ki seedhi giri.','Abhishek|I nearly died. An iron ladder fell on us.'],
      ['Kadam|00.12. Collar se kheencha.','Kadam|00.12. Pulled him out by the collar.']
    ],
      [2,['c13_jhooth',['Abhishek|Pehli baar poocha. Paanch star. Lunch waale jhooth ko ek.','Abhishek|First time you’ve asked. Five stars. One for your lie about lunch.']]]),
    actions:[A(['“00:12? Video hai? Dikhao.”','“00:12? Is it on video? Show me.”'],'milaan')]})),


  S('milaan',night({time:'01:10',place:['Fort ki gali, laptop par','The lane, on the laptop'],title:['Abhishek ka video, 00:12','Abhishek’s video, 00:12'],art:shot('abEdit',30,50,1.7),mood:'tense',
    text:[['Abhishek|Meri cheekh ko do star. Seedhi ki awaaz ko paanch.','Abhishek|Two stars for my scream. Five for the ladder.']],
    variants:[{if:'c13_likho',text:[
      ['Abhishek|Meri cheekh ko do star. Seedhi ki awaaz ko paanch.','Abhishek|Two stars for my scream. Five for the ladder.'],
      ['Mugdha ne likha tha: “00:12. Line 4. Ek bada. Teen chhote.”','Mugdha had typed: “00:12. Line 4. One big. Three small.”']
    ]}],
    goal:['Seedhi ki awaaz ko khiskao. Jis line se mile, us line ko chhuo.','Slide the ladder’s sound. When it matches a line, tap that line.'],
    hints:[['Seedhi ka nishaan: ek bada, phir teen chhote.','The ladder’s marks: one big, then three small.'],['Line 3 ka nishaan kaanch ka hai. 00:12 par Line 4 dekho.','The marks on Line 3 are glass. Look at Line 4, at 00:12.']],
    play:{type:'c13_milaan',tall:true,len:16,start:1.2,sample:ladder,label:['Gali ka video','Video from the lane'],ticks:[[0,'00:12:00'],[4,':04'],[8,':08'],[12,':12']],
      rows:[
        {id:'me',name:['Tum','You'],track:[{at:1,k:'voice',len:1.6},{at:6.2,k:'voice',len:1.3},{at:13.5,k:'voice',len:1.7}],open:move(ladder,8.6).map(e => ({...e,soft:.62}))},
        {id:'1',name:['Mugdha','Mugdha'],track:[...tap7(.6),...tap7(4.6),...tap7(9.4),...tap7(13)],why:['Ye Mugdha ki ungliyaan hain.','Those are Mugdha’s fingers.']},
        {id:'2',name:['Rege','Rege'],track:[{at:2.6,k:'voice',len:2.2},{at:6.9,k:'cough'},{at:12,k:'voice',len:2.6}],why:['Ye khaansi hai. Ek hi nishaan.','That’s a cough. Only one mark.']},
        {id:'3',name:['Bhave','Bhave'],track:[{at:5.6,k:'glass',n:2,step:.35},{at:11.8,k:'paper',len:1.6}],why:['Do patle nishaan. Ye glass hai.','Two thin marks. That’s the glass.']},
        {id:'4',name:['Line 4','Line 4'],track:move(ladder,8.6),cut:11.5}
      ],ok:'4',at:8.6,snap:.35,
      also:['Tumhari khidki khuli thi. Tumhari line par bhi hai. Ab baaki line dekho.','Your window was open, so it’s on your line too. Now check the others.'],
      miss:['Yahan nishaan nahi milte. Khiskate raho.','The marks don’t line up here. Keep sliding.'],stamp:['EK HI AWAAZ','SAME SOUND']},
    win:A(['Gali ko dekho','Look round the lane'],'sach',{note:'seedhi',learn:['Line 4 ne koi naam nahi suna tha. Usne seedhi suni thi.','Line 4 never heard a name. It heard the ladder.']})})),

  S('sach',night({time:'01:12',place:['Fort ki gali','The lane in Fort'],title:['Seedhi yahan giri thi','This is where the ladder fell'],mood:'tense',
    text:[
      ['Line 4 ka phone isi gali mein tha. Par kahan?','Line 4’s phone was in this lane. But where?'],
      ['Seedhi ke saath kaagaz ke phool bhi gire. Laal patti har jagah hai.','The paper flowers came down with the ladder. Red petals everywhere.']
    ],
    goal:['Patti har jagah giri. Kahan nahi giri?','Petals fell everywhere. Where didn’t they?'],
    hints:[['Seedhi ke daayin taraf zameen dekho.','Look at the ground to the right of the ladder.'],['Do saaf jagah hain, paas paas. Do pairon jitni door.','There are two clean patches, side by side. As far apart as a pair of feet.']],
    play:{type:'search',dark:false,art:{art:'c13_zameen'},finds:[
      {x:63,y:61,r:12,must:true,name:['Do saaf nishaan','Two clean patches'],say:['Do joote. Inke neeche ek bhi patti nahi.','Two shoes. Not one petal underneath.']},
      {x:27,y:62,r:14,name:['Seedhi','The ladder'],say:['Lohe ki. Bas do haath door giri.','Iron. It missed by two arm’s lengths.']},
      {x:25,y:21,r:12,name:['Hari roshni','A green light'],say:['Ye tumhari khidki ki roshni hai. Theek upar.','That’s the light from your window. Straight above.']}
    ],miss:['Yahan bhi patti giri hai.','Petals fell here too.']},
    win:A(['Nishaan ke peechhe jao','Follow the prints'],'yahin',{learn:['Jab patti giri, koi yahan khada tha. Tumhari khidki ke theek neeche.','When the petals fell, someone was standing here. Right under your window.']})})),

  S('yahin',night({time:'01:12',place:['Fort ki gali','The lane in Fort'],title:['Nishaan kahan jaate hain','Where the prints go'],art:{draw:'c13_foto',id:'c13_dar',live:'lamp',at:[66,6]},mood:'tense',sfx:'sting',slam:['TUMHARI BUILDING','YOUR BUILDING'],
    text:[
      ['Laal patti joote se chipak kar gayi hai. Sadak ki taraf nahi.','Red petals went with the shoes. Not towards the road.'],
      ['Tumhari hi building ke andar. Wapas koi nishaan nahi aata.','Into your own building. Nothing comes back out.'],
      ['Mysa|Aur maine kuch bola bhi nahi tha.','Mysa|And I hadn’t even said a name.'],
      ['Kadam|01.12. Gali band karo.','Kadam|01.12. Close off the lane.']
    ],
    variants:[
      ['c13_hira',['Mysa|Hira nahi thi. Maine galat naam liya.','Mysa|It wasn’t Hira. I said the wrong name.']],
      ['c13_zarine',['Mysa|Zarine sach mein chai bana rahi thi.','Mysa|Zarine really was making tea.']],
      ['c13_patni',['Mysa|Saboot galat nikla. Naam shaayad nahi.','Mysa|The proof was wrong. The name may not be.']]
    ].map(([flag,line]) => ({if:flag,text:[
      ['Laal patti joote se chipak kar gayi hai. Sadak ki taraf nahi.','Red petals went with the shoes. Not towards the road.'],
      ['Tumhari hi building ke andar. Wapas koi nishaan nahi aata.','Into your own building. Nothing comes back out.'],
      line,
      ['Kadam|01.12. Gali band karo.','Kadam|01.12. Close off the lane.']
    ]})),
    goal:['Aaj ki do baatein yaad karo. Phir upar dekho.','Think back over two things from today. Then look up.'],
    spots:[
      H(20,26,['Khidki','The window'],null,{if:'c13_band',once:true,say:['Khidki band thi. Isliye upar tumhe kuch sunai nahi diya.','Your window was shut. That’s why you heard nothing up there.']}),
      H(20,26,['Khidki','The window'],null,{if:'c13_khuli',once:true,say:['Khidki khuli thi. Wahi awaaz tumhare phone mein bhi gayi thi.','Your window was open. The same crash went into your phone too.']}),
      H(88,44,['Hira ki baat','What Hira said'],null,{if:'c13_naram',once:true,say:['Hira|Theek. Aaj bhi Fort mein hi kaam hai.','Hira|Fine. Still works right here in Fort.']}),
      H(88,44,['Hira ki baat','What Hira said'],null,{if:'c13_zor',once:true,say:['Kadam|01.12. Hira ne naam likh ke diya. Lifaafa kal khulega.','Kadam|01.12. Hira gave us the name in writing. Envelope opens tomorrow.']})
    ],
    actions:[A(['Upar dekho','Look up'],'batti')]})),

  S('batti',night({time:'01:13',place:['Fort ki gali','The lane in Fort'],title:['Do khidkiyaan','Two windows'],art:{draw:'c13_khidki',lit:true},mood:'still',
    text:[
      ['Poori building andheri hai. Sirf do khidkiyon mein batti hai.','The whole building is dark. Only two windows are lit.'],
      ['Hari waali tumhari hai.','The green one is yours.']
    ],
    goal:['Doosri khidki ko chhuo.','Tap the other window.'],
    spots:[H(69,36,['Doosri khidki','The other window'],'end')]})),

  S('end',{end:true,time:'01:13',day:1,threat:null,place:['Fort ki gali','The lane in Fort'],title:['Batti bujh gayi','The light goes out'],art:{draw:'c13_khidki',lit:false},mood:'still',
    text:[
      ['Kadam upar pahunche. Kamra khaali. Kursi abhi garam thi.','Kadam got to the room. Empty. The chair was still warm.'],
      ['Paanch daftar. Gyaarah chaabiyaan. Ek naam baaki.','Five offices. Eleven keys. One name missing.'],
      ['Ira ka phone ab bhi band hai.','Ira’s phone is still switched off.'],
      ['Mugdha ki parchi: “Aapne jhooth nahi bola, ma’am. Kursi rokungi.”','A note from Mugdha: “You didn’t lie to me, ma’am. I’ll save your seat.”']
    ],
    variants:cross([
      ['Kadam upar pahunche. Kamra khaali. Kursi abhi garam thi.','Kadam got to the room. Empty. The chair was still warm.'],
      ['Paanch daftar. Gyaarah chaabiyaan. Ek naam baaki.','Five offices. Eleven keys. One name missing.'],
      ['Ira ka phone ab bhi band hai.','Ira’s phone is still switched off.'],
      ['Mugdha ki parchi: “Aapne jhooth nahi bola, ma’am. Kursi rokungi.”','A note from Mugdha: “You didn’t lie to me, ma’am. I’ll save your seat.”']
    ],
      [2,['c13_khud',['Bar Council ko shikaayat mil gayi. Neeche tumhari hi sahi hai.','The Bar Council has the complaint. The signature on it is yours.']],
        ['c13_zbhej',['Shikaayat Zarine ne bheji. Aakhri line: “Main phir bhi uski partner hoon.”','Zarine sent the complaint. Last line: “I am still her partner.”']]],
      [3,['c13_sachdi',['Mugdha ki parchi: “Ab apni kursi khud rok lijiyega, ma’am.”','A note from Mugdha: “You’ll have to save your own seat from now on, ma’am.”']],
        [['c13_jhoothdi','HUM13',here],['Mugdha ki parchi. Ek hi line: “Aapko pata tha, ma’am?”','A note from Mugdha. One line: “You knew, ma’am?”']],
        [['c13_jhoothdi',{any:[silent,gone]}],['Mugdha ab bhi Unit 9 ke darwaaze ko dekh rahi hai.','At Unit 9, Mugdha is still watching the door.']]]),
    next:['9 March. Papa ka lamp. Do cup paani. Aur raat nau baje, tumhara naam.','9 March. Papa’s lamp. Two cups of water. And at nine that night, your name.']})
  ]}
})
