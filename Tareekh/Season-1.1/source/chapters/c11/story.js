// Chapter 11 · Saatvan naam. Custom plays and drawings: review/c11/custom-plays.md
TAREEKH.chapter(11, ({S,A,H}) => {
  const IRA = {label:['Ira','Ira'], time:'00:00', day:1}
  const NIGHT = ['Ghar, Dadar','Home, Dadar'], UNIT = ['Unit 9','Unit 9'], DESK = ['Unit 9, DCP ki mez','Unit 9, the DCP’s desk'], TAXI = ['Taxi, Dadar ki taraf','Taxi, towards Dadar']
  // every pairing of two lists of [flag, value]
  const pairs = (a,b,make) => a.flatMap(([i,x]) => b.map(([j,y]) => ({if:[i,j], ...make(x,y)})))

  // the first hearing: four papers in your lap, one of them breaks what Tambe says
  const parchi = more => ({type:'c11_parchi', tall:true, caught:['DCP|Madam. Dono haath mez ke upar.','DCP|Madam. Both hands on the desk.'],
    lines:[
      {t:['“Paani maine bhara. Jug mera, haath mera.”','“I poured the water. My jug, my hand.”'],press:['Tambe|Main sabko paani deta hoon. Deta tha.','Tambe|I give everyone water. I used to.']},
      {t:['“Light waale ne pehle khaali glass hataya.”','“Before that, he’d moved the empty glass.”'],press:['Tambe|Chamak Revaa ji ki aankh mein ja rahi thi. Usne ek ungli se sarkaya.','Tambe|It was shining in Revaa ji’s eyes. He pushed it with one finger.']},
      {t:['“Phir light ki taraf se ek haath aaya.”','“Then a hand came from where the light was.”'],press:['Tambe|Maine dekha, saheb. Apni aankhon se.','Tambe|I saw it, sir. With my own eyes.']},
      {t:['“Nishaan usi doosri baar ke hain.”','“The prints are from that second time.”'],press:['Tambe|Sab yahi keh rahe hain, saheb. Toh wahi hoga.','Tambe|That’s what everyone’s saying, sir. So it must be.']}],
    cards:[{id:'awaaz',tag:['Khat','Knock'],why:['Kazi, dheere se: “Khat sabne suni. Isse nishaan ka kya?”','Kazi, under her breath: “Everyone heard the knock. What’s that got to do with prints?”']},
      {id:'nishaan',tag:['Glass ke nishaan','Prints on glass'],ok:true},...more,
      {id:'bayaan',tag:['Uski baat','His words'],why:['Kazi, dheere se: “Ye toh wahi keh raha hai. Kuch aur do.”','Kazi, under her breath: “That’s just what he’s saying now. Something else.”']}],
    win:[['Kazi|Nishaan kab ke hain, report nahi jaanti. Aur khaali glass usne pehle chhua tha. Aapne hi likhwaya hai.','Kazi|The report doesn’t know when. And he’d already touched it empty. You said so yourself.'],['Tambe|…Haan. Likhwaya tha.','Tambe|…Yes. I did say that.'],['DCP|Theek hai, nishaan gaye. Par haath toh isne dekha. Das baje tak dikhao, kiska tha.','DCP|Fine, the prints are out. But he saw a hand. You’ve got till ten to show me whose.']]
  })
  const crossWin = {
    soft:[
      ['Mysa|Neeche se jo haath aa raha hai, uski aasteen dekho.','Mysa|Look at the sleeve on that hand, the one coming from below.'],
      ['Tambe|Poori aasteen. Khaaki.','Tambe|Full sleeve. Khaki.'],
      ['Mysa|Us kamre mein khaaki kitne logon ne pehni thi?','Mysa|How many people in that room were wearing khaki?'],
      ['Tambe|…Ek. Light gir rahi thi. Maine pakad li. Order tod diya.','Tambe|…One. The light was falling. I grabbed it. I broke an order.'],
      ['Tambe|Main raat bhar apne hi haath se darta raha.','Tambe|All night I’ve been scared of my own hand.']],
    hard:[
      ['Mysa|Neeche se jo haath aa raha hai, uski aasteen dekho.','Mysa|Look at the sleeve on that hand, the one coming from below.'],
      ['Tambe ne jawaab nahi diya. Apni aasteen ka button khola aur haath mez par rakh diya.','Tambe doesn’t answer. He undoes his cuff and puts his hand on the desk.'],
      ['DCP|Tambe. Bolo.','DCP|Tambe. Say it.'],
      ['Tambe|Mera hai, saheb. Light gir rahi thi. Maine pakad li. Order tod diya.','Tambe|It’s mine, sir. The light was falling. I grabbed it. I broke an order.'],
      ['Tambe|Madam ne poochha tha. Darr ke maare nahi bola.','Tambe|Madam did ask me. I was too scared to say.']]
  }
  const cross = (road,sketch) => ({
    type:'confront', who:'tambe', stamp:['KHAAKI!','KHAKI!'],
    lines:[
      {t:['Main jug ke paas khada tha.','I was standing by the jug.'], press:['Tambe|Light se do kadam door, madam. Bas do.','Tambe|Two steps from the light, madam. Just two.']},
      {t:['Main apni jagah se hila nahi. Haath bhi nahi uthaya.','I didn’t move from my spot. I didn’t even lift a hand.'], press:['Tambe|Kadam saheb ka order tha. Jagah nahi chhodni.','Tambe|Those were Kadam sir’s orders. Don’t leave your spot.']},
      {t:['Khat hui. Light hili aur seedhi meri aankh mein aayi.','There was a knock. The light swung right into my eyes.'], press:['Tambe|Ek second kuch nahi dikha. Phir ek haath dikha.','Tambe|For a second I saw nothing. Then I saw a hand.']},
      {t:['Haath mere bilkul saamne tha.','The hand was right in front of me.'], press:['Tambe|Itna paas ki main dar gaya.','Tambe|So close it scared me.']}
    ],
    lie:1, art:{art:'c11_tambe',x:40,y:26,zoom:1.55}, cards:['nishaan','teen','awaaz','ghadi',...(sketch ? ['naksha'] : [])], proof:sketch ? ['teen','naksha'] : 'teen',
    wrong:{
      ghadi:['DCP|Ghadi? Aapko time chahiye ya jawaab?','DCP|A clock? Do you want the time or an answer?'],
      awaaz:['Tambe|Khat maine bhi suni, madam. Par main hila nahi.','Tambe|I heard the knock too, madam. But I didn’t move.'],
      nishaan:['DCP|Nishaan dopahar ko nipat gaye. Aage.','DCP|We finished with prints this afternoon. Next.'],
      naksha:['DCP|Naksha theek hai. Par ye kaunsi baat ko galat karta hai?','DCP|Fine, sketches. Which of his lines do they break?']
    },
    miss:['Tambe|Ye toh sach hai, madam.','Tambe|That bit’s true, madam.'],
    win:[...(sketch ? [['Mysa|Raat ko tumne khud ko light ke paas banaya. Subah door.','Mysa|Last night you drew yourself by the light. This morning, away from it.']] : []),...crossWin[road]]
  })

  const flipHints = [['Deewar ki ghadi dekho. Live kitne baje thi?','Look at the wall clock. What time was the Live?'],['Ambulance ke aage uska naam ulta kyun likha hota hai? Sheet ko panne ki tarah palto.','Why is the word written backwards on the front of an ambulance? Turn the sheet over, like a page.']]
  const flipLearn = ['Sheesha daayein ko baayan dikhata hai. Paanch baje asal mein saat the. Baayein kalai asal mein daayein thi. Woh Abhishek hi hai.','A mirror swaps right and left. Five o’clock was really seven. The left wrist was really the right. It’s Abhishek.']
  const letter = {paper:{style:'note',hand:true,lines:[['Ira aur Revaa pehle se ek doosre ko jaanti thin. Mujhe pata tha.','Ira and Revaa already knew each other. I knew that.'],['Kal tumhe bataana tha. Nahi bataya.','I should have told you yesterday. I didn’t.'],['Jisne paani diya, uske saath akeli mat rehna. Apne ghar mein bhi nahi.','Don’t be alone with whoever gave her the water. Not even at home.']],foot:['Abhishek','Abhishek']}}

  return {
  title:['Saatvan naam','The seventh name'], date:['Ravivaar, 5 March','Sunday, 5 March'],
  cover:{art:'c11_lockup',x:44,y:20}, hook:['Abhishek lock-up mein hai. Raat das baje TV uska naam lega.','Abhishek is in a cell. At ten tonight the TV will say his name.'],
  threat:{label:['Abhishek','Abhishek'], time:'22:00'},
  recap:[
    ['~Khata ki list mein chhe naam hain, har naam ke saath ek tareekh. Aakhri naam tumhara hai: 9 March.','~Khata’s list has six names, each with a date. The last one is yours: 9 March.'],
    ['Kal Revaa Inspector Kadam ke ghar se Live thi. Paani peete hi gir gayi. Woh nahi bachi.','Yesterday Revaa was live from Inspector Kadam’s flat. She drank some water and fell. She didn’t make it.'],
    ['Glass tumhari junior Ira ne diya tha, par pakda Abhishek gaya. Aur ••417 naam ka ek number tumhe do baar message kar chuka hai.','Your junior, Ira, handed her the glass, but they arrested Abhishek. And a number ending in 417 has messaged you twice.']
  ],
  line:[['05:46',['Mini ka phone','Mini calls']],['09:10',['TV par 31 second','31 seconds on TV']],['13:30',['Pehli hearing','First hearing']],['14:00',['Asli film aayi','The real footage']],['21:05',['Doosri hearing','Second hearing']],['22:12',['Saatvan naam','The seventh name']]],
  sets:['EARLY11'], defaults:{LIED9:true},
  people:[
    {id:'kazi',names:['Kazi'],name:'Kazi',say:['Abhishek ki vakeel','Abhishek’s lawyer'],about:['Abhishek ki vakeel. Har baat likhwa leti hai. Khaana kabhi nahi chhodti.','Abhishek’s lawyer. She gets everything in writing and never skips a meal.']},
    {id:'sameer',names:['Sameer'],name:'Sameer',say:['Revaa ka pati','Revaa’s husband'],about:['Revaa ka pati. Unki ek chhoti beti hai.','Revaa’s husband. They have a little girl.']},
    {id:'tambe',names:['Tambe'],name:'Constable Tambe',say:['constable, us kamre mein tha','constable, he was in that room'],face:'face-tambe',about:['Kadam ka constable. Revaa ke glass mein paani isne bhara tha. Sabko paani poochhta tha.','One of Kadam’s constables. He poured the water into Revaa’s glass. He used to offer everyone water.']}
  ],
  evidence:{
    phool:{title:['Subah ka phool','This morning’s flower'],text:['Judge Sahab ka aaj ka phool. Pehli baar haath se likha hua. S ki poonchh poore shabd ke neeche jaati hai.','Today’s flower from Judge Sahab. Handwritten, for the first time. The tail of the S runs under the whole word.'],art:{draw:'c11_phool'}},
    revaaphone:{title:['Revaa ka ghar waala phone','Revaa’s phone from home'],text:['2 March se band. Sameer chahta hai ki tum raat ko ise kholo aur jisne bhi likha hai, padh lo.','Dead since 2 March. Sameer wants you to switch it on tonight and read whatever people have sent.'],art:{screen:{head:['Revaa','Revaa'],sub:['band','off'],lines:[['Battery khatam','No battery']]}}},
    bayaan:{title:['Tambe ka statement','Tambe’s statement'],text:['“Pehle light waale ne khaali glass hataya. Paani bharne ke baad uska haath dobara glass tak aaya.”','“First the man on the light moved the empty glass. After I poured, his hand reached for it again.”']},
    nishaan:{title:['Glass ke nishaan','Prints on the glass'],text:['Glass par Abhishek aur Ira, dono ke nishaan hain. Kab lage, ye report nahi bata sakti.','Abhishek’s and Ira’s prints are both on the glass. The report can’t say when they were left.']},
    awaaz:{title:['00:11 ki khat','The knock at 00:11'],text:['Paani girte waqt kuch light se takraya. TV ne tasveer kaati, awaaz nahi.','Something hit the light while the water was being poured. TV cropped the picture, not the sound.'],art:{draw:'c11_film',tight:true}},
    patta:{title:['Light waala patta','The lamp strap'],text:['Garam light pakadne ke liye kapde ka patta. Mummy kehti hain, Abhishek hamesha daayein kalai par baandhta hai.','A cloth strap for handling a hot lamp. Mummy says Abhishek always wears it on his right wrist.']},
    naksha:{title:['Tambe ke do nakshe','Tambe’s two sketches'],text:['Raat waale mein Tambe light se sat ke khada hai. Subah waale mein door.','In last night’s sketch Tambe is right up against the light. In this morning’s he’s well away from it.'],art:{draw:'c11_naksha',v:1}},
    teen:{title:['Sheeshe mein teen haath','Three hands in the mirror'],text:['00:11, almaari ka sheesha. Do haath safed aasteen mein, light par. Teesra neeche se, poori khaaki aasteen.','00:11, the wardrobe mirror. Two hands in white sleeves, on the light. A third from below, in a full khaki sleeve.'],art:{draw:'c11_still'}},
    ghadi:{title:['Deewar ki ghadi','The wall clock'],text:['Tasveer mein paanch baje hain. Live saat baje thi. Kadam kehte hain unki ghadi kabhi galat nahi hoti.','In the picture it says five. The Live was at seven. Kadam says his clock is never wrong.'],art:{draw:'c11_still',look:'clock'}},
    butter:{title:['Bun ka butter paper','Butter paper from the bun'],text:['Aar-paar dikhta hai. Papa isi se do sign milaate the.','You can see through it. Papa used it to compare two signatures.']},
    report:{title:['Kadam ka phaada hua panna','The page Kadam tore up'],text:['“Abhishek ne mana kiya tha. Maine nahi suna.” Kadam ne apni report ka ye panna khud phaad diya.','“Abhishek told me not to. I didn’t listen.” Kadam tore this page out of his own report.']},
    parchi:{title:['Checking ki parchi','The search slip'],text:['4 March, 18:46. Abhishek: safed shirt, aasteen mudi hui, patta daayein kalai par. Tambe: khaaki, poori aasteen.','4 March, 18:46. Abhishek: white shirt, sleeves rolled, strap on right wrist. Tambe: khaki, full sleeves.']},
    arzi7:{title:['Arzi 7','Application 7'],text:['Naam Ira. Tareekh 6 March. Upar likha hai: sirf jawaab. Kisne di, pata nahi.','The name is Ira. The date is 6 March. At the top: answer only. No word on who filed it.']},
    rege:{title:['Phool waale Judge Sahab','The man who sends flowers'],text:['Subah ke phool ka S aur Court Room 6 ke judge V. S. Rege ka S, ek hi haath ka hai.','The S on the morning flower and the S of V. S. Rege, the judge of Court Room 6, are by the same hand.'],art:{draw:'c11_phool',dim:true}}
  },
  questions:[
    {q:['Judge Sahab, jo roz phool bhejte hain, kaun hain?','Who is the Judge Sahab who sends a flower every day?'],from:'phool',to:'judge',a:['V. S. Rege. Court Room 6 ke judge.','V. S. Rege, the judge of Court Room 6.']},
    {q:['Paani bharne ke baad Abhishek ke haath kahaan the?','Where were Abhishek’s hands after the water was poured?'],from:'bayaan',to:'chhoota',a:['Dono light par. Poore nau second.','Both on the light. For all nine seconds.']},
    {q:['Saatvan naam kiska hai?','Whose is the seventh name?'],from:'arzi',to:'khula',a:['Ira ka. Tareekh 6 March.','Ira’s. The date is 6 March.']},
    {q:['Tambe ne kiska haath dekha?','Whose hand did Tambe see?'],from:'cross1',to:'kaun',a:['Apna.','His own.']},
    {q:['Rege ne Ira ko tumhare paas kyun bheja tha?','Why did Rege send Ira to you?'],from:'judge'},
    {q:['••417 kaun hai?','Who is ••417?'],from:'aaya'}
  ],
  scenes:[

  // ───────────── 1 · before the city wakes up
  S('p1',{part:1, at:0, jump:['Subah. Phone baj raha hai.','Early morning. Your phone is ringing.'], title:['Abhishek andar hai','They’ve got Abhishek'], art:{art:'c11_lockup',x:44,y:22}, mood:'still',
    ask:['Raat das baje se pehle Abhishek ko kaise chhudaogi?','How do you get Abhishek out before ten tonight?'],
    text:[['Kal Revaa ki Live sirf 31 second chali. Usne paani piya aur gir gayi. Aspataal mein woh nahi bachi.','Revaa’s Live lasted 31 seconds. She drank some water and fell. She died in hospital.'],['Abhishek uske paas khada light pakde hue tha. Glass par uske nishaan mile.','Abhishek was next to her, holding the light. His fingerprints are on the glass.'],['Tum us case ki witness ho. Uski vakeel nahi ban sakti.','You’re a witness in the case. You can’t be his lawyer.']],
    actions:[A(['Phone uthao','Pick up'],'mini')]}),

  S('mini',{time:'05:46', place:NIGHT, title:['Mini rote hue bhi tez bolti hai','Mini talks fast even when she’s crying'], art:{art:'dadar',x:64,y:16,zoom:1.12}, mood:'still', goal:['Mini ko kya kahogi?','What do you tell Mini?'],
    play:{type:'call', with:'mini', lines:[
      ['Mini|Ma’am, main lock-up ke bahar hoon. Andar nahi jaane de rahe.','Mini|Ma’am, I’m outside the lock-up. They won’t let me in.'],
      ['Mysa|Akeli ho?','Mysa|Are you alone?'],
      ['Abhishek|(door se) Vakeel sahiba! Maine light nahi chhodi! Ek second bhi nahi!','Abhishek|(from far off) Vakeel sahiba! I never let go of that light! Not for one second!'],
      ['Mini|Chup karwa diya. Dabba bhi nahi le rahe. Ghar ka khaana mana hai, bolte hain.','Mini|They’ve shut him up. And they won’t take his lunchbox. No food from home, they say.'],
      ['Mini|TV waale das baje sir ka naam bolenge. Photo ke saath.','Mini|The news is going to say sir’s name at ten tonight. With his photo.'],
      ['Mini|Kal subah shaadi ka kaam hai. Naam aaya toh koi hume nahi bulayega. Kabhi nahi.','Mini|We’ve got a wedding tomorrow morning. If they name him, nobody will book us. Ever.']]},
    actions:[A(['“Aa rahi hoon. Dabba tum kha lo.”','“I’m coming. You eat that lunch.”'],'phool',{set:'c11_minikhaye'}),A(['“Aa rahi hoon. Dabba band rakhna.”','“I’m coming. Keep that lunchbox shut.”'],'phool',{set:'c11_dabba'})]}),

  S('phool',{time:'06:00', place:NIGHT, title:['Roz ka phool','The daily flower'], art:{draw:'c11_phool'}, mood:'quiet',
    text:[['Judge Sahab roz subah chhe baje ek phool bhejte hain. Dus saal ho gaye.','Judge Sahab sends a flower at six every morning. It’s been ten years.'],['Har phone mein aisa ek number hota hai. Tumne kabhi poochha nahi ki ye kaun se Judge Sahab hain.','Every phone has a number like that. You’ve never asked which Judge Sahab he is.']],
    goal:['Aaj ka phool dekho, phir niklo.','Look at today’s flower, then go.'],
    spots:[H(24,52,['Phool','The flower'],null,{once:true,say:['Genda. Asli phool, kisi ki mez par.','A marigold. A real one, on somebody’s desk.']}),H(39,20,['Likhaai','The writing'],null,{once:true,note:'phool',say:['Haath se likha hai. S ki poonchh poore shabd ke neeche jaati hai, phool ki dandi jaisi.','Handwritten. The tail of the S runs under the whole word, like a flower stem.']}),H(30,7,['Sabse upar ki line','The very top line'],null,{secret:true,say:['Yahaan roz “Forwarded” likha hota hai. Aaj nahi.','Every day it says “Forwarded” here. Not today.']})],
    actions:[A(['Maa ko bhi bhej do','Send it on to Maa'],null,{once:true,say:['Maa|Likhaai achhi hai. Time par khaane waala aadmi lagta hai.','Maa|Nice handwriting. That’s a man who eats on time.']}),A(['Unit 9 ke liye niklo','Leave for Unit 9'],'gate')]}),

  S('gate',{time:'06:34', place:['Unit 9 ka gate','The gate of Unit 9'], title:['Sameer sabse peeche khada hai','Sameer is standing at the back'], art:{art:'view11_1',x:88,y:92,zoom:1.35,fx:'embers'}, mood:'still',
    text:[['Logon ne Revaa ke liye mombattiyan jalayi hain.','People have lit candles for Revaa.'],['Sameer|Ye uska ghar waala phone hai. Do March se band hai.','Sameer|This is her phone from home. It’s been off since the second.'],['Sameer|Jis jis ne likha hoga, aap raat ko padh lena. Mujhse nahi hoga.','Sameer|People will have written. Read them for me tonight. I can’t.'],['Sameer|Ek baat bataiye. Usne kiya?','Sameer|Tell me one thing. Did he do it?']],
    goal:['Sameer ko jawaab do.','Give Sameer an answer.'],
    actions:[A(['“Nahi. Main use jaanti hoon.”','“No. I know him.”'],'bayaan',{set:'c11_yakeen',note:'revaaphone'}),A(['“Raat ko bataungi. Saboot ke saath.”','“I’ll tell you tonight. With proof.”'],'bayaan',{set:'c11_waada',note:'revaaphone'})]}),

  S('bayaan',{time:'06:50', place:UNIT, title:['Ek line par khada case','A case that hangs on one line'], mood:'still',
    text:[['Kazi|Main Kazi, Abhishek ki vakeel. Aap witness hain, toh mere saath khadi mat hoiye.','Kazi|I’m Kazi, Abhishek’s lawyer. You’re a witness, so please don’t stand next to me.'],['Kazi|Glass Ira ne diya. Pakda Abhishek ko gaya. Batao kyun.','Kazi|Ira handed over the glass. They arrested Abhishek. Tell me why.']],
    goal:['Constable Tambe ki kaunsi line ne Abhishek ko phansaya?','Which line in Constable Tambe’s statement sank Abhishek?'],
    play:{type:'line', paper:{style:'form',head:['Constable Tambe ka statement','Constable Tambe’s statement'],lines:[
      ['Paani maine bhara. Jug mere paas tha.','I poured the water. I had the jug.'],
      ['Usse pehle light waale ne khaali glass side mein kiya.','Before that, the man on the light moved the empty glass aside.'],
      ['Paani bharne ke baad uska haath dobara glass tak aaya.','After I poured, his hand reached for the glass again.'],
      ['Phir Ira madam ne glass Revaa ji ko diya.','Then Ira madam gave the glass to Revaa ji.'],
      ['Light waale ke nishaan glass par hain.','The prints on the glass are his.']]},
      ok:[2], miss:['Kazi|Usse koi andar nahi jaata.','Kazi|Nobody goes to jail for that.'],
      why:{0:['Kazi|Tambe ne hi bhara. Ispe jhagda nahi hai.','Kazi|Tambe poured it. Nobody disputes that.'],1:['Kazi|Tab glass khaali tha. Khaali glass se kaun marta hai?','Kazi|It was empty then. Who dies of an empty glass?'],3:['Kazi|Ye poore desh ne dekha. Ira ghar pe hai.','Kazi|The whole country saw that. Ira’s at home.'],4:['Kazi|Nishaan toh Ira ke bhi hain. Usse nahi pakda.','Kazi|Ira’s prints are on it too. They didn’t arrest her.']}},
    hints:[['Glass Tambe ke hisaab se do baar chhua gaya. Kaunsi baar khatarnaak hai?','Tambe says the glass was touched twice. Which time is the dangerous one?'],['Paani bharne ke baad waali line dekho.','Look at what he says happened after the water went in.']],
    win:A(['Kazi ko batao','Tell Kazi'],'kazi',{note:['bayaan','nishaan'],learn:['Poora case ek sawaal par khada hai: paani bharne ke baad uska haath dobara aaya ya nahi?','The whole case hangs on one question: after the water was poured, did his hand come back?']})}),

  S('kazi',{time:'07:02', place:UNIT, title:['Ek band lifafa','A sealed envelope'], art:{draw:'c11_lifafa'}, mood:'still', sfx:'paper',
    text:[['Kazi|Theek hai, aap kaam ki hain. Ye usne aapke liye diya hai.','Kazi|All right, you’ll do. He left this for you.'],['Mysa|Andar kya hai?','Mysa|What’s in it?'],['Kazi|Jo usne aapse chhupaya.','Kazi|Something he kept from you.']],
    goal:['Lifafa abhi khologi, ya uske bahar aane tak rukogi?','Open it now, or wait till he’s out?'],
    actions:[A(['Abhi kholo','Open it now'],'chitthi',{set:'c11_khola'}),A(['“Woh khud batayega. Bahar aake.”','“He can tell me himself. When he’s out.”'],'arzi',{set:'c11_band'})]}),

  S('chitthi',{time:'07:04', place:UNIT, title:['Teen line','Three lines'], art:letter, mood:'still', sfx:'paper',
    text:[['Kazi|Gussa hona hai toh abhi ho lijiye. Paanch minute hain.','Kazi|If you want to be angry, do it now. You’ve got five minutes.'],['Mysa|Do kaafi hain.','Mysa|Two will do.']],
    actions:[A(['Lifafa bag mein rakho','Put it in your bag'],'arzi')],
    variants:[{if:'c11_band', time:'22:17', place:TAXI, mood:'night', threat:null,
      text:[['Kazi|Aaj raat aap dono baat nahi kar sakte. Toh ye le jaiye.','Kazi|You two can’t talk tonight. So you’d better take this.'],['Taxi chalne se pehle tumne lifafa phaad diya.','You tear it open before the taxi has even moved.']],
      actions:[A(['Phone dekho. ~Khata hai.','Check your phone. It’s ~Khata.'],'arzi7')]}]}),

  S('arzi',{time:'07:12', place:['“Court Room 6” group','The “Court Room 6” group'], title:['List mein ek naam badh gaya','The list just got longer'], art:{screen:{head:['Court Room 6','Court Room 6'],sub:['07:12','07:12'],lines:[['~Khata|Ek baat chhoot gayi thi. Arzi 7 mili. Darj.','~Khata|One matter was left out. Application 7 received. Recorded.'],['~Khata|Naam aaj raat khulega. Darj.','~Khata|The name opens tonight. Recorded.']]}}, mood:'tense', sfx:'buzz',
    text:[['Chhe naam the. Chaar ki tareekh nikal chuki hai.','There were six names. Four of the dates have passed.'],['Aaj saatvan juda hai.','Today there’s a seventh.']],
    goal:['Andaza lagao. Naam raat ko khulega.','Make a guess. The name opens tonight.'],
    play:{type:'bet', key:'SEVEN', who:['abhishek','kadam','ira','sameer'], ask:['Saatvan naam kiska hoga?','Whose name is the seventh?'], seal:['Band. Raat ko dekhte hain.','Sealed. We’ll see tonight.']},
    win:A(['Kaam par lauto','Back to work'],'p2')}),

  // ───────────── 2 · the first hearing
  S('p2',{part:2, at:1, jump:['Do ghante baad. Unit 9 ke saamne.','Two hours later. Across from Unit 9.'], title:['Sab ek hi cheez dekh rahe hain','Everyone is watching the same thing'], art:{art:'mysa',x:80,y:40}, mood:'quiet',
    ask:['Tumhare paas DCP ko dikhane ke liye kya hai?','What have you got to show the DCP?'],
    text:[['Sunday hai, court band. Kadam ke boss DCP 13:30 par khud sunenge. Raat tak na maane, toh kal Abhishek jail jaayega.','It’s Sunday, the courts are shut. Kadam’s boss, the DCP, will hear it himself at 13:30. If he isn’t convinced by tonight, Abhishek goes to jail tomorrow.'],['Kazi bolegi. Tumhe chup baithna hai.','Kazi will talk. You’re supposed to keep quiet.'],['Tab tak chaar ghante hain, ek TV hai aur bahut saari chai.','Until then you’ve got four hours, a TV and a lot of tea.']],
    actions:[A(['Stall par jao','Go to the tea stall'],'tv')]}),

  S('tv',{time:'09:10', place:['Chai ka stall','The tea stall'], title:['Chehra bada, baaki sab gayab','All face and nothing else'], art:{art:'view11_2',x:96,y:3,zoom:2.5,tint:'tv'}, mood:'crowd',
    text:[['TV par sirf Revaa ka chehra hai. Awaaz poori hai. Neeche: “Captions: Mugdha K.”','TV shows only Revaa’s face. All the sound is there. “Captions: Mugdha K.”'],['Chaiwala|Subah se chaalis baar. Ab toh chai mein bhi wahi sunai deta hai.','Chaiwala|Forty times since morning. I can hear it in the kettle now.']],
    goal:['Kaunsi awaaz wahaan nahi honi chahiye thi?','Which sound shouldn’t be there?'],
    play:{type:'listen', len:26, marks:[{at:5,kind:'voice',t:['“Maine jhooth bola.”','“I lied.”']},{at:8,kind:'voice',t:['“Paani.”','“Water.”']},{at:10,kind:'water',t:['Jug se paani girta hai','Water from the jug']},{at:11.4,kind:'click',loud:.45,t:['Ek chhoti si khat','A small knock']},{at:16.5,kind:'glass',t:['Glass haath mein aata hai','The glass changes hands']},{at:23,kind:'voice',t:['“Tu?”','“You?”']}], ok:[3],
      miss:['Ye toh hona hi tha.','That was always going to be there.'],
      why:{0:['Yahi bolne toh woh aayi thi.','That’s what she’d come to say.'],1:['Usne khud maanga tha.','She asked for it herself.'],2:['Tambe paani bhar raha hai. Uske statement mein hai.','That’s Tambe pouring. It’s in his statement.'],4:['Ira ne glass diya. Sabne dekha.','Ira hands her the glass. Everyone saw it.'],5:['Usne kisi ko dekha. Par tab tak paani pi chuki thi.','She saw somebody. But by then she’d already drunk it.']}},
    hints:[['Bolna, bharna, dena: ye sab samajh aata hai. Kya bacha?','Talking, pouring, passing: all of that makes sense. What’s left?'],['Paani girne ke beech mein suno.','Listen to the middle of the pouring.']],
    win:A(['Likhne baitho','Sit down and write'],'pehla',{note:'awaaz',learn:['00:11 par kuch light se takraya. Theek usi waqt Tambe ko haath dikha. Tumhe yahi ek second chahiye.','At 00:11 something hit the light. That’s when Tambe saw the hand. This is the second you need.']})}),

  S('pehla',{time:'10:20', place:['Unit 9 ki seedhiyan','The steps of Unit 9'], title:['Pehla panna','Page one'], art:{paper:{style:'note',hand:true,lines:[['Main jaanti hoon ki usne ye nahi kiya.','I know he didn’t do this.'],['Woh roz poochhta hai maine khaya ya nahi.','He asks me every day if I’ve eaten.'],['Woh light kabhi nahi chhodega. Main jaanti hoon.','He would never let go of that light. I know.']]}}, mood:'quiet',
    text:[['Tumne DCP ke liye chaar panne likhe. Ye pehla hai.','You’ve written four pages for the DCP. This is the first.'],['Kazi|“Jaanti hoon” do baar. “Dekha” ek baar bhi nahi.','Kazi|“I know”, twice. “I saw”, not once.'],['Kazi|Mere kaam ka nahi. Usko bhijwa doon? Par Kadam pehle padhega.','Kazi|No use to me. Shall I send it in to him? Kadam will read it first.']],
    goal:['Pehle panne ka kya karogi?','What will you do with page one?'],
    actions:[A(['Bhijwa do. Kadam padhe toh padhe.','Send it in. Let Kadam read it.'],'do',{set:'c11_panna'}),A(['Chaar baar mod ke bag mein rakh lo','Fold it in four and put it in your bag'],'do',{set:'c11_rakha'})]}),

  S('do',{time:'11:38', place:['Unit 9 ki seedhiyan','The steps of Unit 9'], title:['Do jagah, ek ghanta','Two places, one hour'], art:{art:'mysa',x:74,y:70,zoom:1.3}, mood:'quiet',
    text:[['Kazi ko Tambe ke banaye do nakshe mile hain. Hearing se pehle ek hi kaam ho payega.','Kazi has got hold of two sketches Tambe drew. There’s time for one thing before the hearing.']],
    goal:['Mummy ke paas jaogi, ya nakshe dekhogi?','Go to Mummy, or look at the sketches?'],
    play:{type:'call', with:'mummy', lines:[
      ['Mummy|Haath bandhe hain?','Mummy|Hands tied, is it?'],
      ['Mysa|Kiske? Abhishek ke?','Mysa|Whose? Abhishek’s?'],
      ['Mummy|Mere! Doctor bola, aankh ki patti chhui toh haath baandh dega.','Mummy|Mine! The doctor says if I touch this eye patch again he’ll tie them.'],
      ['Mummy|Khaana aaya hai. Mujhse akele nahi khaya jaata.','Mummy|Lunch is here. I can’t eat on my own.']]},
    actions:[A(['“Thaali mat chhuna. Aa rahi hoon.”','“Don’t touch that plate. I’m coming.”'],'mummy',{set:'c11_fed'}),A(['“Raat ko, Mummy. Use saath leke.”','“Tonight, Mummy. I’ll bring him with me.”'],'naksha',{set:'c11_rush'})]}),

  S('mummy',{time:'12:25', place:['Aspataal, Andheri','Hospital, Andheri'], title:['Ek haath se khaana','Eating with one hand'], mood:'quiet',
    text:[['Mummy ne tumhara baayan haath pakad rakha hai. Aankh par patti hai, chhod nahi rahin.','Mummy has hold of your left hand. With that patch on her eye, she isn’t letting go.'],['Mummy|Tu kha. Main nahi chhodungi.','Mummy|You eat. I’m not letting go.']],
    goal:['Ek hi haath se roti todo. Teen kaur khao.','Tear the roti with one hand. Eat three bites.'],
    play:{type:'c11_roti', tall:true, secrets:1, tip:['Roti ka kinaara pakdo aur kheench ke todo.','Grab the edge of the roti and pull a piece off.'], left:['Baayan haath: Mummy ke paas','Your left hand: Mummy has it'],
      two:['Mummy|Doosra haath mera hai.','Mummy|The other hand’s mine.'], near:['Zor se kheencho. Ek haath se roti aasaani se nahi tootti.','Pull harder. A roti doesn’t tear easily with one hand.'], dip:['Mummy|Achaar ghar ka hai. Wahaan lock-up mein kya milta hoga?','Mummy|That pickle’s home-made. I wonder what they give him in there.'],
      says:[['Mummy|TV pe uski kalai ka patta dikha? Light pakadte waqt baandhta hai.','Mummy|Did you see the strap on his wrist, on TV? He ties it on to hold the lamp.'],['Mummy|Hamesha daayein kalai par. Wahin ek baar jala tha.','Mummy|Always the right wrist. That’s where it burnt him once.'],['Mummy|Teen kaur. Chalega. Ab jaa, use le aa.','Mummy|Three bites. That’ll do. Now go and bring him home.']]},
    hints:[['Roti ka baayan kinaara pakdo aur door tak kheencho.','Take hold of the left edge of the roti and drag it well away.'],['Teen tukde hain: upar, beech mein, neeche.','There are three pieces: top, middle and bottom.']],
    win:A(['Hearing ke liye bhaago','Run for the hearing'],'cross1',{note:'patta',learn:['Abhishek light waala patta hamesha daayein kalai par baandhta hai.','Abhishek always wears his lamp strap on the right wrist.']})}),

  S('naksha',{time:'12:10', place:UNIT, title:['Tambe ne kamra do baar banaya','Tambe drew the room twice'], mood:'still',
    text:[['Kazi|Ek raat ko banaya, ek subah. Beech mein kuch hil gaya.','Kazi|He did one last night, one this morning. Something moved in between.']],
    goal:['Doosre nakshe mein kya badla? Use chhuo.','What changed in the second sketch? Tap it.'],
    play:{type:'spot', a:{art:{draw:'c11_naksha',v:1},label:['Raat ko','Last night']}, b:{art:{draw:'c11_naksha',v:2},label:['Subah','This morning']}, need:1,
      spots:[{x:31,y:64,r:9,ok:true},{x:68,y:68,r:10,ok:true},{x:20,y:44,r:7,why:['Light dono mein wahin hai.','The light’s in the same place in both.']},{x:50,y:50,r:8,why:['Jug nahi hila.','The jug hasn’t moved.']},{x:50,y:20,r:9,why:['Revaa ki kursi wahin hai.','Revaa’s chair is where it was.']},{x:90,y:50,r:8,why:['Darwaaze chalte nahi.','Doors don’t walk.']}], miss:['Yahaan dono ek jaise hain.','These bits are the same.']},
    hints:[['Dono nakshe baar baar badal ke dekho. Saamaan nahi, log dekho.','Flip between the two. Forget the furniture, look at the people.'],['Tambe ne apne liye ek nishaan banaya hai: “Main”.','Tambe drew a mark for himself: “Me”.']],
    win:A(['Hearing ke liye andar jao','Go in for the hearing'],'cross1',{note:'naksha',learn:['Raat ko Tambe ne khud ko light se sata hua dikhaya. Subah tak khud ko door kar liya.','Last night Tambe drew himself right up against the light. By morning he’d moved himself away.']})}),

  S('cross1',{time:'13:30', place:DESK, title:['Mez ke neeche se','Under the desk'], mood:'tense', sfx:'door',
    text:[['DCP|Ye court nahi hai, meri mez hai. Witness madam chup rahengi.','DCP|This isn’t a court, it’s my desk. The witness will keep quiet.']],
    goal:['Tambe ki ek baat galat hai. Use todne waala kaagaz Kazi ko do.','One thing Tambe says is wrong. Slip Kazi the paper that breaks it.'],
    play:parchi([{id:'patta',tag:['Patta','Strap'],why:['Kazi, dheere se: “Ye raat ke liye bachao.”','Kazi, under her breath: “Save that one for tonight.”']}]),
    hints:[['Teen baatein Tambe ne khud dekhi. Ek usne sirf suni hai.','Three of these Tambe saw for himself. One he’s only heard.'],['Fingerprint ki report mein time likha hai kya?','Does the fingerprint report give a time?']],
    win:A(['Bahar aao','Step outside'],'p3',{quiet:true,head:['Nishaan gaye. Haath bacha hai.','The prints are out. The hand isn’t.'],learn:['DCP ko ek hi cheez chahiye, das baje se pehle: 00:11 par woh haath kiska tha?','The DCP wants one thing before ten: whose hand was it at 00:11?']}),
    variants:[{if:'c11_rush',play:parchi([{id:'naksha',tag:['Nakshe','Plans'],why:['Kazi, dheere se: “Ye raat ke liye bachao.”','Kazi, under her breath: “Save that one for tonight.”']}])}]}),

  // ───────────── 3 · the real footage
  S('p3',{part:3, at:3, jump:['Aadha ghanta baad','Half an hour later'], title:['Jo TV ne kaat diya','What TV cut out'], art:{art:'phoneVikrant',x:62,y:50}, mood:'still',
    ask:['Asli film mein woh haath dikhega?','Will the real footage show that hand?'],
    text:[['DCP ne Revaa ke phone se asli film mangwayi hai. Kati hui nahi, poori.','The DCP has sent for the original from Revaa’s phone. Not the crop. The whole picture.'],['Woh kamra Kadam ke ghar mein hai aur ab band hai. Film hi andar jaane ka raasta hai.','That room is in Kadam’s flat, and it’s been sealed. The film is the only way back in.'],['Abhishek ne kal raat se kuch nahi khaya. Mini ye sabko bata chuki hai, chaiwale ko bhi.','Abhishek hasn’t eaten since last night. Mini has told everyone, including the chaiwala.']],
    actions:[A(['Phone dekho','Check your phone'],'khaya')]}),

  S('khaya',{time:'14:00', place:['Tumhara phone','Your phone'], title:['Kadam kabhi ye nahi poochhte','Kadam never asks this'], art:{art:'tiffin',x:40,y:62,zoom:1.6}, mood:'quiet', goal:['Kya jawaab dogi?','What do you say?'],
    play:{type:'chat', with:'kadam', head:['Kadam, Unit 9 (teen line)','Kadam, Unit 9 (three lines)'], lines:[
      ['Kadam|14.00. Khaana khaya?','Kadam|14.00. Have you eaten?'],
      ['Mysa|Aap kab se poochhne lage?','Mysa|Since when do you ask?'],
      ['Kadam|14.01. Main nahi poochh raha.','Kadam|14.01. I’m not asking.'],
      ['Kadam|14.01. Mujhe poochhne ko bola gaya hai.','Kadam|14.01. I have been told to ask.']]},
    actions:[A(['“Haan. Unki mummy ne khilaya.”','“Yes. His mummy fed me.”'],'salaakh',{if:'c11_fed',set:'c11_bola'}),A(['“Nahi. Par usko mat bataana.”','“No. But don’t tell him.”'],'salaakh',{if:'c11_rush',set:'c11_bhookhi'}),A(['“Aapne khaya, Inspector?”','“Have you, Inspector?”'],'salaakh',{set:'c11_kadam',bond:{kadam:1}})]}),

  S('salaakh',{time:'14:40', place:['Lock-up, Unit 9','The lock-up, Unit 9'], title:['Do minute, salaakhon ke is paar','Two minutes, this side of the bars'], art:{art:'c11_lockup',x:62,y:18,zoom:1.45,tint:'sepia'}, mood:'still', sfx:'water',
    text:[['Kadam nal dabaye khada hai. Abhishek haath dhota hai.','Kadam holds the tap while Abhishek washes.']],
    actions:[A(['Film aa gayi. Chalo.','The film’s here. Go.'],'mirror')],
    variants:pairs(
      [['c11_dabba',['Kadam|14.40. Ek dabba gir gaya. Andar ki taraf.','Kadam|14.40. A lunchbox fell. On his side.']],['c11_minikhaye',['Abhishek|Mini ne khaya? Achha. Bhookhi Mini galat cut maarti hai.','Abhishek|So Mini ate? Good. She edits badly when she’s hungry.']]],
      [['c11_bola',['Abhishek|Mummy ne khilaya? Paanch star.','Abhishek|Mummy fed you? Five stars.']],['c11_bhookhi',['Kadam|14.41. Kehti hain tumhe na bataun ki nahi khaya.','Kadam|14.41. She says not to tell you she hasn’t eaten.']],['c11_kadam',['Abhishek|Inse poochha? Mujhse toh koi nahi poochhta.','Abhishek|You asked him? Nobody ever asks me.']]],
      (a,b) => ({text:[['Kadam nal dabaye khada hai. Abhishek haath dhota hai.','Kadam holds the tap while Abhishek washes.'],a,b,['Abhishek|Light chhodta toh Revaa par girti.','Abhishek|Let go, and that light falls on her.'],['Abhishek|TV chehra dikhata hai, Vakeel sahiba. Film badi hoti hai.','Abhishek|TV shows you a face, Vakeel sahiba. Films are wider.']]}))}),

  S('mirror',{time:'15:12', place:['Unit 9, band kamra','Unit 9, a locked room'], title:['00:11 par ruki hui film','A film stopped at 00:11'], mood:'tense',
    text:[['Kadam|15.12. Asli film. 00:11 par light Revaa se hat gayi. Andhera hai. Do baar dekha.','Kadam|15.12. The original. At 00:11 the light swings off Revaa. It is dark. I looked twice.']],
    goal:['Kadam ko haath nahi dikhe. Tum dekho.','Kadam saw no hands. You look.'],
    play:{type:'c11_mirror', mode:'find', tall:true},
    hints:[['Beech mein sab dekh chuke hain. Kinaaron tak jao.','Everyone has looked at the middle. Try the edges.'],['Daayein kinaare par almaari khuli hai. Uska palla bada karke dekho.','There’s an open wardrobe on the right edge. Zoom in on its door.'],['Hilti roshni par ungli rakho aur uske saath chalo. Tasveer ruk jaayegi.','Put your finger on the moving light and follow it. The picture will settle.']],
    win:A(['Paas se dekho','Look closer'],'ghadi',{note:'teen',head:['Sheeshe mein mil gaye','They’re in the mirror'],learn:['Almaari ke sheeshe mein teen haath hain. Do safed aasteen mein, light par. Ek khaaki mein, neeche se.','There are three hands in the wardrobe mirror. Two in white sleeves, on the light. One in khaki, from below.']})}),

  S('ghadi',{time:'15:31', place:['Unit 9, band kamra','Unit 9, a locked room'], title:['Kadam ne chashma pehna','Kadam puts on his glasses'], art:{draw:'c11_still'}, mood:'still',
    text:[['Kazi|Chashma kab se?','Kazi|Since when do you wear glasses?'],['Kadam|15.31. Meri beti Sai ka order hai. Tasveer dekhiye.','Kadam|15.31. Orders from my daughter, Sai. Look at the picture.']],
    goal:['Sheeshe mein aur kya dikh raha hai?','What else is in that mirror?'],
    spots:[
      H(17,22,['Deewar ki ghadi','The wall clock'],null,{once:true,set:'c11_ghadi',note:'ghadi',say:['Kazi|Paanch baje? Police waale ki ghadi bhi galat.\nKadam|Meri ghadi kabhi galat nahi hoti.','Kazi|Five o’clock? Even the policeman’s clock is wrong.\nKadam|My clock is never wrong.']}),
      H(68,37,['Upar waala haath','The top hand'],null,{once:true,say:['Kalai par kapde ka patta. Chehra roshni mein gayab hai.','A cloth strap on the wrist. The glare has swallowed his face.']}),
      H(35,19,['Deewar par kaagaz','Paper on the wall'],null,{secret:true,say:['Laal crayon ke teen akshar. Kaunsi bhaasha hai, samajh nahi aata.','Three letters in red crayon. You can’t tell what language it is.']})],
    actions:[A(['DCP ke liye saaf copy maango','Ask for a clean copy for the DCP'],'chai',{if:'c11_ghadi'})]}),

  S('chai',{time:'16:10', place:['Chai ka stall','The tea stall'], title:['Teen bun maska','Three bun maskas'], art:'view11_2', mood:'crowd',
    text:[['Saaf copy raat ko aayegi. DCP bhi. Tab tak kuch nahi ho sakta.','The clean copy comes tonight. So does the DCP. Till then there’s nothing to do.'],['Kazi|Do mere, ek aapka. Khaali pet vakeel galat sawaal poochhta hai.','Kazi|Two for me, one for you. A hungry lawyer asks the wrong questions.'],['Chaiwala|Vakeel log ka rate alag hai.','Chaiwala|Lawyers pay extra.']],
    goal:['Kuch kha lo. Raat lambi hai.','Eat something. It’s going to be a long night.'],
    spots:[
      H(82,72,['Bun','The buns'],null,{once:true,set:'c11_butter',note:'butter',say:['Kazi|Butter paper bag mein?\nMysa|Papa isse sign milaate the.','Kazi|You’re keeping the butter paper?\nMysa|Papa compared signatures with it.']}),
      H(77,18,['TV','The TV'],null,{once:true,say:['Laal patti: “Revaa case: lock-up mein kaun hai? Naam raat das baje.”','Red ticker: “Revaa case: who’s in the cell? The name, tonight at ten.”']}),
      H(14,24,['Sadak','The road'],null,{once:true,say:['Ek ambulance nikli. Aage uska naam ulta likha hai.\nChaiwala|Ulta kyun?\nKazi|Tumhare liye nahi. Aage waali gaadi ke liye.','An ambulance squeezes past. The word on the front is backwards.\nChaiwala|Why backwards?\nKazi|It isn’t for you. It’s for the car in front.']}),
      H(35,10,['Udhaar ka kaagaz','The credit list'],null,{secret:true,say:['“Lock-up, 4 chai. Kadam saheb ke khaate mein.” Kadam ne kisi ko nahi bataya.','“Lock-up, 4 teas. On Kadam saheb’s account.” Kadam hasn’t told anyone.']})],
    actions:[A(['Kone mein akele Tambe ke paas jao','Go over to Tambe, alone in the corner'],'tambe',{if:'c11_butter'})]}),

  S('tambe',{time:'16:25', place:['Chai ka stall','The tea stall'], title:['Ulta rakha glass','A glass turned upside down'], art:{art:'c11_cuff',x:38,y:24}, mood:'quiet',
    text:[['Itni garmi mein bhi Tambe ne poori aasteen band kar rakhi hai.','Even in this heat, Tambe’s sleeves are buttoned to the wrist.'],['Tambe|Main sabko paani poochhta tha, madam. Kal se kisi ko nahi poochha.','Tambe|I always offered people water, madam. Since last night I can’t.'],['Tambe|Statement badalna pade toh kya hota hai?','Tambe|What happens if a man has to change his statement?']],
    goal:['Raat ko isse tumhe hi sawaal poochhne hain. Abhi kya kahogi?','Tonight you’ll be the one questioning him. What do you say now?'],
    actions:[A(['“Sach bologe toh main saath khadi rahungi.”','“Tell the truth and I’ll stand by you.”'],'kaata',{set:'c11_soft',toast:['Tambe ko ye yaad rahega.','Tambe will remember this.']}),A(['“Sach chhupaya toh main nikalwa lungi.”','“Hide the truth and I’ll drag it out of you.”'],'kaata',{set:'c11_hard',toast:['Tambe ko ye yaad rahega.','Tambe will remember this.']})]}),

  S('kaata',{time:'20:45', place:UNIT, title:['Kadam ke dustbin se','Out of Kadam’s bin'], mood:'night', sfx:'paper',
    text:[['Kazi|Kadam ne apni report ka ek panna phaad ke phenka hai. Woh do minute mein upar aa raha hai.','Kazi|Kadam tore up a page of his own report and binned it. He’ll be back upstairs in two minutes.']],
    goal:['Uske aane se pehle panna jodo.','Put the page together before he comes back.'],
    play:{type:'tear', cols:3, rows:2, paper:{style:'form',head:['Report · V. Kadam','Report · V. Kadam'],lines:[['4 March, 22:14. Abhishek ko maine pakda.','4 March, 22:14. I arrested Abhishek.'],['Revaa ko apne ghar laane ka faisla mera tha.','Bringing Revaa to my flat was my decision.'],['Abhishek ne mana kiya tha. Maine nahi suna.','Abhishek told me not to. I didn’t listen.']]}},
    hints:[['Pehle woh tukda dhoondho jispe “Report” likha hai. Woh upar baayein jaata hai.','Find the piece with “Report” on it first. It goes top left.'],['Har line ko baayein se daayein padho. Jahaan line toote, wahaan galat tukda hai.','Read each line from left to right. Where it breaks, a piece is wrong.']],
    timer:{sec:60, say:['Seedhi par Kadam ke joote','Kadam’s boots on the stairs'], goto:'faisla', set:'c11_pakdi', note:'report'},
    win:A(['Palat ke dekho','Turn around'],'faisla',{note:'report',learn:['Abhishek ne Kadam ko pehle hi roka tha. Kadam ne ye panna phaad diya.','Abhishek had tried to stop Kadam. Kadam tore that page up.']})}),

  S('faisla',{time:'20:50', place:UNIT, title:['Kadam ne dekh liya','Kadam has seen it'], art:{art:'vikrant',x:36,y:30,zoom:1.1,tint:'night'}, mood:'tense',
    text:[['Kazi|Ye panna DCP dekhega toh Abhishek ki baat sunega.','Kazi|If the DCP sees this page, he’ll listen to Abhishek.'],['Kazi|Aur Kadam ki kursi jaayegi.','Kazi|And Kadam will lose his post.'],['Kadam|20.50. Sach likha hai. Aap dekh lijiye.','Kadam|20.50. It is true. You decide.']],
    goal:['Phaada hua panna DCP tak pahunchaogi?','Will you let the DCP see that page?'],
    actions:[A(['File mein sabse upar laga do','Put it on top of the file'],'p4',{set:'c11_burn',bond:{kadam:-1},toast:['Kadam ko ye yaad rahega.','Kadam will remember this.']}),A(['Tukde Kadam ke haath mein de do','Put the pieces back in Kadam’s hand'],'p4',{set:'c11_kept',bond:{kadam:1},toast:['Kadam ko ye yaad rahega.','Kadam will remember this.']})],
    variants:[{if:'c11_pakdi',title:['Kadam pehle aa gaya','Kadam got there first'],text:[['Kadam ne aakhri tukda khud rakha aur padha.','Kadam puts the last piece down himself and reads it out.'],['Kadam|20.50. “Abhishek ne mana kiya tha. Maine nahi suna.”','Kadam|20.50. “Abhishek told me not to. I didn’t listen.”'],['Kazi|DCP ye dekhega toh Abhishek ki sunega. Aur aapki kursi jaayegi.','Kazi|If the DCP sees that, he’ll listen to Abhishek. And you’ll lose your post.'],['Kadam|Aap dekh lijiye.','Kadam|You decide.']]}]}),

  // ───────────── 4 · the second hearing
  S('p4',{part:4, at:4, jump:['Raat. 55 minute baaki.','Night. 55 minutes left.'], title:['Doosri hearing','The second hearing'], art:{art:'album',x:64,y:40}, mood:'tense',
    ask:['00:11 par woh haath kiska tha?','Whose hand was that at 00:11?'],
    text:[['Saaf copy aa gayi, patli plastic sheet par. Sheesha ab poora dikhta hai.','The clean copy is in, printed on clear film. You can see the whole mirror now.'],['Das baje TV naam lega. DCP ke haan bole bina Abhishek bahar nahi aayega.','At ten the TV names him. Abhishek walks only if the DCP says yes.'],['Teen din pehle tumne police se jhooth bola tha. DCP woh kaagaz saath laaye hain.','Three days ago you lied to the police. The DCP has brought that paper with him.']],
    actions:[A(['Andar jao','Go in'],'bolo')]}),

  S('bolo',{time:'21:08', place:DESK, title:['Aaj kaun bolega?','Who speaks tonight?'], art:{art:'phoneMysa',x:12,y:80,zoom:1.6}, mood:'tense',
    text:[['Kazi|Ye haath inhone dhoondhe. Sawaal bhi yahi poochhengi.','Kazi|She found this. She should ask the questions.'],['DCP|Ye witness hai. Aur witness bhi jhoothi. Court mein aisa hota hai kya?','DCP|She’s a witness. A lying one. Would a court allow that?']],
    goal:['DCP ko ek line mein manao.','Win the DCP over with one line.'],
    play:{type:'pick', need:1, button:['Yahi bolo','Say it'], cards:[
      {t:['“Main use jaanti hoon, sir.”','“I know him, sir.”'],why:['DCP|Isiliye toh chup baithiye.','DCP|Which is why you should sit down.']},
      {t:['“Ye court nahi hai, sir. Aapki mez hai.”','“This isn’t a court, sir. It’s your desk.”'],ok:true},
      {t:['“Woh jhooth maine khud wapas liya.”','“I took that lie back myself.”'],why:['DCP|Taali bajaun?','DCP|Shall I clap?']},
      {t:['“Kazi se achha main poochhti hoon.”','“I’m better at this than Kazi.”'],why:['Kazi|Sach hai. Phir bhi, aise nahi.','Kazi|True. Still, not like that.']}]},
    hints:[['Dopahar ko DCP ne tumhe kya bolke chup karaya tha?','What did the DCP say this afternoon to keep you quiet?'],['Unhi ki line unhe wapas do.','Give him back his own line.']],
    win:A(['Khadi ho jao','Stand up'],'cross2',{learn:['Yahaan court ke niyam nahi chalte. DCP ne khud kaha tha. Toh witness bhi sawaal poochh sakti hai.','Court rules don’t apply here. The DCP said so himself. So even a witness can ask questions.']}),
    variants:[{if:'c11_burn', title:['DCP ne juda hua panna padha','The DCP reads the taped-up page'], play:null, win:null, hints:null, goal:null,
      text:[['DCP|Kadam. “Maine nahi suna.” Ye kisne phaada?','DCP|Kadam. “I didn’t listen.” Who tore this up?'],['Kadam|21.08. Maine.','Kadam|21.08. I did.'],['DCP|Peeche baitho. Madam, aaj sawaal aap poochhengi.','DCP|Sit at the back. Madam, you ask the questions tonight.']],
      actions:[A(['Khadi ho jao','Stand up'],'cross2')]}]}),

  S('cross2',{time:'21:16', place:DESK, title:['Tambe se sawaal','Questioning Tambe'], mood:'tense',
    text:[['Tambe|Madam, aapne kaha tha saath khadi rahengi.','Tambe|Madam, you said you’d stand by me.'],['Mysa|Khadi hoon. Batao kya dekha.','Mysa|I am. Tell me what you saw.']],
    goal:['Dabaao, suno, aur galat line par saboot rakho.','Press him, listen, and put the proof on the line that’s wrong.'],
    play:cross('soft'),
    hints:[['Kadam ke order ke baare mein usse dabaa ke poochho.','Press him about Kadam’s orders.'],['Sheeshe ka teesra haath kis rang ki aasteen mein tha?','What colour was the sleeve on the third hand in the mirror?']],
    win:A(['DCP ki taraf dekho','Look at the DCP'],'kaun',{learn:['Jo haath Tambe ne dekha, woh uska apna tha. Abhishek ke khilaaf ab koi witness nahi.','The hand Tambe saw was his own. There’s no witness against Abhishek now.']}),
    variants:[{if:'c11_rush',play:cross('soft',true)},
      {if:'c11_hard',play:cross('hard'),text:[['Tambe tumhari taraf nahi dekh raha. Uski aasteen band hai.','Tambe won’t look at you. His sleeves are buttoned.'],['Mysa|Shuru se. Kya dekha?','Mysa|From the start. What did you see?']]},
      {if:['c11_hard','c11_rush'],play:cross('hard',true)}]}),

  S('kaun',{time:'21:34', place:DESK, title:['Baaki do haath','The other two hands'], art:{draw:'c11_still',look:'strap'}, mood:'tense', sfx:'sting', shake:true, slam:['YE KAUN HAI?','WHO IS THIS?'],
    text:[['DCP|Khaaki Tambe ki. Maan liya. Baaki do haath kiske hain?','DCP|The khaki one is Tambe. Whose are the other two?'],
      ['DCP|Kadam ki parchi: Abhishek ka patta daayein kalai par. Iska baayein par hai.','DCP|Kadam’s slip: Abhishek’s strap is on his right wrist. This man’s is on the left.'],
      ['DCP|Toh light kisi aur ke paas thi. Abhishek ke haath khaali the.','DCP|So someone else had the light. And Abhishek’s hands were free.'],
      ['Kadam|21.34. Parchi sahi hai. Maine khud likhi thi.','Kadam|21.34. The slip is right. I wrote it myself.']],
    actions:[A(['Tasveer uthao','Pick up the picture'],'flip',{note:'parchi'})],
    variants:[{if:'c11_fed',text:[['DCP|Khaaki Tambe ki. Maan liya. Baaki do haath kiske hain?','DCP|The khaki one is Tambe. Whose are the other two?'],
      ['Mysa|Patta dekhiye. Uski mummy ne bataya, hamesha daayein kalai par.','Mysa|Look at the strap. His mummy told me. Always the right wrist.'],
      ['DCP|Kadam ki parchi bhi yahi kehti hai. Iska baayein par hai.','DCP|Kadam’s slip says the same. This man’s is on the left.'],
      ['DCP|Toh light kisi aur ke paas thi. Abhishek ke haath khaali the.','DCP|So someone else had the light. And Abhishek’s hands were free.']]}]}),

  S('flip',{time:'21:38', place:DESK, title:['Do minute','Two minutes'], mood:'tense',
    text:[['DCP|Mujhe bolke mat bataiye. Dikhaiye.','DCP|Don’t tell me. Show me.']],
    goal:['Sabit karo ki ye Abhishek hi hai.','Prove that this is Abhishek.'],
    play:{type:'c11_mirror', mode:'flip', tall:true}, hints:flipHints,
    timer:{sec:70, say:['DCP uthne waale hain','The DCP is about to leave'], goto:'flip2', set:'c11_slow'},
    win:A(['DCP ki taraf badhao','Slide it to the DCP'],'das',{head:['Saat baje','Seven o’clock'],learn:flipLearn})}),

  S('flip2',{time:'21:46', place:DESK, title:['DCP darwaaze par hain','The DCP is at the door'], mood:'tense', sfx:'door',
    text:[['Kadam|21.46. Thamba, sir.','Kadam|21.46. Thamba, sir.'],['Kadam ne aaj tak kisi senior ko nahi roka tha.','Kadam has never told a senior officer to stop before.']],
    goal:['Sabit karo ki ye Abhishek hi hai. Ab koi jaldi nahi.','Prove that this is Abhishek. No rush now.'],
    play:{type:'c11_mirror', mode:'flip', tall:true}, hints:flipHints,
    win:A(['Sheet unke saamne rakho','Put the sheet in front of him'],'tvnaam',{head:['Saat baje','Seven o’clock'],learn:flipLearn})}),

  S('das',{time:'21:44', place:DESK, title:['Sola minute','Sixteen minutes'], art:{draw:'c11_still',flip:true,look:'clock'}, mood:'tense',
    text:[['Kadam|21.44. Meri ghadi sahi thi. Par ye ek hi second hai.','Kadam|21.44. My clock was right. But this is only one second.'],['DCP|Maan gaya. Ye ek tasveer do, sign karta hoon.','DCP|All right, I’m convinced. Give me this one picture and I’ll sign.'],['Kazi|Le lijiye. Das bajne mein sola minute hain.','Kazi|Take it. It’s sixteen minutes to ten.']],
    goal:['DCP ko kya dogi?','What do you give the DCP?'],
    timer:{sec:20, say:['Das bajne waale hain','It’s nearly ten'], goto:'tvnaam', set:'c11_slow'},
    actions:[A(['“Ye lijiye, sir. Sign kar dijiye.”','“Here you are, sir. Please sign.”'],'tvnaam',{set:'c11_ek'}),A(['“Ek second kaafi nahi. Poore nau dekhiye.”','“One second isn’t enough. Watch all nine.”'],'nau',{set:'EARLY11'})]}),

  S('tvnaam',{time:'22:00', place:DESK, title:['TV ne naam le liya','The TV says his name'], art:{cctv:{cam:'NEWS',at:'22:00',art:{art:'abhicall',x:62,y:35,zoom:1.5},note:['Revaa case: pakda gaya aadmi','Revaa case: the arrested man']}}, mood:'crowd', sfx:'sting', slam:['ABHISHEK','ABHISHEK'],
    text:[['DCP ko phone aaya: “00:11 theek hai. 00:12 par haath kahaan the?” Unke paas jawaab nahi tha.','The DCP gets a call. “Fine, 00:11. Where are his hands at 00:12?” He doesn’t have an answer.'],['Lock-up se awaaz aayi.','A voice from the lock-up.'],['Abhishek|Photo kaisi aayi hai meri?','Abhishek|How do I look in the photo?'],['Kadam|22.00. Theek.','Kadam|22.00. Fine.']],
    actions:[A(['“Ab poore nau second dekhiye, sir.”','“Now watch all nine seconds, sir.”'],'nau')],
    variants:[{if:'c11_slow',text:[['DCP ka pen khula hi tha ki bahar kisi ka TV bol pada.','The DCP has only just uncapped his pen when somebody’s TV starts up outside.'],['Lock-up se awaaz aayi.','A voice from the lock-up.'],['Abhishek|Photo kaisi aayi hai meri?','Abhishek|How do I look in the photo?'],['Kadam|22.00. Theek.','Kadam|22.00. Fine.']]}]}),

  S('nau',{time:'21:47', place:DESK, title:['Nau second','Nine seconds'], art:{draw:'c11_still',flip:true}, mood:'still',
    text:[['DCP|Uski kalai par ungli rakhiye. Jahaan aapki uthi, samjhunga usne bhi chhoda.','DCP|Put your finger on his wrist. If yours comes off, I’ll say his did too.'],['Tambe ke jug se Revaa ke haath tak. Film chalu.','From Tambe’s jug to Revaa’s hand. The film rolls.']],
    goal:['Nau second tak ungli mat uthao.','Don’t lift your finger for nine seconds.'],
    play:{type:'c11_nine', tall:true, sec:9, label:['Ghere mein ungli rakho','Put your finger in the circle'], slip:['DCP|Uth gayi. Phir se.','DCP|It came off. Again.']},
    hints:[['Uski kalai par ghera hai. Wahaan dabao aur film khatam hone tak ruko.','There’s a circle on his wrist. Press there and wait till the film stops.'],['Ungli hilao mat. Bas rakhe raho.','Don’t move your finger about. Just leave it there.']],
    win:A(['Ungli uthao','Lift your finger'],'chhoota',{learn:['Nau second. Dono haath light par. Bhare glass ko Abhishek ne chhua hi nahi.','Nine seconds. Both hands on the light. Abhishek never touched the full glass.']}),
    variants:[{unless:'EARLY11',time:'22:03'}]}),

  S('chhoota',{time:'21:58', place:UNIT, title:['Bahar','Out'], art:{paper:{style:'form',head:['Chhod diya','Released'],lines:[['Abhishek ka haath dobara glass tak nahi aaya.','Abhishek did not reach for the glass again.'],['Aaj rokne ki koi wajah nahi.','There is no reason to hold him today.']],foot:['V. Kadam','V. Kadam'],stamp:['BAHAR','OUT']}}, mood:'quiet', sfx:'win',
    text:[['Abhishek bahar hai.','Abhishek is out.']],
    actions:[A(['Bahar niklo','Go outside'],'p5')],
    variants:pairs(
      [['EARLY11',{time:'21:58',at:'21.59',a:['21:58 par sign. Das baje TV ke paas koi naam nahi tha.','Signed at 21:58. At ten, the TV has no name to read.'],b:['Mini|sir kal ka kaam bach gaya. subah chaar baje. ab so jaao','Mini|sir we’ve still got tomorrow’s job. 4 am. now go to sleep'],title:['Kisi ne naam nahi liya','Nobody said his name']}],['-EARLY11',{time:'22:10',at:'22.11',a:['22:10 par sign. Naam sab sun chuke the.','Signed at 22:10. Everyone has already heard the name.'],b:['Mini|kal ka kaam gaya sir. advance maine lauta diya. apne paison se','Mini|we lost tomorrow’s job sir. i gave back the advance. out of my own money'],title:['Das minute ki deri','Ten minutes too late']}]],
      [['c11_kept',{dcp:['DCP|Kadam. Galat aadmi, ek poora din. Kal se tumhari inquiry.','DCP|Kadam. The wrong man, for a whole day. Your inquiry starts tomorrow.'],kadam:at => ['Kadam|'+at+'. Ek hi aadmi ka statement baaki tha. Mera. Likh diya.','Kadam|'+at+'. One statement was missing. Mine. Written now.']}],
       ['c11_burn',{dcp:['DCP|Kadam. “Maine nahi suna.” Kal inquiry mein ye line tum khud padhoge.','DCP|Kadam. “I didn’t listen.” Tomorrow you’ll read that line to the inquiry yourself.'],kadam:at => ['Kadam|'+at+'. Ho. Madam ne sahi kiya.','Kadam|'+at+'. Yes. Madam did the right thing.']}]],
      (x,k) => ({time:x.time,title:x.title,text:[x.a,x.b,k.dcp,k.kadam(x.at)]}))}),

  // ───────────── 5 · the seventh name
  S('p5',{part:5, at:5, jump:['Sadak par, raat ko','Out on the road, at night'], title:['Saatvan naam','The seventh name'], art:{art:'wait',x:97,y:58,zoom:1.7}, mood:'night',
    ask:['Saatvan naam kiska hai?','Whose is the seventh name?'],
    text:[['Abhishek bahar hai. Par tum witness ho, toh aaj raat tum dono baat nahi kar sakte.','Abhishek is out. But you’re a witness, so you two can’t talk tonight.'],['Uski mummy jaag rahi hain. Tumhari maa dawai leke so chuki hain.','His mummy is waiting up. Your maa has taken her pills and gone to bed.'],['Aur ~Khata ne kaha tha: naam raat ko khulega.','And ~Khata said the name would open tonight.']],
    actions:[A(['Sadak paar dekho','Look across the road'],'sadak')]}),

  S('sadak',{time:'22:14', place:['Unit 9 ke bahar','Outside Unit 9'], title:['Bina bole','Without a word'], art:{art:'wait',x:72,y:46,zoom:1.45}, mood:'night', threat:null,
    text:[['Abhishek sadak ke us paar hai. Beech mein Kadam.','Abhishek is across the road. Kadam stands in the middle.'],['Kadam|22.14. Baat nahi. Ishaara bhi nahi.','Kadam|22.14. No talking. No signals.'],['Phir usne ghadi dekhi aur peeth ghuma li.','Then he checks his watch and turns his back.'],['Abhishek ne haath munh tak uthaya: khaya?','Abhishek lifts a hand to his mouth: eaten?']],
    goal:['Haath se jawaab do.','Answer with your hands.'],
    spots:[H(62,44,['Kadam ka phone','Kadam’s phone'],null,{secret:true,say:['Sai|BABA MERA PAPER KISNE DEKHA??\nKadam|22.15. Sabne.','Sai|BABA WHO SAW MY DRAWING??\nKadam|22.15. Everyone.']}),H(80,72,['Tambe','Tambe'],null,{if:'c11_soft',once:true,say:['Tambe|Biscuit, madam?\nKal raat ke baad pehli baar usne kisi se kuch poochha.','Tambe|Biscuit, madam?\nIt’s the first thing he’s offered anyone since last night.']}),H(80,72,['Tambe','Tambe'],null,{if:'c11_hard',once:true,say:['Tambe seedhi par baitha hai. Usne tumhe dekha, phir zameen ko.','Tambe is sitting on the steps. He looks at you, then at the ground.']})],
    actions:[
      A(['Sar hilao: nahi','Shake your head: no'],null,{unless:'c11_ishaara',set:'c11_ishaara',say:['Usne bun ke do tukde kiye. Bada waala Mini ke haath tumhe bhijwaya.','He tears a bun in two and sends Mini across with the bigger half.']}),
      A(['Haan ka ishaara karo','Nod: yes'],null,{unless:'c11_ishaara',set:'c11_ishaara',say:['Usne ek ungli uthayi. Ek star. Jhooth pakda gaya.','He holds up one finger. One star. He knows you’re lying.']}),
      A(['Ulta usi se poochho: tumne?','Point back at him: have you?'],null,{unless:'c11_ishaara',set:'c11_ishaara',say:['Usne Kadam ka dabba ulta karke dikhaya. Khaali. Do chammach gire.','He turns Kadam’s lunchbox upside down. Empty. Two spoons fall out.']}),
      A(['Bag se pehla panna nikaal ke dikhao','Take page one out of your bag and hold it up'],null,{if:['c11_rakha','-c11_ishaara'],set:'c11_ishaara',say:['Itni door se woh padh nahi sakta. Phir bhi usne paanch ungliyan uthayi.','He can’t possibly read it from there. He holds up five fingers anyway.']}),
      A(['Taxi rokho','Stop a taxi'],'arzi7',{if:['c11_ishaara','c11_khola']}),
      A(['Taxi rokho. Kazi daudti hui aa rahi hai.','Stop a taxi. Kazi is running after you.'],'chitthi',{if:['c11_ishaara','c11_band']})],
    variants:[{if:'c11_panna',text:[['Abhishek sadak ke us paar hai. Tumhara pehla panna uski jeb mein hai.','Abhishek is across the road. Your page one is in his pocket.'],['Kadam|22.14. Baat nahi. Ishaara bhi nahi. Panna maine padha tha.','Kadam|22.14. No talking. No signals. I read the page.'],['Phir usne peeth ghuma li.','Then he turns his back.'],['Abhishek ne haath munh tak uthaya: khaya?','Abhishek lifts a hand to his mouth: eaten?']]}]}),

  S('arzi7',{time:'22:20', place:TAXI, title:['Arzi 7 khuli','Application 7 opens'], mood:'night', sfx:'buzz',
    text:[['~Khata|Arzi 7 khuli. Darj.','~Khata|Application 7, opened. Recorded.']],
    goal:['Kaali patti ragdo. Saatvan naam padho.','Rub off the black strip. Read the seventh name.'],
    play:{type:'redact', paper:{style:'court',head:['Arzi 7 · sirf jawaab','Application 7 · answer only'],lines:[['Naam: Ira Deshmukh','Name: Ira Deshmukh'],['Tareekh: 6 March','Date: 6 March'],['Daksh apna sach likh ke kisko dene waala tha, ise pata tha.','She knew who Daksh was going to give his confession to.'],['Isne kisi ko nahi bataya.','She told no one.'],['Arzi kisne di: naam band','Filed by: name withheld']]}, hide:[0]},
    hints:[['Ungli ko poori patti par chalao.','Run your finger along the whole strip.'],['Baayein se daayein, do teen baar.','Left to right, two or three times.']],
    win:A(['Naya message dekho','Check the new message'],'khula',{note:'arzi7',learn:['Saatvan naam Ira ka hai aur tareekh kal ki. “Sirf jawaab” ka matlab koi nahi jaanta.','The seventh name is Ira, and the date is tomorrow. Nobody knows what “answer only” means.']})}),

  S('khula',{time:'22:24', place:TAXI, title:['Do roti','Two rotis'], art:{art:'phoneMysa',x:96,y:20,zoom:1.7,tint:'night'}, mood:'night', threat:IRA, goal:['Ira ko bataogi?','Will you tell Ira?'],
    reveal:{key:'SEVEN', right:['ira'], yes:['Tumne subah Ira likha tha.','This morning you wrote: Ira.'], no:['Subah tumne kisi aur ka naam likha tha.','This morning you wrote somebody else’s name.']},
    play:{type:'chat', with:'ira', lines:[
      ['Ira|Ma’am. Main aapke ghar ke neeche hoon.','Ira|Ma’am. I’m downstairs at your place.'],
      ['Ira|Police waali madam saath hain. Unka naam Kulkarni hai.','Ira|There’s a policewoman with me. Her name’s Kulkarni.'],
      ['Ira|Kal aapne bola tha kuch kha lena. Mere paas do roti hain.','Ira|Yesterday you told me to eat something. I’ve got two rotis.']]},
    actions:[A(['“Ira, list mein tumhara naam aaya hai.”','“Ira, your name is on the list.”'],'likhaai',{set:'c11_told'}),A(['“Ruko. Main pahunch rahi hoon.”','“Wait there. I’m nearly home.”'],'likhaai',{set:'c11_chhupa'})]}),

  S('likhaai',{time:'22:28', place:TAXI, title:['Ira ko kisne bheja tha?','Who sent you Ira?'], mood:'night', threat:IRA,
    text:[['Philo|Madam, Ira madam ki file ka pehla panna. Maine nikaal ke hi rakha tha. - P','Philo|Madam, the first page of Ira madam’s file. I had it out already. - P'],['Do saal purana. Sifarish: V. S. Rege. Court Room 6 ke judge.','Two years old. Recommended by V. S. Rege, the judge from Court Room 6.']],
    goal:['Ye S tumne aaj kahin dekha hai. Butter paper par utaaro aur milao.','You saw this S today. Trace it on the butter paper and find its match.'],
    play:{type:'c11_trace', tall:true},
    hints:[['Is S ki poonchh dekho. Aaj aur kiski likhaai mein aisi poonchh thi?','Look at the tail on that S. Whose writing had a tail like that today?'],['Subah chhe baje waala phool. Agar na baithe toh butter paper palto.','The flower from six this morning. If it won’t fit, flip the butter paper.']],
    win:A(['Unhe likho','Write to him'],'judge',{note:'rege',head:['Ek hi haath','The same hand'],learn:['Roz phool bhejne waale Judge Sahab hi V. S. Rege hain. Ira ko tumhare paas unhone bheja tha.','The Judge Sahab who sends you flowers is V. S. Rege. And he’s the one who sent you Ira.']})}),

  S('judge',{time:'22:32', place:TAXI, title:['Judge Sahab likh rahe hain','Judge Sahab is typing'], art:{draw:'c11_phool',dim:true}, mood:'night', threat:IRA,
    play:{type:'chat', with:'judge', head:['Judge Sahab (forward)','Judge Sahab (forward)'], lines:[
      ['Mysa|Rege sahab?','Mysa|Rege sahab?'],
      ['Do neele tick.','Two blue ticks.'],
      ['Dus saal mein pehli baar wahaan “typing” aaya.','For the first time in ten years, it says “typing” there.'],
      ['Judge Sahab|Us ladki ko ek minute akela mat chhodna.','Judge Sahab|Don’t leave that girl alone for a minute.']]},
    actions:[A(['Seedhiyan chadho','Run up the stairs'],'ghar')]}),

  S('ghar',{time:'22:36', place:['Papa ka kamra, Dadar','Papa’s room, Dadar'], title:['Ira aaj bhi yahaan soyegi','Ira is sleeping here again'], mood:'night', threat:IRA,
    text:[['Abhishek ne likha tha: uske saath akeli mat rehna. Judge Sahab ne: use akela mat chhodna.','Abhishek wrote: don’t be alone with her. Judge Sahab wrote: don’t leave her alone.'],['Kulkarni|Main kahaan baithun, madam? Jahaan se sab dikhe.','Kulkarni|Where do I sit, madam? I want to see everything.']],
    goal:['Tube light kharaab hai. Torch se kamra dekho.','The tube light’s gone. Check the room with your torch.'],
    play:{type:'search', dark:true, art:'c11_ghar', finds:[
      {x:52,y:62,r:11,must:true,name:['Kursi','The chair'],say:['Yahaan se bistar bhi dikhta hai aur darwaaza bhi. Kulkarni yahin baithegi.','From here you can see the bed and the door. Kulkarni gets this one.']},
      {x:80,y:36,r:12,must:true,name:['Darwaaza','The doorway'],say:['Ira khadi hai, haath mein do roti. Kab se, pata nahi.\nIra|Kundi sirf andar se lagti hai, ma’am. Maine dekh liya.','Ira is standing there with two rotis. You don’t know how long she’s been there.\nIra|It only bolts from the inside, ma’am. I checked.']},
      {x:12,y:66,r:11,must:true,name:['Papa ka charger','Papa’s charger'],say:['Maa Papa ka phone aaj bhi charge par rakhti hain. Tumne use nikaal ke Revaa ka lagaya.','Maa still keeps Papa’s phone on charge. You unplug it and plug in Revaa’s.']},
      {x:31,y:90,r:8,secret:true,name:['Bistar ke neeche','Under the bed'],say:['Papa ki chappal. Terah saal se kisi ne nahi hataayi.','Papa’s slippers. Nobody has moved them in thirteen years.']}], miss:['Yahaan kuch nahi.','Nothing here.']},
    hints:[['Kursi, darwaaza, aur bistar ka sirhaana.','The chair, the doorway, and the head of the bed.'],['Torch ko daayein le jao, phir baayein kinaare tak.','Take the torch to the right, then all the way over to the left.']],
    win:A(['Kulkarni ko bithao','Give Kulkarni her chair'],'kundi',{learn:['Andar aane ka ek hi raasta hai aur kundi andar se lagti hai. Bahar se koi nahi aa sakta.','There’s only one way in, and it bolts from the inside. Nobody can get in tonight.']})}),

  S('kundi',{time:'22:40', place:NIGHT, title:['Do roti, teen log','Two rotis, three people'], art:{art:'view12_2',x:96,y:30,zoom:1.35,tint:'night'}, mood:'night', threat:IRA,
    text:[['Ira|Ma’am, naam padha maine. “Sirf jawaab” likha hai. Jawaab hai mere paas.','Ira|I read my name, ma’am. It says answer only. I do have an answer.'],['Kulkarni kha chuki hai. Tum dono ne ek ek roti khaayi.','Kulkarni has eaten. You and Ira have one roti each.'],['Ira|Main raat ko paani peene uthti hoon. Dariyega mat.','Ira|I get up for water at night. Don’t be scared.']],
    goal:['Rasoi mein paani ka jug rakha hai. Raat ko kahaan rahega?','There’s a jug of water in the kitchen. Where does it spend the night?'],
    actions:[A(['Jug wahin rehne do. Kundi lagao.','Leave the jug where it is. Bolt the door.'],'aakhri',{set:'c11_jugkhula'}),A(['Jug apne kamre mein le jao. Kundi lagao.','Take the jug to your room. Bolt the door.'],'aakhri',{set:'c11_jugband',toast:['Ira ne jug jaate dekha.','Ira watched the jug go.']})],
    variants:[{if:'c11_chhupa',text:[['Ira|Naam mujhe bhi bheja hai unhone, ma’am. Aap bata deti toh achha lagta.','Ira|They sent me my name too, ma’am. I’d have liked to hear it from you.'],['Kulkarni kha chuki hai. Tum dono ne ek ek roti khaayi.','Kulkarni has eaten. You and Ira have one roti each.'],['Ira|Main raat ko paani peene uthti hoon. Dariyega mat.','Ira|I get up for water at night. Don’t be scared.']]}]}),

  S('aakhri',{time:'22:41', place:NIGHT, title:['Sameer ka kaam baaki hai','One more promise to keep'], art:{draw:'c11_last',dead:true}, mood:'still', sfx:'latch', threat:IRA,
    text:[['Revaa ka phone Papa ke charger par hai.','Revaa’s phone is on Papa’s charger.']],
    goal:['Phone ka button dabaye rakho.','Hold down the power button.'],
    play:{type:'hold', sec:3.4, label:['Button dabaye rakho','Hold the button'], slip:['Screen jali, phir bujh gayi.','The screen lights up, then dies.']},
    hints:[['Screen jalne tak ungli mat hatao.','Keep your finger down till the screen comes on.'],['Chaar second kaafi hain.','Four seconds will do it.']],
    win:A(['Woh ek message kholo','Open that one'],'aaya',{quiet:true,head:['Phone chal gaya','It’s on'],learn:['61 message aaye. 60 mein “RIP” likha hai. Ek mein nahi.','61 messages come in. Sixty of them say RIP. One doesn’t.']}),
    variants:pairs(
      [['c11_yakeen',['Sameer ka message: “Aapne subah hi keh diya tha. Aap sahi thi.”','Sameer has written: “You told me this morning. You were right.”']],['c11_waada',['Sameer ka message: “Aapne raat tak kaha tha. Aapne kar dikhaya.”','Sameer has written: “You said tonight. You kept your word.”']]],
      [['c11_jugkhula',['Ira|Ma’am, aapke liye bhi paani laaoon?','Ira|Ma’am, shall I bring you some water too?']],['c11_jugband',['Ira|Ma’am, jug kahaan gaya? Koi baat nahi. Nal se le leti hoon.','Ira|Ma’am, where’s the jug? Never mind. I’ll use the tap.']]],
      (sameer,ira) => ({text:[sameer,['Revaa ka phone Papa ke charger par laga hai.','Revaa’s phone is on Papa’s charger.'],['Rasoi mein nal khula.','In the kitchen, somebody turns on the tap.'],ira]}))}),

  // the message alone on a black screen; then the black screen, which is a mirror too
  S('aaya',{time:'22:42', title:['Ek message','One message'], art:{draw:'c11_aaya'}, mood:'still', threat:null,
    actions:[A(['Screen bujhne do','Let the screen go dark'],'sheesha')]}),

  S('sheesha',{time:'22:43', title:['Kaali screen','The black screen'], art:{draw:'c11_kaala'}, mood:'still', threat:null,
    text:[['Kaali screen mein tumhare peeche ka darwaaza dikhta hai.','In the black screen you can see the door behind you.'],['Ira|Ma’am, paani. Aapki light jal rahi thi, toh do glass le aayi.','Ira|Water, ma’am. Your light was on, so I brought two.']],
    actions:[A(['Phone ulta rakh do','Put the phone face down'],'end')],
    variants:[{if:'c11_jugband',text:[['Kaali screen mein tumhare peeche ka darwaaza dikhta hai.','In the black screen you can see the door behind you.'],['Ira|Ma’am, paani. Jug aapke kamre mein tha, toh nal se do glass bhar laayi.','Ira|Water, ma’am. The jug was in your room, so I filled two from the tap.']]}]}),

  S('end',{end:true, title:['Bheja gaya: kal, 18:58','Sent: yesterday, 18:58'], art:{art:'view12_1',x:100,y:34,zoom:1.7,tint:'night'}, mood:'tense',
    text:[['Live 19:00 par shuru hui thi. Revaa ne paani uske baad maanga.','The Live began at 19:00. Revaa only asked for water after that.'],['Tumne glass le liya. Piya nahi.','You took the glass. You didn’t drink.']],
    next:['6 March. Ira ke naam ki tareekh. Kundi andar se lagi hai, aur Ira andar hai.','6 March. The date beside Ira’s name. The door is bolted from the inside, and Ira is inside.']})
  ]}
})
