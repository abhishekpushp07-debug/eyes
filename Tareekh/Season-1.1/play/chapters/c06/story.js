// Chapter 6 · Saatvin ghanti. One Sunday, one question: who is reading my messages?
TAREEKH.chapter(6, ({S,A,H}) => {
  // every pair of flags gets its own version of a scene
  const mix = (a,b,make) => a.flatMap(x => b.map(y => ({if:[x,y],...make(x,y)})))
  const BLUE = ['Kaanch ke bahar patti par neeli roshni hui. Tumhara phone.','Blue light on the ledge outside the glass. Your phone.']
  // what Abhishek knows by the evening about the sorry somebody else read
  const sorry = {
    c6_SACH:[['Abhishek|Kal waali sorry phir se bolun? Is baar seedha tumhe.','Abhishek|Shall I say last night’s sorry again? Straight to you this time.'],['Mysa|Bolo. Is baar main jaag rahi hoon.','Mysa|Go on. I’m awake this time.']],
    c6_OODH:[['Abhishek|Maa ne bataya, 23:38 par tum so rahi thin. Subah jhooth kyun bola?','Abhishek|Your mother says you were asleep at 23:38. Why did you lie this morning?'],['Mysa|Tumhari mummy pehle hi dari hui thin. Ek kaafi hai.','Mysa|Your mother was already scared. One of you was enough.']]
  }
  const kadamFirst = {
    c6_FILM:['Kadam|19:31. Film dekhi. Phone ke paas koi nahi. Aapke dost ka baaya pair galat hai.','Kadam|19:31. Watched the film. Nobody near the phone. Your friend’s left foot is wrong.'],
    c6_WORDS:['Kadam|19:31. Kaagaz mila. Likha hai film hai. Film nahi hai.','Kadam|19:31. Got the statement. It says there is a film. There is no film.']
  }
  const kadamLast = {
    c6_TYPED:['Kadam|09:58 waala naam bhi unke paas hai.','Kadam|Then they have the name from 09:58 too.'],
    c6_HELD:['Kadam|Naam aapne phone par nahi likha. Theek kiya.','Kadam|You kept the name off the phone. Right call.']
  }
  const kadam = (film,name) => [
    kadamFirst[film],
    ['Mysa|Screen mere hi daftar mein hai. Abhi koi uske saamne se utha.','Mysa|The screen is in my own office. Somebody just got up from it.'],
    ['Kadam|Do aadmi nikal chuke hain. Aap mat jaaiye. Unhe lagta hai aap neeche khadi hain.','Kadam|Two men are on their way. Don’t go. They think you’re standing downstairs.'],
    ['Kadam|Taala subah aapke saamne khulega. Raat ko toda, toh kahenge saboot humne rakha.','Kadam|We unlock it in the morning, in front of you. Break in tonight and they’ll say we planted it.'],
    kadamLast[name]
  ]
  const rings = {
    c6_SIX:['~Khata|Saat ghantiyan bajin. Aapne chhe likha. Ek ka hisaab nahi hai.','~Khata|Seven rings. You wrote six. One is unaccounted for.'],
    c6_ALL7:['~Khata|Saat ghantiyan bajin. Aapne saaton uski maa ke naam likhin. Ek jhooth hai.','~Khata|Seven rings. You put all seven down to his mother. One is a lie.']
  }
  const names = {
    c6_TYPED:['~Khata|Anjali. 09:58. Kadam ko likha. Mujhe nahi.','~Khata|Anjali. 09:58. Written to Kadam. Not to me.'],
    c6_HELD:['~Khata|Mahim waala naam aapko mil gaya. 09:58. Likha nahi.','~Khata|You have the name from Mahim. 09:58. Not written down.']
  }
  const khata = (r,n) => ({type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[
    ['23:40','23:40'],
    rings[r],
    names[n],
    ['~Khata|19:17. Aapne likha, aap neeche hain. Aap neeche nahi thin.','~Khata|19:17. You wrote that you were downstairs. You were not downstairs.'],
    ['~Khata|Woh naam kisne dikhaya. Likhein.','~Khata|Who showed you that name. Write it.'],
    ['~Khata|Badle mein 29 February ka waqt likha jaayega.','~Khata|In return, the hour for 29 February will be given.']
  ]})
  const after = {
    c6_GAVE:[
      ['Hira|Madam, abhi kisi ne phone kiya. Mera naam liya aur kaat diya.','Hira|Madam, someone just rang. Said my name and hung up.'],
      ['Hira|Aapne likha na?','Hira|You wrote it, didn’t you?']],
    c6_KEPT:[
      ['Hira|Machine pe dhakkan daal diya. Is baar sach mein.','Hira|I’ve covered the typewriter. For real this time.'],
      ['Hira|Subah kaagaz laati hoon. Chai aapki taraf se. Asli waali.','Hira|I’ll bring the papers tomorrow. You’re buying the tea. Real tea.']],
    c6_QUIET:[
      ['Hira|Machine band hai. Phir bhi neend nahi aa rahi.','Hira|The typewriter’s quiet. I still can’t sleep.'],
      ['Hira|Subah kaagaz laati hoon, madam.','Hira|I’ll bring the papers tomorrow, madam.']]
  }
  const third = {
    DOCTOR:['~Khata ki list mein ab likha hai: 3. Dr Wadhwa, 29 February. Do din.','~Khata’s list now says: 3. Dr Wadhwa, 29 February. Two days.'],
    none:['~Khata ki list mein Lata ka naam kata hua hai. 29 February khaali hai.','On ~Khata’s list Lata is crossed out. 29 February is blank.']
  }
  const guard = ['More|Madam, 29 ki list. Kadam saheb ne haath mein dene ko bola.','More|Madam, the list for the 29th. Kadam saheb said into your hand only.']
  const HOUR = ['~Khata|29 February. Raat do baje. Darj.','~Khata|29 February. Two in the morning. Recorded.']
  const later = (d,h,a) => [...a === 'c6_GAVE' ? [HOUR] : [],...after[a],...a === 'c6_GAVE' ? [] : [third[d]],...h === 'c6_HELD' ? [guard] : []]
  const promise = [
    ['Mummy|Beti? Patti ke andar se bhi sab dikhta hai mujhe. Tu seedhi utar rahi hai.','Mummy|Beti? I can see everything, even through this bandage. You’re going down the stairs.'],
    ['Mysa|Aunty, deewar dekhiye.','Mysa|Look at the wall, Aunty.'],
    ['Tumne jaali ke beech se do ungliyan andar ki. Deewar par Abhishek ki parchhai ke seeng nikal aaye.','You slip two fingers in through the grille. On the wall, Abhishek’s shadow grows horns.'],
    ['Mummy|Arrey! Tu bhi mere bete ke seeng banaati hai!','Mummy|Arrey! You give my son horns too!'],
    ['Mummy|Agle Sunday dono aankh khulengi. Sabse pehle isko naachte dekhna hai. Tu sikha.','Mummy|Next Sunday I get both eyes back. The first thing I want to see is him dancing. You teach him.']
  ]
  const slip = {
    c6_BLANK:['Abhishek|Dabbe par naam nahi tha. Namak ne bata diya.','Abhishek|There was no name on the tiffin. The salt gave you away.'],
    c6_NAMED:['Abhishek|Parchi par hum dono ka naam hai. Frame karwa loon?','Abhishek|Both our names on one slip. Should I get it framed?']
  }
  return {
  title:['Saatvin ghanti','The seventh ring'],
  date:['Ravivaar, 27 February','Sunday, 27 February'],
  cover:{art:'c06_patti2',x:22,y:60},
  hook:['Tum so rahi thin. Kisi ne tumhara message padh liya.','You were asleep. Somebody read your message.'],
  threat:{label:['~Khata likhega','~Khata writes'],time:'23:40'},
  recap:[
    ['~Khata naam ke anjaan number ne chhe logon ki list bheji. Har naam ke aage maut ki tareekh. Aakhri naam tumhara hai: 9 March.','An unknown number called ~Khata sent a list. Six names, each with a date to die. The last one is you: 9 March.'],
    ['~Khata ko woh baatein pata hain jo sirf tumhare phone mein thin. Koi use padhta hai.','~Khata knows things that were only ever on your phone. Somebody is reading it.'],
    ['Mahim mein Ashok naam ka typist mara tha. ~Khata uski biwi ka naam maang raha hai. Tumhe yaad nahi.','A typist called Ashok was killed at Mahim. ~Khata wants his wife’s name. You can’t remember it.']
  ],
  line:[
    ['07:02',['Kisi ne padh liya','Someone read it']],
    ['09:31',['Chaawal ka daana','A grain of rice']],
    ['10:57',['Saatvin ghanti','The seventh ring']],
    ['18:43',['Phone akela tha','The phone was alone']],
    ['19:10',['Neeli khidki','The blue window']],
    ['23:40',['~Khata likhega','~Khata writes']]
  ],
  defaults:{KUNAL_SAFE:true,DOCTOR:true},
  people:[
    {id:'mummy',link:false,names:['Mummy'],name:'Mummy',say:['Abhishek ki mummy','Abhishek’s mother'],about:['Abhishek ki mummy. Aaj aankh ka operation hai. Unka kehna hai ki unhe sab dikhta hai.','Abhishek’s mother. She’s having an eye operation today. She says she can see everything.']},
    {id:'hira',names:['Hira'],name:'Hira',say:['court gate ki copy waali','makes copies at the court gate'],about:['Court ke gate par copy ki dukaan chalati hai. Ashok ki bagal mein baithti thi. Naam jaanti hai, bolti nahi.','She runs the copy shop at the court gate. She used to sit next to Ashok. She knows names. She doesn’t say them.']},
    {id:'ashok',names:['Ashok Sawant','Ashok'],name:'Ashok Sawant',say:['court ke gate ka typist','the typist at the court gate'],about:['Court ke gate par typing karta tha. 3 June 2011 ko Mahim mein Kunal ki gaadi se maut hui.','He typed papers at the court gate. Killed at Mahim by Kunal’s car on 3 June 2011.']},
    {id:'anjali',names:['Anjali'],name:'Anjali',say:['Ashok ki biwi','Ashok’s wife'],about:['Shaadi ke din Ashok ki biwi ka naam. Ab woh doosre naam se rehti hai. Hira nahi batati kaunsa.','The name Ashok’s wife was given on her wedding day. She goes by another one now. Hira won’t say which.']},
    {id:'ladka',link:false,names:['Ladka','Boy'],name:['Ladka','Boy'],say:['board dho raha hai','washing the sign'],about:['Netra Kendra ka board dho raha hai.','He’s washing the sign at the eye hospital.'],generic:true}
  ],
  evidence:{
    khula:{title:['Khula hua message','The opened message'],text:['06:00 ka message khula hua tha. Tum 07:02 par uthi thin.','The 06:00 message was already open. You woke up at 07:02.'],art:{screen:{head:['Judge Sahab','Judge Sahab'],sub:['06:00 · padha gaya','06:00 · read'],lines:[['Judge Sahab|Suprabhat 🌺','Judge Sahab|Good morning 🌺']]}}},
    keel:{title:['Khaali keel','The empty nail'],text:['Deewar par sirf keel hai. Aankh jaanchne ka board safai ke liye utra hua hai.','There’s only a nail on the wall. The eye chart has been taken down for cleaning.'],art:{art:'c06_deewar',x:66,y:6,zoom:1.7}},
    seeng:{title:['Seeng waali photo','The photo with horns'],text:['Taxi mein Mummy ne Abhishek ke seeng banaye. Photo bina chashme ke khichi.','Mummy gave Abhishek horns in the taxi. She took it without her glasses.'],art:{screen:{head:['Mummy','Mummy'],sub:['08:06','08:06'],lines:[['Mummy|📷 Mere bete ke seeng nikal aaye','Mummy|📷 My son has grown horns']]}}},
    thaili:{title:['Mudi hui neeli thaili','The crushed blue cover'],text:['Mummy ke ek pair par neeli thaili hai. Doosri mutthi mein dab ke gola ban gayi.','Mummy has a blue cover on one foot. The other one she has crushed into a ball.'],art:{art:'c06_kamra',x:27,y:96,zoom:3.1}},
    mohar:{title:['Hira ki tooti mohar','Hira’s chipped stamp'],text:['Hira ki har copy ke neeche neeli mohar hoti hai. Tooti hui hai, isliye aadha gola hi chhapta hai.','Every copy Hira makes has a blue stamp at the foot. It’s broken, so it only prints half a circle.'],art:{draw:'c06_stamp'}},
    naam:{title:['Chaawal ka daana','The grain of rice'],text:['Shaadi ke din dulhan ka naam: Anjali. Uski ungli par patti thi, isliye Ashok ne likha. Ab woh kis naam se rehti hai, Hira nahi batati.','The bride’s name on her wedding day: Anjali. Her finger was bandaged, so Ashok wrote it. Hira won’t say what she’s called now.'],art:{draw:'c06_grain'}},
    dhakkan:{title:['Hira ki baat','What Hira said'],text:['“Typewriter pe dhakkan daal diya. Hafta bhar ghanti nahi bajegi.”','“I’ve covered my typewriter. That bell won’t ring for a week.”'],art:{art:'view06_1',x:90,y:30,zoom:1.6}},
    saatvin:{title:['Saatvin ghanti','The seventh ring'],text:['Band dabbe mein screen jali, phone baja, phir chup. Kisi ka haath nahi laga.','Inside a locked box a screen lit up, a phone rang, then stopped. No hand touched it.'],art:{art:'c06_tala2',x:53,y:50,zoom:1.7}},
    gole:{title:['Teen jo nahi khule','The three nobody opened'],text:['Machine sab padhti. Isne Philo, Mugdha aur Maa ke message chhod diye. Ye koi insaan hai.','A program would read everything. This reader left Philo’s, Mugdha’s and Maa’s. It’s a person.'],art:{screen:{head:['27 February','27 February'],sub:['band','unopened'],lines:[['🔵 06:50 Philo','🔵 06:50 Philo'],['🔵 07:02 Mugdha','🔵 07:02 Mugdha'],['🔵 13:40 Maa','🔵 13:40 Maa']]}}},
    teenwaqt:{title:['Teen waqt','Three times'],text:['Hira ka message. Bheja 18:43:34. Pahuncha 18:43:35. Padha gaya 18:43:37.','Hira’s message. Sent 18:43:34. Delivered 18:43:35. Read 18:43:37.'],art:{paper:{style:'receipt',head:['Hira ka message','Hira’s message'],lines:[['Bheja          18:43:34','Sent           18:43:34'],['Pahuncha       18:43:35','Delivered      18:43:35'],['Padha gaya     18:43:37','Read           18:43:37']],mark:[2]}}},
    patti:{title:['Akela phone','The phone on its own'],text:['18:43:37. Patti par phone ke paas koi nahi. Tumhara haath Abhishek ke kandhe par hai.','18:43:37. Nobody near the phone on the ledge. Your hand is on Abhishek’s shoulder.'],art:{draw:'c06_ledge',at:'18:43:37',lit:true,hand:true}},
    ghanti:{title:['Saatvin awaaz: ting','The seventh sound: ting'],text:['Hira ke call mein, uski awaaz ke peechhe. Ek chhoti ghanti.','On Hira’s call, behind her voice. One small bell.'],art:{art:'phoneAbhishek',x:15,y:55,zoom:1.9}},
    khidki:{title:['Neeli khidki','The blue window'],text:['Sunday shaam 19:16. Daftar band hai. Andar ek screen jal rahi hai.','Sunday evening, 19:16. The office is shut. Inside, a screen is lit.'],art:{art:'c06_neeli',x:77,y:58,zoom:1.8}},
    utha:{title:['Do second mein khada hua','Up in two seconds'],text:['19:17. Tumne likha: “Main daftar ke neeche hoon.” Do second baad neeli khidki mein koi khada hua, aur chala gaya.','19:17. You wrote: “I’m downstairs at the office.” Two seconds later somebody stood up in the blue window, and left.'],art:{art:'c06_khidki',x:20,y:50}},
    teesri:{title:['Teesri copy','The third copy'],text:['Log do copy maangte hain. Hira teen banaati hai. Teesri us din ke liye jab koi jhooth bole.','People ask for two copies. Hira makes three. The third is for the day somebody lies.'],art:{draw:'c06_stamp',sheets:3}},
    teenpanne:{title:['Teen panne','Three pages'],text:['Ek anjaan number ne bheje. 2016 ke case mein tumhare sawaal. Witness ka naam kata hua hai. Neeche Hira ki aadhi mohar.','From an unknown number. Your questions from the 2016 case. The witness’s name is cut out. Hira’s half stamp at the foot.'],art:{draw:'c06_stamp',page:true}}
  },
  questions:[
    {q:['Mere message kahan se padhe ja rahe hain?','Where are my messages being read?'],from:'a1',to:'f7',a:['Mere apne daftar ke ek computer par. Wahan mera chat khula hai.','On a computer in my own office. My chats are open there.']},
    {q:['Padhne waala program hai ya insaan?','Is the reader a program or a person?'],from:'a3',to:'p4',a:['Insaan. Program ek bhi message chhodta nahi.','A person. A program doesn’t skip messages.']},
    {q:['Ashok ki biwi ka naam kya tha?','What was Ashok’s wife called?'],from:'p2',to:'c4',a:['Anjali. Shaadi ke din chaawal ke daane par likha tha.','Anjali. It was written on a grain of rice on her wedding day.']},
    {q:['Hira Sunday shaam ko kahan thi?','Where was Hira on Sunday evening?'],from:'p5',to:'f4',a:['Ghar nahi. Court ke gate par, tumhare daftar ke saamne.','Not at home. At the court gate, across from your office.']},
    {q:['19:17 par us khidki mein kaun khada hua?','Who stood up in that window at 19:17?'],from:'f7'},
    {q:['Anjali ab kis naam se rehti hai?','What name does Anjali go by now?'],from:'c4'},
    {q:['••417 kaun hai? Mere sawaal uske paas kaise pahunche?','Who is ••417? How did they get my questions?'],from:'n4'}
  ],
  scenes:[

  // ───────────────────────── 1 · morning
  S('p1',{part:1,at:0,time:'07:02',art:{art:'c06_takiya',x:42,y:13},mood:'quiet',
    title:['Phone takiye ke neeche tha','The phone was under your pillow'],jump:['Subah','Morning'],
    ask:['Mera message kaun padhta hai?','Who is reading my messages?'],
    text:[
      ['Dadar. Ravivaar. Tum abhi uthi ho.','Dadar. Sunday. You’ve just woken up.'],
      ['Paanch din se ~Khata ko woh sab pata hai jo sirf tumhare phone mein tha.','For five days ~Khata has known things that were only on your phone.'],
      ['Aaj court band hai. Aaj pata lagaogi kaise.','Court is closed today. Today you find out how.']],
    actions:[A(['Phone uthao','Pick up the phone'],'a1')]}),

  S('a1',{time:'07:02',place:['Dadar, tumhara ghar','Dadar, your flat'],mood:'quiet',sfx:'buzz',
    title:['Raat ke teen message','Three messages overnight'],
    text:[
      ['Mysa|Aankh abhi khuli hai. Phone raat bhar mere sar ke neeche tha.','Mysa|I’ve only just opened my eyes. It was under my head all night.'],
      ['Mysa|Maine inme se ek bhi nahi khola.','Mysa|I haven’t opened a single one of these.']],
    goal:['Ek message ke saath kuch galat hai. Use chhuo.','Something is wrong with one of these messages. Tap it.'],
    hints:[['Naye message ke aage neela gola hota hai.','A new message has a blue dot in front of it.'],['Teen message hain. Gole kitne hain?','Three messages. How many dots?']],
    play:{type:'line',paper:{style:'card',head:['Raat ke message','Overnight'],lines:[
      ['\u2003\u200906:00 · Judge Sahab: Suprabhat 🌺 Baari sabki aati hai','\u2003\u200906:00 · Judge Sahab: Good morning 🌺 Everyone’s turn comes'],
      ['🔵 06:50 · Philo: Neeche ki chaabi mere paas hai, madam','🔵 06:50 · Philo: I have the downstairs key, madam'],
      ['🔵 07:02 · Mugdha: Captions daftar ki tray mein hain','🔵 07:02 · Mugdha: Captions are in the office tray']]},ok:[0],
      why:{1:['Gola hai. Naya hai. Kisi ne nahi khola.','It has its dot. It’s new. Nobody has opened it.'],2:['Gola hai. Abhi abhi aaya hai.','It has its dot. It only just came in.']},
      miss:['Dhyaan se. Teenon ek jaise nahi hain.','Look closely. They’re not all the same.']},
    win:A(['Kadam ko phone karo','Ring Kadam'],'a2',{note:'khula',learn:['Judge Sahab ka message khula hua hai. Kisi ne 06:00 aur 07:02 ke beech padh liya. Tumhare takiye ke neeche.','Judge Sahab’s message is already open. Somebody read it between 06:00 and 07:02. Under your pillow.']})}),

  S('a2',{time:'07:24',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'vikrant',x:44,y:25,zoom:1.1,tint:'dawn'},
    title:['Kadam ka call','Kadam calls'],
    play:{type:'call',with:'kadam',lines:[
      ['Kadam|07:24. Boliye.','Kadam|07:24. Go ahead.'],
      ['Mysa|Main so rahi thi. Phir bhi mera message padha gaya.','Mysa|I was asleep. Somebody read my message anyway.'],
      ['Kadam|29 ko Matunga mein do logon par pehra hai. Tareekh pata hai. Waqt nahi.','Kadam|On the 29th we’re guarding two people in Matunga. I have the date. I don’t have the hour.'],
      ['Kadam|Kaun kahan khada hoga, woh list is phone par nahi bhejunga.','Kadam|The list of who stands where is not coming to that phone.'],
      ['Kadam|~Khata har raat 23:40 par likhta hai. Usse pehle bataiye, kaun padhta hai.','Kadam|~Khata writes every night at 23:40. Tell me who’s reading before that.']]},
    actions:[A(['“Usse pehle bata dungi.”','“You’ll know before that.”'],'a3')]}),

  S('a3',{time:'07:30',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'phoneMysa',x:78,y:25,zoom:1.7,tint:'dawn'},
    title:['Teen hi tareeke hain','There are only three ways'],
    text:[['Mysa|Phone mere sar ke neeche tha. Toh padha kaise?','Mysa|The phone was under my head. So how did they read it?']],
    goal:['Ek andaaza lifaafe mein band karo. Raat tak baaki do galat nikal jaayenge.','Seal one guess. By tonight the other two will be ruled out.'],
    play:{type:'bet',key:'c6',ask:['Tumhe kya lagta hai?','What do you think?'],options:[
      ['Phone ke andar koi program hai','There’s a program inside the phone'],
      ['Message raaste mein padha jaata hai, mujh tak aane se pehle','They’re read on the way, before they reach me'],
      ['Mera chat kisi aur screen par bhi khula hai','My chats are open on another screen too']],
      seal:['Mysa|Raat tak dekhte hain.','Mysa|Let’s see by tonight.']},
    win:A(['Lifaafa rakh do','Put the envelope away'],'a4')}),

  S('a4',{time:'08:06',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'phoneMysa',x:45,y:62,zoom:1.35,tint:'dawn'},
    title:['Abhishek ki mummy','Abhishek’s mother'],
    play:{type:'chat',with:'mummy',lines:[
      ['📷 Taxi mein Abhishek. Sar ke peechhe do ungliyan.','📷 Abhishek in a taxi. Two fingers up behind his head.'],
      ['Mummy|Mere bete ke seeng nikal aaye. Bina chashme ke khichi hai','Mummy|My son has grown horns. Took it without my glasses'],
      ['Mummy|Aaj mera aankh ka operation hai. Tum dono kal lade the na. Phir bhi aa ja, woh bahut dara hua hai','Mummy|My eye operation is today. You two fought yesterday no. Come anyway, he is very scared'],
      ['Mummy|Padh liya na? Toh jawaab de','Mummy|You read it no? So answer'],
      ['Mysa|Aunty, maine toh abhi khola.','Mysa|Aunty, I’ve only just opened it.'],
      ['Mummy|Yahan do minute se neela tick hai. Mujhe sab dikhta hai beta','Mummy|Blue ticks here since two minutes. I can see everything beta']]},
    goal:['Tumhe Hira se usi hospital ke neeche milna hai. Mummy ko kya likhogi?','You’re meeting Hira right below that hospital. What do you write to Mummy?'],
    actions:[
      A(['“Aunty, darr kisko lag raha hai?”','“Aunty, who exactly is scared?”'],'b1',{set:'c6_ASKED',note:'seeng'}),
      A(['“Do minute ke liye aati hoon.”','“I’ll come up for two minutes.”'],'b1',{set:'c6_TWO',note:'seeng'})]}),

  S('b1',{time:'08:41',place:['Vile Parle, Netra Kendra','Vile Parle, the eye hospital'],art:'c06_kamra',mood:'still',
    title:['Mummy ka plan','Mummy has a plan'],
    text:[
      ['Mummy|Do minute? Itne mein toh chai bhi nahi ubalti.','Mummy|Two minutes? Tea takes longer than that.'],
      ['Mummy|Sun. Abhishek form bhar raha hai. Tu auto rok. Hum ghar chalte hain.','Mummy|Listen. Abhishek’s busy with the form. You stop a rickshaw. We’re going home.'],
      ['Mysa|Aur operation?','Mysa|And the operation?'],
      ['Mummy|Kiska? Mujhe toh sab dikhta hai.','Mummy|Whose? I can see everything.']],
    variants:[{if:'c6_ASKED',text:[
      ['Mummy|Mujhe lag raha hai darr. Ye bhi koi likh ke poochhne ki baat hai?','Mummy|I’m the scared one. Is that a thing to ask somebody in writing?'],
      ['Mummy|Sun. Abhishek form bhar raha hai. Tu auto rok. Hum ghar chalte hain.','Mummy|Listen. Abhishek’s busy with the form. You stop a rickshaw. We’re going home.'],
      ['Mysa|Aur operation?','Mysa|And the operation?'],
      ['Mummy|Kiska? Mujhe toh sab dikhta hai.','Mummy|Whose? I can see everything.']]}],
    goal:['Kamra dekho. Kya Mummy ko sach mein sab dikhta hai?','Look round the room. Can Mummy really see everything?'],
    spots:[
      H(48,20,['Saamne ki deewar','The wall in front'],null,{once:true,set:'c6_nail',note:'keel',say:['Ek khaali keel. Neeche parchi: “Aankh jaanchne ka board aaj safai mein hai.”','An empty nail. A note below it: “The eye chart is out for cleaning today.”']}),
      H(29,87,['Neeli thaili','The blue cover'],null,{once:true,note:'thaili',say:['Mummy ke ek pair par neeli thaili hai. Doosri yahan padi hai. Mutthi mein dab ke gola ban gayi.','Mummy has a blue cover on one foot. The other one’s here, squeezed into a ball.']}),
      H(46,75,['Mummy ka bag','Mummy’s handbag'],null,{secret:true,say:['Bag mein chappal, do paratha aur auto ke khulle paise. Ye plan kal raat ka hai.','In the bag: slippers, two parathas, exact change for a rickshaw. She planned this last night.']})],
    actions:[A(['“Aunty, ek baar phir boliye.”','“Say that once more, Aunty.”'],'b2',{if:'c6_nail'})]}),

  S('b2',{time:'08:46',place:['Vile Parle, Netra Kendra','Vile Parle, the eye hospital'],
    title:['Mummy ko sab dikhta hai','Mummy can see everything'],
    goal:['Mummy ki ek baat jhooth hai. Use chuno, phir saboot dikhao.','One of these is a lie. Pick it, then show her the proof.'],
    hints:[['Mummy ne kya padh ke sunaya? Woh cheez kamre mein hai kya?','What did she read out? Is it even in the room?'],['Board waali baat chuno. Khaali keel dikhao.','Pick the line about the chart. Show her the empty nail.']],
    play:{type:'confront',who:'mummy',art:{draw:'c06_deewar'},stamp:['RATTA!','BY HEART!'],lie:1,cards:['seeng','keel','thaili'],proof:'keel',
      lines:[
        {t:['Chashma bag mein hai. Zaroorat hi nahi padti.','My glasses are in my bag. I never need them.'],press:['Mummy|Kal daal mein cheeni daal di thi. Woh toh kisi se bhi ho sakta hai.','Mummy|I put sugar in the dal yesterday. That could happen to anyone.']},
        {t:['Saamne ka board yahin baithe padh liya. E, F, P, T, O, Z.','I read that chart from right here. E, F, P, T, O, Z.'],press:['Mummy|Phir se? E, F, P, T, O, Z. Ulta bhi aata hai. Z, O, T…','Mummy|Want it again? E, F, P, T, O, Z. I can do it backwards. Z, O, T…']},
        {t:['Doctor ko bhi koi jaldi nahi lagti.','The doctor’s in no hurry either.'],press:['Mummy|Poochha nahi maine. Par shakal waisi thi.','Mummy|I didn’t ask him. He just had that sort of face.']},
        {t:['Aur darr? Main cooker ke bagal mein khadi rehti hoon.','And scared? I stand right next to the pressure cooker.'],press:['Mummy|Haath thand se kaanp raha hai. February hai na.','Mummy|My hand’s shaking because it’s cold. It’s February.']}],
      wrong:{
        seeng:['Mummy|Dekha? Itni achhi photo koi andha khich sakta hai?','Mummy|See? Could a blind woman take a photo that good?'],
        thaili:['Mummy|Haath kaanpa toh kya hua? Board toh padh liya na maine.','Mummy|So my hand shakes. I still read that chart, didn’t I?'],
        keel:['Mummy|Keel? Keel ka isse kya lena dena?','Mummy|A nail? What’s a nail got to do with it?']},
      miss:['Mummy|Beta, vakeel tu court mein hai. Yahan main hoon.','Mummy|You’re the lawyer in court, beta. In here it’s me.'],
      win:[
        ['Mysa|Aunty, wahan board hai hi nahi. Sirf keel hai.','Mysa|Aunty, there’s no chart on that wall. Just a nail.'],
        ['Mummy|Raat bhar yaad kiya tha maine. Koi matlab bhi nahi banta uska.','Mummy|I was up all night learning it. It doesn’t even mean anything.'],
        ['Mummy|Ek ghanta meri aankh band rahegi. Us ek ghante Abhishek ko kaun dekhega?','Mummy|My eyes will be shut for an hour. Who watches Abhishek for that hour?'],
        ['Mysa|Main.','Mysa|I will.'],
        ['Mummy|Pakka? Toh 10:20 par isko phone karna. Na uthaye toh phir karna. Main ghanti ginungi.','Mummy|Promise? Then ring him at 10:20. No answer, ring again. I’ll be counting.']]},
    win:A(['Abhishek ko dhoondho','Go and find Abhishek'],'b4',{head:['Pakdi gayin','Caught'],learn:['Mummy ne woh padh diya jo kamre mein tha hi nahi. Kya koi tumhare message bhi aise hi padhta hai? Phone ke paas aaye bina?','Mummy read something that wasn’t even in the room. Is somebody reading your messages the same way? Without ever coming near your phone?']})}),

  S('b4',{time:'08:58',place:['Vile Parle, Netra Kendra','Vile Parle, the eye hospital'],mood:'still',sfx:'buzz',
    art:{screen:{head:['Abhishek (bill mat dena)','Abhishek (no bill, please)'],sub:['kal raat','last night'],lines:[['Abhishek|Galti meri thi. Sorry. So gayi kya?','Abhishek|That was my fault. Sorry. Are you asleep?'],['23:38 · padha gaya','23:38 · read']]}},
    title:['23:38 par kya aaya tha?','What came at 23:38?'],
    text:[
      ['Abhishek|Raat ko sorry likha. Tumne padh li. Jawaab nahi diya.','Abhishek|I wrote sorry last night. You read it. You didn’t answer.'],
      ['Tum so rahi thin. Ye message abhi pehli baar dekha.','You were asleep. This is the first you’ve seen of it.'],
      ['Abhishek|Main ek baje tak neele tick dekhta raha.','Abhishek|I watched the blue ticks till one.'],
      ['Mummy|Ab bhaagega. Annual day se bhi bhaaga tha. Prateek chaar minute dono haath upar kiye khada raha.','Mummy|Now he’ll run. He ran on annual day too. Prateek stood four minutes, both hands up.']],
    goal:['Uski sorry kisi aur ne padhi. Operation abhi hai. Abhishek se kya kahogi?','Somebody else read his sorry. The operation is now. What do you tell him?'],
    actions:[
      A(['“Maine nahi padhi. Mere message koi aur padhta hai.”','“I never saw it. Somebody else reads my messages.”'],'p2',{set:'c6_SACH',bond:{abhishek:1},toast:['Abhishek: “Matlab sorry kisi aur ko bol di?”','Abhishek: “So I said sorry to a stranger?”']}),
      A(['Operation tak chup raho: “Padhi thi. Gussa thi.”','Not before the operation: “I read it. I was angry.”'],'p2',{set:'c6_OODH',bond:{abhishek:-1},toast:['Mummy shaant ho gayin. Abhishek nahi.','Mummy calms down. Abhishek doesn’t.']})]}),

  // ───────────────────────── 2 · the grain of rice
  S('p2',{part:2,at:1,time:'09:31',art:'view06_1',mood:'crowd',
    title:['Jo naam koi nahi bolta','The name nobody will say'],jump:['Bus stop','The bus stop'],
    ask:['Ashok ki biwi ka naam kya tha?','What was Ashok’s wife called?'],
    text:[
      ['Ashok court ke gate par typing karta tha. Mahim mein Kunal ki gaadi se mara.','Ashok typed papers at the court gate. Kunal’s car killed him at Mahim.'],
      ['Tumne Kunal ko chhudaya. Ashok ki biwi ka naam kabhi poochha nahi.','You got Kunal off. You never asked the name of Ashok’s wife.'],
      ['Hira jaanti hai. Hospital ke neeche bus stop par milegi. Andar nahi aayegi.','Hira knows it. She’ll meet you at the bus stop below the hospital. She won’t come inside.']],
    actions:[A(['Bus stop par jao','Go down to the bus stop'],'c1')]}),

  S('c1',{time:'09:31',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],art:'c06_dibba',mood:'crowd',
    title:['Dono haath khaali rakhiye','Keep both hands free'],
    text:[
      ['Hira|Chai laayi hain? Mujhe dijiye. Aapke dono haath lagenge.','Hira|Is that tea? I’ll take it. You’ll need both hands.'],
      ['Ek kaan par pencil. Doosre par safed phool. Haath mein kaagaz se bhara dibba.','A pencil behind one ear, a white flower behind the other. In her arms, a box crammed with paper.'],
      ['Hira|Pakdo. Neeche rakha toh poora Parle laat maarega.','Hira|Hold this. Put it down and all of Parle will kick it.']],
    goal:['Dibbe ka neecha khul raha hai. Sahi pal par pakdo.','The bottom is giving way. Catch it at the right moment.'],
    play:{type:'beat',zone:[.42,.58],speed:1.05,label:['Dibba phisal raha hai','The box is slipping'],button:['Pakdo!','Catch it!'],miss:['Hira|Haath hain ya chammach, madam? Phir se.','Hira|Are those hands or spoons, madam? Again.']},
    win:A(['Dibbe mein jhaanko','Look into the box'],'c2',{head:['Pakad liya','Got it'],learn:['Dibbe mein sirf copy hain. Doosron ke kaagaz. Ek bhi nahi gira.','The box is all copies. Other people’s papers. You didn’t drop one.']})}),

  S('c2',{time:'09:36',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],art:'c06_dibba',mood:'crowd',
    title:['Hira naam nahi bolti','Hira doesn’t say names'],
    text:[
      ['Hira|Padhna mat. Bas pakdo.','Hira|Don’t read them. Just hold them.'],
      ['Mysa|Ek akshar aapne diya tha. Ashok ki biwi ka poora naam chahiye.','Mysa|You gave me one letter. I need her whole name.'],
      ['Hira|Woh ek akshar bhi zyaada tha. Jiska naam, uski marzi.','Hira|That letter was too much. A name is hers to give.'],
      ['Mysa|Toh bulaya kyun?','Mysa|Then why am I here?'],
      ['Hira|Bolungi nahi. Dikha sakti hoon. Ye dabbi dekhiye.','Hira|I won’t say it. But I can show you. See this tin?']],
    goal:['Hira har copy par nishaan lagati hai. Dhoondho, phir dabbi kholo.','Hira marks every copy she makes. Find the mark, then open her tin.'],
    spots:[
      H(64,74,['Neela nishaan','A blue mark'],null,{once:true,set:'c6_stamp',note:'mohar',say:['Neeli mohar. Sirf aadha gola chhapa hai.\nHira|Kona toot gaya. Nayi ke paise kaun dega? Aap?','A blue stamp. Only half the circle has printed.\nHira|The corner’s gone. Who’s paying for a new one? You?']}),
      H(46,26,['Upar waala panna','The top page'],null,{once:true,say:['Hira|Maine kya bola? Padhna mat.','Hira|What did I say? Don’t read them.']})],
    actions:[A(['Dabbi kholo','Open the tin'],'c3',{if:'c6_stamp'})]}),

  S('c3',{time:'09:40',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],mood:'still',
    title:['Shaadi ke chaawal','Rice from the wedding'],
    text:[
      ['Hira|Unke ghar mein dulhan apna naya naam chaawal ke daane par likhti hai. Uski ungli par patti thi. Toh usne Ashok ka haath pakad ke likhwaya.','Hira|In that family the bride writes her new name on a grain of rice. Her finger was bandaged. So she held Ashok’s hand and made him write it.'],
      ['Hira|Dhoondhiye. Aur chheenkna mat.','Hira|Go on, find it. And don’t sneeze.']],
    goal:['Ungli se chaawal hatao. Ek daane par kuch likha hai.','Push the rice aside with your finger. One grain has writing on it.'],
    hints:[['Dheere. Tez karogi toh daane idhar udhar bhaagte hain.','Slowly. Go fast and the grains just run.'],['Neeche, baayi taraf dhoondho. Us daane par kaali syaahi hai. Use Hira ke chashme ke neeche lao.','Look lower down, on the left. That grain has black ink on it. Bring it under Hira’s glasses.']],
    play:{type:'c06_rice',tall:true,mode:'rice',name:'ANJALI',grains:900,secrets:1,
      say:{
        bug:['Hira|Woh keeda hai, madam.','Hira|That’s a bug, madam.'],
        plain:['Hira|Ye khaane waala hai.','Hira|That one’s for eating.'],
        fast:['Hira|Dheere. Shaadi ke hain. Dobara nahi milenge.','Hira|Slowly. They’re from the wedding. I can’t get more.'],
        found:['Hira|Haan. Wahi. Chashma lo mera.','Hira|Yes. That one. Take my glasses.'],
        lens:['Daane ko ghumao. Ek ek akshar dikhega.','Turn the grain. The letters come one at a time.']}},
    win:A(['Daana wapas rakho','Put the grain back'],'c4',{quiet:true,note:'naam',head:['Ek naam','A name'],learn:['Anjali. Shaadi ke din ka naam. Hira ne bola nahi. Tumne padha.','Anjali. Her name on her wedding day. Hira never said it. You read it.']})}),

  S('c4',{time:'09:47',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],art:{art:'view06_1',x:38,y:16,zoom:1.7},mood:'crowd',
    title:['Ab woh kaun hai?','Who is she now?'],
    text:[
      ['Mysa|Ab kahan hai Anjali?','Mysa|Where is Anjali now?'],
      ['Hira|Is naam se ab use koi nahi bulaata. Naya naam usne khud rakha.','Hira|Nobody calls her that any more. She picked the new one herself.'],
      ['Hira|Aur ye phone par mat likhna, madam. Zubaan dijiye.','Hira|And don’t put this on your phone, madam. Give me your word.'],
      ['Mysa|Naya naam kya hai?','Mysa|What’s the new one?'],
      ['Hira ne dabbi band kar di.','Hira shuts the tin.']],
    goal:['Bus aane waali hai. Hira se kaise baat karogi?','The bus is nearly here. How do you play this?'],
    spots:[H(83,62,['Bench ka kona','The end of the bench'],null,{secret:true,say:['Bench par kisi ne khurcha hai: YAHAN KI CHAI MAT PEENA. Hira doosra cup pi rahi hai.','Someone has scratched into the bench: DON’T DRINK THE TEA HERE. Hira is on her second cup.']})],
    actions:[
      A(['“Naam bataiye. Uski jaan ka sawaal hai.”','“Tell me. Her life could depend on it.”'],'c5',{set:'c6_PUSH',bond:{hira:-1}}),
      A(['“Baithiye. Bus abhi das minute door hai.”','“Sit down. The bus is ten minutes away.”'],'c5',{set:'c6_SEAT',bond:{hira:1}})]}),

  S('c5',{time:'09:54',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],art:{art:'view06_1',x:96,y:36,zoom:2.1},mood:'crowd',sfx:'engine',
    title:['Ruko, saans lo, agli line','Stop, breathe, next line'],
    text:[
      ['Hira|Kisi ne saalon se mujhe baithne ko nahi bola.','Hira|Nobody’s offered me a seat in years.'],
      ['Hira|Zinda hai woh. Chai mein teen chamach cheeni. Bas, itna.','Hira|She’s alive. Three sugars in her tea. That’s all you get.'],
      ['Hira|Apne typewriter pe dhakkan daal diya. Hafta bhar ghanti nahi bajegi.','Hira|I’ve covered my typewriter. That bell won’t ring for a week.'],
      ['Mysa|Ghanti?','Mysa|What bell?'],
      ['Hira|Line khatam, toh ting. Ashok bolta tha: ruko, saans lo, agli line.','Hira|End of a line, ting. Ashok used to say: stop, breathe, next line.']],
    variants:[{if:'c6_PUSH',text:[
      ['Hira|Mere purse mein do button hain. Dono band.','Hira|My purse has two buttons. Both shut.'],
      ['Hira|Sab mujhse poochhte hain. Usse poochhne koi nahi jaata.','Hira|Everybody asks me. Nobody goes and asks her.'],
      ['Hira|Apne typewriter pe dhakkan daal diya. Hafta bhar ghanti nahi bajegi.','Hira|I’ve covered my typewriter. That bell won’t ring for a week.'],
      ['Mysa|Ghanti?','Mysa|What bell?'],
      ['Hira|Line khatam, toh ting. Ashok bolta tha: ruko, saans lo, agli line.','Hira|End of a line, ting. Ashok used to say: stop, breathe, next line.']]}],
    spots:[H(80,38,['Jaati hui bus','The bus pulling away'],null,{secret:true,say:['Hira khidki se: “Madam! Aapka daftar Sunday ko bhi khulta hai kya?”','Hira, out of the bus window: “Madam! Is your office open on Sundays?”']})],
    actions:[A(['Bus ko haath hilao','Wave the bus off'],'c6',{note:'dhakkan'})]}),

  S('c6',{time:'09:58',place:['Vile Parle, bus stop','Vile Parle, the bus stop'],art:{art:'phoneVikrant',x:55,y:45,zoom:1.25},mood:'tense',sfx:'buzz',
    title:['Kadam ko naam chahiye','Kadam wants the name'],
    play:{type:'chat',with:'kadam',lines:[
      ['Kadam|09:58. Naam mila?','Kadam|09:58. Got the name?'],
      ['Mysa|Mila. Par ye phone padha jaata hai.','Mysa|I have it. But they read this phone.'],
      ['Kadam|Pata hai. Phir bhi. Sipahi unse pehle pahunchega.','Kadam|I know. Even so. My man will get there first.'],
      ['Kadam|Haath se denge toh kal. Aaj raat woh akeli hogi.','Kadam|By hand means tomorrow. Tonight she’d be alone.']]},
    goal:['Hira ne kaha tha phone par mat likhna. Par Kadam aaj hi Anjali ko bacha sakta hai.','Hira said not on the phone. But Kadam can protect Anjali today.'],
    actions:[
      A(['Likh do: “Anjali.”','Type it: “Anjali.”'],'p3',{set:'c6_TYPED',bond:{kadam:1,hira:-1},toast:['Naam ab tumhare phone mein hai.','The name is on your phone now.']}),
      A(['“Phone par nahi. Haath se dungi.”','“Not on the phone. I’ll give it to you by hand.”'],'p3',{set:'c6_HELD',bond:{kadam:-1},toast:['Kadam: “Toh aaj sipahi nahi.”','Kadam: “Then no guard today.”']})]}),

  // ───────────────────────── 3 · seven rings
  S('p3',{part:3,at:2,time:'10:20',art:{art:'cooper',x:14,y:28,zoom:1.35,tint:'dawn'},mood:'quiet',
    title:['Dus bees par phone karna','Ring him at ten twenty'],jump:['Chhe ghantiyan','Six rings'],
    ask:['Abhishek phone kyun nahi utha raha?','Why won’t Abhishek pick up?'],
    text:[
      ['Operation ho gaya. Mummy ki ek aankh par patti hai.','The operation is over. Mummy has a bandage on one eye.'],
      ['Tumne vaada kiya tha. 10:20 par tumne phone kiya. Kisi ne nahi uthaya.','You made a promise. At 10:20 you rang. Nobody picked up.'],
      ['Tum hospital ke theek neeche khadi ho. Dabba haath mein hai.','You’re standing right below the hospital, holding a tiffin.']],
    actions:[A(['Phir se phone karo','Ring again'],'d1')]}),

  S('d1',{time:'10:38',place:['Vile Parle, hospital ke neeche','Vile Parle, below the hospital'],mood:'quiet',sfx:'ring',
    art:{screen:{head:['Abhishek (bill mat dena)','Abhishek (no bill, please)'],sub:['Tumne kiya','You called'],lines:[['10:20 · nahi uthaya','10:20 · no answer'],['10:26 · nahi uthaya','10:26 · no answer'],['10:32 · nahi uthaya','10:32 · no answer'],['10:38 · nahi uthaya','10:38 · no answer']]}},
    title:['Chaar baar','Four times'],
    text:[
      ['Mysa|Itna bura bhi nahi lada tha maine.','Mysa|I didn’t fight that badly.'],
      ['Mysa|Aur har baar upar Mummy sun rahi hongi.','Mysa|And Mummy’s up there, listening every time.']],
    goal:['Vaada nibhana hai. Upar jaogi ya phone karti rahogi?','You made a promise. Go up, or keep ringing?'],
    actions:[
      A(['Seedhi chadh kar khud dekho','Climb the stairs and see for yourself'],'d2a',{set:'c6_UP'}),
      A(['Yahin raho. Phir se ring karo.','Stay here. Ring again.'],'d2b',{set:'c6_RING'})]}),

  S('d2a',{time:'10:55',place:['Netra Kendra, pehli manzil','The eye hospital, first floor'],art:{face:'ira'},mood:'still',
    title:['Seedhi par Ira','Ira on the stairs'],
    text:[
      ['Ira|Ma’am. Andar phone le jaana mana hai. Dabbe mein band hai.','Ira|Ma’am. They don’t allow phones inside. It’s in a locker.'],
      ['Mysa|Toh usne suna hi nahi.','Mysa|So he never heard it.'],
      ['Ira|Aunty sun rahi hain. Har ghanti par ek ungli kholti hain.','Ira|Aunty can hear it. She puts up a finger for every ring.'],
      ['Mysa|Kitni khuli hain?','Mysa|How many are up?'],
      ['Ira|Chhe, ma’am.','Ira|Six, ma’am.']],
    actions:[A(['Jaali tak jao','Go to the grille'],'d3')]}),

  S('d2b',{time:'10:55',place:['Vile Parle, hospital ke neeche','Vile Parle, below the hospital'],art:{draw:'c06_eyes'},mood:'crowd',
    title:['Board dhone waala ladka','The boy washing the sign'],
    text:[
      ['Board par do badi aankhein. Ek se ganda paani beh raha hai. Dhone waala ladka seedhi se utar aaya.','Two enormous painted eyes, dirty water running out of one. The boy washing them has come down.'],
      ['Ladka|Didi, upar ek band dabbe mein kab se phone baj raha hai.','Boy|Didi, a phone’s been ringing in a locked box up here for ages.'],
      ['Ladka|Ek aunty har ghanti pe ungli kholti hai. Chhe ho gayi.','Boy|There’s an aunty putting up a finger every time. She’s on six.'],
      ['Mysa|Band dabba?','Mysa|A locked box?']],
    actions:[A(['Upar bhaago','Run upstairs'],'d3')]}),

  S('d3',{time:'10:57',place:['Netra Kendra, jaali ke bahar','The eye hospital, outside the grille'],art:{draw:'c06_locker',lit:true},mood:'still',
    title:['Satrah number, neela kaanch','Number seventeen, blue glass'],
    text:[
      ['Jaali ke paar lockers. Saamne baithe Abhishek ka ek joota hil raha hai. Mummy ne kalai pakad rakhi hai.','Lockers behind the grille. Across from them one of Abhishek’s shoes won’t stop tapping. Mummy has him by the wrist.'],
      ['Mysa|Chhe ho gaye. Vaada poora.','Mysa|That’s six. Promise kept.'],
      ['Tumne ek baar aur milaya. Use dekhte hue.','You dial once more. Watching him.']],
    goal:['Ghanti bajne do. Dekho, phone ko kaun chhoota hai.','Let it ring. Watch who touches the phone.'],
    play:{type:'hold',sec:6,label:['Ghanti bajne do','Let it ring'],slip:['Call kat gaya. Jaldi, phir se.','You hung up. Quick, again.']},
    win:A(['Phone rakh do','Hang up'],'d4',{note:'saatvin',head:['Saatvin ghanti','The seventh ring'],learn:['Screen jali, phone baja, phir chup. Kisi ka haath nahi laga. Apna phone bhi ek baar aise hi akela chhod ke dekho.','The screen lit up, it rang, it stopped. No hand near it. Leave your own phone alone like that, and watch.']})}),

  S('d4',{time:'10:58',place:['Netra Kendra, khidki','The eye hospital, the window'],mood:'quiet',
    art:{art:'objP0204',x:50,y:44,zoom:1.12},
    title:['Dabba andar jaayega','The tiffin goes in'],
    text:[
      ['Maa ka dabba subah se haath mein hai. Chaar ungliyon par laal nishaan pad gaye hain.','You’ve carried Maa’s tiffin since morning. It has left red marks on four fingers.'],
      ['Nurse|Kiski taraf se likhoon?','Nurse|Who shall I say it’s from?']],
    goal:['Parchi par kiska naam likhogi?','What name goes on the slip?'],
    actions:[
      A(['“Mysa Sahay.”','“Mysa Sahay.”'],'d5',{set:'c6_NAMED',bond:{abhishek:1}}),
      A(['“Naam rehne dijiye.”','“Leave it blank.”'],'d5',{set:'c6_BLANK'})]}),

  S('d5',{time:'11:01',place:['Netra Kendra, jaali ke bahar','The eye hospital, outside the grille'],art:{art:'c06_seeng',x:52,y:0},mood:'quiet',
    title:['Patti ke andar se sab dikhta hai','She can see through the bandage'],
    play:{type:'call',with:'mummy',lines:[...promise,slip.c6_BLANK]},
    variants:[{if:'c6_NAMED',play:{type:'call',with:'mummy',lines:[...promise,slip.c6_NAMED]}}],
    actions:[A(['“Aaj shaam. Andheri. Aaram waale joote.”','“This evening. Andheri. Comfortable shoes.”'],'d6')]}),

  S('d6',{time:'14:20',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'phoneMysa',x:22,y:80,zoom:1.7},mood:'quiet',sfx:'buzz',
    title:['Saat ungliyan','Seven fingers'],
    play:{type:'chat',with:'abhishek',lines:[
      ['Abhishek|Dabba paanch star. Namak do star. Tumne khaya, Vakeel sahiba?','Abhishek|Tiffin, five stars. Salt, two stars. Have you eaten, Vakeel sahiba?'],
      ['Abhishek|Mummy poori building ko saat ungliyan dikha rahi hain','Abhishek|Mummy is showing the whole building seven fingers'],
      ['Abhishek|Keh rahi hain saat baar phone aaya, saaton unke liye','Abhishek|She says it rang seven times and all seven were for her'],
      ['Abhishek|Saaton?','Abhishek|All seven?']]},
    goal:['Chhe vaade ke the. Saatvin tumne apne liye ki thi. Kya likhogi?','Six were the promise. The seventh was for you. What do you type?'],
    actions:[
      A(['“Chhe.”','“Six.”'],'d7',{set:'c6_SIX',bond:{abhishek:1},toast:['Abhishek likh raha hai… mita raha hai… likh raha hai…','Abhishek is typing… deleting… typing…']}),
      A(['“Haan. Saaton.”','“Yes. All seven.”'],'d7',{set:'c6_ALL7',toast:['Abhishek: “Achha. Bol deta hoon.”','Abhishek: “Okay. I’ll tell her.”']})]}),

  // the dog that did not bark
  S('d7',{time:'14:31',place:['Dadar, tumhara ghar','Dadar, your flat'],mood:'still',
    title:['Program ya insaan?','A program or a person?'],
    text:[
      ['Mysa|Jab jab phone dekha, kuch message pehle se khule hue the. Kuch nahi.','Mysa|Every time I looked, some messages were already open. Some weren’t.']],
    variants:[{if:{flag:'bet_c6',is:'0'},text:[
      ['Mysa|Jab jab phone dekha, kuch message pehle se khule hue the. Kuch nahi.','Mysa|Every time I looked, some messages were already open. Some weren’t.'],
      ['Mysa|Subah lifaafe mein maine “program” likha tha.','Mysa|This morning I sealed “a program” in that envelope.']]}],
    goal:['Kaun se 3 message batate hain ki padhne waala program nahi, insaan hai?','Which 3 messages show that the reader is a person, not a program?'],
    hints:[['Agar phone ke andar program hota, toh kya woh ek bhi message chhodta?','If it was a program inside the phone, would it skip even one message?'],['Jin teen ke aage ab bhi gola hai, unhe kisi ne nahi khola. Wahi chhuo.','Three still have their dot. Nobody opened those. Tap them.']],
    play:{type:'line',need:3,paper:{style:'card',head:['Jab maine phone dekha','When I looked'],lines:[
      ['\u2003\u200923:38 · Abhishek: Galti meri thi. Sorry','\u2003\u200923:38 · Abhishek: My fault. Sorry'],
      ['\u2003\u200906:00 · Judge Sahab: Suprabhat 🌺','\u2003\u200906:00 · Judge Sahab: Good morning 🌺'],
      ['🔵 06:50 · Philo: Chaabi mere paas hai','🔵 06:50 · Philo: I have the key'],
      ['🔵 07:02 · Mugdha: Captions rakh diye','🔵 07:02 · Mugdha: Captions are in'],
      ['\u2003\u200908:04 · Mummy: Bete ke seeng nikal aaye','\u2003\u200908:04 · Mummy: My son has horns'],
      ['🔵 13:40 · Maa: Dabba wapas aaya?','🔵 13:40 · Maa: Is the tiffin back?']]},ok:[2,3,5],
      why:{0:['Ye khul chuka tha. Par program bhi ise khol deta.','This one had been opened. But a program would have opened it too.'],1:['Khula hua. Isse itna pata chalta hai ki kisi ne padha. Kaun, ye nahi.','Opened. That tells you it was read. Not by what.'],4:['Do minute mein khul gaya. Program toh aur jaldi khol leta.','Opened within two minutes. A program would have been quicker.']},
      miss:['Ulta socho. Kya nahi hua?','Turn it round. What didn’t happen?']},
    win:A(['Ek jaal socho','Think of a trap'],'p4',{note:'gole',head:['Jo nahi padhe gaye','The ones nobody read'],learn:['Program sab padhta. Isne teen chhod diye. Ye koi insaan hai. Baithta hai, uthta hai, aur chunta hai ki kya padhna hai.','A program would read everything. This one left three. It’s a person. Somebody who sits down, gets up, and chooses what to read.']})}),

  // ───────────────────────── 4 · one song
  S('p4',{part:4,at:3,time:'18:30',art:{art:'view06_2',x:36,y:22,zoom:1.9},mood:'crowd',
    title:['Ek gaane tak','For one song'],jump:['Andheri ka hall','The hall in Andheri'],
    ask:['Phone bilkul akela ho, tab bhi koi padhega?','If the phone is completely alone, will somebody still read it?'],
    text:[
      ['Andheri ka purana hall. Board par bas ek shabd bacha hai: NEW.','An old dance hall in Andheri. Only one word is left on the sign: NEW.'],
      ['Abhishek ko Mummy ke liye ek gaana seekhna hai. Tumhe apne phone ke liye ek gaana chahiye.','Abhishek needs one song for Mummy. You need one song for your phone.'],
      ['Yahan ka niyam: phone bahar patti par rehta hai. Akela.','House rule: your phone stays outside on the ledge. Alone.']],
    actions:[A(['Andar jao','Go in'],'e1')]}),

  S('e1',{time:'18:36',place:['Andheri, dance hall','Andheri, the dance hall'],art:{art:'view06_2',x:50,y:50,zoom:1},mood:'crowd',
    title:['Phone ke liye jaal','A trap for a phone'],
    text:[
      ['Mysa|Mini, tumhara camera poora gaana chalega?','Mysa|Mini, will your camera run the whole song?'],
      ['Mini|Haan, maam. Caption Mugdha likhegi. Hum bol paayein, usse pehle woh type kar deti hai. Kya dikhna chahiye?','Mini|Yes, maam. Mugdha’s doing the captions. She types faster than we talk. What do you want in the shot?']],
    goal:['Saabit karna hai ki phone ko kisi ne nahi chhua. 3 cheezein chuno.','You must prove nobody touched the phone. Choose 3 things for the shot.'],
    hints:[['Koi poochhega: kab? Frame mein jawaab hona chahiye.','Someone will ask: when? The shot has to answer.'],['Koi ye bhi poochhega: tab tum khud kahan thin?','Someone will also ask: and where were you?']],
    play:{type:'pick',tall:false,need:3,button:['Camera laga do','Set the camera'],cards:[
      {t:['Naachne waale','The dancers'],why:['Mini|Unko alag se shoot kar rahi hoon. Unka aapke phone se kya lena dena?','Mini|I’m filming them separately. What have they got to do with your phone?']},
      {t:['Patti par tumhara phone','Your phone on the ledge'],ok:true},
      {t:['Abhishek ke joote','Abhishek’s shoes'],why:['Mini|Unko saboot nahi chahiye, maam. Woh khud crime hain.','Mini|Those don’t need evidence, maam. Those are the crime.']},
      {t:['Hall ki ghadi','The clock on the wall'],ok:true},
      {t:['Hall ka bada darwaza','The main door'],why:['Mini|Jo bhi aayega, phone tak toh aayega. Patti dikh rahi hai na.','Mini|Whoever comes in still has to reach the phone. And we’ve got the ledge.']},
      {t:['Kaanch ke peechhe tum khud','You, behind the glass'],ok:true}]},
    win:A(['Phone patti par chhod do','Leave your phone on the ledge'],'e2',{head:['Jaal taiyaar','The trap is set'],learn:['Phone, waqt aur tum. Teenon ek frame mein. Koi nahi keh sakta ki tumne khud padha.','The phone, the time and you, all in one shot. Nobody can say you read it yourself.']})}),

  S('e2',{time:'18:40',place:['Andheri, dubbing ka kamra','Andheri, the dubbing room'],art:{art:'view06_2',x:78,y:62,zoom:1.7},mood:'crowd',
    title:['Abhishek ko bataogi?','Do you tell Abhishek?'],
    text:[
      ['Abhishek|Main ye sirf Mummy ke liye kar raha hoon.','Abhishek|I’m only doing this for Mummy.'],
      ['Mini|Sir, kaanch mein aap dono bhi dikhoge. Chalega?','Mini|Sir, you’ll both show up through the glass. Is that okay?'],
      ['Abhishek|Haan. Mera achha waala side lena.','Abhishek|Sure. Get my good side.']],
    goal:['Use lagta hai camera naach ke liye hai. Sach bataogi?','He thinks the camera is there for the dancing. Do you tell him?'],
    actions:[
      A(['“Ye saboot ke liye hai. Naach ke liye nahi.”','“It’s for evidence. Not for the dancing.”'],'e3',{set:'c6_TOLD',bond:{abhishek:1},toast:['Abhishek: “Toh main saboot hoon? Pet andar kar loon?”','Abhishek: “So I’m evidence? Should I hold my stomach in?”']}),
      A(['Chup raho. Ek gaana toh use mile.','Say nothing. Let him have one song.'],'e3',{set:'c6_SECRET'})]}),

  S('e3',{time:'18:41',place:['Andheri, dubbing ka kamra','Andheri, the dubbing room'],mood:'still',
    title:['Gaana nahi, sirf dhol','No music, just the drum'],
    text:sorry.c6_SACH,
    variants:[{if:'c6_OODH',text:sorry.c6_OODH}],
    goal:['Yahan gaana sunai nahi deta. Dhol jahan dhadke, wahi pair. Aakhir mein taali.','You can’t hear the song in here. Step where the drum hits. Finish with a clap.'],
    hints:[['Jis taraf ka gola pair tak pahunche, us taraf dabao.','Tap the side where the ring closes on the foot.'],['Aakhri chakkar mein Abhishek mudega. Tum taal mat chhodna. Woh laut ke aayega.','On the last turn Abhishek spins away. Keep the beat. He’s coming back.']],
    play:{type:'c06_dance',tall:true,bpm:92,
      say:{
        crash:['Mysa|Mere pair par jo hai, woh wapas le lo.','Mysa|Whatever that is on my foot, take it back.'],
        shoes:['Abhishek|Joote utaar dete hain. Dono zinda rahenge.','Abhishek|Shoes off. We’ll both live longer.'],
        good:['Abhishek|Ruko. Ye sahi tha? Ye sahi tha!','Abhishek|Wait. Was that right? That was right!'],
        late:['Abhishek|Main jaldi mein tha ya tum late thin?','Abhishek|Was I early or were you late?'],
        early:['Abhishek|Abhi nahi. Gola pair tak aane do.','Abhishek|Not yet. Let the ring reach the foot.'],
        wrong:['Abhishek|Doosra! Doosra pair!','Abhishek|Other one! Other foot!'],
        turn:['Abhishek|Haath upar rakhna. Is baar main laut ke aaunga.','Abhishek|Keep your hands up. This time I’m coming back.'],
        alone:['Mysa|Prateek ko kaisa laga hoga, ab samjhi.','Mysa|Now I know how Prateek felt.'],
        clap:['Abhishek|Dekha? Aaya na!','Abhishek|See? I came back!']}},
    win:A(['Ek kadam paas aao','Take one step closer'],'e4',{head:['Taali!','Clap!'],learn:['Chaar minute nahi lage. Is baar woh laut ke aaya. Prateek ko batana padega.','It didn’t take four minutes. This time he came back. Somebody should tell Prateek.']})}),

  S('e4',{time:'18:43',place:['Andheri, dubbing ka kamra','Andheri, the dubbing room'],art:{draw:'c06_inside'},mood:'tense',sfx:'heart',
    title:['Neeli roshni','Blue light'],
    text:[
      ['Abhishek|Mummy bolti hain saaton unke liye the.','Abhishek|Mummy says all seven were for her.'],
      ['Mysa|Chhe the.','Mysa|Six were.'],
      ['Abhishek|Toh saatvin…','Abhishek|Then the seventh…'],
      BLUE],
    variants:[{if:'c6_SIX',text:[
      ['Abhishek|Chhe Mummy ke the. Saatvin kiski thi?','Abhishek|Six were Mummy’s. Whose was the seventh?'],
      ['Mysa|Tum galat pair par ho.','Mysa|You’re on the wrong foot.'],
      ['Abhishek|Main toh khada hoon.','Abhishek|I’m standing still.'],
      BLUE]}],
    goal:['Bhaago mat. Camera dekh raha hai. Haath uske kandhe par rakho.','Don’t run. The camera is watching. Keep your hand on his shoulder.'],
    play:{type:'hold',tall:false,sec:5,label:['Haath kandhe par rakho','Keep your hand there'],slip:['Haath hata toh saboot gaya. Phir se.','Move your hand and the proof is gone. Again.']},
    win:A(['Bahar jaake phone uthao','Go out and get your phone'],'e6',{head:['Paanch second','Five seconds'],learn:['Tum hili nahi. Bahar screen jali aur bujh gayi. Paas koi nahi aaya.','You didn’t move. Outside, the screen lit up and went dark. Nobody came near it.']})}),

  S('e6',{time:'18:46',place:['Andheri, patti ke paas','Andheri, by the ledge'],art:{art:'view06_2',x:3,y:80,zoom:2.2},mood:'tense',
    title:['Patti par wahi phone','Right where you left it'],
    play:{type:'chat',with:'hira',lines:[
      ['18:43','18:43'],
      ['Hira|Madam main kal aapke waale kaagaz wapas le aaun?','Hira|Madam shall I bring your papers back tomorrow?'],
      ['Mysa|Haan. Maine abhi dekha.','Mysa|Yes. I’ve only just seen this.'],
      ['Hira|kaise madam. aapne toh turant padh liya tha','Hira|how madam. you read it straight away'],
      ['Hira|ye dekho','Hira|look'],
      ['📷 Bheja 18:43:34 · Pahuncha 18:43:35 · Padha gaya 18:43:37','📷 Sent 18:43:34 · Delivered 18:43:35 · Read 18:43:37'],
      ['Hira|main toh ghar pe hoon. kaagaz yahin se laana hai','Hira|i’m at home. have to bring the papers from here']]},
    actions:[A(['“Mini, film dikhao.”','“Mini, show me the film.”'],'e7',{note:'teenwaqt'})]}),

  S('e7',{time:'18:50',place:['Andheri, Mini ka camera','Andheri, Mini’s camera'],mood:'tense',
    title:['Gola kab gaya?','When did the dot go?'],
    text:[
      ['Mysa|Naye message ke aage gola hota hai. Koi khole toh gola chala jaata hai.','Mysa|A new message has a dot. Open it and the dot goes.'],
      ['Mini|Toh film mein gola jaate hue dikhega, maam.','Mini|Then the film will show it going, maam.']],
    goal:['Film wahan roko jahan gola gayab hua. Phone ke paas kaun hai?','Stop the film where the dot vanishes. Who is near the phone?'],
    hints:[['Bade kaanch mein phone ki screen dekho. Ek ek frame aage badho.','Watch the phone’s screen in the big lens. Go one frame at a time.'],['Message 18:43:35 par aaya. Do second baad dekho.','The message came at 18:43:35. Look two seconds later.']],
    play:{type:'scrub',button:['Yahin roko','Freeze it here'],ok:[4],frames:[
      {at:'18:43:31',art:{draw:'c06_ledge',at:'18:43:31',zoom:'off'}},
      {at:'18:43:34',art:{draw:'c06_ledge',at:'18:43:34',zoom:'off'}},
      {at:'18:43:35',art:{draw:'c06_ledge',at:'18:43:35',lit:true,hand:true,zoom:'dot'}},
      {at:'18:43:36',art:{draw:'c06_ledge',at:'18:43:36',lit:true,hand:true,zoom:'dot'}},
      {at:'18:43:37',art:{draw:'c06_ledge',at:'18:43:37',lit:true,hand:true,zoom:'read'}},
      {at:'18:43:41',art:{draw:'c06_ledge',at:'18:43:41',hand:true,zoom:'off'}}],
      why:{2:['Mini|Message abhi aaya hai, maam. Gola hai.','Mini|It’s only just come in, maam. The dot’s there.'],3:['Mini|Gola abhi bhi hai.','Mini|The dot’s still there.'],5:['Mini|Tab tak toh screen band ho gayi thi.','Mini|The screen had gone off by then.']},
      miss:['Mini|Yahan toh message aaya hi nahi, maam.','Mini|The message hasn’t even come in yet, maam.']},
    win:A(['Abhishek ko film dikhao','Show Abhishek the film'],'e9',{note:'patti',head:['Koi nahi hai','Nobody'],learn:['Message pahuncha, do second ruka, phir khul gaya. Phone akela. Tumhara haath Abhishek ke kandhe par. Padhne waala kisi aur screen ke saamne hai.','It arrived. It sat there two seconds. It opened. The phone is alone, your hand is on Abhishek’s shoulder. The reader is at some other screen.']})}),

  S('e9',{time:'18:52',place:['Andheri, dance hall','Andheri, the dance hall'],art:{draw:'c06_ledge',at:'18:43:37',lit:true,hand:true,still:true},mood:'still',slam:['KOI NAHI THA','NOBODY THERE'],
    title:['Ye film kiski hai?','Whose film is this?'],
    text:[
      ['Abhishek|Toh andar bhi tum kaam pe thin.','Abhishek|So you were working. Even in there.'],
      ['Mysa|Ek aankh se.','Mysa|With one eye.'],
      ['Abhishek|Aur doosri?','Abhishek|And the other one?'],
      ['Mysa|Band thi.','Mysa|Shut.']],
    variants:[{if:'c6_TOLD',text:[
      ['Abhishek|Main saboot mein bhi galat pair par hoon.','Abhishek|Even as evidence, I’m on the wrong foot.'],
      ['Mysa|Haath sahi jagah hai.','Mysa|The hand’s in the right place.'],
      ['Abhishek|Woh tumhara hai.','Abhishek|That one’s yours.']]}],
    reveal:{key:'c6',right:'2',
      yes:['Sahi. Phone ke andar kuch nahi, raaste mein koi nahi. Tumhare message kisi aur screen par khulte hain.','You were right. Nothing inside the phone, nobody on the way. Your messages open on another screen.'],
      no:['Nahi. Program teeno message nahi chhodta. Aur raaste mein padhta, toh gola pehle hi chala jaata. Ye kisi aur screen par khulte hain.','No. A program wouldn’t have skipped three. And on the way, there’d never have been a dot. They open on another screen.']},
    goal:['Kadam ko saboot chahiye. Us film mein tum dono bhi ho.','Kadam needs proof. The two of you are in that film.'],
    spots:[H(41,23,['Lamp','The lamp'],null,{secret:true,once:true,say:['Lamp par Abhishek ka joota latak raha hai. Kaise pahuncha, koi nahi bata raha.','One of Abhishek’s shoes is hanging off the lamp. Nobody will explain how.']})],
    actions:[
      A(['Mini ke phone se poori film Kadam ko bhejo','Send Kadam the whole film, from Mini’s phone'],'p5',{set:'c6_FILM',bond:{kadam:1,abhishek:-1}}),
      A(['Film apne paas. Kadam ko Mini likh ke de.','Keep the film. Mini writes Kadam a statement.'],'p5',{set:'c6_WORDS',bond:{abhishek:1}})]}),

  // ───────────────────────── 5 · Hira
  S('p5',{part:5,at:4,time:'19:10',art:{art:'phoneAbhishek',x:60,y:40,zoom:1},mood:'night',
    title:['Sirf Hira ka message','Only Hira’s message'],jump:['Ek phone call','One phone call'],
    ask:['Woh doosri screen kahan hai?','Where is that other screen?'],
    text:[
      ['Shaam ko teen message aaye. Sirf Hira waala khula. Do second mein.','Three messages came this evening. Only Hira’s was opened. In two seconds.'],
      ['Hira kehti hai woh subah ki bus se ghar chali gayi.','Hira says she took the morning bus home.'],
      ['Mini call record karegi. Abhishek sunega. Awaaz pakadna uska kaam hai.','Mini will record the call. Abhishek will listen. Catching sounds is his job.']],
    actions:[A(['Hira ko phone karo','Ring Hira'],'f1')]}),

  S('f1',{time:'19:10',place:['Andheri, seedhiyon par','Andheri, on the stairs'],art:{art:'phoneMysa',x:55,y:45,zoom:1.9,tint:'night'},mood:'night',
    title:['Hira ghar par hai','Hira is at home'],
    play:{type:'call',with:'hira',lines:[
      ['Hira|Haan madam. Jaldi boliye. Chaawal chadha rahi hoon.','Hira|Yes, madam. Make it quick. I’m putting the rice on.'],
      ['Mysa|Ghar pahunch gayin?','Mysa|You got home, then?'],
      ['Hira|Kab ki. Dukaan band, machine band, main bhi band.','Hira|Ages ago. The shop’s shut, the typewriter’s shut, I’m shut.'],
      ['Mysa|Aapka message kisne padha, Hira ji?','Mysa|Who read your message, Hira ji?'],
      ['Hira|Aapka phone, aapki aankh. Mujhse kya poochhti ho?','Hira|Your phone, your eyes. Why ask me?'],
      ['Abhishek|Ruko. Peechhe kuch baja.','Abhishek|Hang on. Something rang behind her.']]},
    actions:[A(['Recording chalao','Play the recording'],'f2')]}),

  S('f2',{time:'19:11',place:['Andheri, seedhiyon par','Andheri, on the stairs'],art:{art:'phoneAbhishek',x:15,y:55,zoom:1.9},mood:'still',
    title:['Saat awaazein','Seven sounds'],
    text:[['Abhishek|Saat awaazein hain. Ek ghar ki nahi hai.','Abhishek|Seven sounds. One of them doesn’t belong in a home.']],
    goal:['Woh awaaz dhoondho jo Hira ke ghar mein nahi ho sakti.','Find the sound that can’t be coming from Hira’s home.'],
    hints:[['Subah bus stop par Hira ne ek ghanti ki baat ki thi.','At the bus stop this morning Hira talked about a bell.'],['Line khatam hone par kya bajta hai? Saatvin awaaz chhuo.','What rings at the end of a line? Tap the seventh sound.']],
    play:{type:'listen',len:14,ok:[6],marks:[
      {at:.9,kind:'voice',t:['“Chaawal chadha rahi hoon.”','“I’m putting the rice on.”']},
      {at:2.8,kind:'water',t:['Paani','Water']},
      {at:4.7,kind:'engine',t:['Door se bus','A bus, a long way off']},
      {at:6.5,kind:'step',t:['Kisi ke kadam','Footsteps']},
      {at:8.4,kind:'voice',t:['“Machine band, main bhi band.”','“The typewriter’s shut, I’m shut.”']},
      {at:10.4,kind:'type',t:['Tak tak tak. Sabzi kat rahi hai?','Tak tak tak. Chopping vegetables?']},
      {at:12.1,kind:'bell',t:['Ting','Ting']}],
      why:{
        0:['Abhishek|Ye Hira hai. Peechhe suno.','Abhishek|That’s Hira. Listen behind her.'],
        1:['Abhishek|Chaawal hai toh paani bhi hoga.','Abhishek|If there’s rice there’s water.'],
        2:['Abhishek|Bus toh har ghar ke neeche se jaati hai.','Abhishek|Everybody lives near a bus.'],
        3:['Abhishek|Ghar mein log chalte hain. Tumhare ghar mein nahi?','Abhishek|People walk around at home. Not at yours?'],
        4:['Abhishek|Ye Hira hai. Peechhe suno.','Abhishek|That’s Hira. Listen behind her.'],
        5:['Abhishek|Chaaku bhi ho sakta hai. Par chaaku ke baad ye kya baja?','Abhishek|Could be a knife. But knives don’t do what comes next.']},
      miss:['Abhishek|Ye toh kahin bhi ho sakta hai.','Abhishek|That could be anywhere.']},
    win:A(['Hira ko phir phone karo','Ring Hira back'],'f3',{note:'ghanti',head:['Saatvin awaaz','The seventh sound'],learn:['“Ting.” Subah Hira ne khud bataya tha ye kab bajti hai. Uske kitchen mein ye kya kar rahi hai?','“Ting.” Hira told you herself this morning when that rings. What’s it doing in her kitchen?']})}),

  S('f3',{time:'19:12',place:['Andheri, seedhiyon par','Andheri, on the stairs'],mood:'tense',sfx:'ring',
    title:['Hira ka jhooth','Hira’s lie'],
    goal:['Hira ki chaar baatein. Ek jhooth hai. Zor do, phir saboot dikhao.','Hira says four things. One is a lie. Press her, then show the proof.'],
    hints:[['Hira ne call par kaam ke baare mein kya kaha? Peechhe kya chal raha tha?','What did Hira say about work? What was running behind her?'],['Machine waali baat chuno. Phir use saatvin awaaz sunao.','Pick the line about the typewriter. Then play her the seventh sound.']],
    play:{type:'confront',who:'hira',art:{draw:'c06_typewriter',cover:true},stamp:['TING!','TING!'],lie:2,cards:['teenwaqt','dhakkan','ghanti','patti'],proof:'ghanti',
      lines:[
        {t:['Subah 09:56 ki bus pakdi. Aapne khud haath hilaya.','I took the 09:56 this morning. You waved me off yourself.'],press:['Hira|Khidki waali seat thi. Conductor se poochh lo. Uske paas mere do rupaye hain.','Hira|Window seat. Ask the conductor. He still owes me two rupees.']},
        {t:['Message maine bheja. Angootha mera hi tha.','I sent the message. It was my thumb.'],press:['Hira|Kaagaz aapke hain, isliye poochha. Poochhna bhi mana hai?','Hira|They’re your papers, so I asked first. Is asking not allowed?']},
        {t:['Aaj koi kaam nahi. Machine dhakkan ke neeche hai.','No work today. The typewriter’s under its cover.'],press:['Hira|Dhakkan hai. Dhool hai. Dhool pe haath ka nishaan hai. Woh… purana hai.','Hira|There’s the cover. There’s dust. There’s a handprint in the dust. That’s… an old one.']},
        {t:['Do neele tick aaye. Matlab padha gaya.','Two blue ticks came up. That means it was read.'],press:['Hira chup hai. Phir: “Daftar mein itne log hain, madam. Unse kyun nahi poochhti?”','Hira goes quiet. Then: “There are plenty of people in your office, madam. Why not ask them?”']}],
      wrong:{
        teenwaqt:['Hira|Ye toh maine hi bheja. Apne khilaaf saboot main khud bhejungi?','Hira|I’m the one who sent you that. You think I’d post proof against myself?'],
        dhakkan:['Hira|Haan. Yahi toh main bhi bol rahi hoon.','Hira|Yes. That’s what I’m saying too.'],
        patti:['Hira|Phone akela tha, toh mujhe kyun daant rahi ho?','Hira|If the phone was alone, why am I the one getting shouted at?'],
        ghanti:['Hira|Ghanti? Is baat se ghanti ka kya lena dena?','Hira|A bell? What’s a bell got to do with that?']},
      miss:['Hira|Madam, recharge khatam ho raha hai. Kaam ki baat karo.','Hira|I’m running out of balance, madam. Get to the point.'],
      win:[
        ['Mysa|Ghar mein cooker bajta hai, Hira ji. Line khatam hone ki ghanti nahi.','Mysa|Kitchens have cookers, Hira ji. They don’t ring at the end of a line.'],
        ['Hira|Purani machine hai. Dhakkan daalo tab bhi chup nahi rehti.','Hira|It’s an old machine. Cover it and it still won’t keep quiet.'],
        ['Hira|Haan, Fort mein hoon. Kal aapke kaagaz lautane hain. Usse pehle copy bana rahi hoon.','Hira|Yes. I’m in Fort. Tomorrow your papers go back to you. So tonight I’m copying them.'],
        ['Hira|Log do copy maangte hain. Main teen banaati hoon. Teesri us din ke liye jab koi jhooth bole.','Hira|People ask for two copies. I make three. The third is for the day somebody lies.']]},
    win:A(['Teesri copy ke baare mein poochho','Ask about the third copy'],'f4',{note:'teesri',head:['Hira ghar nahi gayi','Hira never went home'],learn:['Hira ghar par nahi, court ke gate par hai. Tumhare daftar ke theek saamne.','Hira isn’t at home. She’s at the court gate, right across from your office.']})}),

  S('f4',{time:'19:15',place:['Andheri, seedhiyon par','Andheri, on the stairs'],art:{draw:'c06_stamp',sheets:3},mood:'still',
    title:['Teesri copy','The third copy'],
    text:[
      ['Mysa|Kiske kaagaz hain ye?','Mysa|Whose papers are they?'],
      ['Hira|Padhogi toh pehchaan logi.','Hira|You’ll know them when you read them.'],
      ['Mysa|Teesri copy kahan jaati hai?','Mysa|Where does the third copy go?'],
      ['Hira|Aapne baithne ko bola tha, isliye bata rahi hoon. Ek ja chuki hai.','Hira|You offered me a seat, so I’ll tell you. One has already gone out.']],
    variants:[{if:'c6_PUSH',text:[
      ['Mysa|Kiske kaagaz hain ye?','Mysa|Whose papers are they?'],
      ['Hira|Padhogi toh pehchaan logi.','Hira|You’ll know them when you read them.'],
      ['Mysa|Teesri copy kahan jaati hai?','Mysa|Where does the third copy go?'],
      ['Hira|Subah aapne zor lagaya tha. Zor se toh mera purse bhi nahi khulta.','Hira|You pushed me this morning. Pushing doesn’t even open my purse.']]}],
    goal:['Hira ke paas teesri copy hai. Kya kahogi?','Hira has a third copy. What do you tell her?'],
    actions:[
      A(['“Woh copy phaad dijiye.”','“Tear that copy up.”'],'f5',{set:'c6_TEAR',bond:{hira:-1},toast:['Hira: “Phaadne se jhooth sach ho jaata hai?”','Hira: “Does tearing it make a lie true?”']}),
      A(['“Rakhiye. Subah mujhe padhne dijiye.”','“Keep it. Let me read it in the morning.”'],'f5',{set:'c6_KEEP',bond:{hira:1},toast:['Hira: “Pehli baar kisi ne poochha.”','Hira: “You’re the first who ever asked.”']})]}),

  S('f5',{time:'19:16',place:['Fort, court ke gate se','Fort, from the court gate'],art:{art:'c06_neeli',x:78,y:100,zoom:1.32},mood:'tense',sfx:'heart',
    title:['Aaj Sunday hai na?','It’s Sunday, isn’t it?'],
    text:[
      ['Hira|Ek minute, madam. Aaj Sunday hai na?','Hira|One minute, madam. It’s Sunday, isn’t it?'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Hira|Toh aapke daftar ki khidki neeli kyun hai?','Hira|Then why is your office window blue?'],
      ['Tumne ek baar apna chat us daftar ke computer par khola tha. Saalon pehle. Band kabhi nahi kiya.','You opened your chats on a computer in that office once. Years ago. You never closed them.']],
    actions:[A(['“Video call. Mujhe khidki dikhaiye.”','“Video call. Show me that window.”'],'f6',{note:'khidki'})]}),

  S('f6',{time:'19:17',place:['Hira ke phone se','Through Hira’s phone'],mood:'tense',
    title:['Kaun baitha hai?','Who’s sitting there?'],
    text:[
      ['Hira|Dikh raha hai? Neeli hai bas. Hil kuch nahi raha.','Hira|Can you see it? Just blue. Nothing’s moving.'],
      ['Mysa|Jo bhi andar hai, woh abhi mera phone padh raha hai.','Mysa|Whoever’s in there is reading my phone right now.']],
    goal:['Abhishek ko aisa message likho ki padhne waala kursi chhod ke bhaage.','Text Abhishek something that gets the reader out of that chair.'],
    hints:[['Message Abhishek ko jaayega. Par usse pehle use koi aur padhega.','It goes to Abhishek. Somebody else will read it too.'],['Tum us kursi par hoti, toh kya padh ke turant uthti?','If you were in that chair, what would make you jump up?']],
    play:{type:'c06_khidki',tall:true,
      drafts:[
        {t:['Mujhe pata hai tum padh rahe ho.','I know you’re reading this.'],first:['Abhishek|Main? Main toh tumhare saamne baitha hoon.','Abhishek|Me? I’m sitting right in front of you.'],say:['Hira|Kuch nahi hila, madam.\nAbhishek|Ye toh unhe pehle din se pata hai.','Hira|Nothing’s moved, madam.\nAbhishek|They’ve known that since day one.']},
        {t:['Main daftar ke neeche hoon.','I’m downstairs at the office.'],ok:true,first:['Abhishek|Mere phone ke hisaab se tum Fort mein ho.','Abhishek|According to my phone, you’re in Fort.']},
        {t:['Kal subah milte hain. Good night.','See you in the morning. Good night.'],first:['Abhishek|Saath baithe ho, aur good night bhej rahi ho?','Abhishek|You’re sitting next to me and texting me good night?'],say:['Hira|Neeli hi hai. Jo bhi hai, aaraam se baitha hai.','Hira|Still blue. Whoever it is, they’re comfortable.']}],
      say:{up:['Hira|Madam. Koi khada hua.','Hira|Madam. Somebody just stood up.'],gone:['Hira|Chala gaya. Screen abhi bhi jal rahi hai.','Hira|Gone. The screen’s still on.']}},
    win:A(['Kadam ko phone karo','Ring Kadam'],'f7',{quiet:true,note:'utha',head:['Do second','Two seconds'],learn:['Ek. Do. Aur koi khada ho gaya. Jo tumhare message padhta hai, woh tumhare apne daftar mein baitha tha.','One. Two. And somebody stood up. The person who reads your messages was sitting in your own office.']})}),

  S('f7',{time:'19:31',place:['Andheri, Mini ke phone par','Andheri, on Mini’s phone'],art:{art:'vikrant',x:58,y:60,zoom:1.35,tint:'night'},mood:'tense',
    title:['Mat jaaiye','Don’t go'],
    play:{type:'call',with:'kadam',lines:kadam('c6_FILM','c6_HELD')},
    variants:mix(['c6_FILM','c6_WORDS'],['c6_TYPED','c6_HELD'],(a,b) => ({play:{type:'call',with:'kadam',lines:kadam(a,b)}})),
    actions:[A(['“Theek hai. Subah.”','“All right. Morning.”'],'p6')]}),

  // ───────────────────────── 6 · night
  S('p6',{part:6,at:5,time:'20:36',art:{art:'c06_neeli',x:75,y:100,zoom:1.8},mood:'night',
    title:['Aaj ka hisaab','Today’s account'],jump:['Raat','Night'],
    ask:['~Khata ke paas aaj ka kya kya hai?','How much of today does ~Khata have?'],
    text:[
      ['Kadam ke aadmi pahunche. Taala laga tha. Khidki neeli thi. Andar koi nahi.','Kadam’s men got there. The door was locked. The window was blue. Nobody inside.'],
      ['Tumhe pata chal gaya hai. Aur ab unhe bhi pata hai ki tumhe pata hai.','You know. And now they know that you know.'],
      ['23:40 par ~Khata likhega.','At 23:40 ~Khata writes.']],
    actions:[A(['Phone dekho','Check the phone'],'n1')]}),

  S('n1',{time:'20:36',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{draw:'c06_photo',pic:'wait',x:46,y:24,zoom:1.3},mood:'night',sfx:'note',
    title:['Jo bhi padh raha hai, uske liye','To whoever is reading this'],
    text:[
      ['Abhishek|Mummy ko film dikhani thi. Bola, meri vakeel ke paas hai.','Abhishek|Mummy wanted to see the film. I said my lawyer has it.'],
      ['Abhishek|Aur saatvin?','Abhishek|And the seventh?'],
      ['Mysa|Phone par nahi. Koi padhta hai.','Mysa|Not on the phone. Somebody reads it.'],
      ['Abhishek|Toh unke liye: aaj maine poora ek gaana naacha. Darj kar lo. Ab so jao.','Abhishek|Then this is for them: today I danced one whole song. Record that. Now go to bed.']],
    variants:[{if:'c6_FILM',text:[
      ['Abhishek|Kadam sahab ne mere baaye pair par report likhi hai.','Abhishek|Kadam has filed a report on my left foot.'],
      ['Abhishek|Aur saatvin?','Abhishek|And the seventh?'],
      ['Mysa|Phone par nahi. Koi padhta hai.','Mysa|Not on the phone. Somebody reads it.'],
      ['Abhishek|Toh unke liye: aaj maine poora ek gaana naacha. Darj kar lo. Ab so jao.','Abhishek|Then this is for them: today I danced one whole song. Record that. Now go to bed.']]}],
    actions:[A(['“Good night, baaya pair.”','“Good night, left foot.”'],'n2')]}),

  S('n2',{time:'23:40',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'dadar',x:46,y:86,zoom:2.5,tint:'night'},mood:'tense',sfx:'sting',shake:true,
    title:['~Khata ka hisaab','~Khata’s account'],
    play:khata('c6_SIX','c6_TYPED'),
    variants:mix(['c6_SIX','c6_ALL7'],['c6_TYPED','c6_HELD'],(a,b) => ({play:khata(a,b)})),
    goal:['Hira ka naam do aur 29 ka waqt lo. Ya mana karo, aur bina waqt ke pehra do.','Give up Hira and get the hour. Or refuse, and guard two people blind.'],
    timer:{sec:30,say:['~Khata intezaar kar raha hai','~Khata is waiting'],goto:'n3',set:'c6_QUIET',toast:['~Khata: “Jawaab nahi. Darj.”','~Khata: “No answer. Recorded.”']},
    actions:[
      A(['“Hira.”','“Hira.”'],'n3',{set:'c6_GAVE',bond:{hira:-2},toast:['~Khata: “Darj.”','~Khata: “Recorded.”']}),
      A(['“Jiska naam, uski marzi.”','“That’s hers to give, not mine.”'],'n3',{set:'c6_KEPT',bond:{hira:1},toast:['~Khata: “Waqt nahi likha gaya. Darj.”','~Khata: “Hour not given. Recorded.”']})]}),

  S('n3',{time:'23:52',place:['Dadar, tumhara ghar','Dadar, your flat'],art:{art:'chai',x:72,y:40,zoom:1.5},mood:'night',sfx:'buzz',
    title:['Hira jaag rahi hai','Hira is awake'],
    text:later('DOCTOR','c6_TYPED','c6_KEPT'),
    variants:['c6_GAVE','c6_KEPT','c6_QUIET'].flatMap(a => ['c6_TYPED','c6_HELD'].flatMap(h => [
      {if:[a,h,'DOCTOR'],text:later('DOCTOR',h,a)},
      {if:[a,h,{not:'DOCTOR'}],text:later('none',h,a)}])),
    actions:[A(['Phone ulta rakh do','Turn the phone face down'],'n4')]}),

  S('n4',{time:'23:59',place:['Dadar, tumhara ghar','Dadar, your flat'],mood:'tense',sfx:'buzz',
    title:['Teen tasveerein','Three photographs'],
    text:[
      ['••417|Teen sawaal. Teenon aapke hain.','••417|Three questions. All three yours.'],
      ['Mysa|Ye number ~Khata ka nahi hai.','Mysa|This isn’t ~Khata’s number.']],
    goal:['Naam par kaali patti hai. Subah jaise ungli se hatao.','There’s a black strip over a name. Rub it aside, like this morning.'],
    hints:[['Chaawal ki tarah. Ungli se kinaare karo.','Like the rice. Push it aside with your finger.'],['Teenon panne dekho. Phir sabse neeche dekho.','Go through all three pages. Then look at the very bottom.']],
    // # marks the strip. Under it there is no name, only a hole in the paper.
    play:{type:'c06_rice',tall:true,mode:'ink',pages:[
      {no:'2',lines:[['Sarkari vakeel: # ko parchi dijiye.','Prosecutor: Please give the slip to #.'],['4. Pata yahan nahi padhungi. Aap usi jagah se kaam par jaati thin?','4. I won’t read out the address here. Did you go to work from there?']]},
      {no:'29',fold:true,lines:[['Judge: #, aap baith sakti hain.','Judge: #, you may sit down.'],['99. Jaate hue aap kis taraf se aayin?','99. Which way did you come when you were leaving?']]},
      {no:'33',lines:[['Sarkari vakeel: # abhi bol rahi hain.','Prosecutor: # is still speaking.'],['113. Nikalne ke liye kisi ne mana kiya tha?','113. Did anyone refuse to let you leave?']]}],
      foot:['Sawaal: M. Sahay','Questions: M. Sahay'],
      say:{last:['••417|Baaki panne aapke paas honge.','••417|You’ll have the rest of the pages.']}},
    win:A(['Aakhri panna phir se padho','Read the last page again'],'end',{quiet:true,note:'teenpanne',head:['Aadha neela gola','Half a blue circle'],learn:['2016 ka case. Witness se tumhare sawaal. Neeche Hira ki aadhi mohar. Yahi teesri copy hai.','The 2016 case. Your questions to the witness. Hira’s half stamp at the foot. This is the third copy.']})}),

  S('end',{end:true,time:'23:59',place:['Dadar, tumhara ghar','Dadar, your flat'],mood:'night',
    art:{draw:'c06_stamp',page:true},
    title:['Mere sawaal','My questions'],
    text:[
      ['Mysa|Sawaal mere hain. Neeche naam bhi mera hai.','Mysa|My questions. My name at the bottom.'],
      ['Mysa|Papa ko har witness ka naam yaad rehta tha.','Mysa|Papa remembered every witness by name.']],
    variants:[{if:'c6_TEAR',text:[
      ['Tumne Hira se kaha tha copy phaad do. Teen panne phir bhi aa gaye.','You told Hira to tear up the copy. Three pages came anyway.'],
      ['Mysa|Sawaal mere hain. Neeche naam bhi mera hai.','Mysa|My questions. My name at the bottom.'],
      ['Mysa|Papa ko har witness ka naam yaad rehta tha.','Mysa|Papa remembered every witness by name.']]}],
    next:['Subah daftar ka taala khulega. Raat bhar pehra tha. Phir bhi andar ek screen jal rahi hai.','In the morning they unlock your office. It was guarded all night. Inside, a screen is still lit.']})
  ]}
})
