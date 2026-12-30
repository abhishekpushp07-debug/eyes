TAREEKH.chapter(5, ({S,A,H}) => {
  // Papers the player handles more than once
  const receipt = {style:'form',head:['M. Sahay · Fees ki raseed · 2014','M. Sahay · Fee receipt · 2014'],lines:[
    ['Case: Sister Lata Pawar','Case: Sister Lata Pawar'],
    ['Fees di: Dr H. Wadhwa','Paid by: Dr H. Wadhwa'],
    ['Doctor ka ghar, phone: 4471','Doctor’s home phone: 4471'],
    ['Do copy banayi','Two copies made']]}
  const billPaper = {style:'receipt',head:['Phone ka bill · Ward ki desk · 11 March 2014','Phone bill · Ward desk · 11 March 2014'],lines:[
    ['00:20 · 2214 · 1 min · Rs 1','00:20 · 2214 · 1 min · Rs 1'],
    ['01:42 · 4471 · 38 sec · Rs 0','01:42 · 4471 · 38 sec · Rs 0'],
    ['01:48 · 4471 · 52 sec · Rs 0','01:48 · 4471 · 52 sec · Rs 0'],
    ['01:50 · 4711 · 1 min · Rs 1','01:50 · 4711 · 1 min · Rs 1'],
    ['01:53 · 4471 · 57 sec · Rs 0','01:53 · 4471 · 57 sec · Rs 0'],
    ['01:57 · 4471 · 36 sec · Rs 0','01:57 · 4471 · 36 sec · Rs 0'],
    ['02:00 · 4471 · 55 sec · Rs 0','02:00 · 4471 · 55 sec · Rs 0'],
    ['02:06 · 4471 · 16 sec · Rs 0','02:06 · 4471 · 16 sec · Rs 0'],
    ['06:20 · 2214 · 1 min · Rs 1','06:20 · 2214 · 1 min · Rs 1']]}
  const gatePaper = {style:'register',head:['Gate ka register · 10 aur 11 March 2014','Gate register · 10 and 11 March 2014'],lines:[
    ['20:45 · Dr Wadhwa ghar gaye','20:45 · Dr Wadhwa left for home'],
    ['02:07 tak koi andar nahi aaya','Nobody came in until 02:07'],
    ['02:07 · guard doctor ke ghar gaya','02:07 · guard went to the doctor’s house'],
    ['02:16 · Dr Wadhwa ghar se waapas','02:16 · Dr Wadhwa back from home']],foot:['Copy mili: H. Wadhwa','Copy received: H. Wadhwa']}
  const pageNine = {style:'court',head:['Panna 9 · Sister L. Pawar','Page 9 · Sister L. Pawar'],lines:[
    ['“Sister ko waqt yaad nahi.”','“Sister does not remember the times.”'],
    ['02:00, paanchvi call. Doctor 02:16 par aaye.','02:00, fifth call. The doctor came at 02:16.'],
    ['Unki kursi par unka bhaanja baitha tha.','His nephew was sitting in his chair.'],
    ['“Main yeh sab court mein bolungi.”','“I will say all of this in court.”']],foot:['Badlaav: M. Sahay','Changes: M. Sahay']}
  const bedCard = {style:'card',head:['Wadhwa Nursing Home · March 2014','Wadhwa Nursing Home · March 2014'],lines:[
    ['Bistar 4','Bed 4'],
    ['B/o Sunanda','B/o Sunanda'],
    ['Naam: ______________','Name: ______________'],
    ['Umar: teen din','Age: three days'],
    ['Card liya: pita','Card collected by: father'],
    ['Nurse: Lata Pawar','Nurse: Lata Pawar']]}
  const film = (x,y,zoom) => ({art:'vanity',x,y,zoom,tint:'tv',fx:'grain'})
  const jhootha = {style:'note',hand:true,head:['Lata Pawar ka bayaan','Statement of Lata Pawar'],lines:[
    ['“Us raat main so gayi thi.','“I fell asleep that night.'],
    ['Maine doctor ko phone nahi kiya.”','I did not phone the doctor.”']],foot:['Sahi: ____________','Signed: ____________']}
  const temple = 'c05_mandir'
  const shot = (id,x = 50,y = 50,zoom = 1) => ({draw:'c05_shot',id,x,y,zoom})
  // She signed only if you let it ring and then sent Abhishek somewhere else
  const signed = ['-c5_uthaya','c5_abhimaa']
  // From 19:38 the clock belongs to whoever stands on the line of the 29th
  const his = {label:['Dr Wadhwa','Dr Wadhwa'],time:'00:00',day:3}
  const nobody = {label:['Khaali line','Empty line'],time:'00:00',day:3}
  const clock29 = [{if:'DOCTOR',threat:his},{unless:'DOCTOR',threat:nobody}]
  const list = (mode,half) => ({draw:'c05_kagaz',mode,half})
  const room6 = ['Court Room 6','Court Room 6']

  // The same thread, three mornings after three different nights
  const group = kunal => ({type:'chat',with:'khata',head:room6,lines:[
    ['~Khata|3. Lata Pawar. 29 February. Begunaah hai toh saboot aaj 19:30 tak. Uske baad yeh naam nahi katega. Darj.','~Khata|3. Lata Pawar. 29 February. If she is innocent, proof by 19:30 today. After that, this name stays. Recorded.'],
    ...kunal,
    ['Lata|kya likhoon? maine kuch kiya hi nahi','Lata|write what? i didn’t do anything'],
    ['Lata|us raat doctor ko phone kiya tha. sahay madam ko sab bataya tha','Lata|i phoned the doctor that night. i told sahay madam everything'],
    ['Lata|madam aap batao na inko','Lata|madam you tell them']]})
  const wrote = [['Kunal|lata di aap bhi likh do. maine kal likha. naam kat gaya, zinda hoon 😂','Kunal|lata just write it down like i did. name’s gone, still breathing 😂']]
  const safe = [['Kunal|main toh bach gaya 😂 par naam abhi bhi list mein hai. lata di aap kuch likh do na','Kunal|i made it 😂 but my name’s still up there. lata, just write them something']]
  const hurt = [['Kunal|main seema, kunal ke phone se. woh hospital mein hai','Kunal|seema here, on kunal’s phone. he’s in hospital'],['Kunal|bol nahi sakta. ungli se likha: lata di ko bachao','Kunal|he can’t talk. he wrote it with his finger: save lata']]

  // 14:26: the report from the temple, and a friend who can only be in one place
  const abhiText = (hi,en) => [['Kadam|14:11. '+hi+' Aap Unit 9 aaiye.','Kadam|14:11. '+en+' Come to Unit 9.']]
  const abhiCall = two => ({type:'call',with:'abhishek',lines:[
    ['Abhishek|Thaali dhak kar baitha hoon. Tumne khaya, Vakeel sahiba?','Abhishek|My plate’s covered. I’m waiting for you. Have you eaten, Vakeel sahiba?'],...two,
    ['Mysa|Kisi ne Maa ki photo li hai. Aur Matunga mein doctor Lata se jhooth likhwa raha hai.','Mysa|Someone took a photo of Maa. And in Matunga the doctor’s making Lata sign a lie.'],
    ['Abhishek|Main ek hi hoon. Maa ya Lata ji?','Abhishek|There’s only one of me. Maa, or Lata?']]})

  // 19:15, first round. What breaks the lie depends on whether she signed.
  const wadhwa = (proof,broke) => ({type:'confront',who:'wadhwa',art:{art:'c05_speaker',x:45,y:50},lie:1,proof,cards:['fees','bill','kaagaz','gate','panna9'],
    lines:[
      {t:['Ek saal ka contract hai. Purani baatein chhodiye.','It’s one year’s contract. Let’s leave old stories alone.'],press:['Mysa|Kaun si purani baat?\nDr Wadhwa|Wahi, nurse waali. List ke baare mein maine bhi padha hai.','Mysa|Which old story?\nDr Wadhwa|The nurse. I’ve read about that list too.']},
      {t:['Nurse khud maan gayi hai. Us raat woh so gayi thi.','The nurse has admitted it. She fell asleep that night.'],press:['Mysa|Usne likha, ya aapne?\nDr Wadhwa|Likhaai meri, sahi uski. 2014 mein aapne bhi yahi kiya tha.','Mysa|Did she write it, or did you?\nDr Wadhwa|My writing, her signature. You did the same in 2014.']},
      {t:['Achhi ladki hai. Chaudah saal se kuch nahi boli.','Good girl. Hasn’t said a word in fourteen years.'],press:['Mysa|Uska naam Lata hai.\nDr Wadhwa|Haan, wahi. Nayi thi. Ghabra gayi thi.','Mysa|Her name is Lata.\nDr Wadhwa|That’s the one. She was new. She panicked.']}],
    wrong:{
      fees:['Dr Wadhwa|Haan, fees maine di. Aapne li. Isme galat kya hai?','Dr Wadhwa|Yes, I paid. And you took it. What’s wrong with that?'],
      kaagaz:['Dr Wadhwa|Haan, wahi kaagaz. Usme saaf likha hai ki woh so gayi thi.','Dr Wadhwa|Yes, that’s the one. It says quite clearly that she fell asleep.'],
      gate:['Dr Wadhwa|Main nurse ki neend ki baat kar raha hoon. Gate beech mein kahaan se aaya?','Dr Wadhwa|I’m talking about a nurse who fell asleep. What has the gate got to do with it?'],
      panna9:['Dr Wadhwa|Woh toh aapki likhaai hai. Usse aap phasengi, main nahi.','Dr Wadhwa|That’s your handwriting. It gets you in trouble, not me.'],
      bill:['Dr Wadhwa|Bill baad mein, Mysa-ji. Pehle yeh baat toh sun lijiye.','Dr Wadhwa|Bills later, Mysa-ji. Hear me out first.']},
    miss:['Dr Wadhwa|Mysa-ji, contract ki baat karein?','Dr Wadhwa|Mysa-ji, shall we talk about the contract?'],
    win:[broke,['Dr Wadhwa|…Achha. Toh phone kiya hoga usne.','Dr Wadhwa|…All right. So she did ring.']]})

  // 19:26: ~Khata's question, a word from Kunal's side, and Lata, who holds you to what you said on the phone
  const ask = (k,promised) => [
    ['~Khata|Sister ne yeh kab kaha. Vakeel ke bolne se pehle, ya baad mein.','~Khata|When did Sister say this. Before her lawyer said it, or after.'],
    {KUNAL_SAFE:['Kunal|main nahi likh paaya tha. aap likh do. please 😂','Kunal|i couldn’t write mine. you write yours. please 😂'],KUNAL_WROTE:['Kunal|pehla word hi mushkil hai. uske baad ruka nahi jaata 😂','Kunal|only the first word’s hard. after that you can’t stop 😂'],KUNAL_HURT:['Kadam|19:26. Kunal ne nahi likha tha. Woh hospital mein hai.','Kadam|19:26. Kunal didn’t write his. He’s in hospital.']}[k],
    promised ? ['Lata|Aapne phone par bola tha, sach aap likhengi.','Lata|On the phone you said you’d write the truth yourself.'] : ['Lata|Meri maa bhi padhegi, madam.','Lata|My mother will read it, madam.']]

  // What it costs Lata when nobody writes his name
  const chalk = [
    ['Lata|duty board ka chalk abhi geela hai. doctor ne khud badla hai','Lata|the chalk on the duty board’s still wet. the doctor’s changed it himself'],
    ['Lata|29 february, raat. sister lata pawar. dr wadhwa','Lata|29 february, night. sister lata pawar. dr wadhwa'],
    ['Lata|us raat ward mein bas hum dono','Lata|just the two of us on the ward that night']]

  // The order you gave Maa at 14:05 comes back at 21:31
  const hook = (hi,en) => [
    ['Mysa|Yeh hook kisne lagaya, Maa?','Mysa|Who did up this hook, Maa?'],
    [hi,en],
    ['Mysa|Usne kuch bola?','Mysa|Did they say anything?'],
    ['Maa|Ek lafz nahi. Mudi toh koi nahi tha.','Maa|Not a word. I turned round and there was nobody.'],
    ['Mysa|Maa… agar woh bolta, toh kya tum awaaz pehchaan letin?','Mysa|Maa… if they’d spoken, would you have known the voice?']]

  return {
  title:['Chautha','The Fourth Day'], date:['Shanivaar, 26 February','Saturday, 26 February'],
  cover:{art:'cooper',x:70,y:60,zoom:1.2}, hook:['Lata ne sach bataya tha. Tumne use chhupa kar case jeeta.','Lata told you the truth. You won her case by hiding it.'],
  threat:{label:['Lata','Lata'],time:'19:30'},
  recap:[
    ['Court Room 6 ki list mein chhe naam hain. Sab tumhare purane case se. Tumne sach chhupa kar jeete the.','There are six names on the Court Room 6 list, all from your old cases. You won them by hiding the truth.'],
    ['Daksh 22 February ko mara. Kal 21:15 par Kunal ki baari thi.','Daksh died on 22 February. Last night at 21:15 it was Kunal’s turn.'],
    ['Naam do tarah se katta hai: khud likh kar maan lo, ya saabit karo ki tum begunaah ho.','There are two ways off the list: write a confession, or prove you’re innocent.']],
  line:[['07:12',['19:30 tak saboot','Proof by 19:30']],['10:31',['Daksh ka ghar','Daksh’s house']],['18:52',['Phaada hua panna','The torn page']],['19:21',['Khaali jagah','The empty line']]],
  sets:['DOCTOR'], keep:['c5_sach','c5_jhooth'], defaults:{sleep:true,KUNAL_SAFE:true},
  people:[
    {id:'wadhwa',names:['Dr Wadhwa','Wadhwa'],name:'Dr Wadhwa',say:['Matunga ke doctor, tumhare client','doctor at Matunga, your client'],about:['Matunga mein nursing home chalate hain. Lata wahin nurse hai. Chaudah saal se tumhare client.','Runs the nursing home at Matunga where Lata works. Your client for fourteen years.']},
    {id:'pita',names:['Naya number','New number'],name:['Naya number','New number'],say:['abhi abhi aaya','just appeared'],about:['Ek number jo tumhare phone mein save nahi hai.','A number you don’t have saved.']}
  ],
  evidence:{
    fees:{title:['Fees ki raseed','The fee receipt'],text:['Lata ke case ki fees Dr Wadhwa ne di thi. Raseed par doctor ke ghar ka number hai: 4471. Do copy bani thi.','Dr Wadhwa paid the fees for Lata’s case. His home number is on it: 4471. Two copies were made.'],art:{paper:receipt}},
    bill:{title:['Phone ka bill: chhe call','Phone bill: six calls'],text:['Ward se doctor ke ghar chhe call, 01:42 se 02:06 tak. Kisi ne nahi uthaya.','Six calls from the ward to the doctor’s home, 01:42 to 02:06. Nobody answered.'],art:{paper:billPaper}},
    gate:{title:['Gate ka register','The gate register'],text:['Doctor 20:45 par ghar gaya, 02:16 par waapas aaya. Copy lene ki sahi usi ki hai. Tumne yeh panna phaada tha.','The doctor left for home at 20:45 and came back at 02:16. He signed for the copy himself. You tore this page up.'],art:{paper:gatePaper}},
    panna9:{title:['Panna nau, kaali lines','Page nine, the black lines'],text:['Lata court mein sab bolna chahti thi. Tumne uski teen line kaali karke likha, “Sister ko waqt yaad nahi.”','Lata wanted to tell the court everything. You blacked out her three lines and wrote, “Sister does not remember.”'],art:{paper:pageNine}},
    kaagaz:{title:['Doctor ka banaya kaagaz','The paper the doctor wrote'],text:['“Us raat main so gayi thi. Maine doctor ko phone nahi kiya.” Likhaai doctor ki. Neeche Lata ki sahi ki jagah.','“I fell asleep that night. I did not phone the doctor.” It’s in the doctor’s handwriting, with a space for Lata to sign.'],art:{paper:jhootha}},
    film:{title:['Mummy ke liye film','The film for his mother'],text:['21 February, 18:11. Camera ke peeche koi tha. Usne kaha, “Ek aur.” Daksh ne use “sir” bulaya.','21 February, 18:11. Someone was behind the camera and said, “One more.” Daksh called him “sir”.'],art:film(24,32,2.6)},
    photo:{title:['Maa ki photo, peeche se','Maa’s photo, from behind'],text:['14:04 par anjaan number se aayi. Mandir mein, jooton ke stand ke paas se. Blouse ka beech waala hook khula tha.','Came at 14:04 from an unknown number. Taken at the temple, by the shoe racks. The middle hook of her blouse was open.'],art:temple},
    card:{title:['Bistar 4 ka card','The card from bed 4'],text:['Bachche ke naam ki jagah khaali hai. Sirf “B/o Sunanda” likha hai: Sunanda ka bachcha.','The space for the child’s name is blank. All it says is “B/o Sunanda”: Sunanda’s baby.'],art:{paper:bedCard}}
  },
  questions:[
    {q:['Kya Lata ne us raat doctor ko bulaya tha?','Did Lata call the doctor that night?'],from:'door',to:'ring',a:['Haan. Chhe baar. Use ek ek waqt yaad hai.','Yes. Six times. She remembers every one.']},
    {q:['Do baje doctor kahaan tha?','Where was the doctor at two o’clock?'],from:'bet',to:'leak',a:['Ghar par. Phone baj raha tha aur woh sun raha tha.','At home. The phone was ringing and he could hear it.']},
    {q:['Kya Lata us jhoothe kaagaz par sahi karegi?','Will Lata sign the doctor’s lie?'],from:'chhe',to:'saamne',a:['Doctor ne uski taraf se jhooth likha tha, jaise 2014 mein tumne.','The doctor had written a lie in her name, the way you did in 2014.']},
    {q:['Kya Daksh ne aakhri din khaana khaya tha?','Did Daksh eat on his last day?'],from:'dabba',to:'film1',a:['Nahi. Dabba bilkul khaali aaya tha, nimbu bhi nahi. Matlab kisi aur ko khila diya.','No. The box came back completely empty, lemon and all. He’d fed it to someone else.']},
    {q:['Daksh ki film mein “sir” kaun hai?','Who is “sir” in Daksh’s film?'],from:'film2'},
    {q:['Tumhara panna nau doctor ko kisne bheja?','Who sent the doctor your page nine?'],from:'leak'},
    {q:['Maa ki photo kisne li?','Who took the photo of Maa?'],from:'photo'}
  ],
  scenes:[
  // ───────────── 1 · Dadar
  S('p1',{part:1,at:0,jump:['Subah, Dadar','Morning, Dadar'],title:['Teesra naam','The third name'],ask:['Lata ko bachane ke liye tum kya khone ko tayyar ho?','What are you ready to lose to save Lata?'],
    art:{draw:'c05_top',id:'cooper',x:11,y:30,zoom:1.35},
    text:[
      ['Daksh mar chuka hai. Kal raat Kunal ki baari thi. Ab teesra naam: Lata Pawar, nurse. 29 February.','Daksh is dead. Last night it was Kunal’s turn. Now the third name: Lata Pawar, a nurse. 29 February.'],
      ['2014 mein uske ward ka ek bachcha nahi bacha. Tumne court ko bola, “Sister ko waqt yaad nahi,” aur case jeet gayi.','In 2014 a baby on her ward didn’t live. You told the court, “Sister doesn’t remember the times,” and you won.'],
      ['Woh line jhooth thi.','That line was a lie.']],
    actions:[A(['Phone dekho','Check your phone'],'group')]}),

  S('group',{time:'07:12',place:room6,mood:'quiet',sfx:'buzz',art:{art:'phoneMysa',x:55,y:55,zoom:1.3,tint:'cold'},
    title:['“Saboot aaj. 19:30 tak.”','“Proof. Today. By 19:30.”'],
    play:group(safe),goal:['Lata tumhara jawaab maang rahi hai.','Lata is waiting for your answer.'],
    variants:[{if:'KUNAL_WROTE',play:group(wrote)},{if:'KUNAL_HURT',play:group(hurt)}],
    actions:[
      A(['“Yahaan kuch mat likho. Mere ghar aao.”','“Don’t write anything here. Come to my place.”'],'door',{set:'c5_ghar',bond:{lata:1}}),
      A(['“Pehle mujhe file dekhni padegi.”','“I need to look at the file first.”'],'door',{set:'c5_file'})]}),

  S('door',{time:'08:04',place:['Dadar / Tumhara ghar','Dadar / Your place'],mood:'quiet',sfx:'door',art:'view05_1',
    title:['“Andar aaun, ya aaj bhi intezaar karun?”','“Do I come in, or do I wait again?”'],
    text:[
      ['Lata darwaaze par hai. Usne joote utaare, phir waapas pehen liye.','Lata’s at the door. She took her shoes off, then put them back on.'],
      ['Lata|2014 mein aapne do ghante canteen mein bithaya tha. Socha, pehen hi leti hoon.','Lata|In 2014 you kept me two hours in the canteen. Thought I’d better keep them on.'],
      ['Lata|Ek baat batao. Us raat maine doctor ko kitni baar phone kiya tha?','Lata|Tell me one thing. How many times did I phone the doctor that night?']],
    variants:[{if:'c5_file',text:[
      ['Lata darwaaze par hai. Usne joote utaare, phir waapas pehen liye.','Lata’s at the door. She took her shoes off, then put them back on.'],
      ['Lata|File dekhni padegi? Isliye khud aa gayi. File bolti nahi, madam.','Lata|You need the file? That’s why I came. Files don’t talk, madam.'],
      ['Lata|Ek baat batao. Us raat maine doctor ko kitni baar phone kiya tha?','Lata|Tell me one thing. How many times did I phone the doctor that night?']]}],
    goal:['Woh dekh rahi hai ki tumhe yaad hai ya nahi.','She wants to see whether you remember.'],
    spots:[H(33,42,['Safed saari','The white sari'],null,{secret:true,once:true,say:['Maa ki safed saari sookh rahi hai. Sunehri kinaari. Aaj yahi pehen kar mandir jaayengi.','Maa’s white sari, hung out to dry. Gold border. She’s wearing it to the temple today.']})],
    actions:[
      A(['“Mujhe yaad nahi, Lata.”','“I don’t remember, Lata.”'],'fees',{set:'c5_yaadnahi'}),
      A(['“Ek baar?”','“Once?”'],'fees',{set:'c5_ekbaar'})]}),

  S('fees',{time:'08:11',place:['Dadar / 2014 ki file','Dadar / The 2014 file'],mood:'quiet',sfx:'paper',art:{draw:'c05_mez',on:{art:'morning',x:14,y:30,zoom:1.9},paper:receipt},
    title:['Lata ki fees kisne di thi?','Who paid for Lata’s defence?'],
    text:[
      ['Lata|“Yaad nahi.” Court mein mere naam se aapne yahi line di thi.','Lata|“I don’t remember.” That’s the line you gave the court in my name.'],
      ['Tum file kholti ho. Sabse upar fees ki raseed hai.','You open the file. The fee receipt is on top.'],
      ['Lata|Doctor saheb ne di thi? Aapne kabhi paise nahi maange. Main sochti thi aap achhi hain.','Lata|The doctor paid? You never asked me for money. I thought you were being kind.']],
    variants:[{if:'c5_ekbaar',text:[
      ['Lata|Ek? Chhe baar, madam! Mujhe kisi ko bulaana nahi aata kya?','Lata|Once? Six times, madam! You think I don’t know how to call someone?'],
      ['Tum file kholti ho. Sabse upar fees ki raseed hai.','You open the file. The fee receipt is on top.'],
      ['Lata|Doctor saheb ne di thi? Aapne kabhi paise nahi maange. Main sochti thi aap achhi hain.','Lata|The doctor paid? You never asked me for money. I thought you were being kind.']]}],
    goal:['Raseed padho. Phir Lata ko jawaab do.','Read the receipt. Then answer her.'],
    spots:[H(30,72,['Do copy','Two copies'],null,{secret:true,once:true,say:['Do copy bani thi. Ek yeh rahi. Doosri kiske paas hai?','Two copies. This is one. Who has the other?']})],
    actions:[
      A(['“Client woh tha, Lata. Tum nahi.”','“He was the client, Lata. Not you.”'],'bill',{set:'c5_saaf',note:'fees',bond:{lata:1}}),
      A(['“Tab aisa hi hota tha.”','“That’s how it was done back then.”'],'bill',{set:'c5_hotatha',note:'fees'})]}),

  S('bill',{time:'08:16',place:['Dadar / 2014 ki file','Dadar / The 2014 file'],mood:'quiet',
    title:['Raseed ke peeche ek panna pin hai.','There’s a sheet pinned behind it.'],
    text:[
      ['Lata|Hota nahi tha, madam. Aapne kiya tha.','Lata|It wasn’t “done”, madam. You did it.'],
      ['Lata|Yeh dekho. Jo phone bill main laayi thi. Aapke paas hi tha?','Lata|Look at that. The phone bill I brought you. You had it all along?']],
    variants:[{if:'c5_saaf',text:[
      ['Lata|Itna seedha jawaab. Chaudah saal pehle de detin.','Lata|A straight answer. You could’ve given me that fourteen years ago.'],
      ['Lata|Yeh dekho. Jo phone bill main laayi thi. Aapke paas hi tha?','Lata|Look at that. The phone bill I brought you. You had it all along?']]}],
    goal:['Raseed par doctor ke ghar ka number tha. Us par gayi har call chhuo.','The doctor’s home number was on the receipt. Tap every call made to it.'],
    hints:[['Raseed par “Doctor ka ghar, phone” ke aage dekho.','Look at “Doctor’s home phone” on the receipt.'],['Number 4471 tha. 4711 alag number hai. Kul chhe call hain.','It was 4471. Don’t mix it up with 4711. There are six calls.']],
    play:{type:'line',desk:{art:'morning',x:66,y:88,zoom:1.7},paper:billPaper,ok:[1,2,4,5,6,7],need:6,
      why:{3:['Lata|Woh 4711 hai, dawa ki dukaan. Unhone raat ko bhi phone uthaya tha.','Lata|That’s 4711, the chemist. They picked up, even at that hour.']},
      miss:['Yeh doctor ke ghar ka number nahi hai. Raseed yaad karo.','That isn’t the doctor’s home number. Think back to the receipt.']},
    win:A(['Bill rakh lo','Keep the bill'],'ring',{note:'bill',head:['Chhe baar','Six times'],learn:['Doctor ke ghar chhe call gayi. Har ek ke aage Rs 0. Yaani ek bhi nahi uthi.','Six calls to the doctor’s home. Every one cost Rs 0. That means nobody picked up.']})}),

  S('ring',{time:'08:20',place:['Dadar / Lata ke saath','Dadar / With Lata'],mood:'still',
    title:['“Aap lagao. Waqt main bolungi.”','“You dial. I’ll tell you the times.”'],
    text:[
      ['Lata bill ulta rakhti hai aur aankhein band kar leti hai.','Lata turns the bill face down and shuts her eyes.'],
      ['Lata|Court ko bola gaya tha mujhe waqt yaad nahi. Chalo, dekhte hain.','Lata|They told the court I don’t remember the times. Let’s see.']],
    goal:['Call dabaye rakho. Jab tak ghanti baje, ungli mat uthao.','Hold to call. Don’t lift your finger while it’s ringing.'],
    hints:[['Button dabao aur ghanti poori hone tak dabaye rakho.','Press the button and keep it down until the ringing stops.'],['Paanch call khud kat jaati hain. Chhathi solah second ki hai, use tumhe chhodna hoga.','Five calls end by themselves. The sixth lasts sixteen seconds, and you have to let it go.']],
    play:{type:'c05_ring',tall:true,
      calls:[
        {at:'01:42',sec:38,say:['Lata|01:42. Socha, neend gehri hogi.','Lata|01:42. I thought, he must be a heavy sleeper.']},
        {at:'01:48',sec:52,say:['Lata|01:48. Is baar maine saans rok kar suna.','Lata|01:48. This time I held my breath and listened.']},
        {at:'01:53',sec:57,say:['Lata|01:53. Phone kheench kar bistar tak le gayi. Taar wahin khatam ho gaya.','Lata|01:53. I dragged the phone to the cot. That’s as far as the cord went.']},
        {at:'01:57',sec:36,say:['Lata|01:57. Doctor ki kursi par unka bhaanja. Bola, sone do.','Lata|01:57. His nephew, in the doctor’s chair. “Let him sleep.”']},
        {at:'02:00',sec:55,say:['Lata|02:00. Doctor kehte hain is waqt woh ward mein the.','Lata|02:00. The doctor says he was on the ward right then.']},
        {at:'02:06',sec:16,say:['Lata|02:06. Chhathi baar.','Lata|02:06. The sixth time.']}],
      hope:['Lata|…Hello?','Lata|…Hello?'],
      early:['Lata|Abhi nahi, madam. Maine itni jaldi nahi rakha tha.','Lata|Not yet, madam. I didn’t give up that soon.'],
      sixteen:['Lata|Solah second. Yahaan maine phone rakh diya. Guard ko daudaya.','Lata|Sixteen seconds. This is where I put it down. I sent the guard running.'],
      let:['Ab ungli uthao','Now let go'],
      stay:['Lata|Main bhi aise hi pakde khadi thi, madam. Rakh do.','Lata|I stood there holding on too, madam. Put it down.'],
      dead:['Koi nahi uthata.','Nobody picks up.'],
      slip:['Ungli uth gayi. Lata ruk gayi hai. Wahi call phir se.','Your finger slipped. Lata has stopped. Same call again.'],
      button:['Call dabaye rakho','Hold to call'],over:['02:16. Doctor pehli baar andar aaya.','02:16. The doctor walked in for the first time.']},
    win:A(['Aankhein kholo, Lata','Open your eyes, Lata'],'bet',{quiet:true,head:['Use sab yaad hai','She remembers all of it'],learn:['Bina dekhe Lata ne chhe ke chhe waqt sahi bataye. Court ko tumne ulta bataya tha.','Without looking, Lata got all six times right. You told the court the opposite.']})}),

  S('bet',{time:'08:31',place:['Dadar / Lata ke saath','Dadar / With Lata'],mood:'still',art:{art:'morning',x:40,y:60,zoom:1.6},
    title:['Phone baj raha tha. Kiske liye?','The phone was ringing. For whom?'],
    text:[['Lata|Doctor ne likh ke diya, “Do baje main ward mein tha.” Toh ghar par kaun sun raha tha?','Lata|The doctor put it in writing: “At two I was on the ward.” So who was at home, listening?']],
    play:{type:'bet',key:'c05_doctor',ask:['Doctor ne phone kyun nahi uthaya? Lifaafa shaam ko khulega.','Why didn’t the doctor pick up? You’ll open this tonight.'],
      options:[['Woh sach mein ward mein tha','He really was on the ward'],['So raha tha, ghanti suni hi nahi','He was asleep and never heard it'],['Ghanti suni, par uthaya nahi','He heard it and let it ring']]},
    win:A(['Lifaafa band','Sealed'],'jaana')}),

  S('jaana',{time:'08:52',place:['Dadar / Seedhiyan','Dadar / The stairs'],mood:'quiet',art:{art:'view05_1',x:98,y:35,zoom:1.9},
    title:['“Shaam ko phone karna. Khud.”','“Call me tonight. You, yourself.”'],
    text:[
      ['Lata|Meri begunaahi ka ek hi saboot hai, madam. Aapka jhooth.','Lata|There’s only one proof I’m innocent, madam. Your lie.'],
      ['Mysa|Woh maine likh diya, toh agla case mujh par hoga.','Mysa|If I put that in writing, the next case is mine.'],
      ['Lata|Haan. Is baar canteen mein aap baithna. 19:10 par phone karna.','Lata|Yes. This time you wait in the canteen. Call me at 19:10.'],
      ['Maa|Mysu! Meri safed saari sookhi? Mandir jaana hai!','Maa|Mysu! Is my white sari dry? I’m off to the temple!']],
    goal:['09:30 se Lata ki duty hai. Usi doctor ke ward mein. Woh ab bhi ruki hai.','She’s on duty at 09:30, on that same doctor’s ward. She still hasn’t moved.'],
    actions:[
      A(['“Alarm laga rahi hoon. Dekh lo.”','“I’m setting an alarm. Look.”'],'p2',{set:'c5_alarm',bond:{lata:1},toast:['Lata ne alarm khud dekha.','Lata checked the alarm herself.']}),
      A(['“Mujhe yaad rahega.”','“I’ll remember.”'],'p2',{set:'c5_yaadrahega',toast:['Lata kuch bolte bolte ruk gayi.','Lata nearly said something.']})]}),

  // ───────────── 2 · Juhu
  S('p2',{part:2,at:1,jump:['Subah 10:31, Juhu','10:31, Juhu'],title:['Ek jhooth intezaar kar raha hai','A lie is waiting for you'],ask:['Aaj kiski sunogi, aur kiski nahi?','Who will you listen to today, and who won’t you?'],
    art:{draw:'c05_top',id:'c05_haar',x:46,y:34,zoom:1.05},
    text:[
      ['Lata ki aadhi file office mein band hai. Philo chaabi lekar 18:45 par aayegi.','Half of Lata’s file is locked in your office. Philo’s back with the key at 18:45.'],
      ['Tab tak Daksh ka chautha. Uski mummy ne poochha tha, usne khaana khaya? Tumne kaha, haan, maine dekha.','Until then, Daksh’s chautha, the fourth-day memorial. His mother had asked if he ate. You said you saw him.'],
      ['Tumne dekha nahi tha. Daksh ne kaha tha, aisa bol dena.','You hadn’t. He’d asked you to say it.']],
    variants:[{if:'awake',text:[
      ['Lata ki aadhi file office mein band hai. Philo chaabi lekar 18:45 par aayegi.','Half of Lata’s file is locked in your office. Philo’s back with the key at 18:45.'],
      ['Tab tak Daksh ka chautha. Uski mummy ne poochha tha, usne khaya? Pehle tumne jhooth bola, phir sach.','Until then, Daksh’s chautha, the fourth-day memorial. His mother had asked if he ate. You lied, then told her.'],
      ['Tab woh phone par akeli thi. Aaj ghar bhara hua hai.','That was on the phone. Today the house is full.']]}],
    actions:[A(['Gate tak jao','Go to the gate'],'flash')]}),

  S('flash',{time:'10:31',place:['Juhu / Daksh ka ghar','Juhu / Daksh’s house'],mood:'crowd',art:{draw:'c05_flash'},
    title:['“Ab us nurse ki baari hai?”','“Is it the nurse next?”'],
    text:[
      ['Reporter|Madam! Kunal toh bach gaya. Ab us nurse ka kya hoga?','Reporter|Madam! Kunal made it. What about the nurse?'],
      ['Revaa|2016 ki witness aur vakeel ek photo mein? Nahi, Mysa. Yeh mummy ke liye hai. Andhera hote hi le lo.','Revaa|Witness and lawyer from 2016 in one photo? No, Mysa. This is for his mother. Take it when it goes dark.']],
    variants:[
      {if:'KUNAL_WROTE',text:[
        ['Reporter|Madam! Kunal ne likha aur bach gaya. Nurse kab likhegi?','Reporter|Madam! Kunal wrote his and lived. When does the nurse write hers?'],
        ['Revaa|2016 ki witness aur vakeel ek photo mein? Nahi, Mysa. Yeh mummy ke liye hai. Andhera hote hi le lo.','Revaa|Witness and lawyer from 2016 in one photo? No, Mysa. This is for his mother. Take it when it goes dark.']]},
      {if:'KUNAL_HURT',text:[
        ['Reporter|Madam! Kunal hospital mein hai. Ab us nurse ko kaun bachayega?','Reporter|Madam! Kunal’s in hospital. Who’s going to save the nurse?'],
        ['Revaa|2016 ki witness aur vakeel ek photo mein? Nahi, Mysa. Yeh mummy ke liye hai. Andhera hote hi le lo.','Revaa|Witness and lawyer from 2016 in one photo? No, Mysa. This is for his mother. Take it when it goes dark.']]}],
    goal:['Andhere mein bag lo, flash mein nahi.','Take the bag in the dark, not in the flash.'],
    play:{type:'beat',zone:[.4,.6],speed:1.3,label:['flash · andhera · flash','flash · dark · flash'],button:['Bag lo','Take the bag'],miss:['Flash! Is baar dono ka chehra aa jaata. Phir se.','Flash! That would’ve caught you both. Try again.']},
    win:A(['Gulaab lekar andar jao','Take the rose inside'],'puri',{head:['Bag mein ek gulaab','A rose in the bag'],learn:['Revaa ne saare kaante nikaal diye hain. Daksh har opening par apni mummy ko ek deta tha. Woh khud andar nahi aa paayi.','Revaa has taken off every thorn. Daksh gave his mother one at every opening. Revaa couldn’t make it through the door.']})}),

  S('puri',{time:'10:48',place:['Juhu / Mrs Raizada ke paas','Juhu / With Mrs Raizada'],mood:'crowd',
    art:{draw:'c05_puri'},
    title:['“Raizada! Muh mein kya hai?”','“Raizada! What’s in your mouth?”'],
    text:[
      ['Tum gulaab unki god mein rakhti ho. Woh Daksh ki school copy khol deti hain.','You lay the rose in her lap. She opens Daksh’s old school notebook.'],
      ['Mrs Raizada|Class mein puri kha raha tha. Pakda gaya! Bola, “Sir, ek circle tha.”','Mrs Raizada|He ate a puri in class. Got caught! He says, “Sir, it was one circle.”'],
      ['Mrs Raizada|“Ab do semicircle hain!” Chal, tu gaal phula. Master main.','Mrs Raizada|“Now it’s two semicircles!” Puff out your cheek. I’m the teacher.']],
    goal:['Master ke jaane tak gaal phulaye rakho.','Hold it until the teacher’s gone.'],
    play:{type:'hold',sec:6,label:['Gaal phulao','Puff your cheek'],slip:['Mrs Raizada|Hawa nikal gayi! Chal, class se bahar!','Mrs Raizada|You let the air out! Out of my class!']},
    win:A(['Saans lo','Breathe'],'dabba',{head:['10/10','10/10'],learn:['Woh tumhe aadhi puri deti hain. Poora kamra hans raha hai, chaar din mein pehli baar. Bag mein tumhara phone kaanp kar ruk jaata hai.','She hands you half a puri. The whole room is laughing, for the first time in four days. In your bag, your phone buzzes and stops.']})}),

  S('dabba',{time:'10:54',place:['Juhu / Mrs Raizada ke paas','Juhu / With Mrs Raizada'],mood:'still',art:'objP0204',
    title:['“Khaya tha na usne?”','“He did eat, didn’t he?”'],
    text:[
      ['Mrs Raizada|Sab poochhte hain, bhookha toh nahi gaya? Main bolti hoon, Mysa ne dekha tha.','Mrs Raizada|They all ask me, did he go hungry? I tell them, Mysa saw him eat.'],
      ['Hansi ruk gayi hai. Woh tumhara haath pakad leti hain.','The laughing has stopped. She takes hold of your hand.'],
      ['Mrs Raizada|Bata inhe, beta. Khaya tha na?','Mrs Raizada|Tell them, beta. He ate, didn’t he?']],
    variants:[{if:'awake',text:[
      ['Mrs Raizada|Us raat tune mujhe sach bataya tha. Par yeh sab poochhte hain, bhookha toh nahi gaya?','Mrs Raizada|You told me the truth that night. But they all keep asking, did he go hungry?'],
      ['Hansi ruk gayi hai. Woh tumhara haath pakad leti hain.','The laughing has stopped. She takes hold of your hand.'],
      ['Mrs Raizada|Mera dil rakh le, beta. Bol de, khaya tha.','Mrs Raizada|Do it for me, beta. Tell them he ate.']]}],
    goal:['Poora kamra tumhe dekh raha hai.','The whole room is looking at you.'],
    actions:[
      A(['“Haan. Maine dekha tha.”','“Yes. I saw him.”'],'almaari',{set:'c5_jhooth'}),
      A(['“Nahi, Aunty. Usne mujhse jhooth bulwaya tha.”','“No, Aunty. He asked me to lie for him.”'],'nimbu',{set:'c5_sach',bond:{raizada:1}})]}),

  S('nimbu',{time:'10:57',place:['Juhu / Mrs Raizada ke paas','Juhu / With Mrs Raizada'],mood:'still',art:{art:'c05_chadar',x:74,y:95,zoom:2.1},
    title:['“Pata hai, beta.”','“I know, beta.”'],
    text:[
      ['Mrs Raizada|Pata hai. Dabba bilkul khaali aaya tha. Nimbu bhi nahi.','Mrs Raizada|I know. The box came back empty. Not even the lemon.'],
      ['Mrs Raizada|Woh nimbu khaata hi nahi tha. Nimbu waapas aaye toh usne khaya. Sab saaf, toh kisi aur ko khila diya.','Mrs Raizada|He never touched lemon. If it came back, he’d eaten. If it was all gone, he’d fed someone else.'],
      ['Mrs Raizada|Tu sach bolti hai. Baith. Yeh tere saath dekhungi.','Mrs Raizada|You tell the truth. Sit. I’ll watch this with you.']],
    actions:[A(['Unke paas baitho','Sit down beside her'],'film1')]}),

  S('almaari',{time:'10:57',place:['Juhu / Rasoi','Juhu / The kitchen'],mood:'still',sfx:'door',
    title:['Almaari ke andar ek hisaab','A tally inside the cupboard'],
    text:[
      ['Mrs Raizada|Dekha? Maine kaha tha na. Beta, yeh khaali dabba rasoi mein rakh de.','Mrs Raizada|See? I told you all. Beta, put this empty box in the kitchen for me.'],
      ['Almaari ke darwaaze par unki likhaai hai. Roz ka hisaab.','Inside the cupboard door, in her handwriting, a daily tally.']],
    goal:['Kaun si line batati hai ki unhe sach pehle se pata tha?','Which line shows that she already knew the truth?'],
    hints:[['Daksh 22 February ko gaya.','Daksh died on 22 February.'],['Nimbu waapas aaya toh usne khaya. 22 ko kya waapas aaya?','If the lemon came back, he ate. What came back on the 22nd?']],
    play:{type:'line',desk:{art:'view03_2',x:47,y:42,zoom:2.4},paper:{style:'note',hand:true,head:['Dabba. D. nimbu nahi khaata.','Lunch box. D. doesn’t eat lemon.'],lines:[
        ['18 · nimbu waapas aaya. Usne khaya','18 · lemon came back. He ate'],
        ['19 · nimbu waapas aaya. Usne khaya','19 · lemon came back. He ate'],
        ['20 · sab saaf. Kisi aur ko khilaya','20 · all gone. Fed someone else'],
        ['21 · sab saaf. Phir se!','21 · all gone. Again!'],
        ['22 · sab saaf','22 · all gone']]},ok:[4],
      miss:['Yeh pehle ke din hain. Sawaal uske aakhri din ka hai.','Those are earlier days. The question was about his last one.']},
    win:A(['Film ke paas jao','Go to the film'],'film1',{head:['Unhe pata tha','She knew'],learn:['22 ko dabba bilkul saaf aaya, nimbu bhi nahi. Daksh ne nahi khaya tha. Unhe pata tha, phir bhi tumse poochha.','On the 22nd the box came back empty, lemon and all. Daksh hadn’t eaten. She knew, and asked you anyway.']})}),

  S('film1',{time:'11:03',place:['Juhu / Mummy ke liye film','Juhu / The film for his mother'],mood:'still',
    title:['21 February, 18:11. Bina awaaz.','21 February, 18:11. No sound.'],
    text:[
      ['Yeh film Daksh ne marne se ek din pehle banayi thi.','Daksh made this film the day before he died.'],
      ['Mrs Raizada|Chhota tha toh har cheez ko phone bana leta tha. “Hello, Mummy?” Wahaan rok.','Mrs Raizada|When he was little, anything could be a phone. “Hello, Mummy?” Stop it there.']],
    variants:[{if:'c5_jhooth',text:[
      ['Mrs Raizada|Padh liya? Main dekh rahi thi, tu kya bolegi. Film tu dekh. Main darwaaze par hoon.','Mrs Raizada|Read it? I was watching to see what you’d say. You watch the film. I’ll stay by the door.'],
      ['Mrs Raizada|Chhota tha toh har cheez ko phone bana leta tha. “Hello, Mummy?” Wahaan rok.','Mrs Raizada|When he was little, anything could be a phone. “Hello, Mummy?” Stop it there.']]},
      {if:['awake','c5_jhooth'],text:[
      ['Mrs Raizada|Tune mera dil rakh liya. Ab film tu dekh. Mujhe bahar sabke saamne khush rehna hai.','Mrs Raizada|You did that for me. Now you watch the film. I have to go and be cheerful for them.'],
      ['Mrs Raizada|Chhota tha toh har cheez ko phone bana leta tha. “Hello, Mummy?” Wahaan rok.','Mrs Raizada|When he was little, anything could be a phone. “Hello, Mummy?” Stop it there.']]}],
    goal:['Film wahaan roko jahaan Daksh mummy ko “phone” kar raha hai.','Stop the film where Daksh is “phoning” his mother.'],
    hints:[['Asli phone mat dhoondho. Uske haath mein jo hai, use dekho.','Don’t look for a real phone. Look at what’s in his hand.'],['Dabbe ka dhakkan uske kaan par kab aata hai?','When does the lid of the lunch box reach his ear?']],
    play:{type:'scrub',button:['Yahaan roko','Stop here'],ok:[4],frames:[
        {at:'18:11:06',art:film(8,100,2.6),t:['Shaam ke chhe baje. Dabba abhi bhi bhara hua.','Six in the evening. The box is still full.']},
        {at:'18:11:09',art:film(100,95,2.4),t:['Make-up ke brush.','Make-up brushes.']},
        {at:'18:11:12',art:film(100,8,2.4),t:['Kapde. Camera kisi ke haath mein hai.','Costumes. Somebody is holding the camera.']},
        {at:'18:11:15',art:film(0,62,2.3),t:['Daksh ne kuch uthaya.','Daksh has picked something up.']},
        {at:'18:11:18',art:film(24,32,2.6),t:['Woh hans raha hai.','He’s laughing.']},
        {at:'18:11:22',art:film(66,18,3.1),t:['Woh camera ke peeche kisi ko dekh raha hai.','He’s looking at someone behind the camera.']}],
      why:{0:['Mrs Raizada|Jhootha! Chhe baj gaye aur khaana waise ka waisa hai.','Mrs Raizada|Liar! Six o’clock and he hasn’t touched it.'],3:['Haath uth raha hai. Bas zara aage.','His hand’s going up. Just a bit further.']},
      miss:['Mrs Raizada|Yahaan nahi. Kaan ke paas kuch hona chahiye.','Mrs Raizada|Not here. There should be something at his ear.']},
    win:A(['Awaaz kholo','Turn the sound on'],'ghanti',{head:['“Hello, Mummy?”','“Hello, Mummy?”'],learn:['Dabbe ka dhakkan, kaan par. Dono ka purana khel. Pehle usne mummy ko hansaya. Ab woh kuch bolne wala hai.','The lid of the lunch box, held to his ear. Their old game. He’s made her laugh. Now he’s about to say something.']})}),

  S('ghanti',{time:'11:07',place:['Juhu / Mummy ke liye film','Juhu / The film for his mother'],mood:'still',
    title:['“Haan, beta. Bol.”','“Yes, beta. Tell me.”'],
    text:[
      ['Mrs Raizada khaali dabbe ka dhakkan apne kaan par lagati hain.','Mrs Raizada holds the lid of the empty box to her own ear.'],
      ['Tabhi tumhara phone chamakta hai.','And then your phone lights up.']],
    variants:[{if:'c5_jhooth',text:[
      ['Darwaaze par Mrs Raizada khaali dabbe ka dhakkan apne kaan par lagati hain.','At the door, Mrs Raizada holds the lid of the empty box to her own ear.'],
      ['Tabhi tumhara phone chamakta hai.','And then your phone lights up.']]}],
    goal:['Ek maa sun rahi hai. Ek nurse bula rahi hai. Phone uthaogi?','A mother is listening. A nurse is calling. Will you pick up?'],
    play:{type:'c05_ghanti',sec:16,later:['Phone ulta rakh do','Turn it face down'],dead:['Koi nahi uthata.','Nobody picks up.']},
    actions:[A(['Phone uthao','Pick up'],'phusphus',{set:'c5_uthaya',bond:{lata:1}})],
    win:A(['Film sunte raho','Listen to the film'],'film2',{quiet:true,head:['Solah second','Sixteen seconds'],learn:['Ghanti ruk gayi. Chhathi baar.','It stopped ringing. The sixth time.']})}),

  S('phusphus',{time:'11:07',place:['Phone / Lata','Phone / Lata'],mood:'tense',art:{art:'cooper',x:23,y:36,zoom:2.5,tint:'cold'},
    title:['“Dheere bol rahi hoon, madam.”','“I’m whispering, madam.”'],
    play:{type:'call',with:'lata',ring:false,lines:[
      ['Lata|Chhathi baar mein uthaya. Doctor se toh aap achhi hain.','Lata|You picked up on the sixth. That’s better than the doctor did.'],
      ['Lata|Usne ek kaagaz banaya hai. Likha hai, us raat main so gayi thi.','Lata|He’s drawn up a paper. It says I fell asleep that night.'],
      ['Lata|Bola, sahi kar do. List se naam kat jaayega, naukri bhi bachegi.','Lata|He says sign it. My name comes off the list and I keep my job.'],
      ['Lata|Madam, bahut darr lag raha hai. Kar doon?','Lata|Madam, I’m so scared. Should I just sign?']]},
    goal:['Pen Lata ke haath mein hai. Kya bologi?','The pen is in her hand. What do you tell her?'],
    actions:[
      A(['“Mat karna. Jhooth likhogi toh naam pakka ho jaayega.”','“Don’t. Write a lie and your name stays on for good.”'],'film2',{set:'c5_matkaro'}),
      A(['“Ruko. Shaam ko sach main likhungi.”','“Wait. Tonight I’ll write the truth myself.”'],'film2',{set:'c5_ruko',bond:{lata:1},toast:['Lata yeh baat yaad rakhegi.','Lata will remember you said that.']})]}),

  S('film2',{time:'11:08',place:['Juhu / Mummy ke liye film','Juhu / The film for his mother'],mood:'still',art:film(45,30,1.5),
    title:['“Mummy, maine jhooth bola tha.”','“Mummy, I lied.”'],
    text:[
      ['Kamra phir chup hai. Dhakkan ab bhi unke kaan par hai.','The room is quiet again. The lid is still at her ear.'],
      ['Daksh|Mummy, 2016 mein maine court mein jhooth bola tha. Kisi ne mujhe roka tha. Main nahi ruka.','Daksh|Mummy, in 2016 I lied in court. Someone tried to stop me. I didn’t stop.']],
    variants:[{if:'c5_uthaya',text:[
      ['Mrs Raizada|Phone uthaya? Achha kiya. Meri call toh woh kaat deta tha.','Mrs Raizada|You picked up? Good. He always cut my calls.'],
      ['Daksh|Mummy, 2016 mein maine court mein jhooth bola tha. Kisi ne mujhe roka tha. Main nahi ruka.','Daksh|Mummy, in 2016 I lied in court. Someone tried to stop me. I didn’t stop.']]},
      {if:'c5_jhooth',text:[
      ['Darwaaze ke neeche Mrs Raizada ki parchhaai hai. Woh andar nahi aatin.','You can see Mrs Raizada’s shadow under the door. She doesn’t come in.'],
      ['Daksh|Mummy, 2016 mein maine court mein jhooth bola tha. Kisi ne mujhe roka tha. Main nahi ruka.','Daksh|Mummy, in 2016 I lied in court. Someone tried to stop me. I didn’t stop.']]}],
    goal:['Film mein koi doosra insaan bhi bolta hai. Uski awaaz chuno.','Somebody else speaks in this film. Pick their voice.'],
    hints:[['Aakhir mein Daksh kisi ko “sir” bolta hai. Usse theek pehle kya hua?','Near the end Daksh calls someone “sir”. What came just before that?'],['“Ek aur.” Camera ke saamne waala yeh nahi bolta. Camera ke peeche waala bolta hai.','“One more.” The man in front of the camera doesn’t say that. The one behind it does.']],
    play:{type:'listen',len:20,ok:[4],marks:[
        {at:1.3,kind:'click',t:['Camera chalu','Camera on']},
        {at:4.2,kind:'voice',t:['“Hello, Mummy? Khaana kha liya maine.”','“Hello, Mummy? I’ve had my lunch.”']},
        {at:8,kind:'voice',t:['“Court mein maine jhooth bola tha.”','“I lied in court.”']},
        {at:11.8,kind:'door',t:['Van ka darwaaza','The van door']},
        {at:15,kind:'voice',t:['“Ek aur.”','“One more.”'],loud:.9},
        {at:18,kind:'voice',t:['“Sorry, sir. Is baar seedha camera mein.”','“Sorry, sir. Straight into the camera this time.”']}],
      why:{5:['Yeh Daksh hi hai. Par woh “sir” kise bol raha hai?','That’s Daksh. But who is he calling “sir”?'],3:['Darwaaza hai. Kisi ne kuch bola nahi.','That’s a door. Nobody spoke.']},
      miss:['Yeh Daksh ki apni awaaz hai.','That’s Daksh himself.']},
    win:A(['Film rok do','Stop the film'],'tabbhi',{note:'film',head:['Camera ke peeche koi tha','Someone was behind the camera'],learn:['Kisi ne kaha, “Ek aur.” Daksh ne use “sir” bulaya. Yaani Daksh ka sach kisi aur ne pehle suna.','A voice said, “One more.” Daksh called him “sir”. So somebody else heard Daksh’s confession first.']})}),

  S('tabbhi',{time:'11:14',place:['Juhu / Mrs Raizada ke paas','Juhu / With Mrs Raizada'],mood:'quiet',
    art:{draw:'c05_kitaab',head:['Milne aane waale · 26 February','Visitors · 26 February'],lines:[['Set par sabse pehle woh hansta tha.|Anaya','He was always the first to laugh on set.|Anaya'],['Daksh Raizada ko maaf karne waale bahut the.|Ira','Plenty of people forgave Daksh Raizada.|Ira'],['Bhai, tere bina khaali lagta hai.|Bunty','It’s empty without you, brother.|Bunty']]},
    title:['“Tab bhi.”','“Then too.”'],
    spots:[H(68,54,['Kitaab ki doosri line','The second line in the book'],null,{secret:true,once:true,say:['Kal raat Ira ne yeh line tumhe bheji thi. Tab uspe naam nahi tha.','Ira sent you this line last night. It had no name on it then.']})],
    text:[
      ['Mrs Raizada|Uske papa kehte the, jhooth bolega toh seedha tera muh dekhega.','Mrs Raizada|His father used to say, when he lies he’ll look you right in the face.'],
      ['Mysa|Aur jab sach bolta tha?','Mysa|And when he told the truth?'],
      ['Mrs Raizada|Tab bhi.','Mrs Raizada|Then too.'],
      ['Mrs Raizada|Usne toh bol diya, beta. Ab tu kya karegi?','Mrs Raizada|Well, he’s said his, beta. What about you?']],
    goal:['Unhe kya jawaab dogi?','What do you tell her?'],
    actions:[
      A(['“Main bhi bolungi. Aaj hi.”','“I’ll say mine. Today.”'],'chhe',{set:'c5_vaada',bond:{raizada:1},toast:['Mrs Raizada yeh yaad rakhengi.','Mrs Raizada will hold you to that.']}),
      A(['“Main abhi tayyar nahi hoon.”','“I’m not ready.”'],'chhe',{set:'c5_tayyarnahi'})]}),

  // ───────────── Six missed calls, then a photo
  S('chhe',{time:'11:34',place:['Juhu / Gate ke bahar','Juhu / Outside the gate'],mood:'tense',art:{art:'objP0504',x:62,y:40,zoom:1.7,tint:'cold'},
    title:['Lata ki chhe call','Six calls from Lata'],
    play:{type:'chat',with:'lata',lines:[
      ['Missed call · 10:43','Missed call · 10:43'],['Missed call · 10:49','Missed call · 10:49'],['Missed call · 10:54','Missed call · 10:54'],['Missed call · 10:58','Missed call · 10:58'],['Missed call · 11:01','Missed call · 11:01'],['Missed call · 11:07','Missed call · 11:07'],
      ['Lata|koi baat nahi madam. chhe baar ki aadat hai','Lata|it’s ok madam. six times. i’m used to it'],
      ['Lata|doctor ne kaagaz banaya hai. likha hai us raat main so gayi thi','Lata|the doctor’s written me a paper. it says i fell asleep that night'],
      ['Lata|bola 19:00 se pehle sahi karo','Lata|he wants it signed before 19:00']]},
    variants:[{if:'c5_uthaya',title:['“Sahi nahi ki, madam.”','“I didn’t sign, madam.”'],play:{type:'chat',with:'lata',lines:[
      ['Lata|kaagaz apron mein chhupa liya. yeh dekho','Lata|hid the paper in my apron. look'],
      ['“Us raat main so gayi thi. Maine doctor ko phone nahi kiya. Sahi: ________”','“I fell asleep that night. I did not phone the doctor. Signed: ________”'],
      ['Lata|2014 mein bhi meri taraf se kisi aur ne likha tha','Lata|somebody else did my writing for me in 2014 too'],
      ['Lata|bola 19:00 se pehle sahi karo. baar baar aa raha hai','Lata|he wants it signed before 19:00. he keeps coming back']]}}],
    goal:['Lata ko kya likhogi?','What do you write to Lata?'],
    actions:[
      A(['“Sahi mat karna. 15:00 tak Matunga aati hoon.”','“Don’t sign. I’ll be in Matunga by 15:00.”'],'photo',{set:'c5_teenbaje',note:'kaagaz'}),
      A(['“Sahi mat karna. Aur woh kaagaz phaadna mat.”','“Don’t sign. And don’t tear that paper up.”'],'photo',{set:'c5_rakhna',note:'kaagaz'})]}),

  S('photo',{time:'14:04',place:['Juhu / Anjaan number','Juhu / Unknown number'],mood:'tense',sfx:'buzz',art:temple,
    title:['Kisi ne peeche se photo li hai.','Someone took this from behind.'],
    text:[
      ['Kadam ko film dekar tum nikal rahi ho. Phone phir bajta hai. Is baar Lata nahi hai.','Kadam has the film and you’re leaving. Your phone buzzes again. This time it isn’t Lata.'],
      ['Koi message nahi. Sirf ek aurat ki peeth.','No message. Just a woman’s back.']],
    variants:[{if:'c5_teenbaje',text:[
      ['Tum Matunga ke liye nikal rahi ho, Lata ke paas. Phone phir bajta hai. Is baar Lata nahi hai.','You’re setting off for Matunga, to Lata. Your phone buzzes again. This time it isn’t Lata.'],
      ['Koi message nahi. Sirf ek aurat ki peeth.','No message. Just a woman’s back.']]}],
    goal:['Photo ko chhuo. Yeh kaun hai, aur kahaan khadi hai?','Search the photo. Who is she, and where is she?'],
    hints:[['Saari ki kinaari dekho. Subah kahin dekhi thi?','Look at the border of the sari. Where did you see it this morning?'],['Neeche daayin taraf number hain. Aur peeth ke beech mein kuch khula hai.','There are numbers at the bottom right. And something’s undone in the middle of her back.']],
    play:{type:'search',dark:false,art:temple,miss:['Yahaan kuch khaas nahi.','Nothing special here.'],finds:[
      {x:34,y:68,r:9,must:true,name:['Khula hook','An open hook'],say:['Beech ka hook khula hai. Maa ka haath wahaan tak nahi jaata.','The middle hook is open. Maa can’t reach that one.']},
      {x:82.5,y:72,r:19,must:true,name:['12 · 13 · 14','12 · 13 · 14'],say:['Jooton ka stand. Dadar ke mandir ke bahar yahi number hain.','A shoe rack. These are the numbers outside the temple at Dadar.']},
      {x:49,y:58,r:18,must:true,name:['Sunehri kinaari','Gold border'],say:['Safed saari, sunehri kinaari. Subah yahi tumhare ghar mein sookh rahi thi.','White sari, gold border. This morning it was drying at your place.']}]},
    win:A(['Maa ko phone karo','Call Maa'],'maacall',{note:'photo',head:['Yeh Maa hai.','That’s Maa.'],learn:['Tumhari Maa, abhi, Dadar ke mandir mein. Photo lene waala unse do haath door khada tha.','Your mother, right now, at the Dadar temple. Whoever took this was two arm’s lengths away.']})}),

  S('maacall',{time:'14:05',place:['Phone / Maa','Phone / Maa'],mood:'tense',art:{art:'c05_mandir',x:33,y:74,zoom:2.3,tint:'red'},
    title:['“Kyun, kya hua?”','“Why, what’s wrong?”'],
    play:{type:'call',with:'maa',lines:[
      ['Maa|Arre Mysu! Mandir mein hoon. Phool waala paanch minute bol kar gaya hai.','Maa|Arre, Mysu! I’m at the temple. The flower man said five minutes and vanished.'],
      ['Mysa|Maa, peeche mat dekhna. Aas paas kaun hai?','Mysa|Maa, don’t turn round. Who’s near you?'],
      ['Maa|Bheed hai, beta. More neeche seedhi par hai. Kyun, kya hua?','Maa|It’s a crowd, beta. More’s down on the steps. Why, what’s wrong?']]},
    goal:['Maa ko kya karne ko bologi?','What do you tell her to do?'],
    timer:{sec:20,say:['Woh abhi bhi Maa ke peeche ho sakta hai','They could still be right behind her'],goto:'abhicall',set:'c5_der'},
    actions:[
      A(['“Andar jao. Pandit ji ke paas baitho.”','“Go inside. Sit with the priest.”'],'abhicall',{set:'c5_andar'}),
      A(['“Zor se More ko bulao. Abhi!”','“Shout for More. Now!”'],'abhicall',{set:'c5_shor'})]}),

  S('abhicall',{time:'14:26',place:['Phone / Abhishek','Phone / Abhishek'],mood:'tense',art:'objP0506',
    title:['“Main ek hi hoon. Kahaan jaaun?”','“There’s only one of me. Where do I go?”'],
    text:abhiText('More unke saath hai. Jooton ke stand par ab koi nahi.','More is with her. Nobody at the shoe rack now.'),
    play:abhiCall([['Mysa|Aadhi puri.','Mysa|Half a puri.'],['Abhishek|Aadhi puri, aadha star. Ab batao, awaaz kyun kaanp rahi hai?','Abhishek|Half a puri, half a star. Now tell me why your voice is shaking.']]),
    variants:[
      {if:'c5_shor',text:abhiText('More unke saath hai. Shor hua toh koi bheed mein nikal gaya.','More is with her. She shouted and somebody slipped into the crowd.')},
      {if:'c5_der',text:abhiText('Line kat gayi thi. Unhe dhoondhne mein chaar minute lage.','The line dropped. It took four minutes to find her.')},
      {if:'c5_jhooth',play:abhiCall([['Mysa|…Haan.','Mysa|…Yes.'],['Abhishek|Jhooth bolne se pehle tum ruk jaati ho. Aadha star. Hua kya hai?','Abhishek|You always pause before a lie. Half a star. What’s happened?']])}],
    goal:['Kadam ne tumhe bula liya hai. Abhishek ek hi jagah pahunch sakta hai.','Kadam has called you in. Abhishek can only get to one of them.'],
    actions:[
      A(['“Lata. 2014 mein maine uska sach chhupaya tha.”','“Lata. In 2014 I buried what she told me.”'],'p4',{set:['c5_abhilata','c5_bataya'],bond:{abhishek:1},toast:['Maa ke paas ab sirf More hai.','Maa only has More with her now.']}),
      A(['“Maa. Baaki shaam ko bataungi.”','“Maa. I’ll tell you the rest tonight.”'],'p4',{set:['c5_abhimaa','c5_baadmein'],toast:['Lata ward mein akeli hai.','Lata is alone on that ward.']})]}),

  // ───────────── 4 · Fort
  S('p4',{part:3,at:2,jump:['Shaam 18:52, Fort','18:52, Fort'],title:['Chaudah saal ki fees','Fourteen years of fees'],ask:['Do baje doctor kahaan tha?','Where was the doctor at two?'],
    art:{art:'fort',x:30,y:40,zoom:1.3},
    text:[
      ['Tumne ~Khata se photo ka poochha. Jawaab: “Court sirf accused ko chhoota hai.” Toh photo kisne li?','You asked ~Khata about the photo. The answer: “The court touches only the accused.” Then who took it?'],
      ['Philo Lata ki baaki file ki chaabi le aayi hai. 19:15 par Dr Wadhwa phone karega. Us case ke baad se woh tumhara client hai.','Philo’s back with the key to the rest of Lata’s file. At 19:15 Dr Wadhwa will ring. He’s been your client ever since that case.'],
      ['19:30 tak do jhooth kholne hain. Pehla doctor ka. Doosra tumhara.','Two lies have to come out by 19:30. His first. Then yours.']],
    actions:[A(['Lata ki file kholo','Open Lata’s file'],'tukde')]}),

  S('tukde',{time:'18:55',place:['Fort / Tumhara office','Fort / Your office'],mood:'still',sfx:'paper',
    title:['File ki jeb mein chhe tukde','Six pieces in the file pocket'],
    text:[['Philo|Madam, 2014 mein aap ise phaad kar dustbin tak gayi thin. Phir laut aayin. Maine poochha nahi tha.','Philo|Madam, in 2014 you tore this up and walked to the bin. Then you walked back. I didn’t ask.']],
    goal:['Tukde jodo. Dekho tum kya phenkne chali thi.','Put it back together. See what you nearly threw away.'],
    hints:[['Sabse upar waale do tukdon par “Gate ka register” likha hai.','The two top pieces say “Gate register”.'],['Waqt upar se neeche badhta hai: 20:45, phir 02:07, phir 02:16.','The times run downwards: 20:45, then 02:07, then 02:16.']],
    play:{type:'tear',cols:2,rows:3,paper:gatePaper},
    win:A(['Panna rakh lo','Keep the page'],'abhi',{note:'gate',head:['Phaada tha. Phenka nahi.','Torn up. Never thrown out.'],learn:['Doctor 20:45 par ghar gaya, 02:16 par lauta. Aur is copy par sahi usi ki hai.','The doctor went home at 20:45 and came back at 02:16. And he signed for this copy himself.']})}),

  S('abhi',{time:'19:01',place:['Fort / Tumhara office','Fort / Your office'],mood:'quiet',art:'chai',
    title:['“Aaj pata chala, ya aaj dekha?”','“Did you find out today, or look today?”'],
    text:[
      ['Abhishek|Maa theek hain. Mujhe teen roti khila di. Neeche Lata ji mili. Sab unhone bataya. Tumne nahi.','Abhishek|Maa’s fine. She made me eat three rotis. I met Lata downstairs. She told me everything. You didn’t.'],
      ['Abhishek|Yeh panna chaudah saal se isi kamre mein tha. Aaj pata chala, ya aaj dekha?','Abhishek|This page has been in this room for fourteen years. Did you find out today, or did you look today?']],
    variants:[{if:'c5_abhilata',text:[
      ['Abhishek|Lata ji ke saath canteen mein baitha raha. Poore do ghante. Chai ko ek star.','Abhishek|I sat in the canteen with Lata. Two whole hours. One star for the tea.'],
      ['Abhishek|Yeh panna chaudah saal se isi kamre mein tha. Aaj pata chala, ya aaj dekha?','Abhishek|This page has been in this room for fourteen years. Did you find out today, or did you look today?']]},
      {if:['c5_abhimaa','c5_teenbaje'],text:[
      ['Abhishek|Maa theek hain, teen roti khila di. Neeche Lata ji mili. 15:00 par gate par khadi thi. Tumhare liye.','Abhishek|Maa’s fine. She made me eat three rotis. I met Lata downstairs. At 15:00 she was at the gate. Waiting for you.'],
      ['Abhishek|Yeh panna chaudah saal se isi kamre mein tha. Aaj pata chala, ya aaj dekha?','Abhishek|This page has been in this room for fourteen years. Did you find out today, or did you look today?']]},
      {if:['c5_abhilata','c5_teenbaje'],text:[
      ['Abhishek|15:00 par Lata ji gate par tumhe dhoondh rahi thi. Main mila. Do ghante canteen mein. Chai ko ek star.','Abhishek|At 15:00 Lata was at the gate, looking for you. She got me. Two hours in the canteen. One star for the tea.'],
      ['Abhishek|Yeh panna chaudah saal se isi kamre mein tha. Aaj pata chala, ya aaj dekha?','Abhishek|This page has been in this room for fourteen years. Did you find out today, or did you look today?']]}],
    goal:['Usne chai nahi uthayi. Jawaab ka intezaar hai.','He hasn’t touched his tea. He’s waiting.'],
    spots:[H(68,58,['Doosra cup','The second cup'],null,{secret:true,once:true,say:['Cup ke neeche uska bill hai. “Chai: 10 rupaye. Naraazgi: free.”','His bill is under the cup. “Tea: 10 rupees. Being cross with you: free.”']})],
    actions:[
      A(['“Aaj dekha. Pata hamesha tha.”','“I looked today. I always knew.”'],'ink',{set:'c5_maana',bond:{abhishek:1}}),
      A(['“Mujhe laga main use bacha rahi hoon.”','“I thought I was protecting her.”'],'ink',{set:'c5_bahana'})]}),

  S('ink',{time:'19:06',place:['Fort / Panna nau','Fort / Page nine'],mood:'still',
    title:['Yeh kaali lines tumhari hain.','These black lines are yours.'],
    text:[
      ['Abhishek|Bachaane ke liye uski baat kaat di? Dikhao, kya kaata tha.','Abhishek|You protected her by crossing her out? Show me what you crossed out.'],
      ['Lata ka bayaan. Court jaane se pehle tumne teen line kaali kar di thi.','Lata’s statement. You blacked out three lines before it went to court.']],
    variants:[{if:'c5_maana',text:[
      ['Abhishek|Theek hai. Toh aaj poora padhte hain. Dono.','Abhishek|All right. Then today we read all of it. Both of us.'],
      ['Lata ka bayaan. Court jaane se pehle tumne teen line kaali kar di thi.','Lata’s statement. You blacked out three lines before it went to court.']]}],
    goal:['Ungli se ragad kar kaali syaahi hatao.','Rub the black ink off with your finger.'],
    hints:[['Kaali patti par ungli aage peeche ghumao.','Move your finger back and forth over a black strip.'],['Teeno pattiyan saaf karni hain.','All three strips need to come off.']],
    play:{type:'redact',desk:{art:'view14_2',x:14,y:92,zoom:1.7},paper:pageNine,hide:[1,2,3]},
    win:A(['Ghadi dekho','Look at the clock'],'saamne',{note:'panna9',head:['Tumhari likhaai','Your handwriting'],learn:['Lata sab kuch court mein bolna chahti thi. Uski jagah tumne likha, “Sister ko waqt yaad nahi.”','Lata wanted to say all of it in court. Instead, you wrote, “Sister does not remember the times.”']})}),

  S('saamne',{time:'19:14',place:['Fort / Tumhara office','Fort / Your office'],mood:'quiet',art:{art:'view08_1',x:10,y:62,zoom:1.15},
    title:['19:14. Tum bhool gayi thi.','19:14. You forgot.'],
    text:[
      ['Khidki se Lata dikhti hai. Bench par, phone haath mein, chaar minute se.','You can see Lata from the window. On the bench, phone in hand. Four minutes now.'],
      ['Lata|Aaj bhi yaad nahi raha, madam?','Lata|Forgot again, madam?'],
      ['Lata|Kaagaz laayi hoon. Sahi nahi ki. Doctor ka phone speaker par rakhna. Mat batana ki main sun rahi hoon.','Lata|I’ve brought the paper. I didn’t sign. Put the doctor on speaker. Don’t tell him I’m listening.']],
    variants:[
      {if:signed,title:['“Maine sahi kar di, madam.”','“I signed it, madam.”'],text:[
        ['19:14. Tum bhool gayi thi. Lata khud upar aa gayi hai.','19:14. You forgot. Lata has come up by herself.'],
        ['Lata|Chhe baar phone kiya. Koi nahi aaya. Maine sahi kar di, madam.','Lata|I rang six times. Nobody came. I signed it, madam.'],
        ['Lata|Doctor ka phone speaker par rakhna. Mat batana ki main sun rahi hoon.','Lata|Put the doctor on speaker. Don’t tell him I’m listening.']]},
      {if:'c5_alarm',time:'19:10',sfx:'bell',title:['19:10. Alarm bajta hai.','19:10. The alarm goes off.'],text:[
        ['Tum phone karti ho. Neeche bench par Lata screen apni maa ko dikhati hai.','You call. Down on the bench, Lata holds the screen up for her mother.'],
        ['Lata|Dekha, Aai? Sahay madam. Khud.','Lata|See, Aai? Sahay madam. Herself.'],
        ['Lata|Kaagaz laayi hoon. Sahi nahi ki. Doctor ka phone speaker par rakhna. Mat batana ki main sun rahi hoon.','Lata|I’ve brought the paper. I didn’t sign. Put the doctor on speaker. Don’t tell him I’m listening.']]},
      {if:['c5_alarm',signed],text:[
        ['Tum phone karti ho. Neeche bench par Lata screen apni maa ko dikhati hai.','You call. Down on the bench, Lata holds the screen up for her mother.'],
        ['Lata|Dekha, Aai? Sahay madam. Khud.','Lata|See, Aai? Sahay madam. Herself.'],
        ['Lata|Par maine sahi kar di, madam. Subah chhe baar phone kiya tha. Ab speaker par baat karo. Main chup rahungi.','Lata|But I signed it, madam. I’d rung you six times this morning. Put him on speaker now. I’ll keep quiet.']]}],
    actions:[A(['Dr Wadhwa ka phone uthao','Pick up Dr Wadhwa’s call'],'wadhwa')]}),

  S('wadhwa',{time:'19:15',place:['Speaker par / Dr Wadhwa','On speaker / Dr Wadhwa'],mood:'tense',sfx:'buzz',
    title:['“Sign kar diya, Mysa-ji?”','“Have you signed, Mysa-ji?”'],
    text:[['Lata tumhare saamne baithi hai. Chup.','Lata is sitting across from you. Silent.']],
    goal:['Har line par zor do. Jo jhooth hai, us par saboot rakho.','Press each line. When you find the lie, put the proof on it.'],
    hints:[['Woh kehta hai Lata so gayi thi. So raha insaan kya nahi kar sakta?','He says Lata was asleep. What can’t you do while you’re asleep?'],['Chhe baar kisi ne doctor ke ghar phone kiya tha. Woh kis kaagaz par hai?','Somebody rang the doctor’s house six times. Which paper is that on?']],
    play:wadhwa(['bill','kaagaz'],['Mysa|Sahi kahaan hai, doctor? Aur chhe call neend mein kiye usne?','Mysa|Where’s her signature, doctor? And did she make six calls in her sleep?']),
    variants:[{if:signed,play:wadhwa('bill',['Mysa|Aur chhe call neend mein kiye usne?','Mysa|And she made six calls in her sleep?'])}],
    win:A(['Doctor hans raha hai','The doctor is laughing'],'shukriya',{head:['Woh jaag rahi thi','She was awake'],learn:['Chhe call neend mein nahi hote. Par doctor hans raha hai. Is bill mein usne kuch aur dekh liya.','Nobody makes six calls in their sleep. But the doctor is laughing. He’s seen something else in that bill.']})}),

  S('shukriya',{time:'19:16',place:['Speaker par / Dr Wadhwa','On speaker / Dr Wadhwa'],mood:'tense',
    title:['“Shukriya, Mysa-ji.”','“Thank you, Mysa-ji.”'],
    text:[['Dr Wadhwa|Phone baja aur kisi ne nahi uthaya. Kyunki main ward mein tha! Aapke bill ne mujhe bacha liya.','Dr Wadhwa|It rang and nobody answered. Because I was on the ward! Your bill just saved me.']],
    goal:['Jaise hi jhooth bole, uspe sahi kaagaz patak do.','The moment he lies, slam the right paper on it.'],
    hints:[['Phone ka bill ab uske kaam aa raha hai. Doctor kahaan tha, yeh doosra kaagaz batata hai.','The phone bill is on his side now. A different paper says where he was.'],['Gate ka register: 20:45 gaye, 02:16 aaye. Jab woh kahe ki ward mein tha, tab rakho.','The gate register: out at 20:45, back at 02:16. Use it when he says he was there.']],
    play:{type:'c05_kaato',tall:true,who:'wadhwa',proof:'gate',cards:['bill','gate','fees','panna9'],sec:7.5,
      next:['Usko bolne do','Let him go on'],
      lines:[
        {t:['Aapki fees bhi das percent badha di hai.','I’ve put your fees up too. Ten per cent.'],no:['Dr Wadhwa|Gate? Main toh fees ki baat kar raha hoon, Mysa-ji.','Dr Wadhwa|The gate? I’m talking about your fees, Mysa-ji.']},
        {t:['Do baje main ward mein tha. Likha hua hai.','At two I was on the ward. It’s in writing.'],lie:true},
        {t:['Ghar par phone baja hoga. Khaali ghar mein.','My phone at home may have rung. In an empty house.'],lie:true},
        {t:['Nurse ko yaad nahi tha. Yeh court ko aapne bataya.','The nurse couldn’t remember. It was you who told the court that.'],no:['Dr Wadhwa|Nurse ki yaaddaasht gate par likhi hai kya?','Dr Wadhwa|Is the nurse’s memory written down at the gate?']},
        {t:['Us raat main building se bahar nikla hi nahi.','I never left the building that night.'],lie:true}],
      wrong:{
        bill:['Dr Wadhwa|Phone baja, kisi ne nahi uthaya. Kyunki main ward mein tha! Shukriya, Mysa-ji.','Dr Wadhwa|It rang and nobody answered. Because I was on the ward! Thank you, Mysa-ji.'],
        fees:['Dr Wadhwa|Haan, fees maine di. Aapne li. Isme galat kya hai?','Dr Wadhwa|Yes, I paid. And you took it. What’s wrong with that?'],
        panna9:['Dr Wadhwa|Woh toh aapki likhaai hai. Usse aap phasengi, main nahi.','Dr Wadhwa|That’s your handwriting. It gets you in trouble, not me.']},
      stamp:['JHOOTH!','LIE!'],
      win:[
        ['Mysa|20:45, doctor ghar gaye. 02:16, ghar se waapas. Neeche aapki sahi hai.','Mysa|20:45, doctor left for home. 02:16, back from home. That’s your signature at the bottom.'],
        ['Dr Wadhwa|…Woh panna toh aapne phaad diya tha.','Dr Wadhwa|…You tore that page up.'],
        ['Mysa|Phaada tha. Phenka nahi.','Mysa|I tore it up. I didn’t throw it out.'],
        ['Dr Wadhwa|Haan, phone baj raha tha. Toh? Har raat bajta hai.','Dr Wadhwa|Fine, the phone was ringing. So? It rings every night.'],
        ['Lata|Us raat main baja rahi thi, doctor saheb.','Lata|That night it was me ringing, doctor.']]},
    win:A(['Phone par sannata hai','The line goes quiet'],'leak',{head:['Har raat bajta hai','It rings every night'],learn:['Doctor ghar par tha aur use ghanti sunaai de rahi thi. Lata ne sahi insaan ko bulaya. Chhe baar.','The doctor was at home and he could hear it. Lata called the right man. Six times.']})}),

  S('leak',{time:'19:18',place:['Speaker par / Dr Wadhwa','On speaker / Dr Wadhwa'],mood:'tense',art:{art:'plate',x:38,y:52,zoom:1.5,tint:'sepia'},
    title:['“Yeh line kiski hai, Mysa-ji?”','“Whose line is this, Mysa-ji?”'],
    text:[
      ['Dr Wadhwa|Lata hai wahaan? Suno. “Sister ko waqt yaad nahi.” Panna nau mere paas bhi hai. Kisi ne bheja.','Dr Wadhwa|Lata’s there? Listen to this. “Sister does not remember the times.” I have page nine too. Somebody sent it.'],
      ['Bachcha|Dadu, aao na! Roti thandi ho rahi hai!','Kid|Dadu, come on! The roti’s getting cold!'],
      ['Dr Wadhwa|Aaya, beta. …Boliye. Kisne likha tha?','Dr Wadhwa|Coming, beta. …Well? Who wrote it?']],
    goal:['Lata tumhe dekh rahi hai.','Lata is looking at you.'],
    timer:{sec:20,say:['Lata intezaar kar rahi hai','Lata is waiting'],goto:'p5',set:'c5_kaata'},
    actions:[
      A(['“Maine likha tha.”','“I did.”'],'p5',{set:'c5_meri',bond:{lata:1}}),
      A(['“Contract nahi hoga. Phone rakhiye.”','“There’s no contract. Goodbye.”'],'p5',{set:'c5_kaata'})]}),

  // ───────────── 5 · The empty line
  S('p5',{part:4,at:3,jump:['19:21, nau minute baaki','19:21, nine minutes left'],title:['Khaali jagah','The empty line'],ask:['Lata ki jagah kaun lega?','Who takes Lata’s place?'],
    art:{art:'fort',x:10,y:20,zoom:1.7},
    text:[
      ['Phone kat gaya. Lata boli, “Uska jawaab mujhe bhi chahiye tha, madam.”','The call is over. Lata says, “I wanted to hear that answer too, madam.”'],
      ['Panna nau sirf tumhare office mein tha. Toh doctor tak kaise pahuncha?','Page nine was only ever in your office. So how did he get it?'],
      ['Ab police ko sab dena hai. Bina uske ~Khata kuch nahi maanega.','Now it all has to go to the police. ~Khata won’t accept anything less.']],
    variants:[{if:'c5_meri',text:[
      ['Lata ne pehli baar tumhe yeh bolte suna. Usne sirf sir hilaya.','It’s the first time Lata has heard you say it. She just nods.'],
      ['Panna nau sirf tumhare office mein tha. Toh doctor tak kaise pahuncha?','Page nine was only ever in your office. So how did he get it?'],
      ['Ab police ko sab dena hai. Bina uske ~Khata kuch nahi maanega.','Now it all has to go to the police. ~Khata won’t accept anything less.']]}],
    reveal:{key:'c05_doctor',right:'2',yes:['Tumne sahi socha tha. Usne ghanti suni aur leta raha.','You called it. He heard it ringing and stayed in bed.'],no:['Na woh ward mein tha, na so raha tha. Usne ghanti suni aur leta raha.','He wasn’t on the ward and he wasn’t asleep. He heard it ringing and stayed in bed.']},
    actions:[A(['Kadam ko andar bulao','Ask Kadam in'],'kadam')]}),

  S('kadam',{time:'19:22',place:['Fort / Tumhari mez','Fort / Your desk'],mood:'tense',
    title:['“19:22. Is baar bayaan aapka.”','“19:22. This time it’s your statement.”'],
    text:[
      ['Kadam|Kal Kunal bach gaya. Uska naam nahi kata. Aaj dono chahiye.','Kadam|Yesterday Kunal lived. His name stayed on. Today I want both.'],
      ['Kadam|Court ko yeh aapne bataya tha. Jo jhooth hai, us par thappa. Phir mujhe aapke khilaaf bhi likhna padega.','Kadam|This is what you told the court. Stamp what was a lie. Then I have to write you up as well.']],
    variants:[
      {if:'KUNAL_WROTE',text:[
      ['Kadam|Kal Kunal ne likha. Naam kata. Aaj aapki baari.','Kadam|Yesterday Kunal wrote his. Struck off. Today it’s you.'],
      ['Kadam|Court ko yeh aapne bataya tha. Jo jhooth hai, us par thappa. Phir mujhe aapke khilaaf bhi likhna padega.','Kadam|This is what you told the court. Stamp what was a lie. Then I have to write you up as well.']]},
      {if:'KUNAL_HURT',text:[
      ['Kadam|Kal main 23 minute late tha. Aaj jaldi aaya hoon.','Kadam|Yesterday I was 23 minutes late. Today I’m early.'],
      ['Kadam|Court ko yeh aapne bataya tha. Jo jhooth hai, us par thappa. Phir mujhe aapke khilaaf bhi likhna padega.','Kadam|This is what you told the court. Stamp what was a lie. Then I have to write you up as well.']]}],
    goal:['Kaagaz uthao. Woh jis jhooth ko pakadta hai, us par thappa maaro.','Pick up a paper. Stamp the lie it breaks.'],
    hints:[['Jab tumne court mein yeh sab kaha, teeno kaagaz tumhare paas the.','You had all three papers when you said this in court.'],['Bill: phone hue the. Gate: doctor bahar tha. Panna nau: Lata ko sab yaad tha.','The bill: there were calls. The gate: the doctor was out. Page nine: Lata remembered everything.']],
    play:{type:'c05_thappa',tall:true,secrets:1,cards:['bill','gate','panna9'],need:3,stamp:['JHOOTH','LIE'],
      paper:{style:'court',head:['2014 · Judge V. S. Rege','2014 · Judge V. S. Rege'],lines:[
        ['Sister Pawar us raat duty par thi.','Sister Pawar was on duty that night.'],
        ['Us raat ka phone bill nahi mila.','That night’s phone bill was not found.'],
        ['Do baje doctor ward mein the.','At two the doctor was on the ward.'],
        ['Sister ko waqt yaad nahi.','Sister does not remember the times.'],
        ['Bistar 4 ki jaankari poori hai.','The details for bed 4 are complete.']],foot:['Court se kaha: M. Sahay','Told to the court by: M. Sahay']},
      proof:{1:'bill',2:'gate',3:'panna9'},
      hit:{
        1:['Kadam|Bill aapki file mein tha. Likh liya.','Kadam|The bill was in your own file. Noted.'],
        2:['Kadam|Doctor ghar par tha. Aapko pata tha. Likh liya.','Kadam|He was at home. You knew. Noted.'],
        3:['Lata|Yeh line main har raat sunti hoon.','Lata|I hear that line every night.']},
      why:{
        0:['Kadam|Yeh sach hai. Har baat jhooth nahi thi.','Kadam|That one’s true. Not everything was a lie.'],
        4:['Kadam|Iske khilaaf koi kaagaz hai? Nahi. Toh abhi rehne dijiye.','Kadam|Any paper against that one? No. Then leave it for now.']},
      miss:['Kadam|Yeh kaagaz us line ko nahi todta.','Kadam|That paper doesn’t break that line.'],
      first:['Pehle neeche se ek kaagaz uthao.','Pick up one of the papers below first.'],
      sign:['Kadam|Apni sahi par thappa? Form mein iski jagah nahi hai, madam.','Kadam|Your own signature? There’s no box for that on the form, madam.']},
    win:A(['~Khata ko likho','Write to ~Khata'],'statement',{quiet:true,head:['Teen jhooth, teeno tumhare','Three lies, all yours'],learn:['Doctor ne ek raat chhupayi. Tumne chaudah saal.','The doctor hid one night. You hid fourteen years.']})}),

  S('statement',{time:'19:26',place:room6,mood:'tense',sfx:'heart',
    art:{draw:'c05_mez',on:{art:'phoneMysa',x:100,y:6,zoom:2},paper:{style:'court',head:['Panna 9 · Sister L. Pawar','Page 9 · Sister L. Pawar'],lines:[['“Sister ko waqt yaad nahi.”','“Sister does not remember the times.”']],mark:[0],foot:['Badlaav: M. Sahay','Changes: M. Sahay']}},
    title:['“Pehle, ya baad mein.”','“Before, or after.”'],
    text:ask('KUNAL_SAFE'),
    variants:[{if:'c5_ruko',text:ask('KUNAL_SAFE',true)},...['KUNAL_WROTE','KUNAL_HURT'].flatMap(k => [{if:k,text:ask(k)},{if:[k,'c5_ruko'],text:ask(k,true)}])],
    goal:['Police bhi padhegi. Kya likhogi?','The police will read it too. Your answer?'],
    timer:{sec:25,say:['19:30 aa raha hai','19:30 is coming'],goto:'adhoora',set:'c5_adhoora'},
    actions:[
      A(['“Baad mein. Usne meri baat maan li thi.”','“After. She went along with me.”'],'adhoora',{set:'c5_adhoora'}),
      A(['“Usne kabhi nahi kaha. Woh jhooth mera tha.”','“She never said it. That was my lie.”'],'kata',{set:'c5_likha',bond:{lata:1}})]}),

  S('adhoora',{time:'19:28',place:room6,mood:'tense',sfx:'error',art:list('adhoora'),
    title:['“Adhoora. Do minute. Darj.”','“Incomplete. Two minutes. Recorded.”'],
    text:[
      ['Lata|Maine kab maana tha? Kis panne par meri sahi hai?','Lata|When did I go along with it? Show me where I signed.'],
      ['Lata|Abhi bhi aap hi jeetna chahti hain, madam?','Lata|You still want to win, don’t you, madam?']],
    goal:['19:28. Aakhri mauka.','19:28. Last chance.'],
    actions:[
      A(['“Usne kabhi nahi kaha. Woh jhooth mera tha.”','“She never said it. That was my lie.”'],'kata',{set:'c5_likha'}),
      A(['Phone Lata ko do. Woh khud likhegi.','Give Lata the phone. Let her write it.'],'kata',{set:'c5_latalikhe',bond:{lata:1}})]}),

  S('kata',{time:'19:30',threat:null,place:room6,mood:'still',slam:['BEGUNAAH','INNOCENT'],
    art:list('kata'),
    title:['3. Lata Pawar. Naam kata.','3. Lata Pawar. Struck off.'],
    text:[
      ['Lata|Kat gaya?','Lata|Is it gone?'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Lata|Udhar bhi? Jahaan main kaam karti hoon?','Lata|There too? Where I work?']],
    variants:[{if:'c5_latalikhe',text:[
      ['Lata ne likha tha: “maine sab bataya tha. madam ne kaata.” Bas.','What Lata wrote was: “i told her everything. madam crossed it out.” That was all.'],
      ['Lata|Kat gaya?','Lata|Is it gone?'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Lata|Udhar bhi? Jahaan main kaam karti hoon?','Lata|There too? Where I work?']]}],
    actions:[A(['~Khata phir se likh raha hai…','~Khata is typing again…'],'jagah')]}),

  S('jagah',{time:'19:33',place:room6,mood:'tense',threat:{label:['Khaali line','Empty line'],time:'19:45'},
    art:list('jagah'),
    title:['Lata ki line ab khaali hai.','Lata’s line is empty now.'],
    text:[
      ['~Khata|29 February khaali nahi rehta. Us raat ka doshi kaun. 19:45 tak aap likhein, ya court likhega.','~Khata|29 February does not stay empty. Who was to blame. Write it by 19:45, or the court will.'],
      ['Kadam|19:33. Uska naam mere paas hai. Duty se hatana mere haath mein nahi.','Kadam|19:33. I have his name. Taking him off duty isn’t up to me.'],
      ['Lata|Police 2014 mein bhi aayi thi, saheb. Kal main phir usi ke neeche kaam karungi.','Lata|The police came in 2014 too, saheb. Tomorrow I’m back working under him.']],
    goal:['Is list par doctor ka naam likhogi?','Will you put the doctor on this list?'],
    actions:[
      A(['Pen uthao','Pick up the pen'],'pen'),
      A(['“Main koi naam nahi dungi.”','“I’m not giving you a name.”'],'nahi'),
      A(['Apna naam likho','Write your own name'],null,{once:true,set:'c5_apna',say:['~Khata|Aapki taareekh 9 March hai. Ek naam, ek taareekh. Darj.','~Khata|Your date is 9 March. One name, one date. Recorded.']})]}),

  S('pen',{time:'19:35',place:['Fort / Khaali line','Fort / The empty line'],mood:'still',sfx:'heart',threat:{label:['Khaali line','Empty line'],time:'19:45'},
    title:['Naam likhne mein nau second lagte hain.','It takes nine seconds to write a name.'],
    text:[
      ['Lata|Uske ghar mein bachcha hai. Maine suna.','Lata|There’s a child in his house. I heard.'],
      ['Lata|“Har raat bajta hai.” Woh bhi suna.','Lata|“It rings every night.” I heard that too.']],
    goal:['Naam likhne ke liye dabaye rakho. Pen kabhi bhi rakh sakti ho.','Hold to write the name. You can put the pen down at any moment.'],
    hints:[['Dabaye rakhogi toh naam poora ho jaayega. Chhodogi toh wahin ruk jaayega.','Keep holding and the name gets finished. Let go and it stops there.'],['Naam poora karna zaroori nahi hai. Neeche “Pen rakh do” bhi hai.','You don’t have to finish the name. “Put the pen down” is there too.']],
    play:{type:'c05_pen',tall:true,name:'Dr Hemant Wadhwa',sec:9,line:['3.','3.'],date:['29 February','29 February'],
      button:['Likhna shuru karo','Start writing'],more:['Likhti raho','Keep writing'],
      pause:['Pen ruka hua hai. Naam adhoora hai.','The pen has stopped. The name isn’t finished.'],
      echo:[{at:.3,t:['“Dadu, aao na!”','“Dadu, come on!”']},{at:.62,t:['“Har raat bajta hai.”','“It rings every night.”']}]},
    actions:[A(['Pen rakh do','Put the pen down'],'nahi',{set:'c5_ruki'})],
    win:A(['Pen rakh do','Put the pen down'],'likha',{quiet:true,set:'DOCTOR',head:['Likh diya','Written'],learn:['Naam tumhari likhaai mein hai. Is list par mitaane ka button nahi hota.','It’s in your handwriting. There’s no delete button on this list.']})}),

  S('likha',{time:'19:38',place:room6,mood:'still',slam:['DARJ','RECORDED'],threat:his,
    art:list('likha'),
    title:['“3. Dr Hemant Wadhwa. Darj.”','“3. Dr Hemant Wadhwa. Recorded.”'],
    text:[
      ['Kadam|19:38. Ab mujhe use bhi bachana hai.','Kadam|19:38. Now I have to save him too.'],
      ['Lata|Woh mar gaya, toh main roz wahaan kaise jaungi?','Lata|If he dies, how do I walk in there every day?'],
      ['Woh haath se screen dhak deti hai.','She covers the screen with her hand.'],
      ['Lata|Chaudah saal socha tha, yeh dekh kar achha lagega.','Lata|Fourteen years I thought this would feel good.']],
    actions:[A(['Tumhara phone baj raha hai','Your phone is buzzing'],'dochat')]}),

  S('nahi',{time:'19:38',place:room6,mood:'still',threat:nobody,
    art:list('nahi'),
    title:['“3. Khaali. Ab court likhega. Darj.”','“3. Empty. The court will write it. Recorded.”'],
    text:[
      ['Kadam|19:38. Sahi kiya aapne.','Kadam|19:38. You did the right thing.'],
      ['Lata|Haan. 2014 mein bhi sabne sahi kiya tha.','Lata|Yes. Everyone did the right thing in 2014 too.'],
      ['Lata|Aapko kal bhi sab andar bula lenge, madam. Mujhe kaun bulaayega?','Lata|They’ll all still let you in tomorrow, madam. Who’s going to let me in?']],
    variants:[{if:'c5_apna',text:[
      ['Kadam|19:38. Sahi kiya aapne.','Kadam|19:38. You did the right thing.'],
      ['Lata|Aap apna naam likh rahi thin. Maine dekha. Usse mera kya hoga?','Lata|You were going to write your own name. I saw. What good does that do me?'],
      ['Lata|Aapko kal bhi sab andar bula lenge, madam. Mujhe kaun bulaayega?','Lata|They’ll all still let you in tomorrow, madam. Who’s going to let me in?']]},
      {if:['c5_ruki','c5_shuru'],art:list('nahi',true),text:[
      ['List par aadha naam hai. ~Khata ne us par lakeer kheench di: “Adhoora. Nahi gina.”','There’s half a name on the list. ~Khata has drawn a line through it: “Incomplete. Not counted.”'],
      ['Lata|Itne paas aakar ruk gayin.','Lata|You got that close, and stopped.'],
      ['Lata|Aapko kal bhi sab andar bula lenge, madam. Mujhe kaun bulaayega?','Lata|They’ll all still let you in tomorrow, madam. Who’s going to let me in?']]}],
    actions:[A(['Lata ko jaane do','Let Lata go'],'board')]}),

  S('dochat',{time:'19:52',place:['Chat / Dr Wadhwa','Chat / Dr Wadhwa'],mood:'tense',sfx:'buzz',threat:his,art:shot('c05_sms',40,30,1.1),
    title:['“Aap meri vakeel hain na?”','“You’re my lawyer, aren’t you?”'],
    play:{type:'chat',with:'wadhwa',lines:[
      ['Dr Wadhwa|Mere phone par mera naam aaya hai. 29 February. Yeh kya mazaak hai?','Dr Wadhwa|My name just came up on my phone. 29 February. Is this a joke?'],
      ['Dr Wadhwa|Inspector bolta hai ghar se mat nikaliye.','Dr Wadhwa|The inspector tells me not to leave the house.'],
      ['Dr Wadhwa|Mera pota mere kamre mein sota hai, Mysa-ji.','Dr Wadhwa|My grandson sleeps in my room, Mysa-ji.'],
      ['Dr Wadhwa|Aap meri vakeel hain. Bachaiye mujhe.','Dr Wadhwa|You’re my lawyer. Save me.']]},
    goal:['Kya jawaab dogi?','What do you answer?'],
    actions:[
      A(['“Us raat ka sach likhiye. Police ko dijiye. Naam kat jaayega.”','“Write down the truth. Give it to the police. You’ll be struck off.”'],'card',{set:'c5_raasta'}),
      A(['“Main ab aapki vakeel nahi hoon.”','“I’m not your lawyer any more.”'],'card',{set:'c5_alag'})]}),

  S('board',{time:'20:24',place:['Chat / Lata','Chat / Lata'],mood:'tense',sfx:'buzz',threat:nobody,art:shot('c05_board'),
    title:['“Group mein kata. Board par nahi.”','“Gone from the group. Not from the board.”'],
    play:{type:'chat',with:'lata',lines:[
      ['Lata|madam bag lene ward gayi thi','Lata|madam i went by the ward to get my bag'],...chalk]},
    variants:[{if:{flag:'bond_lata',min:3},play:{type:'chat',with:'lata',lines:[
      ['Lata|madam aapne jo likha, Aai ko do baar padh ke sunaya','Lata|madam i read Aai what you wrote. twice'],...chalk]}}],
    goal:['Kya likhogi?','What do you write?'],
    actions:[
      A(['“29 ko main bhi aaungi.”','“I’ll be there on the 29th.”'],'card',{set:'c5_aaungi',bond:{lata:1}}),
      A(['“Us raat chhutti le lo, Lata.”','“Take that night off, Lata.”'],'card',{set:'c5_chhutti'})]}),

  // Night
  S('card',{time:'21:02',place:['Taxi / Ghar ki taraf','Taxi / On the way home'],mood:'night',sfx:'buzz',
    title:['“Bistar 4 mein jo tha. Naam likhein.”','“The one in bed 4. Write his name.”'],
    text:[
      ['Lata|theek hai. alarm laga lena madam','Lata|ok. set an alarm madam'],
      ['~Khata|Bistar 4 mein jo tha. Uska naam likhein.','~Khata|The one in bed 4. Write his name.']],
    variants:[...clock29,
      {if:'c5_chhutti',text:[
        ['Lata|main chhutti loon toh bachchon ko kaun dekhega','Lata|if i take the night off who watches the babies'],
        ['~Khata|Bistar 4 mein jo tha. Uska naam likhein.','~Khata|The one in bed 4. Write his name.']]},
      {if:'c5_raasta',text:[
        ['Dr Wadhwa|Main kuch nahi likhunga. Us raat kuch hua hi nahi tha.','Dr Wadhwa|I’m not writing anything. Nothing happened that night.'],
        ['~Khata|Bistar 4 mein jo tha. Uska naam likhein.','~Khata|The one in bed 4. Write his name.']]},
      {if:'c5_alag',text:[
        ['Dr Wadhwa ne tumhe block kar diya hai.','Dr Wadhwa has blocked you.'],
        ['~Khata|Bistar 4 mein jo tha. Uska naam likhein.','~Khata|The one in bed 4. Write his name.']]}],
    goal:['Card mein bachche ka apna naam dhoondho.','Find the baby’s own name on the card.'],
    hints:[['“B/o” matlab “baby of”. Sunanda uski maa hai.','“B/o” means “baby of”. Sunanda is his mother.'],['“Naam” waali line chhuo. Us par kya likha hai?','Tap the line that says “Name”. What’s written on it?']],
    play:{type:'line',desk:{art:'view04_1',x:62,y:96,zoom:1.5},paper:bedCard,ok:[2],
      why:{0:['Yeh bistar ka number hai. Case mein sab use isi se bulaate the. Tum bhi.','That’s the bed number. It’s what everyone called him in the case. You too.'],1:['“B/o” matlab “baby of”. Yeh uski maa ka naam hai.','“B/o” means “baby of”. That’s his mother’s name.']},
      miss:['Yeh uska naam nahi hai.','That isn’t his name.']},
    win:A(['~Khata ko batao','Tell ~Khata'],'beta',{quiet:true,note:'card',head:['Khaali','Blank'],learn:['Naam ki jagah khaali hai. Court mein tumne kaha tha, “Jaankari poori hai.” Tumne kabhi poochha hi nahi.','The space for his name is blank. You told the court, “The details are complete.” You never once asked.']})}),

  S('beta',{time:'21:09',place:['Taxi / Do message','Taxi / Two messages'],mood:'night',sfx:'buzz',
    art:{art:'view04_1',x:96,y:40,zoom:1.5,tint:'night'},
    title:['“Woh mera beta tha.”','“He was my son.”'],
    text:[
      ['Mrs Raizada|Tayyar nahi thi, phir bhi kar diya. Tere liye nimbu bhej rahi hoon.','Mrs Raizada|You weren’t ready and you did it anyway. I’m sending you a lemon.'],
      ['Naya number|b/o sunanda. woh mera beta tha','New number|b/o sunanda. he was my son']],
    variants:[...clock29,{if:'c5_vaada',text:[
      ['Mrs Raizada|Tune kaha tha, aaj hi. Kar diya. Tere liye nimbu bhej rahi hoon.','Mrs Raizada|You said today, and you did it. I’m sending you a lemon.'],
      ['Naya number|b/o sunanda. woh mera beta tha','New number|b/o sunanda. he was my son']]}],
    goal:['Us bachche ke pita ko kya likhogi?','What do you write to that baby’s father?'],
    actions:[
      A(['“Aapne uska naam kya rakha tha?”','“What did you name him?”'],'ghar',{set:'c5_naam'}),
      A(['“Mujhe maaf kar dijiye.”','“I’m sorry.”'],'ghar',{set:'c5_maafi'})]}),

  S('ghar',{time:'21:26',place:['Dadar / Tumhara ghar','Dadar / Your place'],mood:'still',
    title:['“Khaana garam karun?”','“Shall I heat up some food?”'],
    text:[['Usne message padh liya. Jawaab nahi aaya.','He’s read your message. No answer.'],
        ['Maa|Philo ne dal bheji hai. Ira garam karke abhi gayi. More neeche kha raha hai. Tune khaya?','Maa|Philo sent dal. Ira warmed it up, she’s just left. More’s having his downstairs. Have you eaten?'],
        ['Maa chulhe ki taraf mudti hain. Wahi safed saari.','Maa turns back to the stove. The same white sari.']],
    variants:[...clock29,
      {if:'c5_naam',text:[['Naya number|pehli baar kisi ne poochha','New number|nobody ever asked before'],
        ['Maa|Philo ne dal bheji hai. Ira garam karke abhi gayi. More neeche kha raha hai. Tune khaya?','Maa|Philo sent dal. Ira warmed it up, she’s just left. More’s having his downstairs. Have you eaten?'],
        ['Maa chulhe ki taraf mudti hain. Wahi safed saari.','Maa turns back to the stove. The same white sari.']]},
      {if:'c5_abhimaa',text:[['Usne message padh liya. Jawaab nahi aaya.','He’s read your message. No answer.'],
        ['Maa|Abhishek teen roti kha gaya. Dal Philo ne bheji, Ira garam karke abhi gayi. Tune khaya?','Maa|Abhishek ate three rotis. Philo sent the dal, Ira warmed it up, she’s just left. Have you eaten?'],
        ['Maa chulhe ki taraf mudti hain. Wahi safed saari.','Maa turns back to the stove. The same white sari.']]},
      {if:['c5_abhimaa','c5_naam'],text:[['Naya number|pehli baar kisi ne poochha','New number|nobody ever asked before'],
        ['Maa|Abhishek teen roti kha gaya. Dal Philo ne bheji, Ira garam karke abhi gayi. Tune khaya?','Maa|Abhishek ate three rotis. Philo sent the dal, Ira warmed it up, she’s just left. Have you eaten?'],
        ['Maa chulhe ki taraf mudti hain. Wahi safed saari.','Maa turns back to the stove. The same white sari.']]}],
    goal:['Dopahar se beech ka hook khula hai. Pallu hatao aur hook laga do.','That middle hook’s been open since this afternoon. Move the sari and do it up.'],
    hints:[['Pallu par ungli rakho aur daayin taraf kheencho.','Put your finger on the sari and pull it to the right.'],['Ab beech ke hook ko chhuo.','Now touch the middle hook.']],
    play:{type:'c05_hook',was:['14:04','14:04'],hold:['Pallu daayin taraf kheencho','Pull the sari to the right'],touch:['Beech ka hook laga do','Do up the middle hook'],found:['Yeh toh band hai.','It’s already done up.']},
    win:A(['“Maa, ek minute.”','“Maa, wait a second.”'],'end',{quiet:true,head:['Hook band hai','The hook is closed'],learn:['14:04 par khula tha. Maa ka haath wahaan tak nahi jaata. Toh kisne lagaya?','At 14:04 it was open. Maa can’t reach it. So who did it up?']})}),

  S('end',{end:true,time:'21:31',place:['Dadar / Tumhara ghar','Dadar / Your place'],mood:'still',sfx:'sting',art:{art:'c05_hook',x:38,y:55,zoom:1.1},
    title:['“Kisi ne peeche se laga diya.”','“Somebody did it up for me.”'],
    text:hook('Maa|Tune bola na, andar jao. Tabhi kisi ne peeche se laga diya. Thande haath. Maine jeete raho bol diya.','Maa|You said go inside, and somebody did it up for me from behind. Cold hands. I said God bless you.'),
    variants:[
      {if:'c5_shor',text:hook('Maa|Main More ko bula rahi thi, tabhi kisi ne peeche se laga diya. Thande haath. Maine jeete raho bol diya.','Maa|I was shouting for More, and somebody did it up for me from behind. Cold hands. I said God bless you.')},
      {if:'c5_der',text:hook('Maa|Line kati na, tabhi kisi ne peeche se laga diya. Thande haath. Maine jeete raho bol diya.','Maa|The line dropped, and somebody did it up for me from behind. Cold hands. I said God bless you.')}],
    next:['Kal: Hira ke paas chaawal ka ek daana hai. Us par ek naam likha hai. Aur tumhare message koi aur bhi padh raha hai.','Tomorrow: Hira has a grain of rice with a name written on it. And someone else is reading your messages.']})
  ]}
})
