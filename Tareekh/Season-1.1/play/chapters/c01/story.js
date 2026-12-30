// Chapter 1 · Shaadi mein qatl. Every string is a pair: [Hinglish, English].
TAREEKH.chapter(1, ({S,A,H}) => {
  // The one line that has to come back letter for letter (Chapters 2 and 14 quote it).
  const DRAFT = ['Daksh, tum ye nahi karoge. Tumhe andaza hai mera kya hoga','Daksh, you can’t do this. What about me']
  const NEXT = {label:['Kunal','Kunal'], time:'00:00', day:3}
  const LIST = [
    ['1. Daksh Raizada · 22 February','1. Daksh Raizada · 22 February'],
    ['2. Kunal Sethi · 25 February','2. Kunal Sethi · 25 February'],
    ['3. Lata Pawar · 29 February','3. Lata Pawar · 29 February'],
    ['4. Narmada Salunke · 4 March','4. Narmada Salunke · 4 March'],
    ['5. Ratan Bhatia · 9 March','5. Ratan Bhatia · 9 March'],
    ['6. Bachav paksh · 9 March','6. The defence · 9 March']]
  const NAMED = still => ({draw:'c01_named', still, head:['Court Room 6','Court Room 6'], lines:[...LIST,['6. Mysa Sahay · 9 March','6. Mysa Sahay · 9 March']]})

  const seen = went => ({type:'sort', left:['Dekha hai','We saw it'], right:['Andaza hai','We’re guessing'], cards:[
    {t:['Peti mein khaali jagah 4 se 12 ho gayi.','The gap in the crate moved from 4 to 12.'], side:'left', why:['Kadam|Ye toh dono photo mein saaf hai.','Kadam|That’s plain in both photos.']},
    {t:['Daksh ne wahi badli hui bottle pi.','Daksh drank the bottle that was swapped.'], side:'right', why:['Kadam|Kisne dekha?','Kadam|Who saw that?']},
    went ? {t:['Dhakkan maine khola. Seal nahi boli.','I opened the cap. The seal didn’t click.'], side:'left', why:['Kadam|Ye aapne apne haath se kiya hai.','Kadam|You did that with your own hand.']}
         : {t:['Ek haath Daksh ki bottle ki taraf badha.','A hand reached for Daksh’s bottle.'], side:'left', why:['Kadam|Aapne dekha tha. Phone par bola tha.','Kadam|You saw it. You told me on the phone.']},
    {t:['Ye murder hai.','This is murder.'], side:'right', why:['Kadam|Abhi toh woh zinda hai.','Kadam|He’s still alive.']}]})

  // Kadam's page: the night, as he wrote it. It is built from what the player did.
  // The words in [ ] get a ring of red pencil.
  const page = (told,went) => ({draw:'c01_book', head:['Kadam ki diary · 22 February','Kadam’s notebook · 22 February'], lines:[
    ['20:40 · [Sahay]. Phone. Chehra badla.','20:40 · [Sahay]. Phone. Face changed.'],
    told ? ['20:57 · [Boli]: Daksh ka voice note.','20:57 · [She] said: voice note from Daksh.'] : ['20:57 · [Boli]: sab theek.','20:57 · [She] said: I’m fine.'],
    went ? ['21:22 · Daksh ki bottle [Sahay] ne kholi.','21:22 · [Sahay] opened Daksh’s bottle.'] : ['21:22 · [Sahay] door se dekhti rahi.','21:22 · [Sahay] watched from far off.'],
    ['21:41 · Daksh gira mila. Paas: [Sahay].','21:41 · Daksh down. Nearest: [Sahay].'],
    ['22:29 · “[Mera kya hoga.]”','22:29 · “[What about me.]”']]})

  // Mysa's own chat with Daksh: the same phone as at 20:41, and the line is not in it.
  const mychat = last => ({draw:'c01_thread', head:['Daksh Raizada','Daksh Raizada'], sub:['aakhri baar online 21:19','last seen 21:19'], at:'22:28', lines:[
    {voice:'20:39'},
    {gone:['20:41 · yahan kuch nahi hai','20:41 · nothing here']},
    last]})

  const kadamCall = told => ({type:'call', with:'kadam', lines:[
    ['Kadam|22:29. Mujhe ek message aaya hai. Anjaan number se. Teen shabd.','Kadam|22:29. I’ve had a message. Unknown number. Three words.'],
    ['Kadam|“Mera kya hoga.”','Kadam|“What about me.”'],
    told ? ['Kadam|Aapne mujhe voice note ka bataya tha. Apne jawab ka nahi.','Kadam|You told me about his voice note. Not about your answer.']
         : ['Kadam|Maine poocha tha, sab theek? Aapne kaha, haan.','Kadam|I asked you if everything was all right. You said yes.'],
    ['Kadam|Ye shabd aapke hain, Mysa ji?','Kadam|Are these your words, Ms Sahay?']]})

  // One minute before the group reads her out, she wrote to Papa. This is the thought that stays.
  const PAPA = {c1_papa1:['Aaj haar gayi, Papa.','I lost today, Papa.'], c1_papa2:['Maine uski maa se jhooth bola.','I lied to his mother.'], c1_papa3:['Khat nahi hua tha. Main chup rahi.','It didn’t click. I said nothing.'], c1_papa4:['Main door khadi dekhti rahi.','I stood far off and watched.']}
  const afterText = (a,b,p) => [
    ['Kunal|mysa?? ye tune daksh ko likha tha??','Kunal|mysa?? you wrote this to daksh??'],
    a === 'c1_show' ? ['Ratan|Subah tumne mujhe sach dikhaya tha, beta. Ye kya hai?','Ratan|This morning you showed me the truth, beta. What is this?']
      : ['Ratan|Subah bhi tumne phone ulta rakha tha, beta. Maine dekha tha.','Ratan|You turned your phone over this morning too, beta. I saw.'],
    b === 'c1_come' ? ['Abhishek tumhare paas khada hai. Usne bhi padh liya.','Abhishek is standing beside you. He’s read it too.'] : ['Abhishek|Hello? Tum chup kyun ho gayi?','Abhishek|Hello? Why have you gone quiet?'],
    ['Aur Papa waali line? “'+PAPA[p][0]+'” Woh bhi kisi ne padh li?','And your line to Papa? “'+PAPA[p][1]+'” Did somebody read that too?']]

  return {
  title:['Shaadi mein qatl','Murder at a wedding'], date:['Mangalvaar, 22 February','Tuesday, 22 February'],
  cover:{art:'blackout'}, hook:['Gaana baja. Taaliyaan baji. Stage khaali tha.','The song played. Everyone clapped. The stage was empty.'],
  threat:{label:['Daksh ka show','Daksh’s show'], time:'21:40'},
  recap:[
    ['Tum Mysa ho, defence ki vakeel. Tumne teen case jeete jinme sach dab gaya.','You’re Mysa, a defence lawyer. You won three cases by burying the truth.'],
    ['Anjaan number ~Khata ne chhe naam aur chhe tareekhein bheji. Aakhri naam tumhara hai.','An unknown number, ~Khata, has sent six names and six dates. The last name is yours.'],
    ['Pehla naam Daksh ka hai. Tareekh aaj ki hai.','The first name is Daksh. The date is today.']],
  line:[
    ['06:01',['List aayi','The list arrives']],
    ['11:20',['Daksh ko roko','Stop Daksh']],
    ['20:39',['Aakhri ghanta','The last hour']],
    ['21:41',['Khaali stage','Empty stage']],
    ['22:20',['Kadam ka phone','Kadam calls']]],
  sets:['RIG','GATE','went','far','sleep','awake','stay','late','yes','delay','no'],
  keep:['c1_show','c1_hide','c1_told','c1_lied','c1_home','c1_seal','c1_papa1','c1_papa2','c1_papa3','c1_papa4'],

  people:[
    {id:'daksh', names:['Daksh Raizada','Daksh'], name:'Daksh Raizada', face:'face-daksh', say:['film star, tumhara client','film star, your client'], about:['Film star. 2016 ke case mein tumne use bachaya tha. Har show se pehle aadha meetha kisi naye ladke ya ladki ko deta hai.','A film star. You got him off in 2016. Before every show he shares a sweet with whoever is new on the job.']},
    {id:'ira', names:['Ira'], name:'Ira', face:'face-ira', say:['tumhari junior','your junior'], about:['Tumhari junior vakeel. Aaj shaadi mein tumhare saath hai.','Your junior at the law office. She’s at the wedding with you today.']},
    {id:'kunal', names:['Kunal Sethi','Kunal'], name:'Kunal Sethi', say:['singer, list mein doosra','singer, second on the list'], about:['Singer. 2012 ke case mein tumne use bachaya tha. Dar lagta hai toh joke maarta hai. List mein doosra naam: 25 February.','A singer. You got him off in 2012. He jokes when he’s scared. Second on the list: 25 February.']},
    {id:'raizada', names:['Mrs Raizada'], name:'Mrs Raizada', say:['Daksh ki mummy','Daksh’s mother'], about:['Daksh ki mummy. Roz subah paanch baje uthkar uska dabba banati hain.','Daksh’s mother. She’s up at five every morning to make his lunch.']},
    {id:'gawde', names:['Gawde'], name:'Constable Gawde', face:'face-gawde', say:['constable, paani ki peti par','constable, on the water crate'], about:['Kadam ki constable. Aaj Daksh ki paani ki peti par nazar rakh rahi hai.','One of Kadam’s constables. Today she’s watching Daksh’s water crate.']},
    {id:'shinde', names:['Shinde'], name:'Constable Shinde', say:['constable, Daksh ke saath','constable, with Daksh'], about:['Kadam ka constable. Aaj poore din Daksh ke saath hai.','One of Kadam’s constables. He’s with Daksh all day.']},
    {id:'tambe', names:['Tambe'], name:'Constable Tambe', say:['constable, Unit 9','constable, Unit 9'], about:['Kadam ka teesra aadmi. Woh kahan khada hoga, ye tum tay karti ho.','Kadam’s third man. You decide where he stands.']},
    {id:'guest', link:false, names:['Mehmaan','Guest'], name:['Mehmaan uncle','Guest'], say:['pehli row mein the','was in the front row'], about:['Shaadi ka mehmaan. Har jagah phone lekar video banata hai.','A wedding guest. Films everything, everywhere.']}
  ],

  evidence:{
    mic:{title:['Daksh ka mic','Daksh’s mic'], text:['Parde ke peechhe zameen par pada tha. Band. Gaana phir bhi chal raha tha, kyunki gaana recording hai.','It was on the floor behind the curtain. Switched off. The song was still going, because the song is a recording.'], art:{art:'reverse',x:22,y:88,zoom:2.4}},
    gate:{title:['Gate ki peeli batti','The yellow light at the gate'], text:['Parde ki jhiri se seedha gate dikhta hai. Wahan ek peeli batti jal rahi hai.','Through the gap in the curtain you can see straight to the gate. There’s a yellow lamp there.'], art:{art:'blackout',x:50,y:46,zoom:2.8}},
    thread:{title:['Sunehra dhaaga','A gold thread'], text:['Daksh ke mic par dulhan ke dupatte ka ek sunehra dhaaga atka tha. Stage par jaane se pehle woh usse milne gaya tha.','A gold thread from the bride’s dupatta was caught on Daksh’s mic. He had gone to see her before the show.'], art:{art:'c01_wing',x:15,y:80,zoom:3}},
    frame:{title:['Beti ka video · 21:39:55','His daughter’s video · 21:39:55'], text:['Gaane se paanch second pehle ka frame. Peeli batti jal rahi hai. Uske neeche koi nahi hai.','Five seconds before the song. The yellow light is on. There’s nobody under it.'], art:'wing0'},
    list:{title:['Court Room 6 ki list','The Court Room 6 list'], text:['Chhe naam, chhe tareekhein. Sab tumhare purane case ke log. Aakhri line tum ho.','Six names, six dates. Everyone is from your old cases. The last line is you.'], art:{paper:{style:'court', head:['Court Room 6','Court Room 6'], lines:LIST}}},
    keyboard:{title:['Office ka naya keyboard','The new office keyboard'], text:['Office IT ka message, subah 06:00 par. Tumhare phone mein naya keyboard lag gaya hai. Drafts apne aap save honge.','A message from Office IT, at 6 this morning. There’s a new keyboard on your phone. Drafts save by themselves.'], art:{art:'phoneMysa',x:55,y:50,zoom:1.4}},
    file16:{title:['2016 ki file','The 2016 file'], text:['Daksh ka case. Court Room 6, Judge V. S. Rege. Witness number 1 ke naam par kaali patti hai. Tumhe woh naam yaad nahi.','Daksh’s case. Court Room 6, Judge V. S. Rege. There’s a black bar over the name of witness number 1. You don’t remember the name.'], art:'P02f2'},
    clock:{title:['Rohit aur Yash','Rohit and Yash'], text:['Rohit · 29 February 2024, 23:52\nYash · 9 August 2026, 13:10\nDono ka naam group se usi minute hata jis minute woh mare. Police ne dono ko haadsa likha tha.','Rohit · 29 February 2024, 23:52\nYash · 9 August 2026, 13:10\nEach name came off the list the minute the man died. The police had called both of them accidents.'], art:'cuttings'},
    yash:{title:['Yash ka aakhri message','Yash’s last message'], text:['“Kisi ne mujhe ek tareekh bheji hai. 9 August. Papa ko mat batana, hansenge.” Tumne padha tha. Jawab nahi diya.','“Someone’s sent me a date. 9 August. Don’t tell Papa, he’ll laugh.” You read it. You never replied.'], art:{art:'phoneMysa',x:45,y:45,zoom:1.7,tint:'cold'}},
    named:{title:['List mein tumhara naam','Your name on the list'], text:['10:09. ~Khata ne “Bachav paksh” kaat kar tumhara poora naam likh diya. 9 March.','10:09. ~Khata crossed out “The defence” and wrote your full name. 9 March.'], art:NAMED(true)},
    coin:{title:['SOBERUP · 1 saal','SOBERUP · 1 year'], text:['Daksh ke sheeshe mein khonsa hua sikka. Ek saal se usne sharaab chhodi hui thi. Usne tumhe bataya nahi tha.','The coin tucked into Daksh’s mirror. He’d been sober for a year. He never told you.'], art:{art:'vanity',x:97,y:98,zoom:3}},
    contract:{title:['Daksh ka contract','Daksh’s contract'], text:['Do cheezein sirf Daksh chhuega: DR ONLY waali paani ki peti, aur stage ki pehli light, jo woh khud panel se jalata hai.\nGate ki peeli batti hotel ki hai. Din raat jalti hai.','Two things only Daksh touches: the water crate marked DR ONLY, and the first stage light, which he turns on himself at the panel.\nThe yellow gate light belongs to the hotel. It’s on day and night.'], art:{paper:{style:'form', head:['Contract · Daksh Raizada','Contract · Daksh Raizada'], mark:[0,1], lines:[
      ['Paani: 12 bottle, “DR ONLY”. Koi aur nahi chhuega.','Water: 12 bottles, “DR ONLY”. Nobody else touches them.'],
      ['Stage ki pehli light artist khud panel se jalayega.','The artist turns on the first stage light himself, at the panel.'],
      ['Gate ki peeli batti hotel ki. Din raat chaalu.','The yellow gate light is the hotel’s. On day and night.']]}}},
    bill:{title:['Abhishek ka bill','Abhishek’s bill'], text:['15 September aur 31 December. Do raat woh tumhare gate par khada raha. Dono ke aage likha hai: zero.','15 September and 31 December. Two nights he stood outside your gate. Next to both he wrote: zero.'], art:{art:'plate',x:60,y:50,zoom:1.3}},
    blind:{title:['Camera 4 · nau minute','Camera 4 · nine minutes'], text:['17:59 par gende ki ladi camera ke saamne gir gayi. 18:08 tak paani ki peti kisi ne nahi dekhi.','At 17:59 a string of marigolds dropped in front of the camera. Until 18:08 nobody could see the water crate.'], art:'V0104f2'},
    screw:{title:['Badla hua pench','The changed screw'], text:['Light panel ka ek pench 16:05 ke baad badla gaya. Datta ne kaha, dabba kisi ne nahi khola.','One screw on the light panel was changed after 16:05. Datta said nobody had opened the box.'], art:{art:'stage2',x:34,y:94,zoom:2.8}},
    postA:{title:['Tambe · light panel par','Tambe · at the light panel'], text:['Tambe light panel par hai. Kisi ko chhoone nahi dega. Gate 2 par koi police nahi hai.','Tambe is at the light panel. Nobody touches it. There’s no police at Gate 2.'], art:{film:'B327'}},
    postB:{title:['Tambe · Gate 2 par','Tambe · at Gate 2'], text:['Tambe Gate 2 par hai. Har pass ka waqt likh raha hai. Light panel ke paas koi police nahi hai.','Tambe is at Gate 2, writing down the time on every pass. There’s no police at the light panel.'], art:{film:'B328'}},
    vn:{title:['Daksh ka voice note · 20:39','Daksh’s voice note · 20:39'], text:['1 March ko Daksh Nandini Bhave ko 2016 ka poora sach likhkar dene waala tha. Usne poocha tha, tum saath chalogi?','On 1 March Daksh was going to give Nandini Bhave the whole truth about 2016, in writing. He asked if you’d come with him.'], art:{art:'twinphones',x:100,y:58,zoom:2.4}},
    lawnA:{title:['Mera bayaan · 21:22','My statement · 21:22'], text:['Bottle ka dhakkan maine khola. Seal ki awaaz nahi aayi. Main kuch bolti, tab tak woh aadhi pee chuka tha.','I opened the cap. I didn’t hear the seal break. Before I could say so, he’d drunk half.'], art:{art:'cap',x:50,y:30,zoom:1.4}},
    lawnB:{title:['Mera bayaan · 21:22','My statement · 21:22'], text:['Main door thi, Kadam se phone par. Ek haath bottle ki taraf badha. Chehra nahi dikha. Bheed hati toh bottle aadhi khaali thi.','I was far off, on the phone to Kadam. A hand reached for the bottle. I never saw a face. When the crowd cleared, it was half empty.'], art:'c01_far2'},
    L2:{title:['Aadhi bottle · L-2','The half bottle · L-2'], text:['Daksh ne isi se paani piya tha. Shinde ne Tambe ke saamne seal ki. Number L-2.','Daksh drank from this one. Shinde sealed it in front of Tambe. Number L-2.'], art:'evidence'},
    crate:{title:['Paani ki peti','The water crate'], text:['20:54 aur 20:56. Dono photo mein gyarah bottle. Par khaali khaana 4 se 12 ho gaya.','20:54 and 20:56. Eleven bottles in both photos. But the empty slot moved from 4 to 12.'], art:'crate2'},
    cam4:{title:['Safed apron','The white apron'], text:['20:53 se 20:57 tak Camera 4 ke aage koi safed apron khada tha. Peti nahi dikhi. Chehra bhi nahi.','From 20:53 to 20:57 someone in a white apron stood in front of Camera 4. You can’t see the crate, or a face.'], art:{film:'V0105'}},
    pass:{title:['Chautha pass','The fourth pass'], text:['Tent ke chaar pass diye the. Teen wapas aaye. Chauthe lifafe par kisi ka naam nahi.','Four passes were given out for the tent. Three came back. There’s no name on the fourth envelope.'], art:'envelopes'},
    peda:{title:['Aadha peda · 20:56','Half a sweet · 20:56'], text:['Har show se pehle Daksh aadha meetha kisi naye ko deta tha. Aaj Ira ki baari thi.','Before every show Daksh gave half a sweet to whoever was new. That night it was Ira’s turn.'], art:'c01_peda'},
    bag:{title:['Kapde ka jhola','The cloth bag'], text:['Rasam ki photo mein, peti se laga hua. Kisi ne nahi poocha kiska hai.','In the photo, right up against the crate. Nobody has asked whose it is.'], art:{art:'ritual1',x:97,y:42,zoom:3}},
    cooper:{title:['Hospital · 22:12','Hospital · 22:12'], text:['Daksh ki maut 22:12 par hui. Wajah abhi nahi pata. Kadam ne tumhe 22:20 par bataya.','Daksh died at 22:12. The cause isn’t known yet. Kadam told you at 22:20.'], art:'cooper'},
    nine:{title:['Nau minute','Nine minutes'], text:['Rohit aur Yash ke naam usi minute hate the. Daksh ka nau minute baad, Kadam ke tumhe batane ke ek minute baad. ~Khata ne kaha: khabar bachav paksh ne di.','Rohit and Yash came off the same minute. Daksh came off nine minutes late, one minute after Kadam told you. ~Khata says the defence gave the news.'], art:{art:'screen',x:38,y:92,zoom:2}},
    draft:{title:['Jo message bheja nahi','The message you never sent'], text:['20:41 par type kiya. Bheja nahi. Mita diya. 22:28 par ~Khata ne wahi line group mein daal di.','You typed it at 20:41. You didn’t send it. You deleted it. At 22:28 ~Khata put that same line in the group.'], art:mychat({sys:['22:28 · aur group mein, poora','22:28 · and in the group, all of it']})},
    papa:{title:['Papa ki chat','Papa’s chat'], text:['Kal unhe gaye terah saal honge. Tum har raat unhe ek line likhti ho. Kisi ne kabhi nahi padhi. Shayad.','It’ll be thirteen years tomorrow. You write him a line every night. Nobody has ever read them. You think.'], art:'chair'}
  },

  questions:[
    {q:['Jo message tumne bheja hi nahi, woh ~Khata tak kaise pahuncha?','How did ~Khata get a message you never sent?'], from:'after'},
    {q:['Woh teen shabd Kadam ko kisne bheje?','Who sent those three words to Kadam?'], from:'call22'},
    {q:['Paani ki peti mein kiska haath gaya?','Whose hand was in the water crate?'], from:'crate'},
    {q:['Chautha pass kiske paas hai?','Who has the fourth pass?'], from:'tent'},
    {q:['Datta ne light panel ke baare mein jhooth kyun bola?','Why did Datta lie about the light panel?'], from:'post'},
    {q:['~Khata kaun hai?','Who is ~Khata?'], from:'list'},
    {q:['Kya Daksh sach mein stage par aaya tha?','Did Daksh really come on stage?'], from:'video', to:'seal', a:['Nahi. Do sau log khaali stage ke liye taali baja rahe the.','No. Two hundred people were clapping for an empty stage.']},
    {q:['Kya ye list sach mein maarti hai?','Does this list really kill?'], from:'list', to:'yash', a:['Haan. Rohit aur Yash ka naam usi minute hata jis minute woh mare.','Yes. Rohit and Yash came off it the very minute they died.']},
    {q:['Khooni Daksh tak kis raaste se pahunchega?','How would a killer get to Daksh?'], from:'star', to:'cam', a:['Do raaste: uska paani, aur light panel.','Two ways: his water, and the light panel.']},
    {q:['Peti kis waqt chhedi gayi?','When did someone touch the crate?'], from:'p5', to:'tent', a:['20:54 aur 20:56 ke beech.','Between 20:54 and 20:56.']}
  ],

  scenes:[
    // ------------------------------------------------ 1 · Khaali stage
    S('p1',{part:1, at:3, time:'21:41', place:['Juhu · Shaadi','Juhu · The wedding'], art:{draw:'c01_empty'}, mood:'crowd',
      title:['Khaali stage','The empty stage'], jump:['Aaj raat','Tonight'], ask:['Daksh kahan hai?','Where is Daksh?'],
      text:[
        ['Tum Mysa ho, vakeel. Film star Daksh tumhara client hai.','You’re Mysa, a lawyer. Film star Daksh is your client.'],
        ['Subah ek anjaan number ne likha: Daksh aaj marega. Tum use bachane aayi ho.','This morning an unknown number wrote: Daksh dies today. You came here to stop it.'],
        ['Abhi use is shaadi mein naachna tha. Gaana baj raha hai. Stage khaali hai.','He should be dancing at this wedding right now. The song is playing. The stage is empty.']],
      actions:[A(['Stage ki taraf bhaago','Run to the stage'],'open')]}),

    S('open',{time:'21:41', place:['Stage ke paas','By the stage'], art:'blackout', mood:'crowd', title:['Gaana chal raha hai. Hero gayab hai.','The song’s on. The hero’s missing.'],
      text:[
        ['Dulhan haath badhaaye khadi hai. Saamne koi nahi.','The bride is holding out her hand. There’s nobody there to take it.'],
        ['Datta|Madam, gaana chal gaya, par Daksh sir nikle hi nahi!','Datta|Madam, the song’s started and Daksh sir never came out!'],
        ['Ira|Ma’am! Idhar. Laal parde ke peechhe.','Ira|Ma’am! Here. Behind the red curtain.']],
      goal:['Parda ungli se pakdo aur kheencho.','Grab the curtain with your finger and pull.'],
      hints:[['Parde ko ek taraf kheencho.','Drag the curtain to one side.'],['Parde ko bas chhu lo, woh khul jaayega.','Just tap the curtain. It’ll open.']],
      play:{type:'c01_curtain', tall:true, back:'clearwing', tag:['Kheencho','Pull']},
      win:A(['Uske paas jao','Go to him'],'wing',{quiet:true, head:['Parde ke peechhe','Behind the curtain'], learn:['Daksh stage tak pahuncha hi nahi. Woh parde ke peechhe zameen par pada hai.','Daksh never made it to the stage. He’s on the floor behind the curtain.']})}),

    S('wing',{time:'21:42', place:['Parde ke peechhe','Behind the curtain'], mood:'tense', title:['Torch jalao','Switch on your torch'],
      text:[
        ['Shinde|Sab peechhe! Ambulance aa rahi hai.','Shinde|Everybody back! The ambulance is coming.'],
        ['Ira|Ma’am, hotel waale floor saaf karne aa rahe hain.','Ira|Ma’am, the hotel staff are on their way to clean the floor.']],
      goal:['Safai se pehle torch ghumao. Teen cheezein dhoondo.','Sweep your torch before they mop. Find three things.'],
      hints:[['Zameen dekho. Baayin taraf kuch gira hua hai.','Look at the floor. Something has fallen on the left.'],['Uske haath ke paas dekho. Aur parde ki jhiri ke baahar.','Look near his hand. And out through the gap in the curtain.']],
      play:{type:'search', art:{art:'c01_wing',fx:'dust'}, dark:true, miss:['Yahan kuch nahi.','Nothing here.'], finds:[
        {x:33,y:84,r:8, name:['Mic','Mic'], must:true, note:'mic', say:['Daksh ka mic. Band pada hai. Gaana phir bhi chal raha hai.','Daksh’s mic. It’s switched off. The song’s still playing.']},
        {x:47,y:11,r:8, name:['Peeli batti','Yellow light'], must:true, note:'gate', say:['Parde ki jhiri se seedha gate dikhta hai. Wahan peeli batti jal rahi hai.','Through the gap you can see all the way to the gate. A yellow light is on.']},
        {x:45,y:58,r:8, name:['Nabz','Pulse'], must:true, say:['Shinde|Nabz hai, madam. Bahut halki.','Shinde|There’s a pulse, madam. Very faint.']},
        {x:15.5,y:79,r:6, name:['Sunehra dhaaga','Gold thread'], secret:true, note:'thread', say:['Mic par ek sunehra dhaaga atka hai. Dulhan ke dupatte ka.','There’s a gold thread caught on the mic. It’s from the bride’s dupatta.']}]},
      win:A(['Pehli row tak jao','Go to the front row'],'video',{learn:['Daksh zinda hai. Uska mic band hai, phir bhi gaana baj raha hai. Yaani jo sabne suna, woh recording thi.','Daksh is alive. His mic is off and the song’s still playing. So what everyone heard was a recording.']})}),

    S('video',{time:'21:43', place:['Pehli row','The front row'], mood:'crowd', title:['“Maine khud dekha tha!”','“I saw him with my own eyes!”'],
      text:[
        ['Kadam|21:43. Sab bol rahe hain, stage par aaya, chakkar aaya, gir gaya. File band?','Kadam|21:43. They all say he came on, felt dizzy and fell. Case closed?'],
        ['Mehmaan|Bilkul! Gaana baja, tabhi peeli light jali, aur woh saamne! Meri beti ka video dekho!','Guest|Of course! The song started, the yellow light came on, and there he was! My daughter filmed it!']],
      goal:['Video wahan roko jahan uncle ki kahani jhooth nikle.','Stop the video at the moment that proves him wrong.'],
      hints:[['Upar ghadi hai. Gaana 21:40:00 par baja tha.','There’s a clock at the top. The song started at 21:40:00.'],['Gaane se pehle ka frame dhoondo, jisme parda dikh raha ho.','Find a frame from before the song where you can see the curtain.']],
      play:{type:'scrub', ok:[1,2], button:['Yahan roko','Stop here'],
        frames:[
          {at:'21:39:40', art:{art:'dance',x:18,y:45,zoom:1.9}, t:['Dulhan ki behnein naach rahi hain.','The bride’s sisters are dancing.']},
          {at:'21:39:55', art:'wing0', t:['Log taali bajane lage.','People start clapping.']},
          {at:'21:39:58', art:'wing3', t:['Phool ki do pattiyan.','A petal or two.']},
          {at:'21:40:01', art:'wing6', t:['Gaana shuru. Phool hi phool.','The song’s on. Petals everywhere.']},
          {at:'21:40:20', art:{art:'dance',x:80,y:45,zoom:1.7}, t:['Dulhan haath badhaati hai.','The bride holds out her hand.']}],
        why:{
          0:['Ira|Isme toh stage hi nahi dikh raha, ma’am.','Ira|You can’t see the stage in that one, ma’am.'],
          3:['Mehmaan|Dekha? Gaana bhi hai, light bhi hai!','Guest|See? There’s the song, and there’s the light!'],
          4:['Mehmaan|Haan, yahi! Daksh bas zara side mein hoga.','Guest|Yes, that one! Daksh must be just out of the picture.']}},
      win:A(['Uncle se poochho','Question him'],'uncle',{note:'frame', learn:['Gaana abhi baja nahi. Peeli light pehle se jal rahi hai. Aur uske neeche koi nahi.','The song hasn’t started. The yellow light is already on. There’s nobody under it.']})}),

    S('uncle',{time:'21:44', place:['Pehli row','The front row'], mood:'crowd', title:['“Do sau log jhooth bolenge?”','“Are two hundred people lying?”'],
      text:[
        ['Kadam|21:44. Do minute, Mysa ji. Phir file band.','Kadam|21:44. Two minutes, Ms Sahay. Then I close it.'],
        ['Mysa|Uncle, ek baar phir batayiye. Kya dekha tha?','Mysa|Tell me once more, sir. What did you see?']],
      goal:['Uski ek baat galat hai. Line chhukar poochho, phir saboot dikhao.','One of his lines is wrong. Tap a line to press him, then show your proof.'],
      hints:[['Gaana, taali, seat: ye sab sach hai. Light waali baat dobara suno.','The song, the clapping, the seat: all true. Listen to the part about the light again.'],['Light gaane se pehle hi jal rahi thi. Ye kis cheez mein dikhta hai?','The light was on before the song. What shows you that?']],
      play:{type:'confront', who:'guest', art:{art:'bottle',x:0,y:18,zoom:2.5}, stamp:['STAGE KHAALI!','EMPTY STAGE!'], lie:2, proof:'frame', cards:['mic','gate','frame'],
        lines:[
          {t:['Main nau baje se pehli row mein tha. Paani peene bhi nahi utha.','I’ve been in the front row since nine. Didn’t even get up for water.'], press:['Mehmaan|Biwi se jhagda karke ye seat li hai, madam. Hilne waala nahi tha!','Guest|I fought my own wife for that seat, madam. I wasn’t going anywhere!']},
          {t:['21:40 par uska gaana baja. Awaaz ekdum saaf thi.','At 21:40 his song came on. Clear as a bell.'], press:['Mehmaan|Theek hai, gaata Kunal Sethi hai. Par hero toh Daksh hi hai na!','Guest|Fine, Kunal Sethi does the singing. But Daksh is the hero!']},
          {t:['Gaane ke saath hi peeli light jali. Usi light mein maine use dekha.','The yellow light came on with the song. That’s the light I saw him in.'], press:['Mehmaan|Pehle ghup andhera tha. Phir gaana, phir light, phir Daksh. Isi order mein!','Guest|It was pitch dark before. Then the song, then the light, then Daksh. In that order!']},
          {t:['Do sau log taali baja rahe the. Do sau log jhooth bolenge?','Two hundred people were clapping. Are two hundred people lying?'], press:['Mehmaan|Mere toh haath abhi tak laal hain. Dekhiye!','Guest|My hands are still red. Look!']}],
        wrong:{
          mic:['Mehmaan|Mic neeche pada tha? Toh doosra hoga. Bade star ke paas do hote hain!','Guest|It was on the floor? Then he had another one. Big stars always have two!'],
          gate:['Mehmaan|Haan haan, wahi batti! Gaane ke saath jali. Yahi toh bol raha hoon!','Guest|Yes, yes, that light! It came on with the song. That’s what I’m telling you!']},
        miss:['Mehmaan|Madam, meri aankhein chhe by chhe hain!','Guest|Madam, I have perfect eyesight!'],
        win:[
          ['Mysa|21:39:55. Gaana abhi baja nahi. Batti jal rahi hai. Uske neeche kaun hai?','Mysa|21:39:55. The song hasn’t started. The light’s already on. Who’s standing under it?'],
          ['Mehmaan|Woh… woh toh gate ki batti hai.','Guest|That… that’s just the light at the gate.'],
          ['Mehmaan|Toh hum do sau log… kiske liye taali baja rahe the?','Guest|Then the two hundred of us… who were we clapping for?']]},
      win:A(['Kadam ke paas jao','Go to Kadam'],'seal',{learn:['Daksh stage par aaya hi nahi. Jo hua, parde ke peechhe hua.','Daksh never came on stage. Whatever happened to him happened behind the curtain.']})}),

    S('seal',{time:'21:45', place:['Ambulance ke paas','By the ambulance'], art:{art:'vikrant',x:55,y:35,zoom:1.25,tint:'night'}, mood:'tense', title:['Parde ke paas kaun tha?','Who was by the curtain?'],
      text:[
        ['Kadam|Theek. Parde ke peechhe hua. Wahan sabse paas kaun khada tha?','Kadam|All right. Behind the curtain. Who was standing closest to it?'],
        ['Mysa|Main.','Mysa|I was.'],
        ['Kadam|Aur subah mujhe ye list kisne bheji? “Daksh Raizada, 22 February.”','Kadam|And who sent me that list this morning? “Daksh Raizada, 22 February.”'],
        ['Mysa|Woh bhi maine.','Mysa|That was me too.']],
      play:{type:'bet', key:'c1_who', who:['datta','shinde','ira','khata'], ask:['Agar ye kisi ne kiya hai, toh kisne? Ek naam band lifafe mein daalo.','If somebody did this, who? Put one name in a sealed envelope.'], seal:['Lifafa band. Ab subah se dekho. Us par nazar rakhna.','Sealed. Now go back to the morning, and watch that one.']},
      win:A(['Subah se dekho','Go back to the morning'],'p2',{note:'list'})}),

    // ------------------------------------------------ 2 · Chhe naam
    S('p2',{part:2, at:0, time:'06:01', place:['Dadar · Tumhara ghar','Dadar · Your home'], art:{art:'c01_album',x:75,y:20}, mood:'train',
      title:['Chhe naam','Six names'], jump:['15 ghante pehle','15 hours earlier'], ask:['Ye list kisne bheji? Aur kya ye sach mein maarti hai?','Who sent this list? And does it really kill?'],
      text:[
        ['Daksh parde ke peechhe mila. Sabse paas tum thi.','Daksh was found behind the curtain. You were the closest to him.'],
        ['Aur uski maut ki tareekh police ko subah hi tumne bheji thi.','And this morning it was you who sent the police the date of his death.'],
        ['Kisi ne woh tareekh tumhe 06:01 par bheji thi.','Somebody had sent it to you, at 06:01.']],
      actions:[A(['Subah mein jao','Go to the morning'],'dawn')]}),

    S('dawn',{time:'06:01', place:['Dadar · Tumhara ghar','Dadar · Your home'], art:'dadar', mood:'train', sfx:'train', title:['Chhe baje ki local','The six o’clock local'],
      text:[['Khidki par dhund hai. Takiye ke neeche phone baja.','The window’s all fogged up. Your phone buzzes under the pillow.']],
      goal:['Khidki ki dhund ungli se ponchho. Phir message kholo.','Wipe the fog off the window with your finger. Then open the message.'],
      hints:[['Kaanch par ungli ragdo.','Rub the glass with your finger.'],['Ragadte raho, message upar aa jaayega.','Keep rubbing. The message will slide in at the top.']],
      play:{type:'c01_window', tall:true, film:'local', still:'line', open:['Message kholo','Open the message'], alerts:[
        ['Office IT|Naya keyboard lag gaya hai. Drafts apne aap save honge.','Office IT|Your new keyboard is on. Drafts will save by themselves.'],
        ['Judge Sahab|Suprabhat. Har subah ek nayi tareekh laati hai. 🌼','Judge Sahab|Good morning. Every morning brings a new date. 🌼'],
        ['Court Room 6|~Khata ne tumhe add kiya.','Court Room 6|~Khata added you.']]},
      win:A(['Group kholo','Open the group'],'list',{note:'keyboard', learn:['Kisi ne tumhe ek group mein daala hai. Naam: Court Room 6. Usi kamre mein tumne apne teen sabse bade case jeete the.','Someone has added you to a group called Court Room 6. That’s the room where you won your three biggest cases.']})}),

    S('list',{time:'06:01', place:['Court Room 6','Court Room 6'], art:{art:'dadar',x:62,y:88,zoom:1.9}, mood:'still', title:['Chhe naam, chhe tareekhein','Six names, six dates'],
      goal:['Sab tumhara jawab dekh rahe hain.','Everyone is waiting to see what you do.'],
      play:{type:'chat', with:'khata', head:['Court Room 6','Court Room 6'], lines:[
        ['~Khata|Daksh Raizada. 22 February.','~Khata|Daksh Raizada. 22 February.'],
        ['~Khata|Kunal Sethi. 25 February.','~Khata|Kunal Sethi. 25 February.'],
        ['~Khata|Lata Pawar. 29 February.','~Khata|Lata Pawar. 29 February.'],
        ['~Khata|Narmada Salunke. 4 March.','~Khata|Narmada Salunke. 4 March.'],
        ['~Khata|Ratan Bhatia. 9 March.','~Khata|Ratan Bhatia. 9 March.'],
        ['~Khata|Bachav paksh. 9 March.','~Khata|The defence. 9 March.'],
        ['Kunal|arre isme main bhi hoon 😂 congrats daksh bhai, tu first hai','Kunal|hey i’m on this too 😂 congrats daksh bro, you’re first'],
        ['Daksh|22 February? Woh toh aaj hai.','Daksh|22 February? That’s today.'],
        ['Daksh|Aur “bachav paksh” matlab meri vakeel. Mysa ji, woh toh aap hain.','Daksh|And “the defence” means my lawyer. Mysa ji, that’s you.']]},
      actions:[
        A(['Galat number hai.','You’ve got the wrong number.'],null,{set:['c1_said','c1_wrong'], unless:'c1_said', say:['~Khata|Number sahi hai, Ms Sahay. Kursi bhi.','~Khata|It is the right number, Ms Sahay. And the right chair.']}),
        A(['Group chhod do','Leave the group'],null,{set:['c1_said','c1_left'], unless:'c1_said', say:['06:02 · Tumne group chhod diya.\n06:02 · ~Khata ne tumhe wapas add kiya.\n~Khata|Yahan se koi uthkar nahi jaata. Darj.','06:02 · You left the group.\n06:02 · ~Khata added you back.\n~Khata|Nobody gets up and leaves. Recorded.']}),
        A(['Chup raho, screenshot lo','Say nothing. Take a screenshot.'],null,{set:['c1_said','c1_quiet'], unless:'c1_said', say:['~Khata|Bachav paksh chup hai. Darj.','~Khata|The defence is silent. Recorded.']}),
        A(['List police ko bhejo','Send the list to the police'],'clocks',{if:'c1_said'})]}),

    S('clocks',{time:'08:17', place:['Fort · Tumhara office','Fort · Your office'], mood:'still', title:['Police ko lagta hai, mazaak hai','The police think it’s a joke'],
      text:[
        ['Kadam|08:17. Fake court scam. Is saal 41 complaint. Paise mat dijiye.','Kadam|08:17. Fake court scam. 41 complaints this year. Don’t pay.'],
        ['Ira|Ma’am, is group mein ek aur naam tha. Yash. Use 9 August ko, 13:10 par hataya gaya.','Ira|Ma’am, there was another name in this group. Yash. He was removed on 9 August, at 13:10.'],
        ['Ira|Ye agle din ka akhbaar hai.','Ira|This is the next day’s paper.']],
      goal:['Akhbaar ki woh line chhuo jo Kadam ko chup kara de.','Tap the line in the paper that will shut Kadam up.'],
      hints:[['Group se naam kis waqt hata, wahi waqt akhbaar mein dhoondo.','What time did his name come off the group? Find that time in the paper.'],['13:10 matlab dopahar ke 1:10.','13:10 is 1:10 in the afternoon.']],
      spots:[H(46,17,['Laal dori waali file','The file with the red ribbon'],null,{once:true, secret:true, note:'file16', say:['2016 ki file. Court Room 6, Judge V. S. Rege. Witness number 1 ke naam par kaali patti hai. Tumhe woh naam yaad nahi.','The 2016 file. Court Room 6, Judge V. S. Rege. There’s a black bar over the name of witness number 1. You don’t remember the name.']})],
      play:{type:'line', ok:[2], paper:{style:'news', head:['10 August 2026','10 August 2026'], lines:[
          ['Producer Ratan Bhatia ke bete ki maut','Producer Ratan Bhatia’s son dead'],
          ['Yash Bhatia ki site par haadsa','Accident at Yash Bhatia’s site'],
          ['Doctor: maut dopahar 1:10 par hui','Doctor: he died at 1:10 pm'],
          ['Police: “Shak ki koi baat nahi.”','Police: “Nothing suspicious.”'],
          ['2016 mein Daksh ke saath chhoota tha','Walked free in 2016, with Daksh'],
          ['Kal ka mausam: baarish','Tomorrow: rain']]},
        miss:['Kadam|Isse kuch saabit nahi hota.','Kadam|That proves nothing.'],
        why:{
          0:['Kadam|Headline maine bhi padhi thi.','Kadam|I read the headline too.'],
          1:['Kadam|Haadse roz hote hain.','Kadam|Accidents happen every day.'],
          3:['Kadam|Ye toh meri hi line hai.','Kadam|That’s my own line.'],
          4:['Kadam|Purana case hai. Mujhe waqt chahiye.','Kadam|That’s an old case. Give me a time.'],
          5:['Kadam|Mausam batane ke liye phone kiya hai?','Kadam|You rang to tell me the weather?']}},
      win:A(['Apne phone mein Yash ko dhoondo','Look for Yash in your phone'],'yash',{note:'clock', head:['Wahi minute','The same minute'], learn:['Naam 13:10 par hata. Yash 1:10 par mara. Isse pehle Rohit ke saath bhi yahi hua tha.\nKadam|Ye hamari galti thi. Main Juhu aa raha hoon.','The name came off at 13:10. Yash died at 1:10 pm. Before him, the same thing happened to Rohit.\nKadam|We missed this. I’m coming to Juhu.']})}),

    S('yash',{time:'10:08', place:['Fort · Tumhara office','Fort · Your office'], mood:'still', title:['Yash ne tumse madad maangi thi','Yash had asked you for help'],
      art:{draw:'c01_thread', head:['Yash','Yash'], sub:['7 August 2026','7 August 2026'], at:'10:08', lines:[
        {in:['Mysa didi, kisi ne mujhe ek tareekh bheji hai. “9 August.” Papa ko mat batana, hansenge.','Mysa didi, someone’s sent me a date. “9 August.” Don’t tell Papa, he’ll laugh.'], at:'11:02'},
        {sys:['Tumne padha: 11:02. Jawab: nahi diya.','You read it: 11:02. Reply: none.']}]},
      text:[
        ['Do din baad Yash mar gaya. Aaj uske papa tumhare saamne baithe hain.','Two days later Yash was dead. Now his father is sitting across from you.'],
        ['Ratan|Beta, usne tumse kuch kaha tha kya?','Ratan|Beta, did he say anything to you?']],
      goal:['Message tumhare haath mein khula hai. Kya karogi?','The message is open in your hand. What do you do?'],
      actions:[
        A(['“Uncle, aap khud padh lijiye.”','“You should read this yourself.”'],'name',{set:'c1_show', note:'yash'}),
        A(['Phone ulta rakh do. “Nahi, uncle.”','Turn the phone face down. “No. Nothing.”'],'name',{set:'c1_hide', note:'yash', toast:['Unhone tumhara haath dekh liya.','He saw your hand move.']})]}),

    S('name',{time:'10:09', place:['Court Room 6','Court Room 6'], art:NAMED(false), mood:'tense', title:['Ab poora naam likha hai','Now it has your full name'],
      text:[
        ['Ratan|Mujhe bataya tha usne. Khaane par. Main hansa tha.','Ratan|He did tell me. Over dinner. I laughed.'],
        ['Tabhi list badal gayi. “Bachav paksh” kat gaya.','Right then, the list changes. “The defence” gets crossed out.']],
      variants:[{if:'c1_hide', text:[
        ['Ratan|Dar lagta tha toh pehle tumhe phone karta tha. Mujhe baad mein. Khair.','Ratan|When he was scared he called you first. Me later. Never mind.'],
        ['Tabhi list badal gayi. “Bachav paksh” kat gaya.','Right then, the list changes. “The defence” gets crossed out.']]}],
      actions:[A(['Daksh ko phone lagao','Call Daksh'],'goli',{note:'named'})]}),

    S('goli',{time:'11:18', place:['Fort · Tumhara office','Fort · Your office'], art:'c01_desk', mood:'quiet', title:['“BP ko umar nahi pata hoti.”','“Your BP does not know your age.”'],
      text:[
        ['Philo|Madam, aapki BP ki goli. Kal raat waali bhi strip mein hai.','Philo|Madam, your BP tablet. Last night’s is still in the strip.'],
        ['Mysa|Main 40 ki hoon, Philo.','Mysa|I’m 40, Philo.'],
        ['Philo|BP ko umar nahi pata hoti, madam.','Philo|Your BP does not know that, madam.']],
      goal:['Daksh ka phone lag raha hai. Tab tak bottle kholo.','Daksh’s phone is ringing. Open the bottle while you wait.'],
      hints:[['Dhakkan pakdo aur ungli gol ghumao, ghadi se ulta.','Hold the cap and turn your finger anticlockwise.'],['Bas dhakkan ko chhu lo. Woh ghoom jaayega.','Just tap the cap. It’ll turn.']],
      play:{type:'c01_cap', tall:true, neck:'c01_desk', click:['KHAT!','CLICK!']},
      win:A(['Daksh se baat karo','Talk to Daksh'],'star',{quiet:true, head:['Khat!','Click!'], learn:['Ye seal tootne ki awaaz thi. Matlab tumse pehle kisi ne ye bottle nahi kholi.','That was the seal breaking. It means nobody opened this bottle before you.']})}),

    S('star',{time:'11:20', place:['Daksh ki van','Daksh’s van'], art:'vanity', mood:'quiet', title:['“Hello? Dabbe mein network nahi hai!”','“Hello? No signal on this lunchbox!”'],
      text:[
        ['Mysa|Daksh, aaj tumhari tareekh hai. Aaj ka show chhod do.','Mysa|Daksh, today is your date. Skip the show.'],
        ['Daksh|Dulhan aath saal ki thi, tab promise kiya tha. Uski shaadi mein nachunga.','Daksh|The bride was eight when I promised her. I’m dancing at her wedding.'],
        ['Daksh|Aapki ek baat maan lunga. Do nahi.','Daksh|I’ll do one thing you ask. Not two.']],
      goal:['Woh jaayega hi. Usse ek hi promise le sakti ho. Kaunsa?','He’s going. You can get one promise out of him. Which one?'],
      spots:[
        H(22,87,['Dabba','Lunchbox'],null,{once:true, say:['Daksh|Mummy ka dabba. Khaali nahi lautaya toh police se pehle woh aa jaayengi.','Daksh|Mummy’s lunch. If it doesn’t go back empty, she’ll get here before the police do.']}),
        H(92,95,['Sikka','A coin'],null,{once:true, secret:true, note:'coin', say:['Sheeshe mein ek sikka khonsa hai: SOBERUP, 1 saal. Usne tumhe kabhi bataya nahi.','There’s a coin tucked into the mirror: SOBERUP, 1 year. He never told you.']})],
      actions:[
        A(['“Show ke baad seedha ghar. Cab abhi book karo.”','“Straight home after the show. Book the cab now.”'],'contract',{set:'c1_home'}),
        A(['“Paani sirf seal waala. Khat ki awaaz aani chahiye.”','“Sealed water only. You have to hear it click.”'],'contract',{set:'c1_seal'})]}),

    S('contract',{time:'12:05', place:['Phone · Abhishek','Phone · Abhishek'], mood:'quiet', title:['Sirf Daksh kya chhuega?','What will only Daksh touch?'],
      text:[
        ['Daksh|Contract bhej diya. Aur Mummy ka phone aaye toh bolna, maine kha liya.','Daksh|Sent you the contract. And if Mummy calls, tell her I ate.'],
        ['Abhishek|Subah chhe baje horror show? Dedh star. Par suno, khooni wahi cheez chunega jise sirf Daksh chhuega.','Abhishek|A horror show at six in the morning? One and a half stars. But listen. A killer would pick something only Daksh touches.']],
      goal:['Contract mein chhe cheezein hain. Kaunsi do sirf Daksh chhuega?','Six things in his contract. Which two will only Daksh touch?'],
      hints:[['Har cheez par socho: ise aur kaun pakdega?','For each one, ask: who else would handle this?'],['Ek cheez woh peeta hai. Ek cheez woh khud jalata hai.','One he drinks. One he switches on himself.']],
      play:{type:'pick', need:2, button:['In dono par camera lagao','Put a camera on these two'], cards:[
          {t:['Dulhan ka haath','The bride’s hand'], art:{art:'dance',x:69,y:40,zoom:2.3}, why:['Abhishek|Dulhan se toh aaj do sau log haath milaayenge.','Abhishek|Two hundred people will shake that hand tonight.']},
          {t:['Pehli light. Star khud jalayega.','The first light. The star turns it on.'], art:{art:'stage1',x:0,y:92,zoom:2.3}, ok:true},
          {t:['Gate ki batti. Din raat chaalu.','The gate light. On day and night.'], art:{art:'wing0',x:50,y:52,zoom:3}, why:['Abhishek|Woh kabhi band hi nahi hoti. Use kaun chhuega?','Abhishek|It’s never switched off. Who’d ever touch it?']},
          {t:['Paani ki peti, “DR ONLY”','The water crate, “DR ONLY”'], art:{art:'tent',x:86,y:94,zoom:2.4}, ok:true},
          {t:['Khaane ki plate','The dinner plates'], art:{art:'plate',x:40,y:40,zoom:1.2}, why:['Abhishek|Khaane ke paas sabse pehle main pahunchunga, Vakeel sahiba.','Abhishek|The first man at the food will be me, Vakeel sahiba.']},
          {t:['Host ka mic','The host’s mic'], art:{art:'evidence',x:0,y:82,zoom:2.3}, why:['Abhishek|Mic pehle host pakdega. Aur shaadi mein host mic chhodta nahi.','Abhishek|The host gets that mic first. And no wedding host ever lets go of a mic.']}]},
      win:A(['Shaam tak nazar rakho','Keep watch till evening'],'cam',{note:'contract', learn:['Daksh tak do raaste hain: uska paani, aur stage ka light panel. Abhishek ne dono par camera laga diya.','There are two ways to reach Daksh: his water, and the light panel by the stage. Abhishek has put a camera on each.']})}),

    S('cam',{time:'17:59', place:['Juhu · Camera 4','Juhu · Camera 4'], mood:'tense', sfx:'buzz', title:['Camera 4 andha ho gaya','Camera 4 has gone blind'],
      text:[
        ['Abhishek|Vakeel sahiba, camera 4 gaya! Paani ki peti nahi dikh rahi!','Abhishek|Vakeel sahiba, camera 4’s gone! I can’t see the water crate!'],
        ['Mysa|Par uski ghadi toh chal rahi hai.','Mysa|But its clock is still running.']],
      goal:['Neeche ki ring ghumao, jab tak saaf na dikhe ki saamne kya hai.','Turn the ring until you can see what’s in front of the lens.'],
      hints:[['Ring ko daayin baayin kheencho. Ek jagah tasveer saaf hogi.','Drag the ring left and right. At one point the picture goes sharp.'],['Tasveer saaf hote hi ungli rok do.','Stop your finger the moment it’s sharp.']],
      play:{type:'c01_focus', tall:true, art:'V0104f2', after:{art:'tent',x:84,y:92,zoom:1.7}, cam:'CAM 4 / TENT', blind:['Kuch nahi dikh raha','Can’t see a thing'], sharp:['Gende ke phool!','Marigolds!'], ring:['Focus','Focus']},
      win:A(['Abhishek ka message dekho','Read Abhishek’s message'],'bill',{note:'blind', learn:['Gende ki ladi camera ke saamne aa giri thi. 17:59 se 18:08, nau minute, paani ki peti kisi ne nahi dekhi.','A string of marigolds had come down over the lens. For nine minutes, 17:59 to 18:08, nobody could see the water crate.']})}),

    S('bill',{time:'18:12', place:['Abhishek ka message','A message from Abhishek'], art:'plate', mood:'quiet', title:['Kul bill: zero','Total bill: zero'],
      text:[
        ['Abhishek|Crew ka khaana aaya. Do gol roti. Chaar star. Tumne khaya, Vakeel sahiba?','Abhishek|Crew dinner. Two perfectly round rotis. Four stars. Have you eaten, Vakeel sahiba?'],
        ['Mysa|Pehle apna bill bhejo.','Mysa|Send me your bill first.'],
        ['Abhishek|Bhej diya. Do line kaali kar di hain. Woh mat dekhna.','Abhishek|Sent. I’ve blacked out two lines. Don’t look at those.'],
        ['Mysa|Ab toh dekhungi.','Mysa|Well, now I have to.']],
      goal:['Kaali line ungli se ragdo.','Rub the black ink off with your finger.'],
      hints:[['Kaali patti par ungli aage peechhe chalao.','Rub your finger back and forth over the black bar.'],['Do patti hain. Dono poori saaf karo.','There are two bars. Clear them both.']],
      play:{type:'redact', hide:[1,4], paper:{style:'receipt', head:['Bill · Vakeel sahiba','Bill · Vakeel sahiba'], lines:[
          ['9 Aug · Do raat nigrani · 14,000','9 Aug · Two nights on watch · 14,000'],
          ['15 Sep · Tumhara gate, raat bhar · 0','15 Sep · Your gate, all night · 0'],
          ['6 Oct · Witness ki chai · 40','6 Oct · Tea for a witness · 40'],
          ['23 Dec · Ek jhooth, pakda gaya · 5,000','23 Dec · One lie, caught · 5,000'],
          ['31 Dec · Tumhara gate, raat bhar · 0','31 Dec · Your gate, all night · 0'],
          ['22 Feb · Juhu, ek shaadi · 12,000','22 Feb · Juhu, a wedding · 12,000']],
        foot:['Aaj tak liya: 0','Paid so far: 0']}},
      win:A(['Gate 2 par jao','Go to Gate 2'],'chai',{quiet:true, note:'bill', head:['Kaali line ke neeche','Under the black ink'], learn:['Do raat Abhishek tumhare gate par khada raha. Uska paisa nahi likha. Bas chhupa diya.','Two nights Abhishek stood outside your gate. He didn’t charge for them. He just hid them.']})}),

    S('chai',{time:'18:16', place:['Juhu · Gate 2','Juhu · Gate 2'], art:'chai', mood:'night', title:['Do cup','Two cups'],
      text:[
        ['Abhishek|Toh tumne kaali line ragad hi di.','Abhishek|So you did rub off the ink.'],
        ['Mysa|31 December ko maine tumhe upar bulaya tha. Do cup chai banayi thi.','Mysa|On 31 December I asked you to come up. I made two cups of tea.'],
        ['Abhishek|Main gaadi mein baitha raha. Darr gaya tha.','Abhishek|I sat in the car. I got scared.'],
        ['Mysa|Subah dono cup phenke.','Mysa|In the morning I threw both of them out.']],
      goal:['Aaj show ke baad woh Gate 2 par chai lekar rukega. Kya bologi?','After the show he’ll wait at Gate 2 with tea. What do you tell him?'],
      actions:[
        A(['“Do cup lena. Main aaungi.”','“Get two cups. I’ll come.”'],'panel',{set:'stay', bond:{abhishek:1}}),
        A(['“Ek hi lena. Mujhe der lagegi.”','“Just get one. I’ll be late.”'],'panel',{set:'late'})]}),

    S('panel',{time:'19:34', place:['Juhu · Light panel','Juhu · The light panel'], mood:'tense', title:['Chaar farq, ek jhooth','Four changes, one lie'],
      text:[
        ['Datta|Chaabi subah se mere paas hai, madam. Dabba kisi ne nahi khola.','Datta|I’ve had the key since morning, madam. Nobody’s opened this box.'],
        ['Abhishek|16:05 aur 19:31 ki photo hain. Chaar cheezein badli hain.','Abhishek|I’ve got photos from 16:05 and 19:31. Four things have changed.']],
      goal:['Kaunsa farq bina tool ke ho hi nahi sakta? Use chhuo.','Which change couldn’t happen without a tool? Tap it.'],
      hints:[['Seedhi koi bhi hata sakta hai. Phool khud gir sakte hain.','Anyone can carry off a ladder. Flowers fall by themselves.'],['Dabbe ke chaaron pench dekho. Neeche daayin taraf waala.','Look at the four screws on the box. The one at the bottom right.']],
      play:{type:'spot', need:1, a:{art:'stage1',label:['16:05','16:05']}, b:{art:'stage2',label:['19:31','19:31']}, miss:['Yahan kuch nahi badla.','Nothing’s changed there.'], spots:[
          {x:31.6,y:84,r:6,ok:true},
          {x:46,y:52,r:9, why:['Datta|Seedhi maine hi hatayi, madam. Kaam khatam.','Datta|I moved the ladder, madam. The job was done.']},
          {x:77,y:55,r:8, why:['Abhishek|Ladi ka dhaaga toot gaya. Shaadi mein roz hota hai.','Abhishek|The string snapped. Happens at every wedding.']},
          {x:90,y:52,r:8, why:['Abhishek|Waiter hai. Sirf kebab se khatra hai.','Abhishek|That’s a waiter. The only danger there is the kebabs.']},
          {x:28,y:40,r:8, why:['Tab yahan kaam chal raha tha. Dabba band tha.','They were still working then. The box was shut.']},
          {x:7.7,y:65,r:5, why:['Ye pench dono photo mein ek jaisa hai.','This screw looks the same in both photos.']},
          {x:31.6,y:65,r:5, why:['Ye pench dono photo mein ek jaisa hai.','This screw looks the same in both photos.']},
          {x:7.7,y:84,r:5, why:['Ye pench dono photo mein ek jaisa hai.','This screw looks the same in both photos.']}]},
      win:A(['Datta se poochho','Ask Datta'],'post',{note:'screw', learn:['Ek pench naya hai. 16:05 ke baad kisi ne ye dabba khola tha. Datta kehta hai kisi ne nahi khola.','One screw is new. Someone opened this box after 16:05. Datta says nobody did.']})}),

    S('post',{time:'19:35', place:['Juhu · Kadam ke saath','Juhu · With Kadam'], art:{art:'vikrant',x:50,y:20,zoom:1.7,tint:'dawn'}, mood:'tense', title:['Ek aadmi, do darwaze','One man, two doors'],
      text:[
        ['Datta|Ek pench dheela tha, madam. Chhe baje maine hi kas diya. Bas.','Datta|One screw was loose, madam. I tightened it at six. That’s all.'],
        ['Mysa|Abhi toh aapne kaha, dabba kisi ne khola nahi.','Mysa|You just told me nobody had opened it.'],
        ['Kadam|19:35. Ek constable Daksh ke saath. Ek paani par. Bacha Tambe.','Kadam|19:35. One constable’s with Daksh. One’s on the water. That leaves Tambe.'],
        ['Kadam|Khaali jagah do hain. Light panel, aur Gate 2. Ek boliye.','Kadam|Two gaps. The light panel, and Gate 2. Pick one.']],
      goal:['Jahan Tambe nahi hoga, wahan koi nahi hoga.','Wherever Tambe isn’t, there’s nobody.'],
      actions:[
        A(['“Light panel. Koi use chhue nahi.”','“The light panel. Nobody touches it.”'],'p4',{set:'RIG', note:'postA'}),
        A(['“Gate 2. Har aane waale ka waqt likhe.”','“Gate 2. He logs everyone who comes in.”'],'p4',{set:'GATE', note:'postB'})]}),

    // ------------------------------------------------ 3 · Aakhri ghanta
    S('p4',{part:3, at:2, time:'20:39', place:['Juhu · Shaadi','Juhu · The wedding'], art:'lawn', mood:'crowd',
      title:['Daksh ka aakhri ghanta','Daksh’s last hour'], jump:['Show mein ek ghanta','One hour to the show'], ask:['Is ek ghante mein Daksh tak kaun pahuncha?','Who got to Daksh in that hour?'],
      text:[
        ['Datta ne light panel khola tha, aur pehle jhooth bola. Ab Tambe wahin khada hai.','Datta opened the light panel, and first he lied about it. Now Tambe is standing right there.'],
        ['Gate 2 par koi police nahi hai.','There’s no police at Gate 2.'],
        ['Ek constable Daksh ke saath hai, ek paani ke paas. Sab theek lag raha hai.','One constable’s with Daksh, one’s with the water. Everything looks fine.']],
      variants:[{if:'GATE', text:[
        ['Datta ne light panel khola tha, aur pehle jhooth bola. Wahan koi police nahi hai.','Datta opened the light panel, and first he lied about it. There’s no police on it.'],
        ['Tambe Gate 2 par hai. Har pass ka waqt likh raha hai.','Tambe is at Gate 2, writing down the time on every pass.'],
        ['Ek constable Daksh ke saath hai, ek paani ke paas. Sab theek lag raha hai.','One constable’s with Daksh, one’s with the water. Everything looks fine.']]}],
      actions:[A(['Phone baj raha hai','Your phone is buzzing'],'vo')]}),

    S('vo',{time:'20:39', place:['Daksh ka voice note','A voice note from Daksh'], art:{art:'twinphones',x:100,y:58,zoom:2.4}, mood:'still', title:['Phone kaan par lagao','Hold the phone to your ear'],
      play:{type:'call', with:'daksh', ring:false, kind:['Voice note','Voice note'], lines:[
        ['Daksh|Mysa ji. Show se pehle bol deta hoon. Baad mein himmat nahi hogi.','Daksh|Mysa ji. I’ll say this before the show. I won’t have the guts after.'],
        ['Daksh|1 March ko main Nandini Bhave ke paas ja raha hoon. Wahi sarkari vakeel. 2016 ka poora sach likhkar dunga.','Daksh|On 1 March I’m going to Nandini Bhave, the prosecutor. I’m giving her the whole truth about 2016, in writing.'],
        ['Daksh|Aapne mujhe bachaya tha. Main bacha nahi.','Daksh|You got me off. I never got free.'],
        ['Daksh|Aap chalengi mere saath?','Daksh|Will you come with me?']]},
      actions:[A(['Jawab type karo','Type a reply'],'erase',{note:'vn'})]}),

    S('erase',{time:'20:41', place:['Tumhari aur Daksh ki chat','Your chat with Daksh'], art:'screen', mood:'tense', title:['Jo mann mein hai, likh do','Write what you’re thinking'],
      text:[['2016 mein tumne sach dabakar Daksh ko chhudaya tha. Ab woh sab likh dega, toh tumhara license gaya.','In 2016 you buried the truth to get Daksh off. If he writes it all down now, you lose your licence.']],
      goal:['Keys dabao. Jo mann mein hai, nikaal do.','Hit the keys. Say what you really want to say.'],
      hints:[['Keyboard par kahin bhi tap karo. Har tap par ek shabd aayega.','Tap anywhere on the keyboard. Every tap types a word.'],['Ab laal button ko baayin taraf kheencho. Message mit jaayega.','Now drag the red button to the left. The message will disappear.']],
      play:{type:'c01_erase', tall:true, draft:DRAFT, send:['Bhejo','Send'], wipe:['Mitane ke liye kheecho','Swipe to delete'], stop:['Angootha ruk jaata hai. Ye bhej diya toh wapas nahi aayega.','Your thumb stops. If you send this, you can’t take it back.']},
      win:A(['Phone neeche rakho','Put the phone down'],'sab',{quiet:true, head:['Mit gaya','Gone'], learn:['Message mit gaya. Tumne bheja nahi. Kisi ko kabhi pata nahi chalega.','The message is gone. You didn’t send it. Nobody will ever know.']})}),

    S('sab',{time:'20:57', place:['Juhu · Kadam ke saath','Juhu · With Kadam'], art:{film:'B327'}, mood:'crowd', title:['“Sab theek?”','“Everything all right?”'],
      text:[
        ['Kadam|20:57. Peti mein gyarah bottle. Ek woh shaam ko pi chuke hain. Panel par Tambe.','Kadam|20:57. Eleven bottles in the crate. He drank one this evening. Tambe’s on the panel.'],
        ['Kadam|20:40 par aapne phone suna. Chehra badal gaya. Sab theek?','Kadam|20:40, you listened to something on your phone. Your face changed. Everything all right?']],
      goal:['Kadam sab likhta hai. Use kya bologi?','Kadam writes everything down. What do you tell him?'],
      spots:[H(75,62,['Light panel','Light panel'],null,{once:true, secret:true, say:['Datta|Aaj toh main bhi isko haath nahi laga raha, madam.','Datta|Tonight even I’m keeping my hands off it, madam.']})],
      variants:[{if:'GATE', art:{film:'B328'},
        text:[
          ['Kadam|20:57. Peti mein gyarah bottle. Ek woh shaam ko pi chuke hain. Gate par Tambe.','Kadam|20:57. Eleven bottles in the crate. He drank one this evening. Tambe’s on the gate.'],
          ['Kadam|20:40 par aapne phone suna. Chehra badal gaya. Sab theek?','Kadam|20:40, you listened to something on your phone. Your face changed. Everything all right?']],
        spots:[H(52,86,['Register','Register'],null,{once:true, secret:true, say:['Tambe|Chautha pass andar gaya, madam. Waqt likha hai. Naam ki jagah khaali hai.','Tambe|The fourth pass went in, madam. I’ve got the time. The name is blank.']})]}],
      actions:[
        A(['“Haan. Sab theek hai.”','“Yes. I’m fine.”'],'raizada',{set:'c1_lied', toast:['Kadam ne diary mein kuch likha.','Kadam writes something in his notebook.']}),
        A(['“Daksh ka voice note tha. Case ki baat.”','“A voice note from Daksh. About the old case.”'],'raizada',{set:'c1_told', bond:{kadam:1}, toast:['Kadam ne diary mein kuch likha.','Kadam writes something in his notebook.']})]}),

    S('raizada',{time:'21:14', place:['Phone · Daksh ki mummy','Phone · Daksh’s mother'], art:'objP0204', mood:'still', title:['“Usne khaana khaya?”','“Did he eat?”'],
      play:{type:'call', with:'raizada', lines:[
        ['Mrs Raizada|Beta, Daksh phone nahi utha raha. Usne khaana khaya?','Mrs Raizada|Beta, Daksh isn’t picking up. Did he eat?'],
        ['Mysa|Haan Aunty. Poora. Maine khud dekha.','Mysa|Yes, Aunty. All of it. I saw him.'],
        ['Mrs Raizada|Woh sabse yahi bulwata hai. Khair. Dabba khaali aana chahiye.','Mrs Raizada|He makes everyone say that. Well. That lunchbox had better come back empty.'],
        ['Mrs Raizada|Main so jaaun? Subah paanch baje uthkar phir banana hai.','Mrs Raizada|Shall I go to sleep? I have to be up at five to make the next one.']]},
      actions:[
        A(['“So jaaiye, Aunty. Main hoon na yahan.”','“Go to sleep, Aunty. I’m here.”'],'reply',{set:'sleep'}),
        A(['“Thoda jaagiye. Show ke baad phone karti hoon.”','“Stay up a little. I’ll call after the show.”'],'reply',{set:'awake'})]}),

    S('reply',{time:'21:17', place:['Tumhari aur Daksh ki chat','Your chat with Daksh'], art:{art:'screen',x:70,y:45,zoom:1.12,fx:'dust'}, mood:'tense', title:['Do neele tick','Two blue ticks'],
      play:{type:'chat', with:'daksh', lines:[
        ['Daksh|Mysa ji, voice note suna?','Daksh|Mysa ji, did you hear my voice note?'],
        ['Daksh|Do neele tick dikh rahe hain mujhe 🙂','Daksh|I can see the two blue ticks, you know 🙂'],
        ['Daksh|Do minute mein ye log phone le lenge. Kuch toh boliye.','Daksh|They’re taking my phone in two minutes. Say something.']]},
      timer:{sec:25, say:['Daksh ka phone jaane waala hai','They’re about to take his phone'], goto:'lawn', set:['delay','c1_silent'], toast:['Daksh offline ho gaya.','Daksh went offline.']},
      actions:[
        A(['Likh do. Main saath chalungi.','Write it. I’ll come with you.'],'lawn',{set:'yes'}),
        A(['Kal subah milkar baat karein?','Can we talk tomorrow morning?'],'lawn',{set:'delay'}),
        A(['Bhave se mat milo, Daksh.','Don’t go to Bhave, Daksh.'],'lawn',{set:'no'})]}),

    S('lawn',{time:'21:21', place:['Juhu · Lawn','Juhu · The lawn'], art:{art:'c01_lawn',x:50,y:84,zoom:1.3}, mood:'tense', sfx:'heart', title:['Chaalees kadam door','Forty steps away'],
      text:[
        ['Daksh|Theek hai. Kal subah. Mummy ka dabba le aaunga.','Daksh|Okay. Tomorrow morning. I’ll bring Mummy’s lunch.'],
        ['Woh lawn ke beech khada hai. Ek haath mein mic, doosre mein paani ki bottle. Tumhe bula raha hai.','He’s out in the middle of the lawn. Mic in one hand, a bottle of water in the other. He’s waving you over.'],
        ['Kadam|Mysa ji, wahin rukiye. Shinde uske saath hai.','Kadam|Ms Sahay, stay there. Shinde’s with him.']],
      variants:[
        {if:'c1_silent', text:[
          ['Daksh|Jawab nahi diya. Koi baat nahi. Kal subah.','Daksh|No answer. That’s okay. Tomorrow morning.'],
          ['Woh lawn ke beech khada hai. Ek haath mein mic, doosre mein paani ki bottle. Tumhe bula raha hai.','He’s out in the middle of the lawn. Mic in one hand, a bottle of water in the other. He’s waving you over.'],
          ['Kadam|Mysa ji, wahin rukiye. Shinde uske saath hai.','Kadam|Ms Sahay, stay there. Shinde’s with him.']]},
        {if:'yes', text:[
          ['Daksh|Barah saal se isi jawab ka wait tha.','Daksh|I’ve waited twelve years for that answer.'],
          ['Woh lawn ke beech khada hai. Ek haath mein mic, doosre mein paani ki bottle. Tumhe bula raha hai.','He’s out in the middle of the lawn. Mic in one hand, a bottle of water in the other. He’s waving you over.'],
          ['Kadam|Mysa ji, wahin rukiye. Shinde uske saath hai.','Kadam|Ms Sahay, stay there. Shinde’s with him.']]},
        {if:'no', text:[
          ['Daksh|Barah saal aapki suni. Aaj apni sununga.','Daksh|Twelve years I listened to you. Tonight I’ll listen to me.'],
          ['Woh lawn ke beech khada hai. Ek haath mein mic, doosre mein paani ki bottle. Tumhe bula raha hai.','He’s out in the middle of the lawn. Mic in one hand, a bottle of water in the other. He’s waving you over.'],
          ['Kadam|Mysa ji, wahin rukiye. Shinde uske saath hai.','Kadam|Ms Sahay, stay there. Shinde’s with him.']]}],
      goal:['Uske haath mein bottle hai. Bhaagogi, ya yahin se Kadam ko phone karogi?','He’s holding a bottle. Do you run to him, or call Kadam from here?'],
      timer:{sec:20, say:['Uska haath dhakkan par hai','His hand is on the cap'], goto:'far', set:'far'},
      actions:[
        A(['Bhaago','Run'],'run',{set:'went'}),
        A(['Kadam ko phone karo','Call Kadam'],'far',{set:'far'})]}),

    S('run',{time:'21:21', place:['Juhu · Lawn','Juhu · The lawn'], art:{art:'bottle',x:18,y:70,zoom:1.8,fx:'dust'}, mood:'crowd', sfx:'whoosh', title:['Naachne waalon ke beech se','Through the dancers'],
      text:[['Mehmaan|Arre madam! Aaiye, ek step ho jaaye!','Guest|Madam! Come on, just one step!']],
      goal:['Jab beech mein jagah bane, usi pal nikal jao.','The moment a gap opens, go.'],
      hints:[['Jab nishaan beech ki patti mein aaye, tab dabao.','Press when the marker is inside the bright band.'],['Har galti par jagah thodi badi ho jaati hai.','The gap gets a little wider every time you miss.']],
      play:{type:'beat', zone:[.42,.58], speed:1.2, label:['Bheed','The crowd'], button:['Ab!','Now!'], miss:['Mehmaan|Waah madam! Ek baar aur!','Guest|Lovely, madam! One more time!']},
      win:A(['Daksh ke paas jao','Go up to Daksh'],'cap',{learn:['Tum pahunch gayi. Bottle abhi bhi band hai.','You made it. The bottle’s still closed.']})}),

    S('cap',{time:'21:22', place:['Juhu · Lawn','Juhu · The lawn'], art:'cap', mood:'crowd', title:['“Zara khol dengi?”','“Could you open this?”'],
      text:[['Daksh|Aa hi gayi aap! Mic rakha toh ye log le jaayenge. Zara khol dengi?','Daksh|You came! If I put the mic down they’ll take it off me. Could you open this?']],
      variants:[{if:'c1_seal', title:['“Toh aap hi kholiye.”','“So you open it.”'], text:[['Daksh|Aapne hi kaha tha, khat ki awaaz aani chahiye. Toh aap hi kholiye.','Daksh|You’re the one who said it has to click. So you open it.']]}],
      goal:['Dhakkan ko baayin taraf ghumao.','Twist the cap to the left.'],
      hints:[['Dhakkan pakdo aur ungli gol ghumao, ghadi se ulta.','Hold the cap and turn your finger anticlockwise.'],['Bas dhakkan ko chhu lo. Woh ghoom jaayega.','Just tap the cap. It’ll turn.']],
      play:{type:'c01_cap', tall:true, neck:'c01_neck'},
      win:A(['Upar dekho','Look up'],'near',{quiet:true, note:'lawnA', head:['Chup','Silence'], learn:['Khat nahi hua.','It didn’t click.']})}),

    S('near',{time:'21:22', place:['Juhu · Lawn','Juhu · The lawn'], art:{art:'c01_half',x:37,y:26,zoom:1.45}, mood:'still', title:['Aadhi bottle','Half a bottle'],
      text:[
        ['Tum kuch bolti, usse pehle woh aadhi bottle pee chuka tha.','Before you can say a word, he’s drunk half of it.'],
        ['Daksh|Mummy ka phone aaya tha?','Daksh|Did Mummy call?'],
        ['Mysa|Haan. Bol diya, tumne kha liya.','Mysa|Yes. I told her you ate.'],
        ['Daksh|Aap jhooth bahut achha bolti hain, Mysa ji.','Daksh|You’re a very good liar, Mysa ji.']],
      variants:[{if:'c1_seal', text:[
        ['Daksh|Khat hua na? Shor mein suna nahi.','Daksh|It clicked, right? I can’t hear a thing out here.'],
        ['Tum kuch bolti, usse pehle woh aadhi bottle pee chuka tha.','Before you can say a word, he’s drunk half of it.'],
        ['Daksh|Aur Mummy ko bol diya na, maine kha liya? Aap jhooth bahut achha bolti hain, Mysa ji.','Daksh|And you told Mummy I ate? You’re a very good liar, Mysa ji.']]},
        {if:'c1_ruko', goal:['Woh door jaa chuka hai. Bottle tumhare haath mein hai.','He’s gone. The bottle is in your hand.']}],
      goal:['Dhakkan se khat ki awaaz nahi aayi thi. Kuch bolo.','That cap never clicked. Say something.'],
      actions:[
        A(['“Daksh, ruko. Ye bottle…”','“Daksh, wait. That bottle…”'],null,{set:'c1_ruko', unless:'c1_ruko', say:['Dhol baj utha. Do ladkiyaan use kheench kar le gayi.\nDaksh|Pehli row mein baithiye, Mysa ji! Aaj dil se nachunga!','The drums start up. Two girls pull him away.\nDaksh|Sit in the front row, Mysa ji! Tonight I’m really going to dance!']}),
        A(['Bottle Shinde ko do. “Sambhalkar rakhna.”','Give Shinde the bottle. “Hold on to this.”'],'p5',{if:'c1_ruko', note:'L2'})]}),

    S('far',{time:'21:22', place:['Juhu · Lawn','Juhu · The lawn'], art:'c01_lawn', mood:'tense', title:['Woh haath kiska hai?','Whose hand is that?'],
      text:[
        ['Mysa|Inspector, bottle rukwaaiye! Uske paas koi hai.','Mysa|Inspector, stop that bottle! There’s somebody next to him.'],
        ['Kadam|Shinde. Bottle. Abhi.','Kadam|Shinde. The bottle. Now.']],
      variants:[{if:'c1_seal', text:[
        ['Daksh ne bottle kaan se lagayi. Jaise tumne kaha tha.','Daksh holds the bottle to his ear. Just like you told him to.'],
        ['Mysa|Inspector, bottle rukwaaiye! Uske paas koi hai.','Mysa|Inspector, stop that bottle! There’s somebody next to him.'],
        ['Kadam|Shinde. Bottle. Abhi.','Kadam|Shinde. The bottle. Now.']]}],
      goal:['Phone ka camera uske haath par rakho. Ungli hilni nahi chahiye.','Zoom in on his hands. Keep your finger still.'],
      hints:[['Button dabaye rakho jab tak gola poora na ho.','Keep the button pressed until the circle is full.'],['Ungli uthi toh bheed aage aa jaayegi.','If your finger lifts, the crowd moves in front.']],
      play:{type:'c01_zoom', tall:true, sec:7, label:['Dabaye rakho, hilna mat','Hold it. Don’t move.'], slip:['Bheed aage aa gayi. Phir se zoom karo.','The crowd’s in the way. Zoom in again.']},
      win:A(['Phone neeche karo','Lower your phone'],'p5',{quiet:true, note:['lawnB','L2'], head:['Der ho gayi','Too late'], learn:['Ek haath bottle ki taraf badha. Chehra bheed ke peechhe tha. Shinde pahuncha, tab tak bottle aadhi khaali thi.','A hand reached for the bottle. The crowd hid the face. By the time Shinde got there, it was half empty.']})}),

    // ------------------------------------------------ 4 · Gyarah bottle
    S('p5',{part:4, at:3, time:'21:47', place:['Juhu · Shaadi','Juhu · The wedding'], art:'evidence', mood:'crowd', sfx:'siren',
      title:['Gyarah bottle','Eleven bottles'], jump:['Wapas raat mein','Back to tonight'], ask:['Woh bottle Daksh tak kaise pahunchi?','How did that bottle get to Daksh?'],
      text:[
        ['Khat nahi hua tha. Par Daksh hans raha tha, toh tumne socha, shor mein suna nahi.','It never clicked. But Daksh was laughing, so you told yourself it was the noise.'],
        ['19 minute baad woh parde ke peechhe pada mila.','Nineteen minutes later he was lying behind the curtain.'],
        ['Ambulance nikal gayi hai. Woh abhi zinda hai.','The ambulance has left. He’s still alive.']],
      variants:[{if:'far', text:[
        ['Ek haath Daksh ki bottle ki taraf badha tha. Tum door khadi thi.','A hand had reached for Daksh’s bottle. You were too far away.'],
        ['19 minute baad woh parde ke peechhe pada mila.','Nineteen minutes later he was lying behind the curtain.'],
        ['Ambulance nikal gayi hai. Woh abhi zinda hai.','The ambulance has left. He’s still alive.']]}],
      actions:[A(['Paani ki peti dekho','Look at the water crate'],'crate')]}),

    S('crate',{time:'21:48', place:['Khaane ka tent','The food tent'], mood:'tense', title:['Do photo, do minute','Two photos, two minutes'],
      text:[
        ['Gawde|Maine do baar gina, madam. Dono baar gyarah.','Gawde|I counted twice, madam. Eleven both times.'],
        ['Ira|Ma’am, photographer ne show se pehle ki do photo bheji hain. 20:54 aur 20:56.','Ira|Ma’am, the photographer’s sent two photos from before the show. 20:54 and 20:56.']],
      goal:['Ginti sahi hai. Phir bhi do khaane badal gaye. Kaunse?','The count is right. But two of the slots have changed. Which ones?'],
      hints:[['Bottle mat gino. Khaali jagah dhoondo.','Don’t count the bottles. Look for the gap.'],['20:54 mein upar daayin taraf khaali hai. 20:56 mein?','At 20:54 the gap is top right. And at 20:56?']],
      play:{type:'spot', need:2, a:{art:'crate1',label:['20:54','20:54']}, b:{art:'crate2',label:['20:56','20:56']}, miss:['Gawde|Yahan toh dono baar bottle thi, madam.','Gawde|There was a bottle there both times, madam.'], spots:[
          {x:70,y:22,r:7.5,ok:true},
          {x:72,y:75,r:7.5,ok:true},
          {x:26,y:43,r:7, why:['Gawde|R waali bottle dono photo mein wahin hai.','Gawde|The one marked R hasn’t moved.']}]},
      win:A(['Dekho, aas paas kaun tha','See who was nearby'],'tent',{note:'crate', learn:['Khaali jagah 4 se 12 ho gayi. Un do minute mein kisi ka haath peti mein tha. Ginti wahi rahi, isliye kisi ne dekha nahi.','The gap moved from 4 to 12. Somebody’s hand was in that crate. The count stayed the same, so nobody noticed.']})}),

    S('tent',{time:'21:49', place:['Khaane ka tent · 20:54','The food tent · 20:54'], art:{draw:'c01_tent'}, mood:'tense', title:['Peti ke paas kaun kaun tha?','Who was near the crate?'],
      text:[
        ['Abhishek|Us waqt Camera 4 ke aage ek safed apron khada tha. Chehra nahi dikha.','Abhishek|A white apron was standing in front of Camera 4 right then. No face.'],
        ['Ira|Ma’am, tent ke chaar pass diye the. Teen wapas aaye. Gate par police nahi thi.','Ira|Ma’am, I gave out four passes for the tent. Three came back. There was no police at the gate.']],
      variants:[{if:'GATE', text:[
        ['Abhishek|Us waqt Camera 4 ke aage ek safed apron khada tha. Chehra nahi dikha.','Abhishek|A white apron was standing in front of Camera 4 right then. No face.'],
        ['Ira|Ma’am, tent ke chaar pass diye the. Teen wapas aaye. Tambe ke register mein chauthe ka naam khaali hai.','Ira|Ma’am, I gave out four passes for the tent. Three came back. In Tambe’s register the fourth has no name.']]}],
      goal:['Photo mein har ek ko chhuo. Phir Kadam ko bayaan do.','Tap everyone in the photo. Then give Kadam your statement.'],
      spots:[
        H(13,14,['Gawde','Gawde'],null,{once:true, say:['Gawde|Do kadam door thi, madam. Par sab Daksh sir ko dekh rahe the. Main bhi.','Gawde|I was two steps away, madam. But everyone was looking at Daksh sir. So was I.']}),
        H(63,63,['Ira','Ira'],null,{once:true, note:'peda', say:['Ira|Show se pehle sir aadha peda kisi naye ko dete hain, ma’am. Aaj mujhe diya.','Ira|He gives half a sweet to whoever’s new, ma’am. This time it was me.']}),
        H(61,16,['Safed kurta','White kurta'],null,{once:true, say:['Tent ka ladka. Naam kisi ne poocha hi nahi.','One of the tent staff. Nobody asked his name.']}),
        H(14,66,['Phone waala','The man filming'],null,{once:true, say:['Wahi uncle! Yahan bhi video. Yaani ye do minute unke phone mein bhi hain.','It’s that uncle again! Filming. So these two minutes are on his phone too.']}),
        H(93,44,['Kapde ka jhola','A cloth bag'],null,{once:true, secret:true, note:'bag', say:['Peti se laga hua ek kapde ka jhola. Kisi ne nahi poocha kiska hai.','A cloth bag, right up against the crate. Nobody’s asked whose it is.']})],
      actions:[A(['Kadam ko bayaan do','Give Kadam your statement'],'proof',{note:['cam4','pass']})]}),

    S('proof',{time:'21:51', place:['Juhu · Tumhara bayaan','Juhu · Your statement'], art:{art:'evidence',x:70,y:40,zoom:1.6}, mood:'still', title:['Dekha, ya maan liya?','Seen, or assumed?'],
      text:[
        ['Kadam|21:51. Wahi likhunga jo dekha gaya hai.','Kadam|21:51. I’ll only write down what was seen.'],
        ['Kadam|Andaza court mein nahi chalta. Ye aapne hi sikhaya hai.','Kadam|Guesses don’t stand up in court. I learned that from you.']],
      goal:['Har line ko sahi taraf phenko.','Flick each line to the right side.'],
      hints:[['Poochho: kya ye photo mein hai, ya kisi ne khud dekha?','Ask yourself: is it in a photo, or did somebody see it?'],['Kisi ke dimaag mein kya tha, ye koi nahi dekh sakta.','Nobody can see what was in someone’s head.']],
      play:seen(false),
      variants:[{if:'went', play:seen(true)}],
      win:A(['Hospital ke phone ka wait karo','Wait for the hospital to call'],'hospital',{learn:['Pakka itna hai: kisi ne peti chhedi, aur ek pass gayab hai. Wahi bottle Daksh ne pi, ye abhi saabit nahi hua.','Here’s what’s certain: somebody touched the crate, and one pass is missing. We can’t prove Daksh drank that bottle.']})}),

    S('hospital',{time:'22:20', place:['Phone · Hospital','Phone · Hospital'], art:'cooper', mood:'still', sfx:'buzz', title:['“Mysa ji, baith jaiye.”','“Ms Sahay, please sit down.”'],
      text:[
        ['Kadam|22:12 par doctor ne Daksh ko dead declare kiya. Wajah abhi nahi pata. Aapko likhkar bhi bheja hai.','Kadam|The doctor declared Daksh dead at 22:12. No cause yet. I’ve sent it to you in writing too.'],
        ['Mysa|Unki mummy so rahi hain. Maine hi sulaya tha.','Mysa|His mother’s asleep. I told her to go to bed.'],
        ['Kadam|Unhe kaun batayega?','Kadam|Who’s going to tell her?']],
      variants:[{if:'awake', text:[
        ['Kadam|22:12 par doctor ne Daksh ko dead declare kiya. Wajah abhi nahi pata. Aapko likhkar bhi bheja hai.','Kadam|The doctor declared Daksh dead at 22:12. No cause yet. I’ve sent it to you in writing too.'],
        ['Mysa|Unki mummy jaag rahi hain. Mere phone ka wait kar rahi hain.','Mysa|His mother’s still up. She’s waiting for me to call.'],
        ['Kadam|Unhe kaun batayega?','Kadam|Who’s going to tell her?']]}],
      goal:['Ye phone kaun karega?','Who makes that call?'],
      actions:[
        A(['“Main bataungi.”','“I’ll tell her.”'],'removed',{set:'c1_tell', note:'cooper'}),
        A(['“Aap jaaiye. Mujhse nahi hoga.”','“Please, you go. I can’t.”'],'removed',{set:'c1_cant', note:'cooper'})]}),

    S('removed',{time:'22:21', place:['Court Room 6','Court Room 6'], art:{art:'reverse',x:42,y:80,zoom:1.05,tint:'cold',fx:'flicker'}, mood:'tense', title:['Naam kata','Name struck'],
      play:{type:'chat', with:'khata', head:['Court Room 6','Court Room 6'], lines:[
        ['~Khata|1. Daksh Raizada. 22 February. Naam kata.','~Khata|1. Daksh Raizada. 22 February. Name struck.'],
        ['22:21 · ~Khata ne Daksh ko group se hata diya.','22:21 · ~Khata removed Daksh.'],
        ['Kunal|nahi yaar. nahi nahi nahi','Kunal|no. no no no no'],
        ['22:21 · Kunal ne subah ka ek message mita diya.','22:21 · Kunal deleted a message from this morning.'],
        ['~Khata|2. Kunal Sethi. 25 February.','~Khata|2. Kunal Sethi. 25 February.']]},
      goal:['Rohit aur Yash usi minute hate the. Is baar? ~Khata se ek sawaal poochho.','Rohit and Yash came off that same minute. And this time? Ask ~Khata one question.'],
      actions:[
        A(['Daksh 22:12 par gaya. Tumne 22:21 par hataya. Khabar kisne di?','He died at 22:12. You struck him at 22:21. Who told you?'],null,{set:['c1_asked','c1_nine'], unless:'c1_asked', note:'nine', say:['~Khata|Bachav paksh ne.\nMysa|Maine? Maine toh kisi ko nahi bataya.','~Khata|The defence did.\nMysa|Me? I haven’t told anyone.']}),
        A(['Tum ho kaun?','Who are you?'],null,{set:['c1_asked','c1_whoru'], unless:'c1_asked', say:['~Khata|Naam poochhna aapne der se seekha. Darj.','~Khata|You learned to ask for names too late. Recorded.']}),
        A(['Uski maa abhi jaanti bhi nahi. Naam wapas daalo.','His mother doesn’t even know yet. Put his name back.'],null,{set:['c1_asked','c1_put'], unless:'c1_asked', say:['~Khata|Kata hua naam wapas nahi likha jaata. Darj.','~Khata|A struck name is not written again. Recorded.']}),
        A(['Phone neeche rakho','Put the phone down'],'mother',{if:'c1_asked'})]}),

    S('mother',{time:'22:24', place:['Phone · Daksh ki mummy','Phone · Daksh’s mother'], art:'grief', mood:'still', threat:NEXT, title:['Phone bajta raha','It rang and rang'],
      text:[
        ['Tumne phone lagaya. Koi nahi utha.','You called her. Nobody picked up.'],
        ['“So jaaiye, Aunty. Main hoon na yahan.” Ye tumne kaha tha.','“Go to sleep, Aunty. I’m here.” Those were your words.'],
        ['Subah paanch baje unka alarm bajega. Dabbe ke liye.','Her alarm will go off at five. To make his lunch.']],
      variants:[
        {if:['sleep','c1_cant'], art:{art:'objP0204',x:50,y:70,zoom:1.35,tint:'night'}, title:['Paanch baje ka alarm','The five o’clock alarm'], text:[
          ['Kadam|22:24. Ghar mein andhera hai. Ghanti bajaun?','Kadam|22:24. The house is dark. Do I ring the bell?'],
          ['Mysa|Nahi. Unhe subah tak sone dijiye.','Mysa|No. Let her sleep till morning.'],
          ['Subah paanch baje unka alarm bajega. Dabbe ke liye.','Her alarm will go off at five. To make his lunch.']]},
        {if:['awake','c1_tell'], title:['“Phone do usko.”','“Put him on.”'], text:[
          ['Mrs Raizada|Ho gaya show? Sach bata, usne khaya tha?','Mrs Raizada|Is the show over? Tell me the truth, did he eat?'],
          ['Mysa|Nahi, Aunty. Usne mujhse bulwaya tha.','Mysa|No, Aunty. He got me to say that.'],
          ['Mrs Raizada|Mujhe pata tha. Phone do usko.','Mrs Raizada|I knew it. Put him on.'],
          ['Mysa|Aunty…','Mysa|Aunty…']]},
        {if:['awake','c1_cant'], title:['“Tu ro kyun rahi hai?”','“Why are you crying?”'], text:[
          ['Mrs Raizada|Beta, neeche police ki gaadi aayi hai. Kisi ke ghar chori hui kya?','Mrs Raizada|Beta, there’s a police car downstairs. Has somebody been robbed?'],
          ['Mysa|Aunty, unhe andar aane dijiye.','Mysa|Aunty, let them in.'],
          ['Mrs Raizada|Tu ro kyun rahi hai?','Mrs Raizada|Why are you crying?']]}],
      actions:[A(['Papa ki chat kholo','Open your chat with Papa'],'papa')]}),

    S('papa',{time:'22:26', place:['Tumhari aur Papa ki chat','Your chat with Papa'], art:{art:'chair',tint:'night'}, mood:'quiet', threat:NEXT, title:['Har raat ek line','One line every night'],
      text:[
        ['Maa|Kal Papa ki barsi hai. Aath baje mandir. Do baar haan mat bolna, bas aa jaana.','Maa|It’s Papa’s prayers tomorrow. Temple, eight o’clock. Don’t say yes twice, just come.'],
        ['Papa ko gaye terah saal ho gaye. Tum aaj bhi har raat unhe ek line likhti ho.','He’s been gone thirteen years. You still write him one line every night.']],
      goal:['Aaj Papa ko kya likhogi?','What do you write to Papa tonight?'],
      spots:[H(17,68,['Chashma','His glasses'],null,{once:true, secret:true, say:['Chashma ekdum saaf hai. Maa roz ponchhti hain.','The glasses are spotless. Maa still cleans them every day.']})],
      actions:[
        A(['“Aaj haar gayi, Papa.”','“I lost today, Papa.”'],'tea2',{set:'c1_papa1', note:'papa'}),
        A(['“Maine uski maa se jhooth bola.”','“I lied to his mother.”'],'tea2',{set:'c1_papa2', note:'papa'}),
        A(['“Khat nahi hua tha. Main chup rahi.”','“It didn’t click. I said nothing.”'],'tea2',{set:'c1_papa3', note:'papa', if:'went'}),
        A(['“Main door khadi dekhti rahi.”','“I stood far off and watched.”'],'tea2',{set:'c1_papa4', note:'papa', if:'far'})]}),

    S('tea2',{time:'22:27', place:['Phone · Gate 2','Phone · Gate 2'], art:'wait', mood:'night', threat:NEXT, title:['Thandi chai','Cold tea'],
      text:[
        ['Abhishek|Ek hi cup liya tha. Thanda ho gaya. Phir bhi khada hoon.','Abhishek|I got one cup, like you said. It’s cold now. I’m still here.'],
        ['Mysa|Daksh nahi raha.','Mysa|Daksh is gone.'],
        ['Abhishek|…Main andar aa jaaun?','Abhishek|…Should I come in?']],
      variants:[
        {if:'stay', text:[
          ['Abhishek|Do cup. Dono thande. Tum aa rahi ho na?','Abhishek|Two cups. Both cold. You are coming, right?'],
          ['Mysa|Daksh nahi raha.','Mysa|Daksh is gone.'],
          ['Abhishek|…Main andar aa jaaun?','Abhishek|…Should I come in?']]},
        {if:['late','c1_home'], text:[
          ['Abhishek|Ek hi cup liya tha. Thanda ho gaya.','Abhishek|I got one cup, like you said. It’s cold now.'],
          ['Abhishek|Yahan ek cab khadi hai. Driver poochh raha hai, Daksh sahab kab aayenge.','Abhishek|There’s a cab here. The driver’s asking when Daksh sir is coming out.'],
          ['Mysa|Use bhej do. Woh nahi aayega.','Mysa|Send him away. He’s not coming.'],
          ['Abhishek|…Main andar aa jaaun?','Abhishek|…Should I come in?']]},
        {if:['stay','c1_home'], text:[
          ['Abhishek|Do cup. Dono thande. Tum aa rahi ho na?','Abhishek|Two cups. Both cold. You are coming, right?'],
          ['Abhishek|Aur yahan ek cab khadi hai. Driver poochh raha hai, Daksh sahab kab aayenge.','Abhishek|And there’s a cab here. The driver’s asking when Daksh sir is coming out.'],
          ['Mysa|Use bhej do. Woh nahi aayega.','Mysa|Send him away. He’s not coming.'],
          ['Abhishek|…Main andar aa jaaun?','Abhishek|…Should I come in?']]}],
      goal:['Pichhli baar tumne bulaya tha aur woh nahi aaya tha.','Last time you asked him to come, he didn’t.'],
      actions:[
        A(['“Haan. Aa jao.”','“Yes. Come.”'],'echo',{set:'c1_come', bond:{abhishek:1}}),
        A(['“Nahi. Bas phone mat kaatna.”','“No. Just don’t hang up.”'],'echo',{set:'c1_line'})]}),

    S('echo',{time:'22:28', place:['Court Room 6','Court Room 6'], art:'screen', mood:'still', threat:NEXT, title:['~Khata likh raha hai…','~Khata is typing…'],
      text:[['Abhishek|Theek hai. Phone kaan par rakho. Main bolta rahunga.','Abhishek|Okay. Keep the phone to your ear. I’ll keep talking.']],
      variants:[{if:'c1_come', text:[['Abhishek|Is baar gaadi mein nahi baithunga. Aa raha hoon.','Abhishek|I’m not sitting in the car this time. I’m on my way.']]}],
      goal:['Group mein kuch aa raha hai.','Something’s coming into the group.'],
      hints:[['Ye shabd tumne pehle bhi dekhe hain. 20:41 par.','You’ve seen these words before. At 20:41.'],['Laal button kheencho. Dekho kya hota hai.','Drag the red button. See what happens.']],
      play:{type:'c01_echo', tall:true, secrets:1, draft:DRAFT, wipe:['Mitane ke liye kheecho','Swipe to delete'], stuck:['Ye message tumhara nahi hai. Tum ise mita nahi sakti.','This isn’t your message. You can’t delete it.'], readers:['Kunal','Lata','Ratan','Narmada'], seen:['ne padh liya','has read it'], stamp:['MERA KYA HOGA','WHAT ABOUT ME'], lead:['20:41 · bheja nahi · darj','20:41 · not sent · recorded'], next:['Chhod do','Let go of it'], space:['Space bar par chhota sa naam likha hai: Khata. Naye keyboard ka naam.','There’s a tiny name on the space bar: Khata. That’s what the new keyboard is called.']},
      win:A(['Apni chat kholo','Open your own chat'],'after',{quiet:true, note:'draft', head:['Ye tumhare shabd hain','Those are your words'], learn:['Tumne ye line kisi ko nahi bheji thi. Phir bhi chaar logon ne padh li. Jo tum type karti ho, koi aur bhi dekh raha hai.','You never sent that line to anyone. Four people have just read it. Somebody else can see what you type.']})}),

    S('after',{time:'22:28', place:['Tumhari aur Daksh ki chat','Your chat with Daksh'], art:mychat({me:['Kal subah milkar baat karein?','Can we talk tomorrow morning?'], at:'21:17 ✓✓'}), mood:'tense', threat:NEXT, title:['Sabne padh liya','Everyone has read it'],
      text:afterText('c1_show','c1_line','c1_papa1'),
      variants:[
        ...['c1_show','c1_hide'].flatMap(a => ['c1_line','c1_come'].flatMap(b => Object.keys(PAPA).map(p => ({if:[a,b,p], text:afterText(a,b,p)})))),
        {if:'yes', art:mychat({me:['Likh do. Main saath chalungi.','Write it. I’ll come with you.'], at:'21:17 ✓✓'})},
        {if:'no', art:mychat({me:['Bhave se mat milo, Daksh.','Don’t go to Bhave, Daksh.'], at:'21:17 ✓✓'})},
        {if:'c1_silent', art:mychat({gone:['21:17 · yahan bhi kuch nahi hai','21:17 · nothing here either']})}],
      actions:[A(['Phone baj raha hai. Kadam.','Your phone’s ringing. It’s Kadam.'],'call22')]}),

    S('call22',{time:'22:29', place:['Phone · Inspector Kadam','Phone · Inspector Kadam'], art:{art:'vikrant',x:70,y:100,zoom:1.9,tint:'cold'}, mood:'tense', threat:NEXT, title:['Teen shabd','Three words'],
      play:kadamCall(true),
      variants:[{if:'c1_lied', play:kadamCall(false)}],
      actions:[
        A(['“Haan. Mere hain.”','“Yes. They’re mine.”'],'end',{set:'c1_owned', bond:{kadam:1}}),
        A(['Kuch mat bolo','Say nothing'],'end',{set:'c1_mum'})]}),

    S('end',{end:true, time:'22:29', place:['Kadam ki diary','Kadam’s notebook'], art:page(true,true), mood:'still', sfx:'paper', title:['Har line mein tum ho','You’re on every line'],
      text:[
        ['Kadam|Pehli baar aapne seedha jawab diya hai. Likh liya.','Kadam|First straight answer you’ve ever given me. Noted.'],
        ['Phir usne apna poora panna padhkar sunaya.','Then he reads you his whole page.'],
        ['Woh teen shabd ~Khata ke number se nahi aaye the. Group mein se kisi aur ne police ko bheje.','Those three words didn’t come from ~Khata’s number. Somebody else in that group sent them to the police.']],
      variants:[
        {if:'c1_mum', text:[
          ['Kadam|Chup rehna bhi likh raha hoon, Mysa ji.','Kadam|I’m writing down the silence too, Ms Sahay.'],
          ['Phir usne apna poora panna padhkar sunaya.','Then he reads you his whole page.'],
          ['Woh teen shabd ~Khata ke number se nahi aaye the. Group mein se kisi aur ne police ko bheje.','Those three words didn’t come from ~Khata’s number. Somebody else in that group sent them to the police.']]},
        {if:['c1_told','far'], art:page(true,false)},
        {if:['c1_lied','went'], art:page(false,true)},
        {if:['c1_lied','far'], art:page(false,false)}],
      next:['Kisne bheje woh teen shabd? Aur list se naam hatane ke teen niyam.','Who sent those three words? And the three rules for getting your name off the list.']})
  ]}
})
