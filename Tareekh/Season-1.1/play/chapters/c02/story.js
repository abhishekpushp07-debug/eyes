TAREEKH.chapter(2, ({S,A,H}) => {
  // ---------- pictures drawn in play.js, their words
  const deskArt = {draw:'c02_desk',menu:[['Kheer','Kheer'],['Basundi','Basundi']],pen:[['BABA','BABA'],['PEN','BRING ME'],['LAANA','A PEN']],lines:[
    ['Court Room 6 se. Group hai.','From Court Room 6. It’s a group.'],['Company ka number.','A company number.'],['Naam:','Name:']]}
  const onTv = o => ({draw:'c02_tv',bg:'showsf2',av:'K',live:['LIVE','LIVE'],name:['Kunal Sethi','Kunal Sethi'],sub:['phone par','on the phone'],strip:['“Daksh, ek baar aur”','“Daksh, once more”'],...o})
  // ---------- lines used in more than one variant
  const sameTent = [
    ['Kadam|ID yaani Ira Deshmukh. MS yaani aap. 18:03 par aapke office ne ek bottle li.','Kadam|ID is Ira Deshmukh. MS is you. At 18:03 your office took a bottle.'],
    ['Kadam|Kis se poochhun?','Kadam|Which of you do I ask?']
  ]
  const threeEnd = [
    ['Maa|Kiska phone hai, Mysu? Aath baje mandir jaana hai. Aaj Papa ki barsi hai.','Maa|Who is it, Mysu? We have the temple at eight. It’s thirteen years since Papa.']
  ]
  const dabbaEnd = [
    ['Mrs Raizada|Subah paanch baje haath apne aap chal pade. Daksh ka dabba ban gaya.','Mrs Raizada|At five this morning my hands just started. I’ve made Daksh’s lunch.'],
    ['Mrs Raizada|Ab kise doon, beta?','Mrs Raizada|Who do I give it to now, beta?']
  ]
  const kunalAt = morning => ({type:'chat',with:'kunal',lines:[
    ['~Khata ne Kunal ke naam ke aage waqt likha: 21:15.','~Khata has put a time next to Kunal’s name: 21:15.'],
    ['Kunal|waqt bhi de diya 😂','Kunal|even given me a time 😂'],
    ['Kunal ne ye message mita diya.','Kunal deleted this message.'],
    morning,
    ['Kunal|tv chaalu kar. daksh waala special','Kunal|put the tv on. that special about daksh'],
    ['Kunal|agle break ke baad mujhe live lenge','Kunal|they’re putting me on live after this break'],
    ['Kunal|yaar saans leta hoon toh bhi seeti baj rahi hai','Kunal|yaar i can hear a whistle every time i breathe']
  ]})
  const msLeft = (ira,kadam) => [ira,kadam,['MS tum ho. Kadam ne case file ka naya panna khola.','MS is you. Kadam turns to a clean page in the case file.']]
  const nineMinutes = first => [first,
    ['Kal shaam 17:59 se 18:08 tak Cam 4 ke saamne phool the. Nau minute Daksh ki peti kisi ne nahi dekhi.','Yesterday, from 17:59 to 18:08, flowers covered Cam 4. For nine minutes nobody saw Daksh’s crate.'],
    ['Un nau minute ki ek parchi mili hai.','There’s one slip from those nine minutes.']]
  // Ratan, round two. He slips on a number nobody gave him.
  const slipOfTongue = biscuit => ({type:'confront',who:'ratan',stamp:['TEEN?','THREE?'],art:{art:'cuttings',x:100,y:0,zoom:3.2,tint:'cold'},lines:[
      {t:['Kunal ne bheja hoga. Raat bhar jaagta hai woh.','It’ll have been Kunal. He’s up all night, that one.'],press:['Mysa|Kunal full stop nahi lagata. Us message mein tha.\nRatan uncle|Achha? Main itna dhyaan nahi deta, beta.','Mysa|Kunal never uses a full stop. That message had one.\nRatan uncle|Did it? I don’t notice such things, beta.']},
      {t:['Kadam se main khud baat kar lunga. Tum chinta mat karo.','I’ll talk to Kadam myself. Don’t you worry.'],press:['Ratan uncle|Police waale mujhe jaante hain, beta. Ek phone ka kaam hai.','Ratan uncle|The police know me, beta. It only takes one phone call.']},
      {t:['Aur darr kis baat ka? Teen shabd se koi jail nahi jaata.','What’s there to be scared of? Nobody goes to jail over three words.'],press:['Ratan uncle|Main toh himmat de raha hoon, beta.','Ratan uncle|I’m only trying to cheer you up, beta.']},
      {t:['Main naraaz nahi hoon. Tum mere Yash ki umar ki ho.','I’m not angry with you. You’re my Yash’s age.'],press:['Ratan uncle|Woh hota toh tumhari taraf se mujhse ladta.','Ratan uncle|If he were here he’d be taking your side against me.']}],
      lie:2,cards:['threewords','group','menu','bait'],proof:['bait','threewords'],
      wrong:{
        group:['Ratan uncle|Haan, padhi thi. Abhi toh bola maine.','Ratan uncle|Yes, I read it. I just told you so.'],
        menu:['Ratan uncle|Company ka number? Meri company mein chaalis log hain. Kisi ka bhi haath lag sakta hai.','Ratan uncle|A company number? I have forty people working for me. It could be any of them.']},
      miss:['Ratan uncle ne chai mein biscuit duboya. Kaunsi baat unhe kisi ne batayi hi nahi thi?','Ratan uncle dips a biscuit. What did he say that nobody ever told him?'],
      win:[
        ['Mysa|Maine likha tha, poora message. “Teen” aapko kisne bataya?','Mysa|I wrote, the whole message. Who told you it was three words?'],
        biscuit,
        ['Ratan uncle|Yash ne tumhe likha tha. Tumne padha aur chup rahi. Tumne likha. Maine padha aur aage bhej diya.','Ratan uncle|My boy wrote to you. You read it and kept quiet. You wrote something. I read it and passed it on.']]})
  const mahimAsk = first => ({type:'chat',with:'kunal',lines:[
    ...first,
    ['Kunal|ek baat poochhun','Kunal|can i ask you something'],
    ['Kunal|meri file mein mahim ka koi pata hai kya','Kunal|is there a mahim address in my file'],
    ['Mysa|Kiska?','Mysa|Whose?'],
    ['Kunal|us aadmi ki wife ka','Kunal|that man’s wife'],
    ['Kunal|bas darwaaze tak jaana hai. ek baar','Kunal|i just want to go as far as her door. once'],
    ['Kunal|rehne de 😂','Kunal|forget it 😂']
  ]})
  const waysOut = mine => ({type:'sort',left:['Katega','Comes off'],right:['Nahi katega','Stays on'],cards:[
    {t:['Kunal Kadam ko phone par sab sach bata de','Kunal tells Kadam the whole truth on the phone'],side:'right',why:['Bola hai, likha nahi. Raseed bhi nahi.','He said it. He didn’t write it. No receipt either.']},
    {t:['Kunal likh ke police ko de aur raseed le','Kunal writes it, hands it to the police, gets a receipt'],side:'left',why:['Teeno cheezein hain. Niyam yahi maangta hai.','All three are there. That’s what the rule asks for.']},
    mine,
    {t:['Lata saabit kare ki woh begunaah hai','Lata proves she’s innocent'],side:'left',why:['Niyam ka doosra hissa: begunaahi ka saboot.','The second half of the rule: proof of innocence.']},
    {t:['Kunal sab likh ke Mysa ko de de','Kunal writes it all down and gives it to you'],side:'right',why:['Tum vakeel ho, police nahi.','You’re a lawyer, not the police.']},
    {t:['Daksh ne kaha tha, “poora sach likhkar dunga”','Daksh had said, “I’m giving her the whole truth, in writing”'],side:'right',why:['Kaha tha. Likha nahi tha.','He said he would. He hadn’t written it.']}]})
  // Rule three, tried on the player's own mouth. Every line is what this player really said.
  const SAID = {
    delay:[['22 Feb, Daksh ko: “Kal subah milkar baat karein?”','22 Feb, to Daksh: “Can we talk tomorrow morning?”'],['Ye jhooth nahi tha. Tumne ek din maanga tha. Daksh ke paas ek din nahi tha.','That wasn’t a lie. You asked for one more day. Daksh didn’t have one.']],
    yes:[['22 Feb, Daksh ko: “Likh do. Main saath chalungi.”','22 Feb, to Daksh: “Write it. I’ll come with you.”'],['Ye jhooth nahi tha. Bas bhejne mein 36 minute lage. Daksh ek kaagaz door tha.','That wasn’t a lie. It just took you 36 minutes to send. Daksh was one sheet of paper away.']],
    no:[['22 Feb, Daksh ko: “Bhave se mat milo.”','22 Feb, to Daksh: “Don’t go to Bhave.”'],['Ye jhooth nahi tha. Ye darr tha. Daksh ek kaagaz door tha.','That wasn’t a lie. That was fear. Daksh was one sheet of paper away.']],
    lie:[['06:49, Maa ko: “Court ka kaam hai.”','06:49, to Maa: “It’s court work.”'],['Jhooth tha. Par Maa accused nahi hai. Aur unhone pakad liya.','It was a lie. But Maa’s no accused. And she caught you.']],
    truth:[['06:49, Maa ko: “Police ne bulaaya hai.”','06:49, to Maa: “The police want to see me.”'],['Ye sach tha. Aaj ka pehla.','That was true. Your first of the day.']],
    named:[['10:40, Kadam ko: “Ratan Bhatia.”','10:40, to Kadam: “Ratan Bhatia.”'],['Ye sach tha. Aur Kadam ko pehle se pata tha.','That was true. And Kadam already knew.']],
    dodge:[['10:40, Kadam ko: “Abhi kuch nahi kahungi.”','10:40, to Kadam: “I won’t comment yet.”']],
    ignored:[['10:40, Kadam ko: (koi jawab nahi)','10:40, to Kadam: (no reply)']]}
  const ownWords = (daksh,maa,kadam) => { const hid = kadam !== 'named', why = {1:SAID[daksh][1],2:SAID[maa][1],3:['Jhooth tha. Par pakadne ke liye, bachaane ke liye nahi.','It was a lie. But it was to catch someone, not to protect them.']}; if (!hid) why[4] = SAID[kadam][1]
    return {type:'line',need:hid ? 2 : 1,ok:hid ? [0,4] : [0],why,desk:{art:'c02_lakdi',x:0,y:80,tint:'night'},paper:{style:'diary',hand:true,head:['Maine kya kya kaha','What I said'],lines:[
      ['2012, court mein: “Mera client begunaah hai.”','2012, in court: “My client is innocent.”'],SAID[daksh][0],SAID[maa][0],['09:41, Ratan uncle ko: “Poora message hai.”','09:41, to Ratan uncle: “He’s got the whole message.”'],SAID[kadam][0]]},
      miss:['Ye niyam teen se nahi judta.','Rule three doesn’t cover that one.']} }
  const everyDay = ['delay','yes','no'].flatMap(d => ['lie','truth'].flatMap(m => ['named','dodge','ignored'].map(k => ({if:[d,'c2_'+m,'c2_'+k],play:ownWords(d,m,k),...k === 'named' ? {} : {
    text:[
      ['~Khata|3. Accused ko bachaane ke liye jhooth bologe, toh tumhara naam bhi likha jaayega.','~Khata|3. Lie to protect an accused and your name goes on too.'],
      ['~Khata|Aaj 10:40. Kadam ne poochha, kisne bheja. Mysa Sahay chup rahi. Darj.','~Khata|Today, 10:40. Kadam asked who sent it. Mysa Sahay kept quiet. Recorded.'],
      ['Kunal|mysa? kiske liye chup rahi','Kunal|mysa? kept quiet for who']],
    goal:['Teesra niyam tumne do baar toda. Dono line dhoondho.','You’ve broken rule three twice. Find both lines.'],
    hints:[['Do cheezein ek saath chahiye: jhooth ho, aur kisi accused ke liye ho.','It has to be both: a lie, and for an accused.'],['Ek 2012 ki hai. Ek aaj 10:40 ki. Kadam ne seedha poochha tha, aur tum jaanti thi.','One is from 2012. One is from 10:40 today. Kadam asked you straight, and you knew.']]}}))))
  const shouldI = last => ({type:'chat',with:'kunal',head:['Kunal (raat ko mat uthana)','Kunal (don’t pick up at night)'],lines:[
    ['Ab Kunal sirf tumhe likh raha hai.','Kunal is writing only to you now.'],
    ['Kunal|toh bolna kaafi nahi. likhna padega','Kunal|so saying it isn’t enough. i have to write it'],
    ['Kunal|main likhunga toh 2012 khulega. tera license bhi jaayega na','Kunal|if i write it 2012 comes out. you’d lose your licence too right'],
    last,
    ['Kunal|bol na. likh doon kya','Kunal|so tell me. should i write it']]})
  const nameLost = first => ({type:'c02_naam',tall:true,sec:60,
    blank:['Patni ka naam','Wife’s name'],leave:['Khaali chhod do','Leave it blank'],
    places:[
      {id:'file',t:['2012 ki file','The 2012 file'],
        paper:{style:'court',head:['2012  Kunal Sethi  Mahim','2012  Kunal Sethi  Mahim'],mark:[2],lines:[
          ['Judge: V. S. Rege','Judge: V. S. Rege'],
          ['Sarkari vakeel: Nandini Bhave','Prosecutor: Nandini Bhave'],
          ['Bachaav ki vakeel: Mysa Sahay','For the defence: Mysa Sahay'],
          ['Unki patni bahar baithi thi. Andar nahi bulaya gaya.','His wife waited outside. She was not called in.']]},
        say:['Tumhara naam saaf likha hai. Uska nahi. Bas “unki patni”.','Your name is there, clear as day. Hers isn’t. Just “his wife”.']},
      {id:'philo',t:['Philo ka message, 20:58','Philo’s message, 20:58'],lines:[first,
        ['Philo|Har panne par “unki patni” hi likha hai, madam. Naam kisi ne nahi likha.','Philo|Every page says “his wife”, madam. Nobody wrote down her name.']]},
      {id:'court',t:['Us din ka court','That day in court'],art:{art:'view08_1',x:26,y:60,zoom:1.22,tint:'sepia'},
        say:['Bahar isi bench par ek aurat baithi thi. Tum uske paas se nikal gayi. Dekha nahi.','A woman sat on this bench outside. You walked straight past. You didn’t look.']}],
    doubt:[
      ['“{x}”? Ye toh main bana rahi hoon.','“{x}”? I’m only making that up.'],
      ['“{x}” ho sakta hai. Koi bhi naam ho sakta hai.','It could be “{x}”. It could be anything.'],
      ['“{x}” mujhe kisne bataya? Kisi ne nahi.','“{x}”. Who told me that? Nobody did.']],
    sum:[['File mein: “unki patni”','In the file: “his wife”'],['Philo ke paas: “unki patni”','From Philo: “his wife”'],['Court mein: khaali bench','In court: an empty bench']],
    almost:['Kunal likh raha hai…','Kunal is typing…'],stop:['Kunal ne likhna band kar diya.','Kunal has stopped typing.']})
  const lastChat = (kunal,papa) => ({type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],wait:1200,lines:[
    ['~Khata|Sawaal baaki. Darj.','~Khata|Question not answered. Recorded.'],
    ...kunal,
    ['23:42','23:42'],
    ...papa,
    ['~Khata|Papa ko, 24 February 2016. “Aaj maine kuch poochha hi nahi.”','~Khata|To Papa, 24 February 2016. “Today I didn’t ask a thing.”'],
    ['Dono line tumne sirf Papa ko likhi thi. Aur keyboard toh 14:20 par hat gaya tha.','You only ever sent those lines to Papa. And the keyboard came off at 14:20.']
  ]})
  const wrote = [
    ['Kunal|main likhne baitha tha. pehli line mein hi atak gaya','Kunal|i sat down to write it. got stuck on the first line'],
    ['Kunal|uska naam mujhe bhi nahi pata','Kunal|i don’t know her name either']]
  const waited = [
    ['Kunal|mysa? tujhe toh pata hoga na','Kunal|mysa? you know it though right'],
    ['Kunal|mysa','Kunal|mysa']]
  const papa1 = [
    ['~Khata|Papa ko, aaj 22:54. “Aapka ek saal aur le liya.”','~Khata|To Papa, tonight, 22:54. “I got you one more year.”'],
    ['Kunal|ye tune likha hai??','Kunal|did you write this??']]
  const papa2 = [
    ['~Khata|Papa ko, aaj 22:54. “Kunal ko nahi bacha paayi toh?”','~Khata|To Papa, tonight, 22:54. “What if I can’t save Kunal?”'],
    ['Kunal|ye mere baare mein hai na','Kunal|that’s about me isn’t it']]
  const papa3 = [
    ['~Khata|Papa ko, aaj 22:54. “Ek naam yaad nahi aa raha, Papa.”','~Khata|To Papa, tonight, 22:54. “There’s a name I can’t remember, Papa.”'],
    ['Kunal|toh tujhe bhi nahi pata','Kunal|so you don’t know either']]

  return {
  title:['Teen niyam','Three rules'], date:['Budhvaar, 23 February','Wednesday, 23 February'],
  cover:{art:'view02_2'}, hook:['Kadam ke paas tumhare teen shabd hain. Tumne woh kabhi bheje hi nahi.','Kadam has three of your words. You never sent them.'],
  threat:{label:['~Khata ka sawaal','~Khata’s question'],time:'23:40'},
  recap:[
    ['Tum Mysa ho, vakeel. ~Khata naam ke ek number ne chhe logon ki list bheji. Har naam ke aage ek tareekh. Aakhri naam tumhara hai.','You are Mysa, a lawyer. A number called ~Khata sent a list of six people. Each name has a date. The last name is yours.'],
    ['Pehla naam Daksh ka tha, tumhara purana client. Kal raat ek shaadi mein uski maut ho gayi. Uski bottle badli gayi thi.','First on it was Daksh, an old client of yours. Last night he died at a wedding. Someone had switched his water bottle.'],
    ['20:41 par tumne gusse mein use ek line likhi aur mita di. 22:28 par ~Khata ne wahi line group mein daal di.','At 20:41 you typed him an angry line, then deleted it. At 22:28 ~Khata posted that same line in the group.']],
  line:[['06:48',['Kadam ka phone','Kadam calls']],['09:30',['Chaar log','Four people']],['12:00',['Tent ki parchi','The tent slip']],['16:41',['Kunal ka waqt','Kunal’s time']],['22:54',['Teen niyam','Three rules']]],
  defaults:{RIG:true,went:true,sleep:true,stay:true,delay:true},
  keep:['c2_promise','c2_write','c2_wait','c2_dabba'],
  people:[
    {id:'kunal',names:['Kunal Sethi','Kunal'],name:'Kunal Sethi',say:['singer, list mein doosra','singer, second on the list'],about:['Singer. 2012 ke case mein tumne use bachaya tha. Darta hai toh mazaak karta hai. List mein doosra naam: 25 February.','A singer. You got him off in 2012. He jokes when he’s scared. Second on the list: 25 February.']},
    {id:'producer',names:['Producer'],name:['Producer','Producer'],say:['TV channel se','from the TV channel'],about:['Daksh waale TV special ki producer.','She is producing the TV special about Daksh.']}
  ],
  evidence:{
    threewords:{title:['Kadam ke paas teen shabd','What Kadam has: three words'],text:['“Mera kya hoga.” 22 February, 22:29, anjaan number se. End mein full stop hai. Baaki line usme nahi hai.','“What about me.” 22 February, 22:29, from an unknown number. It ends with a full stop. The rest of your line isn’t there.'],art:'phoneVikrant'},
    group:{title:['Court Room 6, 22:28','Court Room 6, 22:28'],text:['~Khata ne tumhari poori mitayi hui line group mein daali. Kunal, Lata, Ratan uncle aur Revaa ne padhi.','~Khata posted your whole deleted line in the group. Kunal, Lata, Ratan uncle and Revaa all read it.'],art:'phoneMysa'},
    menu:{title:['Kadam ka kaagaz, ulta padha','Kadam’s paper, read upside down'],text:['“Court Room 6 se. Group hai.” “Company ka number.” Bhejne waale ka naam chai ke glass ke neeche tha.','“From Court Room 6. It’s a group.” “A company number.” The sender’s name was under a glass of tea.'],art:'view02_2'},
    bait:{title:['Tumhara jaal: “poora message”','Your trap: “the whole message”'],text:['Tumne Ratan uncle aur Revaa ko likha ki Kadam ke paas poora message hai. Sach ye hai ki uske paas sirf teen shabd hain.','You told Ratan uncle and Revaa that Kadam has the whole message. The truth is, he only has three words of it.'],art:'phoneMysa'},
    old3:{title:['24 February 2016','24 February 2016'],text:['2016 ke case mein Ratan uncle kuch batana chahte the. Tumne likha: “Mujhe mat batao.”','During the 2016 case Ratan uncle wanted to tell you something. You wrote: “Don’t tell me.”'],art:'cuttings'},
    slip:{title:['Tent ki khidki ki parchi','The slip from the tent window'],text:['DR ONLY, 1 paani, 18:03:40. Raju ne likhi. Office: ID / MS. Lene waale ka naam khaali hai.','DR ONLY, 1 water, 18:03:40. Raju wrote it. Office: ID / MS. No name for who took it.'],art:'tent'},
    count:{title:['Ek bottle zyaada','One bottle too many'],text:['12 aayi, 2 nikli. 10 honi chahiye thi. 19:30 par 11 thi. Ek bottle beech mein andar aayi.','12 came in, 2 went out. There should have been 10. At 19:30 there were 11. One bottle had come in.'],art:'crate1'},
    hand:{title:['Cam 4, phoolon ke beech','Cam 4, between the flowers'],text:['18:03:39 se 18:03:41. Ek haath khidki se bottle andar laata hai aur Daksh ki peti mein rakhta hai. Safed aasteen. Ungliyon ke beech neela pen.','18:03:39 to 18:03:41. A hand brings a bottle in through the window and puts it in Daksh’s crate. A white sleeve. A blue pen between the fingers.'],art:{draw:'c02_hand'}},
    keyboard:{title:['Office ka keyboard','The office keyboard'],text:['Jo tum type karti thi, mitane ke baad bhi save hota tha. Ek copy phone par, ek office ke computer par. 14:20 par hata diya.','It saved what you typed, even after you deleted it. One copy on the phone, one on the office computer. Removed at 14:20.'],art:'phoneAbhishek'},
    road:{title:['Kunal ka voice note, 20:14','Kunal’s voice note, 20:14'],text:['Kehta hai ghar par hai. Peeche bhaari truck hai aur angoothi do baar bajti hai. Woh kisi badi sadak par tha.','He says he’s at home. Behind him there’s a heavy truck, and his ring taps twice. He was out by a big road.'],art:'phoneMysa'},
    rules:{title:['Teen niyam','The three rules'],text:[
      '1. Tareekh nahi badlegi.\n2. Apna gunaah police ko likh ke do aur raseed lo, ya begunaahi ka saboot do. Naam kat jaayega.\n3. Accused ko bachaane ke liye jhooth bologe, toh tumhara naam bhi likha jaayega.',
      '1. The date does not change.\n2. Write down what you did, give it to the police and get a receipt, or prove you’re innocent. The name comes off.\n3. Lie to protect an accused and your name goes on too.'],art:'screen'}
  },
  questions:[
    {q:['Mahim mein jo mara, uski patni ka naam kya hai?','What is the name of the Mahim man’s wife?'],from:'naam'},
    {q:['Keyboard hat gaya tha. Phir ~Khata ne Papa ki chat kaise padhi?','The keyboard was gone. So how did ~Khata read your chat with Papa?'],from:'last'},
    {q:['Raat ko Kunal akela kahaan jaata hai?','Where does Kunal go alone at night?'],from:'note'},
    {q:['18:03 waala haath kiska tha, aur bottle kisne rakhwayi?','Whose hand was it at 18:03, and who wanted that bottle there?'],from:'prove'},
    {q:['2016 mein Ratan uncle tumhe kya batana chahte the?','What did Ratan uncle want to tell you in 2016?'],from:'oldthree'},
    {q:['Kadam ko tumhare teen shabd kisne bheje?','Who sent Kadam your three words?'],from:'three',to:'oldthree',a:['Ratan uncle ne. Court Room 6 group se kaat ke.','Ratan uncle. He cut them out of the Court Room 6 group.']},
    {q:['Tumhari mitayi hui line ~Khata tak kaise pahunchi?','How did ~Khata get the line you deleted?'],from:'three',to:'p4',a:['Office ke keyboard se. Woh mitaya hua text bhi save karta tha.','Through the office keyboard. It saved deleted text as well.']},
    {q:['Peti mein ek bottle zyaada kahaan se aayi?','Where did the extra bottle in the crate come from?'],from:'genda',to:'prove',a:['18:03 par tent ki khidki se. Kisi ne haath badha ke andar rakhi.','Through the tent window at 18:03. A hand reached in and put it there.']},
    {q:['~Khata 23:40 par kya poochhega?','What will ~Khata ask at 23:40?'],from:'exam',to:'naam',a:['Mahim mein jo mara, uski patni ka naam.','The name of the wife of the man who died at Mahim.']}
  ],
  scenes:[
  // ==================== 1 · TEEN LAFZ
  S('p1',{part:1,at:0,time:'06:48',threat:null,art:{art:'line',x:84,y:78,zoom:1.55,tint:'dawn'},mood:'still',jump:['Agli subah','The next morning'],title:['Teen shabd','Three words'],
    ask:['Tumhari mitayi hui line police ko kisne di?','Who gave the police the line you deleted?'],
    text:[
      ['Kal raat ek shaadi mein tumhara client Daksh mara. ~Khata ki list mein pehla naam uska tha. Aakhri naam tumhara hai: 9 March.','Your client Daksh died at a wedding last night. His was the first name on ~Khata’s list. The last one is yours: 9 March.'],
      ['20:41 par tumne Daksh ko ek line likhi, phir mita di. Uske teen shabd ab police ke paas hain.','At 20:41 you typed Daksh a line, then deleted it. Now the police have three words of it.'],
      ['Subah ke 06:48 hue hain. Phone par Inspector Kadam hai.','It’s 06:48 in the morning. Inspector Kadam is on the phone.']],
    actions:[A(['Phone uthao','Answer it'],'call1')]}),
  S('call1',{time:'06:48',threat:null,place:['Dadar / Tumhara ghar','Dadar / Your flat'],art:{art:'dadar',x:50,y:60,tint:'dawn'},mood:'still',title:['“Ek sawaal hai.”','“One question.”'],
    goal:['Kadam sab likh raha hai. Kya bologi?','Kadam is writing it all down. What do you say?'],
    play:{type:'call',with:'kadam',lines:[
      ['Kadam|06:48. Raat waale teen shabd. “Mera kya hoga.” Baat adhuri reh gayi thi.','Kadam|06:48. Last night’s three words. “What about me.” We weren’t finished.'],
      ['Mysa|Itni subah, Inspector?','Mysa|This early, Inspector?'],
      ['Kadam|Ek sawaal. Bas itna hi likha tha?','Kadam|One question. Was that all you wrote?']]},
    timer:{sec:20,say:['Kadam chup hai','Kadam is waiting'],goto:'three',set:'c2_silent'},
    actions:[
      A(['“Haan. Bas itna hi.”','“Yes. That was all.”'],'three',{set:'c2_denied'}),
      A(['“Nahi. Line lambi thi. Kisi ne kaati hai.”','“No. There was more. Someone cut it.”'],'three',{set:'c2_admitted',bond:{kadam:1}})]}),
  S('three',{time:'06:49',threat:null,place:['Dadar / Tumhara ghar','Dadar / Your flat'],mood:'tense',
    art:{draw:'c02_phone',tone:'khaki',bg:'phoneVikrant',at:'06:49',av:'?',head:['Anjaan number','Unknown number'],sub:['Kadam ka phone','On Kadam’s phone'],lines:[['*22 February, 22:29','*22 February, 22:29'],['Mera kya hoga.','What about me.']]},
    title:['Neeche gaadi khadi hai.','There’s a car downstairs.'],
    text:[['Kadam|“Bas itna hi.” Likh liya. Aath baje Juhu. Gaadi neeche khadi hai.','Kadam|“That was all.” Noted. Eight o’clock, Juhu. The car is downstairs.'],...threeEnd],
    variants:[
      {if:'c2_admitted',text:[['Kadam|Kaati hai. Yaani kaatne waala bhi koi hai. Aath baje Juhu. Gaadi neeche khadi hai.','Kadam|Someone cut it. So there is a someone. Eight o’clock, Juhu. The car is downstairs.'],...threeEnd]},
      {if:'c2_silent',text:[['Kadam|Bees second chup rahi aap. Likh liya. Aath baje Juhu. Gaadi neeche khadi hai.','Kadam|Twenty seconds of silence. Noted. Eight o’clock, Juhu. The car is downstairs.'],...threeEnd]}],
    goal:['Neeche police ki gaadi hai. Maa ko kya bologi?','There’s a police car downstairs. What do you tell Maa?'],
    actions:[
      A(['“Court ka kaam hai, Maa. Aap chali jaiye.”','“Court work, Maa. You go on without me.”'],'dabba',{set:'c2_lie'}),
      A(['“Police ne bulaaya hai, Maa. Dariye mat.”','“The police want to see me, Maa. Don’t be scared.”'],'dabba',{set:'c2_truth'})]}),
  S('dabba',{time:'07:20',threat:null,place:['Police ki gaadi / Juhu ke raaste mein','Police car / On the way to Juhu'],art:{art:'objP0204',x:50,y:42,zoom:1.12},mood:'still',title:['Daksh ka dabba','Daksh’s lunch'],
    text:[['Mrs Raizada|Raat ko tumhara phone aaya tha. Main so rahi thi. Tumne hi kaha tha, so jaiye.','Mrs Raizada|You rang last night. I was asleep. You were the one who told me to sleep.'],...dabbaEnd],
    variants:[{if:'awake',text:[['Mrs Raizada|Achha hua tumne khud bataya. Kisi aur se sunti toh maanti nahi.','Mrs Raizada|I’m glad I heard it from you. From anyone else I wouldn’t have believed it.'],...dabbaEnd]}],
    goal:['Unhone abhi ye photo bheji hai. Kya jawab dogi?','She has just sent you this photo. What do you write back?'],
    spots:[H(49,11,['Rumaal','Handkerchief'],null,{secret:true,say:['Rumaal ke kone par dhaage se ek chhota “D” bana hai. Bachpan ka hoga.','There’s a small “D” stitched into the corner of the handkerchief. From when he was little.']})],
    actions:[
      A(['“Mujhe de dijiye. Khaali karke lautaungi.”','“Give it to me. I’ll bring it back empty.”'],'exam',{set:'c2_dabba'}),
      A(['“Aaj aap kha lijiye, Aunty. Please.”','“You eat it today, Aunty. Please.”'],'exam',{set:'c2_nodabba'})]}),
  S('exam',{time:'07:34',place:['Juhu / Police chauki ke bahar','Juhu / Outside the police chowky'],art:{art:'view02_1',x:30,y:55,zoom:1.15},sfx:'buzz',mood:'tense',title:['Aaj raat, 23:40','Tonight, 23:40'],
    play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[
      ['~Khata|Aaj raat 23:40. Mysa Sahay se ek sawaal.','~Khata|Tonight, 23:40. One question for Mysa Sahay.'],
      ['~Khata|Jawab na aaya, toh Mysa Sahay ka likha kuch aur padha jaayega.','~Khata|If no answer comes, something else Mysa Sahay wrote will be read out.'],
      ['Kunal|exam hai kya 😂','Kunal|is this an exam 😂'],
      ['Kunal|sir syllabus toh bata do','Kunal|sir at least tell us the syllabus'],
      ['Revaa|Counsel. Do study.','Revaa|Counsel. Do study.']]},
    goal:['Group mein kuch likhogi?','Do you write anything in the group?'],
    actions:[
      A(['“Abhi poochho.”','“Ask me now.”'],'face',{set:'c2_dared'}),
      A(['Kuch mat likho. Andar jao.','Write nothing. Go inside.'],'face',{set:'c2_kept'})]}),
  S('face',{time:'07:50',place:['Juhu / Police chauki','Juhu / Police chowky'],art:{art:'vikrant',x:39,y:20,zoom:3,tint:'cold'},mood:'tense',title:['Kadam tumhara chehra dekh raha hai.','Kadam is watching your face.'],
    text:[
      ['Kadam|Kal 20:40 par maine likha tha: “Sahay. Phone. Chehra badla.”','Kadam|At 20:40 last night I wrote: “Sahay. Phone. Face changed.”'],
      ['Kadam|Ab ye teen shabd dheere padhunga. Aap bas baithiye.','Kadam|Now I’ll read these three words. Slowly. You just sit there.']],
    goal:['Ungli apni nabz par rakho. Har shabd par woh bhaagegi. Chhodna mat.','Finger on your pulse. It’ll jump at every word. Don’t lose it.'],
    hints:[['Laal gole par ungli rakho aur uske saath saath chalo.','Put your finger on the red dot and go where it goes.'],['Naya shabd aate hi nabz uchhalti hai. Usi pal dhyaan se.','It jumps the moment a new word lands. That’s when to be careful.']],
    play:{type:'c02_nabz',tall:true,each:2.4,words:[['MERA','WHAT'],['KYA','ABOUT'],['HOGA.','ME.']],
      tip:['Ungli yahan rakho','Put your finger here'],buzz:['Bag mein phone baj raha hai. Mat dekho.','Your phone’s buzzing in your bag. Don’t look.'],
      slip:['Nabz chhoot gayi. Kadam ka pen chala. Woh ye shabd phir se padhega.','You lost it. Kadam’s pen moved. He’ll read that word again.']},
    win:A(['Saans chhodo','Breathe out'],'own',{note:'threewords',learn:['Kadam ne poori line nahi dekhi. Woh “Daksh, tum ye nahi karoge” se shuru hoti hai. Use woh mil gayi, toh shak tum par jaayega.','Kadam hasn’t seen the whole line. It starts with “Daksh, you can’t do this.” If he gets that, he’ll suspect you.']})}),
  S('own',{time:'07:58',place:['Juhu / Police chauki','Juhu / Police chowky'],art:{art:'view02_2',x:34,y:40,zoom:1.3},mood:'tense',title:['Line ka baaki hissa','The rest of the line'],
    text:[
      ['Kadam|20:40, aap Daksh ka message sunti hain. 20:41, aap ye likhti hain. 22:12, woh nahi raha.','Kadam|20:40, you listen to a message from Daksh. 20:41, you write this. 22:12, he’s dead.'],
      ['Kadam|“Mera kya hoga.” Isse pehle kya likha tha?','Kadam|“What about me.” What came before it?'],
      ['Bataogi toh file mein jaayega. Mana karogi toh woh phone lega.','Tell him and it goes in the file. Refuse and he takes your phone.']],
    variants:[{if:'c2_denied',text:[
      ['Kadam|06:48 par aapne kaha, “Bas itna hi.” “Mera kya hoga” se koi baat shuru nahi karta.','Kadam|06:48, you say, “That was all.” Nobody starts a sentence with “What about me.”'],
      ['Kadam|Isse pehle kya likha tha?','Kadam|What came before it?'],
      ['Bataogi toh file mein jaayega. Mana karogi toh woh phone lega.','Tell him and it goes in the file. Refuse and he takes your phone.']]}],
    goal:['Kya maanogi?','What do you admit?'],
    timer:{sec:25,say:['Kadam ka pen ruka hai','Kadam’s pen is waiting'],goto:'nophone',set:'c2_phone'},
    actions:[
      A(['“Usse pehle bhi kuch tha. Suniye…”','“There was something before it. Listen…”'],'kcall',{set:'c2_owned',bond:{kadam:1}}),
      A(['“Phone le lijiye. Lock main nahi kholungi.”','“Take my phone. I’m not unlocking it.”'],'nophone',{set:'c2_phone'})]}),
  S('kcall',{time:'08:06',place:['Juhu / Police chauki','Juhu / Police chowky'],art:{art:'phoneVikrant',x:55,y:50,zoom:1.3},mood:'still',title:['Jawab se pehle Kunal ka phone aa gaya.','Kunal rings before you can finish.'],
    play:{type:'call',with:'kunal',lines:[
      ['Kunal|mysa tu zinda hai na','Kunal|mysa you’re alive right'],
      ['Mysa|Police chauki mein hoon. Tu speaker par hai.','Mysa|I’m at the police chowky. You’re on speaker.'],
      ['Kunal|arre. namaste sir. main bhi accused hoon. purana waala','Kunal|oh. hello sir. i’m an accused too. an older model'],
      ['Kadam|08:06. Raat ko kahaan the?','Kadam|08:06. Where were you last night?'],
      ['Kunal|ghar pe sir. subah doodh waale se bhi id maangi maine','Kunal|at home sir. this morning i made the milkman show me his id'],
      ['Kunal|mysa, parso mera number hai na. kisi ko bolna mat, darr lag raha hai','Kunal|mysa, i’m up the day after tomorrow. don’t tell anyone but i’m scared'],
      ['Kunal|speaker par hoon na. achha','Kunal|i’m still on speaker aren’t i. okay']]},
    actions:[A(['“Darwaaza band rakh. Shaam ko phone karti hoon.”','“Keep your door locked. I’ll ring you this evening.”'],'desk',{bond:{kunal:1}})]}),
  S('nophone',{time:'08:02',place:['Juhu / Police chauki','Juhu / Police chowky'],art:{draw:'c02_phone',mode:'call',tone:'cold',bag:true,bg:'view02_2',at:'08:02',av:'K',head:['Kunal','Kunal'],sub:['Phone aa raha hai','Incoming call']},sfx:'buzz',mood:'tense',title:['Phone ab Kadam ke paas hai.','Kadam has your phone now.'],
    text:[
      ['Kadam|Lock court khulwayega. Tab tak ek ghanta ye mere paas.','Kadam|The court can deal with the lock. I’ll keep it for an hour.'],
      ['Plastic ke bag mein screen jalti hai. Kunal. Band. Phir Kunal.','Inside the plastic bag the screen lights up. Kunal. It stops. Kunal again.'],
      ['Kadam|List mein doosra naam yahi hai na?','Kadam|He’s the second name on the list, isn’t he?']],
    goal:['Phone baj raha hai. Tum use chhoo nahi sakti.','It’s ringing. You’re not allowed to touch it.'],
    actions:[
      A(['“Aap utha lijiye. Woh akela hai.”','“You answer it. He’s all alone.”'],'desk',{set:'c2_kadamrang'}),
      A(['Chup raho. Yahan har baat likhi jaati hai.','Say nothing. Everything goes on paper here.'],'desk',{set:'c2_missed'})]}),
  S('desk',{time:'08:20',place:['Juhu / Kadam ki mez','Juhu / Kadam’s desk'],art:deskArt,sfx:'door',mood:'tense',title:['Kadam bahar gaya hai.','Kadam has stepped out.'],
    text:[
      ['Kadam|Kisne bheja, ye pata chale toh mujhe bataiyega.','Kadam|If you find out who sent it, you’ll tell me.'],
      ['Gawde use bahar bulati hai. Mez par uska kaagaz khula reh gaya. Tumhari taraf se ulta.','Gawde calls him outside. His notes are still lying on the desk. From where you sit, they’re upside down.']],
    goal:['Ungli phero aur ulta likha hua padho. Do kaam ki baatein dhoondho.','Move your finger over it and read upside down. Find two things that matter.'],
    hints:[['Kaagaz ke upar waale hisse par dheere ungli phero.','Move slowly over the upper part of the paper.'],['Ek line “Court Room 6” se shuru hoti hai. Doosri mein “company” likha hai.','One line starts with “Court Room 6”. The other has the word “company” in it.']],
    play:{type:'search',tall:true,dark:true,art:deskArt,miss:['Yahan kuch nahi. Kadam ki awaaz abhi door hai.','Nothing there. Kadam’s voice is still a way off.'],finds:[
      {x:36,y:32,r:11,must:true,name:['“Court Room 6 se. Group hai.”','“From Court Room 6. It’s a group.”'],say:['Bhejne waale ne khud likhwaya: ye shabd usne Court Room 6 group mein padhe.','The sender said it himself: he read those words in the Court Room 6 group.'],note:'menu'},
      {x:24,y:59,r:11,must:true,name:['“Company ka number.”','“A company number.”'],say:['Usne apna number chhupaya. Message kisi company ke phone se aaya.','He kept his own number out of it. The message came from a company phone.']},
      {x:51,y:57,r:10,name:['Chai ka glass','A glass of tea'],say:['Naam iske neeche hai. Glass hataya toh geela nishaan reh jaayega.','The name is right under it. Pick it up and the wet ring will give you away.']},
      {x:40,y:86,r:9,name:['Shaadi ka menu','The wedding menu'],say:['Bayaan shaadi ke menu ke peeche likha hai. Meethe mein kheer bhi hai, basundi bhi.','He took the statement on the back of the wedding menu. For dessert: kheer, and also basundi.']},
      {x:88,y:22,r:9,secret:true,name:['Kadam ki diary ka kona','The corner of Kadam’s notebook'],say:['Bade bade akshar: “BABA PEN LAANA.” Ye Kadam ki likhaai nahi hai.','Huge letters: “BABA BRING ME A PEN.” That is not Kadam’s handwriting.']}]},
    win:A(['Seedhi baith jao','Sit up straight'],'p2',{note:'group',learn:['Bhejne waale ne Kadam se phone par baat bhi ki hai, kisi company ke number se. Group mein tumhari line sirf chaar logon ne padhi thi.','The sender has already talked to Kadam, from a company number. Only four people in the group had read your line.']})}),
  // ==================== 2 · KISNE BHEJA
  S('p2',{part:2,at:1,time:'09:30',art:{draw:'c02_cut',rest:['Daksh, tum ye nahi karoge. Tumhe andaza hai','Daksh, you can’t do this.'],cut:['mera kya hoga','What about me']},mood:'quiet',jump:['Fort, tumhara office','Fort, your office'],title:['Chaaron mein se ek','One of the four'],
    ask:['Kunal, Lata, Ratan uncle, Revaa. Kisne tumhe police ke aage rakha?','Kunal, Lata, Ratan uncle, Revaa. Which of them put you in front of the police?'],
    text:[
      ['Kisi ne tumhari line kaati aur aakhri teen shabd Kadam ko bheje.','Someone cut your line and sent Kadam the last three words.'],
      ['Woh line Court Room 6 group mein chaar logon ne padhi thi. Chaaron tumhare purane cases se hain.','Four people read that line in the Court Room 6 group. You know all four from your old cases.'],
      ['Aaj chhutti hai. Office mein sirf tum ho.','It’s a holiday. You’re the only one in the office.']],
    actions:[A(['Chaaron ke baare mein socho','Think about all four'],'bet')]}),
  S('bet',{time:'09:31',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'fort',x:12,y:30,zoom:1.6},title:['Tumhe kis par shak hai?','Who do you suspect?'],
    play:{type:'bet',key:'c2who',who:['kunal','lata','ratan','revaa'],ask:['Teen shabd Kadam ko kisne bheje?','Who sent Kadam the three words?'],seal:['Lifaafa band. Ab saboot chahiye.','Sealed. Now you need proof.']},
    win:A(['Unke purane message kholo','Open their old messages'],'style')}),
  S('style',{time:'09:34',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'fort',x:20,y:78,zoom:2.3,tint:'cold'},title:['Kaun kaise likhta hai?','How does each of them write?'],
    text:[['Kadam waale message ke end mein full stop hai: “Mera kya hoga.”','The message Kadam got ends with a full stop: “What about me.”']],
    goal:['Har message ko uske likhne waale se jodo.','Match each message to the person who wrote it.'],
    hints:[['Ek insaan har baat par hansta hai. Ek ko type karna pasand nahi.','One of them laughs at everything. One of them hates typing.'],['Revaa hamesha English mein likhti hai. “Beta” sirf ek hi insaan bolta hai.','Revaa always sounds like a contract. Only one person calls you “beta”.']],
    play:{type:'match',heads:[['Message','Message'],['Kiska','From']],pairs:[
      [['“congrats bro, tu first 😂”','“congrats bro, you’re first 😂”'],['Kunal','Kunal']],
      [['Voice note, peeche local train','Voice note, a train in the background'],['Lata','Lata']],
      [['“Name your price.”','“Name your price.”'],['Revaa','Revaa']],
      [['“Beta. Phone uthao.”','“Beta. Pick up.”'],['Ratan uncle','Ratan uncle']]],
      wrong:['Nahi. Dono ke likhne ka tareeka alag hai.','No. Those two don’t sound alike.']},
    win:A(['Do log bache','Two left'],'bait',{learn:['Kunal kabhi full stop nahi lagata. Lata bol ke bhejti hai. Bache do: Revaa aur Ratan uncle.','Kunal never uses a full stop. Lata sends voice notes. That leaves two: Revaa and Ratan uncle.']})}),
  S('bait',{time:'09:41',place:['Fort / Tumhara office','Fort / Your office'],art:{draw:'c02_phone',mode:'compose',tone:'desk',bg:'phoneMysa',at:'09:41',av:'2',head:['Ratan uncle, Revaa','Ratan uncle, Revaa'],sub:['Naya message','New message'],lines:[['*Dono ko ek saath jaayega','*Goes to both of them']]},title:['Ek jhootha message','One false message'],
    text:[
      ['Mysa|Seedha poochhungi toh dono mana karenge.','Mysa|If I ask them straight, they’ll both say no.'],
      ['Mysa|Toh jaan ke galat bolungi. Sahi baat sirf bhejne waala jaanta hai.','Mysa|So I’ll get it wrong on purpose. Only the sender knows what’s right.']],
    goal:['Dono ko ek hi message jaayega. Kaunsa jaal bichhaogi?','They’ll both get the same message. Which one is a trap?'],
    hints:[['Aisi baat chuno jo galat ho, aur jise sirf bhejne waala galat bata sake.','Choose something untrue that only the sender would know is untrue.'],['Kadam ke paas asal mein kitna hai? Usse ulta bolo.','How much does Kadam really have? Say the opposite.']],
    play:{type:'pick',need:1,button:['Dono ko bhejo','Send it to both'],cards:[
      {t:['“Kadam ko mere teen shabd mile hain.”','“Kadam has got three words of mine.”'],why:['Ginti tumne khud bata di. Ab koi “teen” bole, toh kahega tumse suna.','You’ve just told them the number. If anyone says “three” now, they heard it from you.']},
      {t:['“Kadam ko message aapne bheja na?”','“It was you who wrote to Kadam, wasn’t it?”'],why:['Jawab aayega “nahi”. Aur aage se sambhal ke bolenge.','You’ll get a “no”. And they’ll be careful from then on.']},
      {t:['“Kadam ke paas mera poora message hai.”','“Kadam has my whole message.”'],ok:true},
      {t:['“~Khata raat ko mujhse sawaal karega.”','“~Khata has a question for me tonight.”'],why:['Ye sab group mein padh chuke hain. Isse kuch pata nahi chalega.','They’ve all read that in the group. It tells you nothing.']}]},
    win:A(['Jawab ka intezaar karo','Wait for a reply'],'ratan',{note:'bait',learn:['Kadam ke paas poora message nahi hai. Ye baat sirf tum jaanti ho, Kadam, aur jisne bheja.','Kadam does not have the whole message. Only you know that, and Kadam, and whoever sent it.']})}),
  S('ratan',{time:'10:20',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'fort',x:85,y:60,zoom:1.4},mood:'tense',title:['“Ghabrao mat, beta.”','“Don’t you worry, beta.”'],
    text:[
      ['Revaa|The whole message? How ghastly, Counsel.','Revaa|The whole message? How ghastly, Counsel.'],
      ['Ratan uncle ne jawab nahi likha. Woh khud aa gaye, do cutting chai aur biscuit leke.','Ratan uncle didn’t write back. He came himself, with two glasses of tea and some biscuits.']],
    goal:['Unki ek baat tumhare kisi saboot se takraati hai. Kaunsi?','One thing he says doesn’t fit what you have. Which one?'],
    hints:[['Har line par socho: mere paas iska ulta kahin likha hua hai?','With each line, ask yourself: do I have something that says the opposite?'],['Das baje so gaye the? Tumhari line group mein 22:28 par aayi. Dekho kis kis ne padhi.','Asleep by ten? Your line went up in the group at 22:28. Look who read it.']],
    play:{type:'confront',who:'ratan',stamp:['22:28','22:28'],art:{art:'cuttings',x:100,y:0,zoom:2.6,tint:'sepia'},lines:[
      {t:['Main raat ko das baje so jaata hoon, beta. Group toh kholta bhi nahi.','I’m asleep by ten, beta. I never even open that group.'],press:['Ratan uncle|Doctor ne bola hai, phone se BP badhta hai. Kal bhi das baje light band.','Ratan uncle|My doctor says phones are bad for my blood pressure. Last night too. Lights out at ten.']},
      {t:['Tumhara message aaya, tabhi pata chala ki Kadam ke paas kuch hai.','I only knew Kadam had something when I got your message.'],press:['Ratan uncle|Haan. Nau iktaalis par. Usse pehle mujhe kya khabar?','Ratan uncle|That’s right. At 09:41. How would I have known before that?']},
      {t:['Police ke paas main kyun jaunga? Us list mein mera naam bhi hai.','Why would I go to the police? My name’s on that list too.'],press:['Ratan uncle|Nau March tumhari bhi hai, meri bhi. Hum toh ek hi naav mein hain.','Ratan uncle|The ninth of March is your date and mine. We’re in the same boat.']},
      {t:['Yash ke baad mera hai kaun? Main tumhara bura kyun chahunga?','Who do I have left after Yash? Why would I want to hurt you?'],press:['Ratan uncle|Main toh himmat dene aaya hoon, beta. Chai bhi khud laaya hoon.','Ratan uncle|I came to cheer you up, beta. I even brought the tea myself.']}],
      lie:0,cards:['threewords','group','menu','bait'],proof:['group'],
      wrong:{
        bait:['Ratan uncle|Haan, yahi likha tha tumne. Isme galat kya hai?','Ratan uncle|Yes, that’s what you wrote. What’s wrong with it?'],
        threewords:['Ratan uncle|Anjaan number hai, beta. Main kya bataun?','Ratan uncle|It’s an unknown number, beta. What can I tell you?'],
        menu:['Ratan uncle|Company ka number? Meri company mein chaalis log hain. Kisi ka bhi haath lag sakta hai.','Ratan uncle|A company number? I have forty people working for me. It could be any of them.']},
      miss:['Ratan uncle chai mein biscuit dubote hain. “Aur poochho, beta.”','Ratan uncle dips a biscuit in his tea. “Ask me more, beta.”'],
      win:[
        ['Mysa|Das baje so gaye the? 22:28 par aapne meri line padhi. Ye raha aapka naam.','Mysa|Asleep by ten? You read my line at 22:28. Here’s your name.'],
        ['Ratan uncle|Theek hai, padhi. Sabne padhi. Padhna gunaah hai kya?','Ratan uncle|Fine, I read it. We all did. Is reading a crime?'],
        ['Ratan uncle|Kunal se poochho. Dara hua aadmi hi police ke paas jaata hai.','Ratan uncle|Ask Kunal. It’s the frightened ones who run to the police.']]},
    win:A(['Unki taraf dekho','Look at him'],'glass',{learn:['Ratan uncle jaag rahe the aur unhone tumhari line padhi thi. Par padhna aur aage bhejna, do alag baatein hain.','Ratan uncle was awake, and he read your line. But reading it and passing it on are two different things.']})}),
  S('glass',{time:'10:24',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'c02_lakdi',x:0,y:30},mood:'still',title:['Do glass chai','Two glasses of tea'],
    text:[
      ['Ratan uncle|Ye tumhari. Bina cheeni ki. Baarah saal baad bhi yaad hai mujhe.','Ratan uncle|This one’s yours. No sugar. Twelve years, and I still remember.'],
      ['Kal raat Daksh ki bottle tumne kholi thi. Khat ki awaaz nahi aayi. Jab tak tum samjhi, woh aadhi pee chuka tha.','Last night you opened Daksh’s bottle for him. It didn’t click. By the time you understood, he’d drunk half of it.']],
    variants:[{if:'far',text:[
      ['Ratan uncle|Ye tumhari. Bina cheeni ki. Baarah saal baad bhi yaad hai mujhe.','Ratan uncle|This one’s yours. No sugar. Twelve years, and I still remember.'],
      ['Kal raat Daksh ne bhi bina soche aadhi bottle pee li thi. Tum door khadi dekhti rahi.','Last night Daksh drank half a bottle without a thought. You stood too far off and watched.']]}],
    goal:['Chai piyogi, ya glass ghuma ke badal dogi? Unki parchhaai aaye, toh ruk jao.','Drink it? Or slide the glasses round and switch them? Freeze when his shadow falls.'],
    hints:[['Glass pakad ke dheere dheere aadha chakkar ghumao. Tez ghumaya toh chai chhalkegi.','Hold a glass and take it slowly half way round. Too fast and it spills.'],['Jab tak woh bol rahe hain, woh khidki dekh rahe hain. Chup hue, toh ruk jao.','While he’s talking he’s looking out of the window. When he goes quiet, stop.']],
    play:{type:'c02_glass',tall:true,tags:[['Tumhari','Yours'],['Unki','His']],
      away:[
        ['Ratan uncle khidki par jaake khade ho gaye.','Ratan uncle goes over and stands at the window.'],
        ['Ratan uncle|Yash isi khidki se cricket dekhta tha.','Ratan uncle|Yash used to watch the cricket from this window.'],
        ['Ratan uncle|Kehta tha, papa, yahan ticket nahi lagta.','Ratan uncle|“Papa,” he’d say, “no ticket needed up here.”'],
        ['Ratan uncle|Uska phone main aaj bhi charge karta hoon.','Ratan uncle|I still charge his phone, you know.'],
        ['Ratan uncle|Kabhi baja nahi. Phir bhi.','Ratan uncle|It never rings. Still.']],
      look:[['Ratan uncle|Piyo na, beta.','Ratan uncle|Drink up, beta.'],['Ratan uncle|Thandi ho jaayegi.','Ratan uncle|It’ll go cold.']],
      spill:['Chai chhalki. Unhone sun liya.','The tea slops over. He heard that.'],
      caught:['Ratan uncle|Glass hila hai, beta. Ya meri nazar kharab hai?','Ratan uncle|That glass moved, beta. Or are my eyes going?']},
    actions:[
      A(['Apni chai pee lo','Drink your tea'],'ratan2',{set:'c2_piya'}),
      A(['Glass door sarka do','Push the glass away'],'ratan2',{set:'c2_chhoda'}),
      A(['Unhone dekh liya','He saw'],'ratan2',{set:'c2_pakdi'})],
    win:A(['Haath hata lo','Take your hand away'],'ratan2',{set:'c2_badla',head:['Glass badal gaye','Switched'],learn:['Woh khidki dekhte rahe aur glass badal gaye. Kal shaam Daksh ki bottle badalne mein bhi bas itna hi waqt laga hoga.','He looked out of a window and the glasses changed places. Switching Daksh’s bottle needn’t have taken any longer.']})}),
  S('ratan2',{time:'10:27',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'fort',x:85,y:60,zoom:1.4},mood:'tense',title:['“Toh phir kaun, beta?”','“Then who, beta?”'],
    text:[
      ['Tumhara glass bhara hua hai. Unhone dekh liya.','Your glass is still full. He’s noticed.'],
      ['Ratan uncle|Koi baat nahi. Kal raat ke baad kaun kiske haath ka peeta hai?','Ratan uncle|Never mind. After last night, who’d drink what somebody hands them?']],
    variants:[
      {if:'c2_piya',text:[
        ['Bina cheeni ki. Jaisi tum peeti ho. Bas chai hai.','No sugar. The way you like it. It’s only tea.'],
        ['Ratan uncle|Dekha? Sab log dushman nahi hote, beta.','Ratan uncle|See? Not everyone’s your enemy, beta.']]},
      {if:'c2_pakdi',text:[
        ['Unhone dono glass apni taraf kheeche aur dono se ek ek ghoont piya.','He pulls both glasses over and takes a sip from each.'],
        ['Ratan uncle|Ab tasalli hui? Baarah saal se jaanti ho mujhe.','Ratan uncle|Happy now? You’ve known me twelve years.']]},
      {if:'c2_badla',text:[
        ['Unhone ek ghoont liya aur ruk gaye.','He takes one sip and stops.'],
        ['Ratan uncle|Isme cheeni nahi hai. Glass badal diye tumne.','Ratan uncle|There’s no sugar in this. You switched them.'],
        ['Ratan uncle|Yash bhi yahi karta tha. Meethi waali ke liye.','Ratan uncle|Yash used to do that. He wanted the sweet one.'],
        ['Phir unhone poora glass khaali kar diya, tumhe dekhte hue.','Then he drinks it to the bottom, looking straight at you.']],play:slipOfTongue(['Biscuit toot ke khaali glass mein gir gaya.','The biscuit breaks and drops into the empty glass.'])}],
    goal:['Padhna maan gaye, bhejna nahi. Ab kahaan phisle?','He admits reading it, not sending it. Where does he slip?'],
    hints:[['Yaad karo tumne unhe kya likha tha: Kadam ke paas POORA message hai.','Remember what you told him: Kadam has the WHOLE message.'],['Unhone “teen shabd” kaha. Ginti kisne batayi? Us line par apna jaal dikhao.','He said “three words”. Who gave him the number? Show him your trap on that line.']],
    play:slipOfTongue(['Biscuit toot ke chai mein gir gaya.','The biscuit breaks and drops into the tea.']),
    win:A(['“Kyun, Ratan uncle?”','“Why, Ratan uncle?”'],'oldthree',{learn:['Ratan uncle ne group mein tumhari line padhi, aakhri teen shabd kaate aur company ke phone se Kadam ko bheje.','Ratan uncle read your line in the group, cut out the last three words and sent them to Kadam from a company phone.']})}),
  S('oldthree',{time:'10:31',place:['Ratan uncle ka phone','Ratan uncle’s phone'],sfx:'heart',mood:'tense',
    art:{draw:'c02_phone',tone:'sepia',bg:'cuttings',at:'10:31',av:'M',head:['Mysa Sahay','Mysa Sahay'],sub:['Baarah saal se sambhaal ke rakha hai','Kept for twelve years'],lines:[['*24 February 2016','*24 February 2016'],['Mujhe mat batao.','Don’t tell me.']]},
    title:['Tumhare doosre teen shabd','Your other three words'],
    text:[
      ['Ratan uncle|2016 ke case mein tumne mujhe bhi teen shabd likhe the. Aur woh bheje bhi the.','Ratan uncle|You wrote me three words too, during the 2016 case. And those, you did send.'],
      ['Ratan uncle|Mera naam Kadam ko diya, toh ye bhi usi ke paas jaayenge.','Ratan uncle|Give Kadam my name and he gets these as well.'],
      ['Mysa|Us din aap mujhe kya batana chahte the?','Mysa|What did you want to tell me that day?'],
      ['Ratan uncle|Tumne poochha kab?','Ratan uncle|When did you ever ask?']],
    reveal:{key:'c2who',right:'ratan',yes:['Tumne lifaafe mein sahi naam rakha tha.','You had the right name in the envelope.'],no:['Tumhara shak kisi aur par tha. Bheja Ratan uncle ne.','You suspected someone else. It was Ratan uncle.']},
    goal:['Kadam ko Ratan uncle ka naam dogi?','Do you give Kadam his name?'],
    actions:[
      A(['Kadam ko phone karo. 2016 khulta hai toh khule.','Call Kadam. If 2016 comes out, it comes out.'],'told',{set:'c2_named',bond:{kadam:1},note:'old3'}),
      A(['Chup raho. 2016 band hi rehne do.','Keep quiet. Let 2016 stay shut.'],'quiet',{set:'c2_hid',bond:{kadam:-1},note:'old3'})]}),
  S('told',{time:'10:40',place:['Fort / Phone par','Fort / On the phone'],art:{art:'fort',x:30,y:75,zoom:2.1},mood:'still',title:['Kadam ko sab pata tha.','Kadam already knew.'],
    play:{type:'call',with:'kadam',lines:[
      ['Mysa|Ratan Bhatia. Company ke phone se bheja.','Mysa|Ratan Bhatia. He sent it from a company phone.'],
      ['Kadam|Mujhe 06:38 se pata hai.','Kadam|I’ve known since 06:38.'],
      ['Mysa|Phir mujhse kyun poochha?','Mysa|Then why did you ask me?'],
      ['Kadam|Naam par chai ka glass maine rakha tha. Dekhna tha, aap bataati hain ya nahi.','Kadam|I put that glass of tea on the name myself. I wanted to see if you’d tell me.'],
      ['Mysa|Ek baat aur hai. 2016 mein maine use likha tha: “Mujhe mat batao.”','Mysa|There’s something else. In 2016 I wrote to him: “Don’t tell me.”'],
      ['Kadam|Likh liya. Baarah baje aaiye. Ab main aapko kuch dikhata hoon.','Kadam|Noted. Come at twelve. Now I’ll show you something.']]},
    actions:[A(['Juhu jao','Go to Juhu'],'p3')]}),
  S('quiet',{time:'10:40',place:['Fort / Tumhara office','Fort / Your office'],art:{art:'cuttings',x:84,y:16,zoom:1.5},mood:'still',title:['Do glass, ek bill','Two glasses, one bill'],
    play:{type:'chat',with:'kadam',lines:[
      ['Ratan uncle dono chai ke paise mez par rakh ke chale gaye.','Ratan uncle leaves the money for both teas on your desk and goes.'],
      ['Kadam|10:40. Bhejne waala mila?','Kadam|10:40. Found the sender?']]},
    goal:['Kadam poochh raha hai. Kya karogi?','Kadam is asking. What do you do?'],
    actions:[
      A(['“Is par abhi kuch nahi kahungi.”','“I won’t comment on that yet.”'],'p3',{set:'c2_dodge'}),
      A(['Padh lo. Jawab mat do.','Read it. Don’t reply.'],'p3',{set:'c2_ignored'})]}),
  // ==================== 3 · 18:03
  S('p3',{part:3,at:2,time:'12:00',art:{draw:'c02_phool'},mood:'tense',jump:['Dopahar, Juhu','Noon, Juhu'],title:['18:03','18:03'],
    ask:['18:03 par tent ki khidki par kya hua tha?','What happened at the tent window at 18:03?'],
    text:nineMinutes(['Teen shabd kisne bheje, ye pata chal gaya. Daksh ki bottle kisne badli, ye nahi.','You know who sent the three words. You don’t know who switched Daksh’s bottle.']),
    variants:[
      {if:'c2_piya',text:nineMinutes(['Aaj subah tumne kisi ke haath ki chai pee li. Kal Daksh ne bhi yahi kiya tha. Uski bottle kisi ne badli thi.','This morning you drank what a man handed you. So did Daksh, last night. Only, somebody had switched his bottle.'])},
      {if:'c2_chhoda',text:nineMinutes(['Aaj subah tumne chai nahi pee. Kal Daksh ne itna nahi socha. Uski bottle kisi ne badli thi.','This morning you left your tea alone. Last night Daksh didn’t think twice. Somebody had switched his bottle.'])},
      {if:'c2_badla',text:nineMinutes(['Aaj subah tumne ek aadmi ke saamne do glass badal diye. Kal shaam kisi ne Daksh ki bottle aise hi badli.','This morning you switched two glasses in front of a man. Last night somebody did the same with Daksh’s bottle.'])},
      {if:'c2_pakdi',text:nineMinutes(['Aaj subah do glass badalte hue tum pakdi gayi. Kal shaam jisne Daksh ki bottle badli, use kisi ne nahi dekha.','This morning you were caught switching two glasses. Last night nobody saw who switched Daksh’s bottle.'])}],
    actions:[A(['Parchi dekho','Look at the slip'],'slip')]}),
  S('slip',{time:'12:10',place:['Juhu / Police chauki','Juhu / Police chowky'],sfx:'paper',mood:'tense',
    art:{paper:{style:'receipt',head:['TENT · DR ONLY','TENT · DR ONLY'],mark:[3],lines:[
      ['1 paani   18:03:40','1 water   18:03:40'],['Likha: Raju','Written: Raju'],['Liya: ..........','Taken: ..........'],['ID / MS','ID / MS']]}},
    title:['Parchi par tumhara office hai.','Your office is on the slip.'],
    text:[['Kadam|Bhatia ka naam aapne khud diya. Isliye ye main khud dikha raha hoon.','Kadam|You gave me Bhatia’s name yourself. So I’m showing you this myself.'],...sameTent],
    variants:[
      {if:'c2_dodge',text:[['Kadam|Naam par chai ka glass maine rakha tha. Aapne likha, “abhi kuch nahi kahungi.” Mujhe 06:38 se pata hai.','Kadam|I put that glass of tea on the name. You wrote, “I won’t comment yet.” I’ve known since 06:38.'],...sameTent]},
      {if:'c2_ignored',text:[['Kadam|Naam par chai ka glass maine rakha tha. Do neele tick, jawab nahi. Mujhe 06:38 se pata hai.','Kadam|I put that glass of tea on the name. Two blue ticks, no reply. I’ve known since 06:38.'],...sameTent]}],
    goal:['Kadam ko jawab chahiye. Kaun dega?','Kadam wants an answer. Who gives it?'],
    actions:[
      A(['“Mujhse poochhiye. Office mera hai.”','“Ask me. It’s my office.”'],'genda',{set:'c2_shield',bond:{ira:1},note:'slip'}),
      A(['“Ira se poochhiye. Par mere saamne.”','“Ask Ira. But with me listening.”'],'iracall',{set:'c2_ira',note:'slip'})]}),
  S('iracall',{time:'12:14',place:['Juhu / Speaker par','Juhu / On speaker'],art:{art:'phoneIra',x:60,y:60,zoom:1.3},mood:'still',title:['“Yaad nahi hai. Likha hua hai.”','“I don’t remember. I wrote it down.”'],
    play:{type:'call',with:'ira',lines:[
      ['Kadam|Kal 18:03 par aap kahaan thi?','Kadam|18:03 yesterday. Where were you?'],
      ['Ira|Suite 214. Daksh sir contract padh rahe the. Maine photo li thi.','Ira|Suite 214. Daksh sir was reading his contract. I took a photo.'],
      ['Kadam|Itna theek se yaad hai?','Kadam|You remember it that exactly?'],
      ['Ira|Yaad nahi hai, sir. Likha hua hai.','Ira|I don’t remember it, sir. I wrote it down.'],
      ['Ira|Ma’am, ye aap mujhse pehle poochh sakti thi.','Ira|Ma’am, you could have asked me first.']]},
    actions:[A(['“Haan. Poochhna chahiye tha.”','“Yes. I should have.”'],'genda')]}),
  S('genda',{time:'12:31',place:['Juhu / Cam 4, Abhishek phone par','Juhu / Cam 4, Abhishek on the phone'],art:'V0104f2',mood:'tense',title:['Nau minute sirf genda','Nine minutes of marigolds'],
    text:[
      ['Gawde|12 aayi, 2 nikli. Phir bhi raat ko 11 thi. Maine khud gini.','Gawde|Twelve came in, two went out. That night there were still eleven. I counted.'],
      ['Kadam|Mere aadmi ne poori recording dekhi. Sirf phool hain.','Kadam|My man watched the whole thing. It’s only flowers.'],
      ['Abhishek|Genda hilta bhi hai, Inspector saheb. Phoolon ke beech mein dekhiye.','Abhishek|Marigolds move, Inspector saheb. Look between them.']],
    variants:[{if:'c2_hid',time:'12:55',place:['Andheri / Abhishek ka edit room','Andheri / Abhishek’s edit room'],text:[
      ['Kadam ne recording nahi dikhayi. Par Gawde ka hisaab ajeeb hai: 12 aayi, 2 nikli, phir bhi 11 bachi.','Kadam wouldn’t show you the footage. But Gawde’s count is odd: twelve came in, two went out, eleven were left.'],
      ['Abhishek|Bunty ne asli copy rakh li thi. Nau minute genda hai. Ek star. Par genda hilta bhi hai.','Abhishek|Bunty kept the original. Nine minutes of marigolds. One star. But marigolds move.']]}],
    goal:['Time aage peeche karo. Phoolon ke beech jo dikhe, uske teen frame rakho.','Slide through time. Keep three frames where you can see something between the flowers.'],
    hints:[['Hawa 18:03:39 ke aas paas tez hoti hai. Wahan ek ek frame chalo.','The wind picks up around 18:03:39. Go one frame at a time there.'],['Teen jagah dekho: 39 second, 40 second, 41 second.','Look in three places: 39 seconds, 40 seconds, 41 seconds.']],
    play:{type:'c02_genda',tall:true,cam:'CAM 4',from:'18:03:36',step:.25,steps:40,start:0,button:['Ye frame rakho','Keep this frame'],kept:['Rakhe hue frame','Frames kept'],done:['ANDAR AAYI','IT CAME IN'],
      closed:['Yahan sirf phool hain. Ek frame aage ya peeche.','Just flowers here. Try a frame either side.'],
      gaps:[
        {id:'wall',at:[4,6],why:['Khaali kapda. Abhi khidki par koi nahi aaya.','Bare cloth. Nobody has come to the window yet.']},
        {id:'window',at:[12,14],ok:true,t:['Khidki se ek haath andar. Safed aasteen. Haath mein bottle.','A hand coming in through the window. White sleeve. A bottle.']},
        {id:'air',at:[17,19],ok:true,t:['Bottle hawa mein. Ungliyon ke beech ek neela pen.','The bottle in mid-air. A blue pen between the fingers.']},
        {id:'crate',at:[21,23],ok:true,t:['Bottle peti ke khaali khaane mein.','The bottle, in the empty slot of the crate.']},
        {id:'cloth',at:[30,32],why:['Sirf mezposh. Haath jaa chuka hai.','Only the tablecloth. The hand has gone.']}]},
    win:A(['Teenon frame ek saath dekho','Look at all three together'],'prove',{note:['hand','count'],learn:['18:03 par bottle bahar nahi gayi. Khidki se ek haath aaya aur Daksh ki peti mein ek bottle rakh gaya. Isliye ginti mein ek zyaada thi.','Nothing went out at 18:03. A hand came in through the window and left a bottle in Daksh’s crate. That’s why the count was one over.']})}),
  S('prove',{time:'13:10',place:['Juhu / Police chauki','Juhu / Police chowky'],art:'c02_kaid',mood:'tense',title:['Parchi par ab ek hi naam hai.','One name left on the slip.'],
    text:msLeft(['Ira|Ma’am, us second main Suite 214 mein thi. Photo li gayi 18:03:41. Aapne poochha nahi, isliye bhej rahi hoon.','Ira|Ma’am, I was in Suite 214 at that second. Photo taken 18:03:41. You didn’t ask, so I’m sending it.'],['Kadam|18:03:41. ID kat gaya. Bacha MS.','Kadam|18:03:41. ID is out. That leaves MS.']),
    variants:[
      {if:'c2_ira',text:msLeft(['Ira|Ma’am, Suite 214 waali photo bhej di hai. Li gayi 18:03:41.','Ira|Ma’am, I’ve sent the photo from Suite 214. Taken 18:03:41.'],['Kadam|18:03:41. ID kat gaya. Bacha MS.','Kadam|18:03:41. ID is out. That leaves MS.'])},
      {if:'c2_shield',text:msLeft(['Ira|Ma’am, us second main Suite 214 mein thi. Photo li gayi 18:03:41. Aapne poochha nahi, isliye bhej rahi hoon.','Ira|Ma’am, I was in Suite 214 at that second. Photo taken 18:03:41. You didn’t ask, so I’m sending it.'],['Kadam|ID kat gaya. “Office mera hai,” aapne kaha tha. Toh MS.','Kadam|ID is out. “It’s my office,” you said. So, MS.'])}],
    goal:['Dono tasveerein palto. Kahaan dikhta hai ki woh haath tumhara nahi?','Flip between the two. What shows that the arm isn’t yours?'],
    hints:[['Chehra mat dhoondho. Dekho kisne kya pehna hai.','Forget faces. Look at what each of them is wearing.'],['Cam 4 par aasteen safed hai. Tumhari?','The sleeve on Cam 4 is white. And yours?']],
    timer:{sec:50,say:['Kadam tumhara naam likh raha hai','Kadam is writing your name'],goto:'lunch',set:'c2_msbaki',toast:['Kadam ne MS ke neeche lakeer kheenchi.','Kadam underlines MS.']},
    play:{type:'spot',need:1,a:{art:'c02_kaid',label:['Cam 4 · 18:03:40','Cam 4 · 18:03:40']},b:{art:{art:'callMysa',x:10,y:100,zoom:1.35},label:['Tum · kal shaam','You · last evening']},
      spots:[{x:38,y:86,r:12,ok:true},{x:38,y:48,r:10,ok:true},{x:17,y:33,r:13,ok:true},{x:51,y:62,r:6,ok:true},
        {x:83,y:64,r:5,why:['Kadam|Pen us tent mein sabke paas tha. Aapke paas bhi.','Kadam|Everyone in that tent had a pen. So did you.']},
        {x:69,y:72,r:11,why:['Kadam|Ungliyan sabki ek jaisi dikhti hain. Aur kuch?','Kadam|One set of fingers looks like another. Anything else?']},
        {x:76,y:30,r:15,why:['Kadam|Cam 4 par chehra hai hi nahi. Kisse milaun?','Kadam|There’s no face on Cam 4. What do I compare yours with?']}],
      miss:['Kadam|Isse kuch saabit nahi hota. Main likh raha hoon.','Kadam|That proves nothing. I’m still writing.']},
    win:A(['“Toh woh haath kiska tha?”','“So whose arm was it?”'],'lunch',{learn:['Us haath ki aasteen safed hai. Tumhari hari thi, sunehre kaam waali. Kadam ne gulaabi pen se MS bhi kaat diya. Pen ke upar khargosh hai. “Udhaar ka hai.”','The sleeve is white. Yours was green and gold. Kadam strikes out MS too, with a pink pen. There’s a rabbit on top. “It’s borrowed.”']})}),
  S('lunch',{time:'14:05',place:['Fort / Band court ke bahar','Fort / Outside the closed court'],art:{art:'objP0202',x:50,y:50},mood:'quiet',title:['Bhindi bachi hai.','There’s bhindi left.'],
    text:[
      ['Abhishek|Tumne khaya, Vakeel sahiba? Tumhare liye bhindi bachayi hai.','Abhishek|Have you eaten, Vakeel sahiba? I saved you the bhindi.'],
      ['Mysa|Aur aloo?','Mysa|And the potatoes?'],
      ['Abhishek|Paanch star the.','Abhishek|They were five stars.'],
      ['Abhishek|Tum theek ho?','Abhishek|Are you okay?']],
    spots:[H(73,50,['Katori','The small bowl'],null,{secret:true,say:['Katori chaat ke saaf ki gayi hai. Uske phone par bhi ek ungli ka nishaan hai. Haldi.','The bowl has been wiped clean with a finger. There’s a print on his phone too. Turmeric.']})],
    variants:[{if:'c2_dabba',art:{art:'objP0204',x:50,y:70,zoom:1.6},title:['Daksh ka dabba, aadha aadha','Daksh’s lunch, half each'],text:[
        ['Abhishek|Aloo, paanch star. Kisne banaye?','Abhishek|Potatoes, five stars. Who made these?'],
        ['Mysa|Daksh ki mummy ne. Aaj subah bhi.','Mysa|Daksh’s mother. She made them this morning too.'],
        ['Abhishek roti wapas rakh deta hai. Tum use tod ke aadhi uske haath mein deti ho.','Abhishek puts the roti back. You tear it and put half in his hand.'],
        ['Abhishek|Tum theek ho?','Abhishek|Are you okay?']],
      spots:[H(50,86,['Neeche waala dabba','The bottom tier'],null,{secret:true,say:['Sabse neeche ek parchi hai: “Poora khatam karna.”','There’s a note in the bottom tier: “Finish all of it.”']})]}],
    goal:['Woh sach mein poochh raha hai. Kya bologi?','He really is asking. What do you say?'],
    actions:[
      A(['“Nahi. Aaj raat akeli nahi rehna.”','“No. I don’t want to be on my own tonight.”'],'keyboard',{set:'c2_open',bond:{abhishek:1}}),
      A(['“Theek hoon. Meri line leak kaise hui, ye batao.”','“I’m fine. Tell me how my line got out.”'],'keyboard',{set:'c2_fine'})]}),
  S('keyboard',{time:'14:20',place:['Fort / Tumhara phone','Fort / Your phone'],mood:'still',title:['Chhota print','The small print'],
    text:[
      ['Abhishek|Tumhare office ka keyboard. Notice kal subah aaya tha. Padha tha?','Abhishek|It’s your office keyboard. The notice came yesterday morning. Did you read it?'],
      ['Mysa|Main vakeel hoon. Main notice doosron ko padhwati hoon.','Mysa|I’m a lawyer. I make other people read notices.'],
      ['Kunal|aaj wednesday hai na. parso friday. bas check kar raha tha 😂','Kunal|today’s wednesday right. so friday’s the day after tomorrow. just checking 😂']],
    goal:['Do line dhoondho: mitaya hua bacha kaise, aur ab woh kahaan rakha hai?','Find two lines: how a deleted text survives, and where it is kept.'],
    hints:[['“Mitaya hua” kis line mein hai?','Which line says “deleted”?'],['Doosri line mein ek jagah ka naam hai, tumhare phone ke bahar.','The other line names a place that isn’t your phone.']],
    play:{type:'line',need:2,ok:[2,3],desk:{art:'cuttings',x:0,y:100,zoom:2.6},paper:{style:'notice',head:['Office keyboard “Khata”','Office keyboard “Khata”'],foot:['Ledgerline','Ledgerline'],lines:[
      ['Kaam ke ghante khud ginega.','Counts your hours.'],
      ['Spelling khud theek karega.','Fixes your spelling.'],
      ['Mitaya hua text bhi save hoga.','Deleted text is saved as well.'],
      ['Ek copy office ke computer par.','A copy on the office computer.'],
      ['Aur kisi ko nahi dikhega.','Nobody else will see it.']]},
      why:{0:['Bill banane ke liye hai. Line isse nahi bachi.','That’s for billing. It didn’t save your line.'],1:['Kaash bas itna hi karta.','If only that were all it did.'],4:['Likha toh yahi hai. 22:28 par poore group ne padha.','That’s what it says. At 22:28 the whole group read it.']},
      miss:['Isse line ka pata nahi chalta.','That doesn’t explain your line.']},
    win:A(['Keyboard hata do','Remove the keyboard'],'p4',{note:'keyboard',learn:['Is keyboard ne tumhari 20:41 waali line bachayi thi. Tumne ise hata diya. Abhishek kehta hai ab koi tumhara phone nahi padh sakta.','This keyboard kept your 20:41 line. You’ve removed it. Abhishek says nobody can read your phone now.']})}),
  // ==================== 4 · KUNAL
  S('p4',{part:4,at:3,time:'16:41',sfx:'buzz',mood:'quiet',jump:['Shaam, Dadar','Evening, Dadar'],
    art:{paper:{style:'court',head:['Court Room 6','Court Room 6'],strike:[0],mark:[1],lines:[['1. Daksh Raizada · 22 February','1. Daksh Raizada · 22 February'],['2. Kunal Sethi · 25 February · 21:15','2. Kunal Sethi · 25 February · 21:15'],['3. Lata Pawar · 29 February','3. Lata Pawar · 29 February'],['4. Narmada Salunke · 4 March','4. Narmada Salunke · 4 March']]}},
    title:['Kunal ka waqt','Kunal’s time'],ask:['Kunal tumse kya chhupa raha hai?','What is Kunal hiding from you?'],
    text:[
      ['List mein agla naam Kunal ka hai. Parso. Ab waqt bhi aa gaya.','Kunal is next on the list. The day after tomorrow. Now there’s a time, too.'],
      ['2011 mein Mahim mein uski gaadi se ek aadmi mara tha. 2012 mein tumne use chhudwa diya.','In 2011 his car killed a man at Mahim. In 2012 you got him off.'],
      ['Ab woh raat ko unke phone uthata hai jo sharaab chhodna chahte hain. Subah tak mazaak sunata hai.','Now he takes night calls from people trying to quit drinking. He tells them jokes till morning.']],
    actions:[A(['Kunal ki chat kholo','Open Kunal’s chat'],'kchat')]}),
  S('kchat',{time:'16:43',place:['Dadar / Tumhara ghar','Dadar / Your flat'],art:{art:'chair',x:20,y:40,zoom:1.4},mood:'tense',title:['Do minute mein woh live hai.','He’s live in two minutes.'],
    play:kunalAt(['Kunal|inspector ne phir phone kiya tha. bola darwaaza band rakho. cute hai 😂','Kunal|the inspector rang me back. told me to lock my door. he’s cute 😂']),
    variants:[
      {if:'c2_kadamrang',play:kunalAt(['Kunal|subah tera phone inspector ne uthaya. maine “hello jaan” bol diya 😂','Kunal|the inspector answered your phone this morning. i’d already said hello darling 😂'])},
      {if:'c2_missed',play:kunalAt(['Kunal|subah saat baar phone kiya. ginne mein time achha kata 😂','Kunal|rang you seven times this morning. counting them passed the time 😂'])}],
    timer:{sec:30,say:['Break khatam hone waala hai','The break is almost over'],goto:'breath',set:'c2_breath'},
    goal:['Kunal ghabraya hua hai. Kya karogi?','Kunal is panicking. What do you do?'],
    actions:[
      A(['“Mujhe phone laga. Pehle saans le.”','“Call me. Breathe first.”'],'breath',{set:'c2_breath',bond:{kunal:1}}),
      A(['“Mat jaa. Channel se main baat karti hoon.”','“Don’t go on. I’ll talk to the channel.”'],'channel',{set:'c2_cut'})]}),
  S('breath',{time:'16:44',place:['Kunal phone par','Kunal on the phone'],art:{draw:'c02_saans',bg:'dadar'},mood:'still',title:['“Mere saath saans le.”','“Breathe with me.”'],
    text:[
      ['Kunal|woh thak thak? angoothi hai meri. darta hoon toh khud bajti hai','Kunal|that tapping? it’s my ring. it does that when i’m scared'],
      ['Mysa|Angoothi ko bajne de. Tu saans le.','Mysa|Let it tap. You breathe.']],
    goal:['Nishaan beech mein aaye, tab “Chhod” dabao.','When the mark reaches the middle, press “Let go”.'],
    hints:[['Nishaan ko do baar aate jaate dekho, phir dabao.','Watch the mark go back and forth twice, then press.'],['Har galti ke baad beech ka hissa bada ho jaata hai.','The middle gets wider after every miss.']],
    play:{type:'beat',zone:[.41,.59],speed:.9,label:['Kunal ki saans','Kunal’s breath'],button:['Chhod','Let go'],miss:['Kunal|nahi nahi. phir se seeti baj gayi','Kunal|no no. there’s the whistle again']},
    win:A(['“Ab jaa. Main dekh rahi hoon.”','“Now go. I’m watching.”'],'live',{learn:['Darr lagta hai toh Kunal ki angoothi do baar bajti hai. Thak, thak. Ye awaaz yaad rakhna.','When Kunal is frightened his ring taps twice. Tap, tap. Remember that sound.']})}),
  S('live',{time:'16:47',place:['TV par / “Daksh, ek baar aur”','On TV / “Daksh, once more”'],art:onTv({}),mood:'quiet',title:['Kunal live hai.','Kunal is live.'],
    text:[
      ['Host|Aaj bhi unki awaaz aati hai aapko?','Host|Do you still hear his voice?'],
      ['Kunal|nahi. ek show mein usne band ko jhuk ke salaam kiya tha. woh yaad aata hai','Kunal|no. he bowed to the band once, in the middle of a show. that’s what i remember'],
      ['Kunal|drummer ki beti ne bola tha, mere papa ko koi dekhta hi nahi','Kunal|the drummer’s little girl had told him, nobody ever looks at my papa']],
    actions:[A(['“Woh bachchi aaj dekh rahi hogi, Kunal.”','“I bet that little girl was watching, Kunal.”'],'mahim')]}),
  S('channel',{time:'16:45',place:['TV channel / Phone par','TV channel / On the phone'],art:onTv({quote:true,strip:['“Mujhe aaj bhi uski awaaz aati hai.”','“I can still hear his voice.”']}),mood:'tense',title:['Jo usne bola hi nahi','What he never said'],
    play:{type:'call',with:'producer',lines:[
      ['Mysa|Kunal Sethi aaj nahi aayega. Uski call mat lagaiye.','Mysa|Kunal Sethi isn’t coming on. Don’t put his call through.'],
      ['Producer|Madam, unka quote toh screen par hai. “Mujhe aaj bhi uski awaaz aati hai.”','Producer|Madam, his quote is already on screen. “I can still hear his voice.”'],
      ['Mysa|Ye Kunal ne kab bola?','Mysa|When did Kunal say that?'],
      ['Producer|Abhi bolte. Break ke baad.','Producer|He was going to. After the break.'],
      ['Mysa|Main vakeel hoon. Ye line mujhe likh ke bhejiye.','Mysa|I’m a lawyer. Put that line in writing for me.'],
      ['TV par Kunal ka naam hat gaya. Ab kisi heroine ki sagaai ki khabar hai.','Kunal’s name disappears from the TV. Now it’s news about some actress’s engagement.']]},
    actions:[A(['Kunal ko batao','Tell Kunal'],'mahim')]}),
  S('mahim',{time:'16:52',place:['Dadar / Tumhara ghar','Dadar / Your flat'],art:{art:'line',x:34,y:100,zoom:2.1},mood:'still',title:['“rehne de”','“forget it”'],
    play:mahimAsk([['Kunal|theek tha na main','Kunal|was i okay']]),
    variants:[{if:'c2_cut',play:mahimAsk([['Kunal|hat gaya naam. thanks yaar','Kunal|they took my name off. thanks yaar'],['Kunal|angoothi bhi chup hui. darta hoon toh khud thak thak karti hai','Kunal|even my ring has stopped. it taps by itself when i’m scared']])}],
    goal:['Is baar Kunal mazaak nahi kar raha. Kya likhogi?','Kunal isn’t joking this time. What do you write?'],
    actions:[
      A(['“Pata nikalwati hoon. Saath chalenge.”','“I’ll get the address. We’ll go together.”'],'philo',{set:'c2_promise',bond:{kunal:1}}),
      A(['“Woh case band hai, Kunal. Mat khol.”','“That case is closed, Kunal. Leave it shut.”'],'philo',{set:'c2_shut'})]}),
  S('philo',{time:'18:02',place:['Dadar / Phone par','Dadar / On the phone'],art:{art:'fort',x:48,y:58,zoom:1.25,tint:'night'},mood:'quiet',title:['Philo ko sab files yaad hain.','Philo knows every file.'],
    text:[['Kunal se waada kiya hai. File Philo ke paas hogi.','You’ve made Kunal a promise. Philo will have the file.']],
    variants:[{if:'c2_shut',text:[['Kunal ko mana kar diya. Phir bhi tumne Philo ko phone lagaya.','You told Kunal no. Then you rang Philo anyway.']]}],
    play:{type:'call',with:'philo',lines:[
      ['Philo|Namaste, madam. Chhutti ke din aapne phone kiya, sab theek hai?','Philo|Good evening, madam. You’re calling on a holiday. Is everything all right?'],
      ['Mysa|Kunal ki 2012 waali file chahiye. Mahim ka ek pata.','Mysa|I need Kunal’s file from 2012. An address in Mahim.'],
      ['Philo|Zaroor, madam. Kiska pata chahiye?','Philo|Certainly, madam. Whose address would you like?'],
      ['Mysa|Jo aadmi mara tha, uski patni ka.','Mysa|The wife of the man who died.'],
      ['Philo|Unka naam bata dijiye, madam. Main dhoondh deti hoon.','Philo|If you tell me her name, madam, I’ll look it up.']]},
    goal:['Kya bologi?','What do you say?'],
    actions:[
      A(['“Naam… yaad nahi.”','“Her name… I don’t remember.”'],'temple',{set:'c2_forgot'}),
      A(['“File mein likha hoga.”','“It’ll be in the file.”'],'temple',{set:'c2_infile'})]}),
  S('temple',{time:'19:56',place:['Dadar / Mandir','Dadar / The temple'],art:{draw:'c02_phone',tone:'agar',bg:'view11_1',at:'19:56',av:'P',head:['Papa','Papa'],sub:['Plan aaj khatam hai','Plan ends today'],lines:[['*Ye number band ho jaayega.','*This number will be switched off.'],['Ek saal aur?','One more year?']]},mood:'quiet',title:['Papa ka number','Papa’s number'],
    text:[
      ['Maa|Police ne kuch khilaya? Chai khaana nahi hoti.','Maa|Did the police feed you? Tea is not food.'],
      ['Maa|Papa ke number ka plan aaj khatam hai. Bank waale roz unhe loan dene phone karte hain.','Maa|Papa’s phone plan ends today. The bank still rings every day to offer him a loan.'],
      ['Mysa|Toh band kar dijiye.','Mysa|Then cancel it, Maa.'],
      ['Maa|Woh unka naam leke bulaate hain.','Maa|They ask for him by name.']],
    variants:[{if:'c2_lie',text:[
      ['Maa|Court ka kaam ho gaya? Aaj Shivratri hai, Mysu. Court band hai.','Maa|Court work all done? It’s Shivratri, Mysu. The courts are shut.'],
      ['Maa|Papa ke number ka plan aaj khatam hai. Bank waale roz unhe loan dene phone karte hain.','Maa|Papa’s phone plan ends today. The bank still rings every day to offer him a loan.'],
      ['Mysa|Toh band kar dijiye.','Mysa|Then cancel it, Maa.'],
      ['Maa|Woh unka naam leke bulaate hain.','Maa|They ask for him by name.']]}],
    goal:['Maa ki ungli button par hai. Apni ungli saath rakho.','Maa’s finger is on the button. Put yours beside it and hold.'],
    hints:[['Button dabaye rakho, jab tak gola poora na ho.','Keep holding until the circle is full.'],['Paanch second lagenge.','It takes five seconds.']],
    play:{type:'hold',sec:5,label:['Ek saal aur','One more year'],slip:['Maa|Ruk. Gaya kya?','Maa|Wait. Did it go through?']},
    win:A(['Raseed Maa ko do','Give Maa the receipt'],'bell',{learn:['Papa ka number ek saal aur chalega. Kal phir bank ka phone aayega. Kal phir Maa uthayengi.','Papa’s number runs for another year. Tomorrow the bank will ring again. Tomorrow Maa will pick up again.']})}),
  S('bell',{time:'20:00',place:['Dadar / Mandir','Dadar / The temple'],sfx:'bell',mood:'still',
    art:{draw:'c02_phone',mode:'call',tone:'warm',bg:'phoneIra',at:'20:00',av:'K',head:['Kunal (raat ko mat uthana)','Kunal (don’t pick up at night)'],sub:['Phone aa raha hai','Incoming call']},title:['Pehli ghanti','The first bell'],
    text:[
      ['Aarti shuru ho rahi hai. Maa ne thaali tumhari taraf badhayi.','The aarti is starting. Maa holds the thali out to you.'],
      ['Maa|Subah main akeli thi, Mysu.','Maa|I was on my own this morning, Mysu.'],
      ['Phone vibrate ho raha hai. Kunal.','Your phone is buzzing. It’s Kunal.']],
    goal:['Maa ki thaali, ya Kunal ka phone?','Maa’s thali, or Kunal’s call?'],
    timer:{sec:20,say:['Phone baj raha hai','It’s still ringing'],goto:'note',set:'c2_maa'},
    actions:[
      A(['Thaali pakdo. Kunal ko baad mein.','Take the thali. Kunal later.'],'note',{set:'c2_maa'}),
      A(['Phone uthao. “Maa, ek minute.”','Pick up. “One minute, Maa.”'],'note',{set:'c2_kunal',bond:{kunal:1}})]}),
  S('note',{time:'20:14',place:['Dadar / Mandir ke bahar','Dadar / Outside the temple'],art:{art:'view15_2',x:74,y:62,zoom:2.2,tint:'night'},mood:'night',title:['“ghar pe hoon yaar”','“i’m home yaar”'],
    text:[
      ['Maa ke haath kaanp rahe the. Tumne thaali ke neeche apni hatheli rakh di.','Maa’s hands were shaking. You put your palm under the thali.'],
      ['Bahar aake dekha. Kunal ne voice note chhoda hai, 24 second ka.','Outside, you check your phone. Kunal has left a voice note. 24 seconds.']],
    variants:[{if:'c2_kunal',text:[
      ['Kunal|kuch nahi. bas kisi ki awaaz sunni thi','Kunal|it’s nothing. just wanted to hear somebody'],
      ['Call kat gayi. Tum mudi toh Maa ki thaali kisi aur ki beti ne pakad rakhi thi.','The line went dead. When you turned round, someone else’s daughter was holding Maa’s thali.'],
      ['Phir Kunal ka voice note aaya. 24 second.','Then Kunal sent a voice note. 24 seconds.']]}],
    goal:['Kunal kehta hai woh ghar par hai. Kaunsi awaaz kuch aur kehti hai?','Kunal says he’s at home. Which sound says he isn’t?'],
    hints:[['Har awaaz ke baare mein poochho: kya ye ghar mein ho sakti hai?','Ask it about each sound: could you hear this inside a home?'],['Chauthi awaaz itni paas ghar ke andar nahi ho sakti.','The fourth sound could never be that close inside a house.']],
    play:{type:'listen',len:24,ok:[3],marks:[
      {at:3,kind:'voice',t:['“ghar pe hoon yaar. so raha hoon”','“i’m home yaar. going to sleep”']},
      {at:7.5,kind:'tick',t:['Thak, thak. Kunal ki angoothi','Tap, tap. Kunal’s ring']},
      {at:12,kind:'door',t:['Dhapp. Kuch band hua','A thud. Something shuts']},
      {at:16.5,kind:'engine',loud:1,t:['Gadgadahat. Phir hawa ka jhonka','A low rumble. Then a rush of air']},
      {at:21,kind:'step',t:['Kisi ke chalne ki awaaz. Phir chup','Footsteps, then nothing']}],
      why:{0:['Ye toh woh khud keh raha hai. Isi ko check karna hai.','That’s just what he says. It’s what you’re checking.'],1:['Angoothi batati hai woh dara hua hai. Kahaan hai, ye nahi.','The ring tells you he’s scared. Not where he is.'],2:['Darwaaza toh ghar mein bhi hota hai.','There are doors at home too.'],4:['Ghar mein bhi chal sakta hai.','He could be walking around at home.']},
      miss:['Ye awaaz ghar mein bhi ho sakti hai.','You could hear that at home too.']},
    win:A(['Kadam ko batao','Tell Kadam'],'p5',{note:'road',learn:['Ek bhaari truck uske bilkul paas se nikla. Kunal ghar par nahi, kisi badi sadak ke kinaare khada hai. Aur usne tumse chhupaya.','A heavy truck went right past him. Kunal isn’t at home. He’s standing by a big road, and he hid it from you.']})}),
  // ==================== 5 · TEEN NIYAM
  S('p5',{part:5,at:4,time:'22:54',art:{art:'chai',x:10,y:8,zoom:1.12},mood:'night',jump:['Raat, Dadar','Night, Dadar'],title:['Teen niyam','Three rules'],
    ask:['~Khata tumse kya poochhega?','What is ~Khata going to ask you?'],
    text:[
      ['Tumne Kadam ko Kunal ke baare mein bataya. Usne kaha: “Pehle aap mujhse sach boliye. Shinde subah uske ghar jaayega.”','You told Kadam about Kunal. He said: “First you tell me the truth. Shinde will go to his place in the morning.”'],
      ['Office ka keyboard hat chuka hai. ~Khata ke paas ab padhne ko kuch nahi.','The office keyboard is gone. ~Khata has nothing left to read out.'],
      ['23:40 tak 46 minute.','Forty-six minutes to 23:40.']],
    variants:[{if:'c2_msbaki',text:[
      ['Tumne Kadam ko Kunal ke baare mein bataya. Usne kaha: “Meri file mein abhi MS likha hai. Shinde subah uske ghar jaayega.”','You told Kadam about Kunal. He said: “My file still says MS. Shinde will go to his place in the morning.”'],
      ['Office ka keyboard hat chuka hai. ~Khata ke paas ab padhne ko kuch nahi.','The office keyboard is gone. ~Khata has nothing left to read out.'],
      ['23:40 tak 46 minute.','Forty-six minutes to 23:40.']]},
      {if:['-c2_hid','-c2_msbaki',{any:['c2_admitted','c2_owned']}],text:[
      ['Tumne Kadam ko Kunal ke baare mein bataya. Usne kaha: “Aapne aaj sach bola hai. Shinde abhi uske ghar nikal raha hai.”','You told Kadam about Kunal. He said: “You’ve been straight with me today. Shinde is on his way to him now.”'],
      ['Office ka keyboard hat chuka hai. ~Khata ke paas ab padhne ko kuch nahi.','The office keyboard is gone. ~Khata has nothing left to read out.'],
      ['23:40 tak 46 minute.','Forty-six minutes to 23:40.']]}],
    actions:[A(['Papa ki chat kholo','Open your chat with Papa'],'papa')]}),
  S('papa',{time:'22:54',place:['Dadar / Papa ki kursi','Dadar / Papa’s chair'],art:{art:'chair',x:50,y:50,tint:'night'},mood:'night',title:['Papa ko roz ek line','One line to Papa, every night'],
    text:[
      ['Abhishek|Ghar pahunch gayi? Bas “haan” likh do.','Abhishek|Home safe? Just write “yes”.'],
      ['Papa ki chat mein har raat do grey tick aate hain. Neele kabhi nahi hue.','Every night Papa’s chat shows two grey ticks. They have never turned blue.']],
    variants:[{if:'c2_open',text:[
      ['Abhishek|Neeche gaadi mein hoon. Upar nahi aaunga. Bas yahin hoon.','Abhishek|I’m in the car downstairs. I won’t come up. I’m just here.'],
      ['Papa ki chat mein har raat do grey tick aate hain. Neele kabhi nahi hue.','Every night Papa’s chat shows two grey ticks. They have never turned blue.']]}],
    goal:['Aaj Papa ko kya likhogi?','What do you write to Papa tonight?'],
    spots:[H(66,74,['Akhbaar','Newspaper'],null,{secret:true,say:['Ye aaj ka akhbaar hai. Maa roz subah naya rakh deti hai.','It’s today’s paper. Maa puts a new one there every morning.']})],
    actions:[
      A(['“Aapka ek saal aur le liya.”','“I got you one more year.”'],'rule1',{set:'c2_papa1'}),
      A(['“Kunal ko nahi bacha paayi toh?”','“What if I can’t save Kunal?”'],'rule1',{set:'c2_papa2'}),
      A(['“Ek naam yaad nahi aa raha, Papa.”','“There’s a name I can’t remember, Papa.”'],'rule1',{set:'c2_papa3'})]}),
  S('rule1',{time:'23:36',place:['Court Room 6','Court Room 6'],sfx:'latch',mood:'night',
    art:{paper:{style:'court',head:['Court Room 6','Court Room 6'],lines:[['1. Tareekh nahi badlegi.','1. The date does not change.']]}},title:['Pehla niyam','The first rule'],
    play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[
      ['~Khata|1. Tareekh nahi badlegi.','~Khata|1. The date does not change.'],
      ['~Khata ne ye message pin kiya.','~Khata pinned this message.'],
      ['Kunal|sir sunday kar do na. friday ko mera show hai 😂','Kunal|sir can we do sunday. i’ve got a show on friday 😂'],
      ['~Khata|25 February. 21:15. Darj.','~Khata|25 February. 21:15. Recorded.'],
      ['Kunal|sir mazaak tha','Kunal|sir i was joking'],
      ['~Khata likh raha hai…','~Khata is typing…']]},
    actions:[A(['Doosra niyam padho','Read the second rule'],'rule2')]}),
  S('rule2',{time:'23:37',place:['Court Room 6','Court Room 6'],sfx:'latch',art:{art:'dadar',x:20,y:20,zoom:1.5,tint:'night'},mood:'night',title:['Naam kat bhi sakta hai.','A name can come off.'],
    text:[
      ['~Khata|2. Apna gunaah police ko likh ke do aur raseed lo. Ya begunaahi ka saboot do. Naam kat jaayega.','~Khata|2. Write down what you did, give it to the police, get a receipt. Or prove you are innocent. The name comes off.'],
      ['Kunal|matlab bach sakte hain??','Kunal|wait we can get out of this??']],
    goal:['Chhe raaste. Kis kis se naam sach mein katega?','Six ways out. Which ones really work?'],
    hints:[['Teen cheezein chahiye: likha hua, police ke paas, raseed ke saath.','It takes three things: in writing, to the police, with a receipt.'],['Ek bhi cheez kam hai toh naam rahega. Bolna, likhna nahi hota.','If one is missing, the name stays. Saying it isn’t writing it.']],
    play:waysOut({t:['Tumne aaj 10:40 par Kadam ko phone par 2016 bataya','At 10:40 today you told Kadam about 2016 on the phone'],side:'right',why:['Tumne bola tha. Likha Kadam ne. Raseed kisi ne nahi di.','You said it. Kadam wrote it. Nobody gave you a receipt.']}),
    variants:[{if:'c2_hid',play:waysOut({t:['Tum aur Ratan uncle, dono 2016 par chup raho','You and Ratan uncle both keep quiet about 2016'],side:'right',why:['Baarah saal se chup ho. Naam phir bhi likha hai.','You’ve kept quiet for twelve years. Your name’s still there.']})}],
    win:A(['Teesra niyam aa raha hai','The third rule is coming in'],'rule3',{learn:['Bolna kaafi nahi. Likho, police ko do, raseed lo. Kunal ab bhi bach sakta hai. Daksh ek kaagaz door tha.','Saying it isn’t enough. Write it, hand it over, get a receipt. Kunal can still be saved. Daksh was one sheet of paper away.']})}),
  S('rule3',{time:'23:39',place:['Court Room 6','Court Room 6'],sfx:'latch',mood:'night',title:['Teesra niyam','The third rule'],art:{art:'c02_lakdi',x:0,y:80,tint:'night'},
    text:[
      ['~Khata|3. Accused ko bachaane ke liye jhooth bologe, toh tumhara naam bhi likha jaayega.','~Khata|3. Lie to protect an accused and your name goes on too.'],
      ['Kunal|mysa ka naam isliye hai kya','Kunal|is that why mysa’s on it']],
    goal:['Tumhari apni kahi baatein. Kis line se tumhara naam list mein aaya?','Things you said yourself. Which line put your name on the list?'],
    hints:[['Do cheezein ek saath chahiye: jhooth ho, aur kisi accused ke liye ho.','It has to be both: a lie, and for an accused.'],['Sabse purani line padho.','Read the oldest one.']],
    play:ownWords('delay','lie','named'),variants:everyDay,
    win:A(['Kunal ka message kholo','Open Kunal’s message'],'likhdoon',{quiet:true,note:'rules',head:['Chhatha naam','The sixth name'],learn:['2012 mein tum jaanti thi ki sach kuch aur hai. Phir bhi tumne ye court mein bola. List mein chhatha naam isi line ka hai.','In 2012 you knew it wasn’t the truth. You stood up in court and said it anyway. That line is why the sixth name is yours.']})}),
  S('likhdoon',{time:'23:39',place:['Kunal / Sirf tumhe','Kunal / Only to you'],art:{art:'chai',x:92,y:12,zoom:1.9,tint:'night'},mood:'night',title:['“likh doon kya”','“should i write it”'],
    play:shouldI(['Kunal|aur tune bola tha saath chalenge','Kunal|and you said we’d go together']),
    variants:[{if:'c2_shut',play:shouldI(['Kunal|par tune hi bola tha, case band hai','Kunal|but you’re the one who said the case is closed'])}],
    goal:['Uski jaan, ya tumhara license. Kunal ko kya kahogi?','His life or your licence. What do you tell Kunal?'],
    timer:{sec:30,say:['23:40 hone waale hain','It’s almost 23:40'],goto:'naam',set:'c2_wait'},
    actions:[
      A(['“Likh de. License jaata hai toh jaaye.”','“Write it. If I lose the licence, I lose it.”'],'naam',{set:'c2_write',bond:{kunal:1}}),
      A(['“Ruk. Pehle main file dekh loon.”','“Wait. Let me look at the file first.”'],'naam',{set:'c2_wait'})]}),
  S('naam',{time:'23:40',threat:null,place:['Court Room 6','Court Room 6'],art:'chair',mood:'night',title:['~Khata ka sawaal','~Khata’s question'],
    text:[['~Khata|Mahim mein jiski jaan gayi, uski patni ka naam likhein.','~Khata|Write the name of the wife of the man who died in Mahim.']],
    variants:[{if:'c2_dared',text:[
      ['~Khata|07:34 par tumne kaha tha, abhi poochho.','~Khata|At 07:34 you said, ask me now.'],
      ['~Khata|Mahim mein jiski jaan gayi, uski patni ka naam likhein.','~Khata|Write the name of the wife of the man who died in Mahim.']]},
      {if:'c2_infile',play:nameLost(['Philo|Aapne kaha tha naam file mein hoga. Maine poori file dekh li.','Philo|You said her name would be in the file. I’ve been through all of it.'])}],
    goal:['Naam yaad karo. Teen jagah dekh sakti ho. Ek minute hai.','Remember her name. You can look in three places. You have one minute.'],
    hints:[['File, Philo ka message, us din ka court. Teeno kholo.','The file, Philo’s message, that day in court. Open all three.'],['Teeno dekh liye? Toh “Khaali chhod do” dabao.','Looked in all three? Then press “Leave it blank”.']],
    play:nameLost(['Philo|Aapko naam yaad nahi tha, isliye maine poori file dekh li.','Philo|You couldn’t remember her name, so I’ve been through the whole file.']),
    win:A(['Screen dekhti raho','Keep looking at the screen'],'last',{quiet:true,head:['23:41','23:41'],learn:['Poora ek minute. Ek akshar nahi.','A whole minute. Not one letter.']})}),
  S('last',{time:'23:41',place:['Court Room 6','Court Room 6'],art:{art:'dadar',x:55,y:80,zoom:2.4,tint:'night'},mood:'night',title:['Khaali jagah','The blank'],
    play:lastChat(wrote,papa1),
    variants:[
      {if:'c2_papa2',play:lastChat(wrote,papa2)},
      {if:'c2_papa3',play:lastChat(wrote,papa3)},
      {if:'c2_wait',play:lastChat(waited,papa1)},
      {if:['c2_wait','c2_papa2'],play:lastChat(waited,papa2)},
      {if:['c2_wait','c2_papa3'],play:lastChat(waited,papa3)}],
    actions:[A(['Tareekh phir se padho','Read the date again'],'end')]}),
  S('end',{end:true,time:'23:43',place:['Dadar / Tumhara ghar','Dadar / Your flat'],mood:'night',
    art:{art:'view08_1',x:30,y:50,tint:'cold'},
    title:['Patni ka naam: ________','His wife’s name: ________'],
    text:[
      ['24 February 2016. Usi din tumne Ratan uncle ko likha tha: “Mujhe mat batao.”','24 February 2016. The same day you wrote to Ratan uncle: “Don’t tell me.”'],
      ['Us aurat ka naam tum bhooli nahi thi.','You didn’t forget that woman’s name.'],
      ['Tumne kabhi poochha hi nahi tha.','You never asked.']],
    next:['Tumhara phone koi aur bhi padh raha hai. Aur Kunal ke paas do raatein hain.','Somebody else is reading your phone. And Kunal has two nights left.']})
  ]}
})
