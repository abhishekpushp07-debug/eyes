// Chapter 14 · Meri beti · 9 March, 07:10 to 19:30
TAREEKH.chapter(14, ({S,A,H}) => {
  // Papers that appear in more than one place
  const slip = {paper:{style:'receipt c14-slip',head:['Delivery slip','Delivery slip'],lines:[
    ['Batti, 1','Lamp, 1'],
    ['Pehle: Dadar, 07:10','First stop: Dadar, 07:10'],
    ['Phir: Court Room 6, stage','Then: Court Room 6, stage'],
    ['Mili: Mrs Sahay','Received: Mrs Sahay']],mark:[3]}}
  const offer = {style:'notice c14-offer',head:['Aaj raat, 21:00','Tonight, 21:00'],lines:[
    ['1. Mere paas baithiye. Seat 10.','1. Sit beside me. Seat 10.'],
    ['Taaliyaan nahi. Ledger police ko.','No applause. Police get the ledger.'],
    ['2. Hum chaaron par complaint kijiye.','2. File against all four of us.'],
    ['Aapke jhooth bhi. Ledger police ko.','Your lies too. Police get the ledger.'],
    ['3. Ek shabd boliye: “Haazir.”','3. Say one word: “Present.”'],
    ['Paanchvi kursi. Naam kat jaayega.','The fifth chair. Your name comes off.'],
    ['Usi pal panne 31 se 45 par tareekh.','Then pages 31 to 45 get their dates.']],
    foot:['Panne 31 se 45: agle pandrah log. - P','Pages 31 to 45: the next fifteen people. - P']}
  const page = {style:'diary c14-do',hand:true,head:['Ye log phir nahi aaye.','These people never came back.'],lines:[
    ['Mahim: Ashok Sawant','Mahim: Ashok Sawant'],
    ['Aspataal: teen din ka beta','Hospital: a three-day-old boy'],
    ['Meri beti','My daughter'],
    ['14 March 2020. In sab par case chalega:','14 March 2020. All of these will stand trial:'],
    ['Kunal, Lata, Daksh, Rohit, Yash, Ratan','Kunal, Lata, Daksh, Rohit, Yash, Ratan'],
    ['Mysa Sahay','Mysa Sahay']],mark:[5]}
  // Philo's diary. She writes everything down, also today. extra = what she put at 10:51
  const today = extra => ({style:'diary c14-aaj',hand:true,head:['Guruvaar, 9 March','Thursday, 9 March'],lines:[
    ['09:00. Office','09:00. Office'],...extra ? [extra] : [],
    ['14:00. Ghar par khaana','14:00. Lunch at home'],
    ['21:00. Mysa Sahay','21:00. Mysa Sahay']],mark:[extra ? 3 : 2]})
  const tomorrow = lines => ({style:'diary c14-aaj c14-kal',hand:true,head:['Shukravaar, 10 March','Friday, 10 March'],lines})
  // One old message to Papa on a phone screen
  const papa = (sub,hi,en) => ({screen:{head:['Papa','Papa'],sub:[sub,sub],lines:[['Mysa|'+hi,'Mysa|'+en],['✓✓','✓✓']]}})

  // After the spill: whose handkerchief, and which name was yours
  const mop = ['Philo mez par gira paani rumaal se ponchhti hai.','Philo wipes up the water with a handkerchief.']
  const mopYours = ['Philo tumhare rumaal se mez ponchhti hai. Phir use tah karti hai.','Philo wipes the desk with your handkerchief. Then she folds it.']
  const chairNight = ['Philo|Usi raat humne paanchvi kursi aapke liye rakhi.','Philo|That was the night we set the fifth chair aside for you.']
  const noName = ['Philo|26 February ko humne aapse ek naam maanga tha. Aapne nahi diya.','Philo|On 26 February we asked you for a name. You did not give us one.']
  const wadhwa = ['Philo|Baaki naam maine likhe. Dr Wadhwa ka naam aapne likha tha, madam.','Philo|I wrote the others. Dr Wadhwa’s name came from you, madam.']
  const wadhwaDead = ['Philo|Baaki naam maine likhe. Dr Wadhwa ka naam aapne likha tha. Woh ab nahi rahe.','Philo|I wrote the others. Dr Wadhwa’s name came from you. He is dead now.']

  // “Why me?” by what you did in the night of 7 March: both lies owned up or kept quiet, and what you told Mugdha about her sister
  const owned = ['Parson raat aapne dono jhooth khud maan liye. Maine woh panna do baar padha, madam.','The night before last you owned up to both of them yourself. I read that page twice, madam.']
  const silent = ['Parson raat aapse dono jhooth ke baare mein poochha gaya. Aap chup rahin, madam. Kursi ke liye aisa hi koi chahiye tha.','The night before last they asked you about both. You stayed silent, madam. That is just who the chair is for.']
  const mugdha = {c13_sachdi:[['Mugdha ne poochha, toh aapne sach bataya.','When Mugdha asked, you told her the truth.'],1],c13_jhoothdi:[['Mugdha ne poochha, toh aapne kaha, pata nahi. Usne wahi likh ke bheja.','When Mugdha asked, you said you did not know. She typed that up as well.'],0],c13_usise:[['Mugdha ne poochha, toh aapne use Ira ke paas bhej diya.','When Mugdha asked, you sent her to Ira.'],0]}
  const whyMe = [['HUM13',owned,1],[{not:'HUM13'},silent,0]].flatMap(([own,line,good]) => [
    [[own,...Object.keys(mugdha).map(k => ({not:k}))],line.map(x => 'Philo|'+x)],
    ...Object.entries(mugdha).map(([k,[more,fine]]) => [[own,k],line.map((x,i) => 'Philo|'+x+' '+(good === fine ? ['Aur ','And w'] : ['Par ','But w'])[i]+(i ? more[i].slice(1) : more[i]))])])

  // What Mysa sees in the corridor, by what she did, and what Kadam finds, by where the lamp is
  const seen = {
    c14_jam:[['Doosri taraf ka darwaza khulta hai. Phir band. Corridor khaali hai.','A door opens on the far side. Then it shuts. The corridor is empty.']],
    c14_chhupi:[['Bench ke peeche se chamakte kaale joote dikhte hain. Ek laal pankhudi girti hai.','From behind the bench you see polished black shoes. A red petal falls.']],
    c14_poochha:[['Pair ruk jaate hain. Kisi ki saans. Phir doosri taraf ka darwaza khulta aur band hota hai.','The footsteps stop. Someone is breathing. Then a door on the far side opens and shuts.']]
  }
  const gone = [
    ['Kadam|19:26. Peeche se andar gaya. Koi nahi. Batti ki jagah haath ke nishaan.','Kadam|19:26. Went in the back way. Nobody. Handprints where the lamp should be.'],
    ['Mysa|Cheez toh ek hi mili thi na?','Mysa|But they only found one thing, right?'],
    ['Kadam|Mili ek. Isi liye deewar se nahi hatunga.','Kadam|Found one. So I’m not leaving that wall.']]
  const there = [
    ['Kadam|19:26. Dono darwaze band. Chaabi aath baje aayegi.','Kadam|19:26. Both doors locked. The key comes at eight.'],
    ['Mysa|Papa ki batti andar hai. Stage par.','Mysa|Papa’s lamp is in there. On the stage.'],
    ['Kadam|Aap haath mat lagana. Baaki main dekhta hoon.','Kadam|Don’t you touch it. Leave the rest to me.']]
  const corridor = Object.entries(seen).flatMap(([k,t]) => [{if:[k,'LAMP_GONE'],text:[...t,...gone]},{if:[k,{not:'LAMP_GONE'}],text:[...t,...there]}])

  // The last screen: your message, and what happens under it. “online” comes first, and it can be explained. The blue cannot.
  const last = (hi,en) => ({draw:'c14_online',msg:[hi,en],old:[['09-03-16',['Jeet gayi, Papa. Teeno chhoot gaye.','I won, Papa. All three walked free.']],['22-02-28',['Aaj kisi ne woh padh liya jo maine bheja hi nahi tha.','Today someone read a thing I never sent.']]]})
  const ticks = [
    ['Online. 6 March ko bhi dikha tha. Maa phone charge par laga rahi hongi.','Online. It did that on 6 March too. Maa must be putting it on to charge.'],
    ['Woh Papa ke message kabhi nahi kholti.','She never opens Papa’s messages.']]

  return {
  title:['Meri beti','My daughter'], date:['Guruvaar, 9 March','Thursday, 9 March'],
  cover:{art:'view14_2'}, hook:['Aaj raat 21:00 par tumhara naam hai.','Tonight at 21:00 it’s your turn.'],
  threat:{label:['Tumhari baari','Your turn'],time:'21:00'},
  recap:[
    ['~Khata ki list mein chhe naam hain. Aakhri do aaj ke hain: Ratan Bhatia aur tum.','There are six names on ~Khata’s list. The last two are for today: Ratan Bhatia and you.'],
    ['List ke peeche chaar log hain. Datta, judge Rege aur sarkari vakeel Bhave mil gaye. Chautha nahi mila.','Four people are behind the list. You’ve found Datta, Judge Rege and the prosecutor, Bhave. Not the fourth.'],
    ['Mahim mein maare gaye Ashok Sawant ki patni ka shaadi waala naam Anjali tha. Woh aaj kahaan hai, koi nahi jaanta.','Ashok Sawant was killed at Mahim. His wife’s name on her wedding day was Anjali. Nobody knows where she is now.']],
  line:[['07:10',['Papa ki batti','Papa’s lamp']],['10:36',['Do cup paani','Two cups of water']],['13:50',['Teen thaali','Three plates']],['15:06',['Papa ki diary','Papa’s diary']],['19:20',['Room 6','Room 6']]],
  sets:['LAMP_GONE'],
  keep:['c14_parchi','c14_taala','c14_haath','c14_piya','c14_napiya','c14_naam','c14_sawaal','c14_rumaal','c14_khaali','c14_likha','c14_kal','c14_na','c14_seedha','c14_kursi','c14_complaint','c14_haazir'],
  defaults:{DIYA:false,DOCTOR:false,WADHWA_DEAD:false,EARLY11:false,HUM13:true,KUNAL_WROTE:true,STAY12:true,LIED9:true},
  people:[
    {id:'runner',link:false,names:['Court ka ladka','Court runner'],name:['Court ka ladka','Court runner'],say:['batti lekar aaya','brought the lamp'],about:['Court ka saamaan idhar se udhar pahunchaata hai. Bina sign ke kuch nahi deta.','He carries things around for the court. He hands over nothing without a signature.']},
    {id:'kulkarni',names:['Kulkarni'],name:'Kulkarni',say:['Unit 9, subah se tumhare saath','Unit 9, with you since morning'],about:['5 March se tumhare ghar par duty. Aaj tumhare saath office aayi hai.','Posted at your home since 5 March. Today she came to the office with you.']},
    {id:'kadam',names:['Inspector Kadam','Kadam','Vikrant'],name:'Inspector Kadam',face:'face-kadam',say:['aaj duty se hataye gaye','taken off duty today'],about:['Unit 9 ke inspector. Aaj subah duty se hata diye gaye. Phir bhi har jagah time par pahunch rahe hain.','Inspector, Unit 9. Taken off duty this morning. He’s still turning up everywhere, on time.']}],
  evidence:{
    slip:{title:['Batti ki delivery slip','The lamp’s delivery slip'],text:['Batti seedha court jaani thi. Maa ne kaha, pehle ghar dikha do. 07:10, Dadar. Sign: Mrs Sahay.','The lamp was meant to go straight to court. Maa asked to see it at home first. 07:10, Dadar. Signed: Mrs Sahay.'],art:slip},
    msgP:{title:['Philo ka message, 06:12','Philo’s message, 06:12'],text:['“Madam, Papa ki batti theek ho gayi hai. Shaam ko seedha court mein milegi. - P”','“Madam, Papa’s lamp has been mended. It will go straight to court for this evening. - P”'],art:{screen:{head:['Philo','Philo'],sub:['06:12','06:12'],lines:[['Philo|Madam, Papa ki batti theek ho gayi hai. Shaam ko seedha court mein milegi. - P','Philo|Madam, Papa’s lamp has been mended. It will go straight to court for this evening. - P']]}}},
    pench:{title:['Batti ka naya pench','The new screw'],text:['Bill par sirf naya taar aur polish hai. Pench bhi naya hai. Theek hone ke baad kisi ne batti phir kholi thi.','The bill says new wire and a polish. The screw is new too. Somebody opened the lamp again after the repair.'],art:{art:'c14_lampnow',x:14,y:26,zoom:3}},
    batti:{title:['Papa ki batti','Papa’s lamp'],text:['Theek hone ke baad ise phir khola gaya tha. Andar ek cheez thi jo batti ki nahi thi. Ab police ke paas hai.','It was opened again after the repair. There was something inside that isn’t part of a lamp. The police have it now.'],art:'c14_lampnow'},
    machine:{title:['Machine number 19','Machine number 19'],text:['Court ke gate par Ashok Sawant ki typing machine. Baksa solah saal se band hai. Chaabi uski patni ke paas hai.','Ashok Sawant’s typewriter at the court gate. The case has been locked for sixteen years. His wife has the key.'],art:{art:'view07_1',x:28,y:62,zoom:2.6}},
    rice:{title:['Chaawal mein likha naam','The name in the rice'],text:['Ashok ki shaadi. Dulhan ki ungli kati hui thi. Usne Ashok ki ungli pakad ke chaawal mein apna naya naam likha. Anjali.','Ashok’s wedding. The bride had cut her finger. She held Ashok’s and wrote her new name in the rice. Anjali.'],art:'c14_rice'},
    phone:{title:['Lautaaya hua phone','The phone that went back'],text:['2012. Hira ne Ashok ka phone uski patni ko lautaaya. Sign ki jagah khaali hai.','2012. Hira gave Ashok’s phone back to his wife. Where she should have signed, it’s blank.'],art:'c14_bahi'},
    seat:{title:['Row 3, seat 9','Row 3, seat 9'],text:['Kunal ke har show mein Ashok Sawant ke naam ki ek khaali seat. Paise bhejne waale ka sign: ek akshar. P.','An empty seat in Ashok Sawant’s name at every Kunal show. Whoever pays signs with one letter. P.'],art:'c14_ticket'},
    chaabi:{title:['Chhoti chaabi, number 19','The small key, number 19'],text:['Tumhare office ki tashtari mein thi. Baaki chaabiyon par naam hain. Is par sirf 19.','It was in the dish at your own office. The other keys have names. This one just says 19.'],art:'c14_key19'},
    aaj:{title:['Philo ki diary, aaj ka panna','Philo’s diary, today’s page'],text:['21:00. Mysa Sahay. Uske baad har panna khaali hai.','21:00. Mysa Sahay. Every page after that is blank.'],art:{paper:today()}},
    offer:{title:['Nau baje ke teen raaste','Three roads for nine o’clock'],text:['Philo ke paas seat 10, complaint, ya “Haazir”. Pehle do mein ledger police ko milta hai. Teesre mein tum bachti ho aur pandrah logon par tareekh lagti hai.','Seat 10 beside Philo, the complaint, or “Present”. The first two take the ledger to the police. The third saves you and dates fifteen others.'],art:{paper:offer}},
    diary:{title:['Papa ki diary ka panna','The page from Papa’s diary'],text:['Neeli likhaai Papa ki: Ashok, teen din ka beta, “Meri beti”. Kaali likhaai 2020 ki, kisi aur ki. Court Room 6 isi panne se shuru hua.','The blue writing is Papa’s: Ashok, a three-day-old boy, “My daughter”. The black is from 2020, by someone else. This page is where Court Room 6 began.'],art:{paper:page}},
    vaada:{title:['Papa ka vaada','Papa’s promise'],text:['“Vakeel sahab, jis din tum kisi witness ka naam poochhogi, us din main court aaunga.”','“Vakeel sahab, the day you ask a witness their name, I’ll come to court.”'],art:{paper:{style:'diary c14-papa',hand:true,lines:[['Vakeel sahab,','Vakeel sahab,'],['jis din tum kisi witness ka','the day you ask a witness'],['naam poochhogi,','their name,'],['us din main court aaunga.','I’ll come to court.']]}}},
    jeet:{title:['9 March 2016, 21:00','9 March 2016, 21:00'],text:['“Jeet gayi, Papa. Teeno chhoot gaye.” Papa ko gaye ek saal ho chuka tha.','“I won, Papa. All three walked free.” Papa had been gone a year.'],art:papa('9 March 2016, 21:00','Jeet gayi, Papa. Teeno chhoot gaye.','I won, Papa. All three walked free.')},
    goli:{title:['Nau baje ki goli','The nine o’clock tablet'],text:['Coat ki andar waali jeb mein BP ki goli. Pudiya par Philo ki likhaai: “21:00. - P”','A BP tablet in the inside pocket of your coat. On the packet, in Philo’s hand: “21:00. - P”'],art:{paper:{style:'card c14-pudiya',hand:true,lines:[['21:00','21:00'],['- P','- P']]}}}
  },
  questions:[
    {q:['Papa ki batti ke andar kya kiya gaya hai?','What’s been done to Papa’s lamp?'],from:'batti',to:'confront',a:['Use phir se khola gaya tha. Woh raat 21:00 ke liye taiyaar ki gayi thi.','It was opened again. It had been made ready for 21:00 tonight.']},
    {q:['Chaar mein se chautha kaun hai?','Who is the fourth of the four?'],from:'bet',to:'naam',a:['Philo. Har naam aur har tareekh uske haath ki hai.','Philo. Every name and every date is in her hand.']},
    {q:['Anjali aaj kahaan hai?','Where is Anjali now?'],from:'p2',to:'naam',a:['Tumhare saamne waali mez par. Solah saal se.','At the desk in front of yours. For sixteen years.']},
    {q:['Philo tumhare hi paas kaam karne kyun aayi?','Why did Philo come to work for you, of all people?'],from:'naam',to:'gina',a:['Taaki tum ek din poochho, woh kaun hai.','So that one day you’d ask who she was.']},
    {q:['9 March, raat 21:00 hi kyun?','Why 9 March, and why 21:00?'],from:'p1',to:'ghadi',a:['Usi waqt tumne Papa ko apni sabse badi jeet ka message bheja tha.','That’s when you sent Papa the message about your biggest win.']},
    {q:['Kya Papa ne tumhare khilaaf likha tha?','Did Papa write against you?'],from:'panna',to:'kyun',a:['Nahi. Woh un logon ke naam likhte the jinke saath bura hua tha.','No. He wrote down the names of people something bad had happened to.']},
    {q:['Room 6 mein andhere mein kaun tha?','Who was in Room 6 in the dark?'],from:'joote'},
    {q:['Nau baje tum kaun sa raasta logi?','Which road will you take at nine?'],from:'offer'},
    {q:['Papa ka phone kisne khola?','Who opened Papa’s phone?'],from:'end'}],

  scenes:[
  // ───────────── 1 · Papa ki batti
  S('p1',{part:1,at:0,time:'07:10',art:{art:'view14_1',x:52,y:26,zoom:1.08,tint:'dawn'},mood:'still',
    jump:['Aaj ki tareekh tumhari hai','Today’s date is yours'],title:['Papa ki batti','Papa’s lamp'],
    ask:['Aaj ke liye jo cheez banayi gayi thi, woh kahaan hai?','Where is the thing that was made for today?'],
    text:[
      ['Tum Mysa ho, ek vakeel. ~Khata ki list mein aakhri naam tumhara hai. Aaj, raat 21:00.','You’re Mysa, a lawyer. The last name on ~Khata’s list is yours. Tonight, 21:00.'],
      ['Datta pakda gaya. Par usne kaha tha, 9 March ki cheez pehle hi ban chuki hai.','Datta’s been caught. But he said the thing for 9 March had already been made.'],
      ['Police ne ghar, office aur court dekhe. Kuch nahi mila. Tabhi ghar ki ghanti baji.','The police searched your home, office and court. They found nothing. Then the doorbell rang.']],
    actions:[A(['Darwaza kholo','Open the door'],'batti')]}),

  S('batti',{time:'07:10',place:['Dadar  /  Ghar','Dadar  /  Home'],art:{art:'c14_diya',x:66,y:46},mood:'still',sfx:'bell',
    title:['Maa ne use god mein utha liya.','Maa gathers it up in her arms.'],
    text:[
      ['Philo ka message, 06:12: Papa ki batti theek ho gayi. Seedha court jaayegi. - P','Philo’s message, 06:12: Papa’s lamp is mended. It’s going straight to court. - P'],
      ['Court ka ladka|Naya taar, polish, bas. Aunty bola, pehle ghar par dikha do.','Court runner|New wire, bit of polish, that’s all. Aunty said, bring it home first.'],
      ['Maa|Unki batti! Arre… itni bhaari toh nahi thi.','Maa|His lamp! Oh… it never used to be this heavy.']],
    goal:['Ladka sign maang raha hai. Pehle batti dekh lo.','The boy wants a signature. Look at the lamp first.'],
    variants:[{if:'DIYA',goal:['Ladka sign maang raha hai. Aur phone baj raha hai.','The boy wants a signature. And the phone is ringing.']}],
    actions:[
      A(['Batti ko paas se dekho','Take a closer look at the lamp'],'lamp',{unless:'DIYA',note:['msgP','slip']}),
      A(['Phone baj raha hai. Kadam.','Your phone is ringing. It’s Kadam.'],'warn',{if:'DIYA',note:['msgP','slip']})]}),

  S('lamp',{time:'07:11',place:['Dadar  /  Khaane ki mez','Dadar  /  Dining table'],art:'album',mood:'tense',
    title:['Haath mat lagao. Sirf dekho.','Don’t touch it. Just look.'],
    text:[
      ['Court ka ladka|Bill dekh lijiye, madam. Naya taar aur polish. Baaki sab purana.','Court runner|Check the bill, ma’am. New wire and a polish. The rest is all old.'],
      ['Maa ki album mein isi batti ki 2016 ki photo hai.','Maa’s album has a photo of this same lamp from 2016.']],
    goal:['Do cheezein dhoondho jo photo mein aisi nahi thi aur bill par nahi hain.','Find two things that aren’t like the photo and aren’t on the bill.'],
    hints:[
      ['Taar aur polish bill par hain. Baaki cheezon ko ek ek karke photo se milao. Baayein se shuru karo.','The wire and the polish are on the bill. Check everything else against the photo, one by one. Start from the left.'],
      ['Baayin taraf ka pench, aur plate ka kinaara. Lens wahan roko. Beech ke kaale button se door raho.','The screw on the left, and the edge of the plate. Hold the lens there. Keep away from the black button in the middle.']],
    play:{type:'c14_lamp',tall:true,mode:'look',need:2,hold:.7,
      points:[
        {id:'pench',x:17,y:50,ok:true,t:['Pench naya hai. Photo mein gol aur ghisa hua tha.','The screw is new. In the photo it was round and worn.']},
        {id:'kinaara',x:63,y:88,ok:true,t:['Plate ke kinaare par taazi kharonch. Kisi ne ise khola hai.','Fresh scratches along the edge of the plate. Someone has had it open.']},
        {id:'chaand',x:83,y:50,t:['Wahi toota hua chaand. Batti Papa ki hi hai.','The same broken moon. It really is Papa’s lamp.']},
        {id:'taar',x:93,y:18,t:['Taar naya hai. Par woh bill par likha hai.','The wire is new. But that’s on the bill.']},
        {id:'number',x:92,y:91,t:['Number 17. Album ki photo mein itna chhota dikhta hi nahi.','Number 17. Too small to show up in the album photo.']},
        {id:'chamak',x:36,y:20,t:['Chamak nayi hai. Polish bhi bill par hai.','It’s shinier. The polish is on the bill too.']}],
      danger:{x:50,y:52,r:15,t:['Button nahi! Lens us se door rakho.','Not the button! Keep the lens away from it.']},
      labels:{before:['Album, 2016','Album, 2016'],now:['Aaj subah','This morning'],left:['cheez baaki','left to find']}},
    win:A(['Lens neeche rakho','Put the lens down'],'hand',{note:'pench',learn:['Taar aur polish bill par hain. Naya pench aur kharonch nahi. Theek hone ke baad ise kisi ne phir khola hai.','The wire and the polish are on the bill. The new screw and the scratches aren’t. Someone opened it again after the repair.']}),
    variants:[{if:'DIYA',time:'07:16',title:['Police ke aane tak, sirf dekho.','Until the police get here, just look.'],
      text:[
        ['Kadam|07:16. Team chaalis minute door hai. Kya badla hai, dekh ke boliye.','Kadam|07:16. The team is forty minutes away. Look, and tell me what’s changed.'],
        ['Court ka ladka|Bill par do hi cheezein hain. Naya taar aur polish.','Court runner|Two things on the bill. New wire and a polish.'],
        ['Maa ki album mein isi batti ki 2016 ki photo hai.','Maa’s album has a photo of this same lamp from 2016.']],
      win:A(['Kadam ko pench batao','Tell Kadam about the screw'],'box',{note:'pench',learn:['Taar aur polish bill par hain. Naya pench aur kharonch nahi. Theek hone ke baad ise kisi ne phir khola hai.','The wire and the polish are on the bill. The new screw and the scratches aren’t. Someone opened it again after the repair.']})}]}),

  S('warn',{time:'07:11',place:['Phone  /  Inspector Kadam','Phone  /  Inspector Kadam'],art:{art:'phoneVikrant',x:55,y:50,zoom:1.3},mood:'tense',sfx:'buzz',
    title:['Duty par nahi. Phir bhi phone.','Off duty. Calling anyway.'],
    goal:['Maa batti ke saath akeli hain. Jaldi.','Maa is alone with the lamp. Quick.'],
    play:{type:'call',with:'kadam',lines:[
      ['Kadam|07:11. Duty par nahi hoon. Phir bhi suniye.','Kadam|07:11. I’m off duty. Listen anyway.'],
      ['Kadam|Papa ki batti. Koi haath na lagaaye. Datta ne khud bola.','Kadam|Your father’s lamp. Nobody touches it. Datta told us himself.'],
      ['Mysa|Datta ne? Kyun?','Mysa|Datta did? Why?'],
      ['Kadam|Bachche ki kabr par aapne use ek minute dilwaaya tha. Woh minute lauta raha hai.','Kadam|You got him a minute at his child’s grave. He’s paying it back.'],
      ['Mysa|Batti ghar par hai. Maa ke haath mein.','Mysa|It’s here at home. Maa’s holding it.'],
      ['Kadam|Thamba. Phone mat rakhna.','Kadam|Thamba. Wait. Stay on the line.']]},
    actions:[
      A(['Chupchaap Maa ke paas jao','Go to Maa without a sound'],'hand'),
      A(['Yahin se chillao, “Maa, ruko!”','Shout from here, “Maa, stop!”'],'hand',{set:'c14_chilla'})]}),

  S('hand',{time:'07:13',place:['Dadar  /  Khaane ki mez','Dadar  /  Dining table'],art:'c14_lampnow',mood:'tense',sfx:'heart',
    title:['Ek chhota sa kaala button','One small black button'],
    text:[
      ['Maa|Unke kamre mein phir yahi roshni hogi. Jala ke dekh loon?','Maa|His room will have this light again. Shall I switch it on?'],
      ['Maa ki ungli button ki taraf ja rahi hai.','Maa’s finger is moving towards the button.']],
    goal:['Batti ko nahi. Maa ka haath pakdo, aur pakde raho.','Not the lamp. Take Maa’s hand, and don’t let go.'],
    hints:[
      ['Batti ko chhoone se bacho. Maa ka haath jahan hai, wahan ungli rakho.','Stay off the lamp. Put your finger where Maa’s hand is.'],
      ['Haath par ungli dabaye rakho jab tak woh batti se door na ho jaaye. Beech mein mat chhodna.','Keep your finger pressed on the hand until it’s clear of the lamp. Don’t let go halfway.']],
    timer:{sec:20,say:['Maa ka haath button tak pahunch raha hai','Maa’s hand is reaching the button'],goto:'plug',set:'c14_der'},
    play:{type:'c14_lamp',tall:true,ownTimer:true,mode:'hand',hold:2.6,
      slip:['Maa|Kya hua? Chhod, dekhne de na.','Maa|What is it? Let go, let me see.'],
      lampTouch:['Batti nahi. Maa ka haath.','Not the lamp. Maa’s hand.'],
      labels:{hold:['Maa ka haath pakde raho','Hold on to Maa’s hand']}},
    win:A(['Maa ko batti se door le jao','Walk Maa away from the lamp'],'decide',{quiet:true,set:'c14_haath',head:['Maa ruk gayi','Maa stopped'],learn:['Button nahi daba. Maa ne sirf itna poocha, “Tere haath itne thande kyun hain?”','The button was never pressed. All Maa asked was, “Why are your hands so cold?”']}),
    variants:[
      {if:'c14_chilla',text:[
        ['Maa|Haan haan, sun liya. Chilla kyun rahi hai? Bas jala ke dekh rahi hoon.','Maa|Yes, yes, I heard. Why are you shouting? I’m only switching it on.'],
        ['Woh chaunk gayi hain. Ungli button ke aur paas aa gayi.','You startled her. Her finger is even closer to the button now.']]},
      {if:'DIYA',win:A(['Lens uthao','Pick up the magnifying glass'],'lamp',{quiet:true,set:['c14_haath','LAMP_GONE'],head:['Maa ruk gayi','Maa stopped'],learn:['Button nahi daba. Maa ne sirf itna poocha, “Tere haath itne thande kyun hain?”','The button was never pressed. All Maa asked was, “Why are your hands so cold?”']})}]}),

  S('plug',{time:'07:13',place:['Dadar  /  Khaane ki mez','Dadar  /  Dining table'],art:{art:'c14_plug',x:46,y:50},mood:'tense',sfx:'breath',
    title:['Ek ungli ki doori','One finger away'],
    text:[
      ['Maa ki ungli button par hai.','Maa’s finger is on the button.'],
      ['Court ka ladka|Aunty! Meri copy par bhi sign. Nahi toh main phas jaata hoon.','Court runner|Aunty! Sign my copy too. I get into trouble otherwise.'],
      ['Maa ungli hata ke pen dhoondhne lagti hain.','Maa takes her finger away and starts looking for a pen.']],
    goal:['Pen milne se pehle kuch karo.','Do something before she finds a pen.'],
    actions:[
      A(['Saans lo. Maa ko batti se door le jao','Breathe. Get Maa away from the lamp'],'decide',{unless:'DIYA'}),
      A(['Saans lo. Kadam abhi line par hain','Breathe. Kadam is still on the line'],'lamp',{if:'DIYA',set:'LAMP_GONE'})]}),

  S('decide',{time:'07:16',place:['Dadar  /  Darwaze par','Dadar  /  At the door'],art:slip,mood:'still',
    title:['Ladka jaldi mein hai.','The boy is in a hurry.'],
    text:[
      ['Court ka ladka|Madam, nau baje tak ise stage par lagana hai.','Court runner|Ma’am, it has to be on the stage by nine this morning.'],
      ['Maa|Jaane de na. Shaam ko tu inhi ki roshni mein bolegi.','Maa|Let it go, na. Tonight you’ll be speaking by his light.'],
      ['Batti court nahi pahunchi, toh jisne kholi hai use pata chal jaayega.','If it never reaches the court, whoever opened it will know.']],
    goal:['Batti ka kya karogi?','What will you do with the lamp?'],
    actions:[
      A(['“Ye kahin nahi jaayegi.” Police bulao','“It isn’t going anywhere.” Call the police'],'box',{set:'LAMP_GONE'}),
      A(['Jaane do, kisi ko shak na ho. Slip par likho, “Pehle police khole”','Let it go, so nobody suspects. Write on the slip, “Police to open first”'],'sent',{set:'c14_parchi'}),
      A(['Sign de do, par batti almaari mein band karo','Sign for it, but lock the lamp in the cupboard'],'sent',{set:'c14_taala'})]}),

  S('box',{time:'07:50',place:['Dadar  /  Seedhiyaan','Dadar  /  The stairs'],art:{art:'view14_1',x:20,y:70,zoom:1.35,tint:'cold'},mood:'still',
    title:['Chaar log aaye. Chaaron ne dastaane pehne the.','Four of them came. All four wore gloves.'],
    text:[
      ['Kadam|07:50. Unhone khol ke dekha. Pench sahi pakda aapne.','Kadam|07:50. They’ve opened it. You were right about the screw.'],
      ['Mysa|Ek hi cheez thi?','Mysa|Was it just the one?'],
      ['Kadam|Mili ek. Hain kitni, ye main nahi bol sakta.','Kadam|They found one. How many there are, I can’t say.'],
      ['Maa|Unki ek hi cheez thi jo abhi tak jalti thi.','Maa|It was the one thing of his that still lit up.']],
    spots:[H(66,88,['Seedhi par kuch chamka','Something glinting on the steps'],null,{secret:true,once:true,say:['Kadam|Do rupaye ka sikka. Meri beti ne diya hai. Bola, “BABA SAMBHAAL KE RAKHNA.”','Kadam|A two-rupee coin. My daughter gave it to me. She said, “BABA KEEP IT SAFE.”']})],
    actions:[A(['Batti police ko de do','Let the police take the lamp'],'bet',{note:'batti'})],
    variants:[{if:'DIYA',text:[
      ['Kadam|07:50. Unhone khol ke dekha. Pench par aap sahi. Batti par Datta.','Kadam|07:50. They’ve opened it. You were right about the screw. Datta about the lamp.'],
      ['Mysa|Ek hi cheez thi?','Mysa|Was it just the one?'],
      ['Kadam|Woh bolta hai ek. Uski ginti par main nahi sota.','Kadam|He says one. I don’t sleep on his count.'],
      ['Maa|Unki ek hi cheez thi jo abhi tak jalti thi.','Maa|It was the one thing of his that still lit up.']]}]}),

  S('sent',{time:'07:24',place:['Dadar  /  Khidki','Dadar  /  The window'],art:{art:'view10_1',x:62,y:55,zoom:1.3,tint:'dawn'},mood:'quiet',sfx:'paper',
    title:['Slip hawa mein ud rahi hai.','The slip is flapping in the wind.'],
    text:[
      ['Court ka ladka|Laga di slip, madam. Hamare yahaan sab kaam slip se hi hota hai.','Court runner|Slip’s on, ma’am. Everything in our place runs on slips.'],
      ['Batti scooter par nikal gayi. Slip ka ek kona abhi se khul gaya hai.','The lamp goes off on his scooter. One corner of the slip has already come loose.'],
      ['Kadam|07:24. Unit 9 ko bol diya. Duty par nahi hoon. Sunenge ya nahi, pata nahi.','Kadam|07:24. I’ve told Unit 9. I’m off duty. Can’t say if they’ll listen.']],
    actions:[A(['Court ke liye taiyaar ho','Get ready for court'],'bet')],
    variants:[{if:'c14_taala',title:['Chaabi tumhari jeb mein hai.','The key is in your pocket.'],art:{art:'view12_1',x:86,y:50,zoom:1.7,tint:'dawn'},text:[
      ['Ladka sign lekar khaali haath gaya. Almaari par taala hai.','The boy left with a signature and no lamp. The cupboard is locked.'],
      ['Kadam|07:24. Team shaam ko aayegi. Tab tak taala mat kholna.','Kadam|07:24. The team will come this evening. Keep it locked till then.'],
      ['Maa|Aur court se phone aaya toh?','Maa|And if the court phones?'],
      ['Mysa|Kehna, kal.','Mysa|Tell them tomorrow.'],
      ['Maa|Theek hai. Doosri chaabi toh mere paas hai hi.','Maa|All right. I’ve got the other key anyway.']]}]}),

  S('bet',{time:'08:05',place:['Dadar se Fort  /  Taxi','Dadar to Fort  /  Taxi'],mood:'quiet',
    art:{paper:{style:'register c14-four',head:['Chaar log','Four people'],lines:[['Datta: batti aur stage','Datta: lights and stage'],['Rege: judge','Rege: the judge'],['Bhave: sarkari vakeel','Bhave: the prosecutor'],['…………','…………']],mark:[3]}},
    title:['Chauthi line khaali hai.','The fourth line is blank.'],
    text:[
      ['Zarine ne batti ka bill bhara. Philo ne message bheja.','Zarine paid the lamp’s bill. Philo sent the message.'],
      ['Hira ne slip ki copy nikaali. Gawde pehle bhi khabar de chuki hai.','Hira copied the slip. Gawde has leaked things before.']],
    goal:['Chautha har naam khud likhta hai. Tumhara bhi. Ek naam lifaafe mein band karo.','The fourth writes every name. Yours too. Seal one name in the envelope.'],
    play:{type:'bet',key:'chautha',who:['hira','philo','gawde','zarine'],ask:['Chautha kaun hai?','Who is the fourth?'],seal:['Lifaafa band. Aaj hi khulega.','Sealed. It opens today.']},
    win:A(['Andaaza band karo','Seal your guess'],'p2')}),

  // ───────────── 2 · Do cup paani
  S('p2',{part:2,at:1,time:'10:36',art:{art:'view07_1',x:64,y:50,zoom:1.04},mood:'quiet',
    jump:['Court ka gate','The court gate'],title:['Machine number 19','Machine number 19'],
    ask:['Anjali aaj kahaan hai?','Where is Anjali now?'],
    text:[
      ['3 June 2011. Kunal ki gaadi se typist Ashok Sawant ki jaan gayi. Kunal ne court mein kaha, “Maine dekha nahi.” Tumne use chhudwaya.','3 June 2011. Kunal’s car killed a typist, Ashok Sawant. In court Kunal said, “I didn’t see.” You got him off.'],
      ['Ashok ki patni kuch kehne aayi thi. Tumne use darwaze par rok diya.','Ashok’s wife came to say something. You stopped her at the door.'],
      ['~Khata baar baar uska naam poochhta hai. Tumhe ek hi pata hai: Anjali.','~Khata keeps asking for her name. You know only one: Anjali.']],
    actions:[A(['Hira ki dukaan par jao','Go to Hira’s copy shop'],'copy')]}),

  S('copy',{time:'10:36',place:['Fort  /  Copy ki dukaan','Fort  /  The copy shop'],art:'view07_1',mood:'quiet',
    title:['Hira bolegi nahi. Rokegi bhi nahi.','Hira won’t tell you. She won’t stop you either.'],
    text:[
      ['Hira|Aaj meri beti ko pehli baar khud date leni padi.','Hira|My daughter had to go and get a date by herself today. First time.'],
      ['Mysa|Kaunse court mein?','Mysa|Which court?'],
      ['Hira|Aankh ke doctor ki, madam. Aur Anjali ka main kuch nahi bolungi. Dekhne se kisne roka hai?','Hira|The eye doctor’s, ma’am. And I’m not saying a word about Anjali. Who’s stopping you looking?']],
    goal:['Anjali ke baare mein yahaan chaar cheezein hain. Chaaron dekho.','There are four things here about Anjali. Look at them all.'],
    spots:[
      H(31,52,['Taala','The lock'],null,{once:true,set:'c14_a',note:'machine',say:['Hira|Ashok ki machine. Number 19. Chaabi uski patni ke paas hai. Solah saal se kisi ne nahi khola.','Hira|Ashok’s machine. Number 19. His wife has the key. Nobody’s opened it in sixteen years.']}),
      H(66,58,['Photo','Photo'],null,{once:true,set:'c14_b',note:'rice',say:['Hira|Dulhan ki ungli kati thi. Toh usne Ashok ki ungli pakad ke chaawal mein naam likha. Anjali.','Hira|The bride had cut her finger. So she held Ashok’s and wrote her name in the rice. Anjali.']}),
      H(50,84,['Register','Register'],null,{once:true,set:'c14_c',note:'phone',say:['Hira|Ashok ka phone maine uski patni ko lautaaya. Kaha sign karo. Boli, kis naam se?','Hira|I gave Ashok’s phone back to his wife. I said, sign here. She said, in which name?']}),
      H(86,82,['Tickets','Tickets'],null,{once:true,set:'c14_d',note:'seat',say:['Hira|Kunal ke har show mein Ashok ke naam ki khaali seat. Paise har baar time par. Sign bas ek akshar ka.','Hira|An empty seat in Ashok’s name at every Kunal show. Paid on time, every time. Signed with one letter.']}),
      H(9,42,['Ped mein tin ka dabba','A tin box in the tree'],null,{secret:true,once:true,say:['Hira|Ye? Kisi ke pehle din ka bus ticket. 2012. Use lagta hai maine phenk diya.','Hira|This? A bus ticket from someone’s first day at work. 2012. She thinks I threw it away.']})],
    actions:[A(['Kaagaz saath mein rakho','Lay the papers side by side'],'link',{if:['c14_a','c14_b','c14_c','c14_d']})]}),

  S('link',{time:'10:40',place:['Fort  /  Copy ki dukaan','Fort  /  The copy shop'],art:{art:'cuttings',x:60,y:40,zoom:1.4},mood:'still',
    title:['Do kaagaz, ek aadat','Two papers, one habit'],
    text:[['Sab kuch Anjali tak jaata hai. Par Anjali kahaan gayi?','It all leads to Anjali. But where did Anjali go?']],
    goal:['Kaun se do kaagaz ek hi insaan ne likhe hain?','Which two were written by the same person?'],
    hints:[
      ['Naam mat dekho. Dekho ki likhne waala sign kaise karta hai.','Forget the names. Look at how the writer signs off.'],
      ['Khaali seat ke paise “P” bhejta hai. Aaj subah tumhe kisne “P” likh ke message bheja tha?','“P” pays for the empty seat. Who signed a message to you with a “P” this morning?']],
    play:{type:'link',cards:['rice','machine','phone','seat','msgP'],pair:['seat','msgP'],
      wrong:['Dono Anjali tak jaate hain. Par likhne waala ek nahi hai.','They both lead to Anjali. But they weren’t written by the same person.'],
      say:['Paise mile. - P. Shaam ko milegi. - P.','Paid. - P. For this evening. - P.']},
    win:A(['Upar chalo. Apne office.','Go upstairs. To your own office.'],'desk',{learn:['Ashok ki khaali seat ke paise “P” bhejti hai. Wahi “P” jo solah saal se tumhari diary ke neeche likha hota hai.','“P” pays for Ashok’s empty seat. The same “P” that’s been at the bottom of your diary for sixteen years.']})}),

  S('desk',{time:'10:42',place:['Fort  /  Tumhara office','Fort  /  Your office'],art:'view14_2',mood:'still',sfx:'water',
    title:['Do cup. Ek tumhara.','Two cups. One is yours.'],
    text:[
      ['Philo|Madam, Kalkatte waalon ko agle hafte ka time doon?','Philo|Shall I give the Calcutta people a time next week, madam?'],
      ['Philo|Aaj bahut garmi hai. Paani pee lijiye.','Philo|It is very hot today. Do have some water.'],
      ['Woh dono cup bharti hai. Ek boond bhi nahi girti.','She fills them both. Not a drop goes astray.']],
    goal:['Aaraam se baat karo. Uski mez par teen cheezein dhoondho.','Keep it pleasant. Find three things on her desk.'],
    hints:[
      ['Solah saal se tum is tashtari se chaabi uthaati ho. Aaj neeche tak dekho.','You’ve picked your key out of this dish for sixteen years. Look right to the bottom today.'],
      ['Tashtari ki chaabiyaan, khuli diary, aur Philo ki kursi.','The keys in the dish, the open diary, and Philo’s chair.']],
    play:{type:'search',art:'view14_2',dark:false,finds:[
      {x:62,y:62,r:9,name:['Chhoti chaabi','A small key'],say:['Har chaabi par naam hai. Sabse neeche waali par sirf number. 19.','Every key has a name on it. The one at the bottom only has a number. 19.'],must:true,note:'chaabi'},
      {x:24,y:40,r:12,name:['Aaj ka panna','Today’s page'],say:['21:00. Mysa Sahay. Uske baad saare panne khaali hain.','21:00. Mysa Sahay. Every page after that is blank.'],must:true,note:'aaj'},
      {x:88,y:34,r:11,name:['Philo ki kursi','Philo’s chair'],say:['Yahaan baith ke tumhari screen seedhi dikhti hai.','From here you can see straight to your screen.'],must:true},
      {x:82,y:73,r:7,name:['Khoya hua kangan','Your lost bangle'],say:['Tum do saal se ise dhoondh rahi thi. Philo ne sambhaal ke rakha hai. Bataya nahi.','You’ve been looking for this for two years. Philo has kept it safe. She never said.'],secret:true}]},
    win:A(['Uske saamne baitho','Sit down across from her'],'ghoont',{learn:['Machine 19 ki chaabi Anjali ke paas honi chahiye. Woh solah saal se tumhari apni tashtari mein hai.','Anjali should have the key to machine 19. For sixteen years it’s been in your own dish.']})}),

  // Do you drink it? She asks nicely, and she is the one who may have dated your death.
  S('ghoont',{time:'10:45',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{draw:'c14_cups',near:true},mood:'tense',sfx:'water',
    title:['Cup tumhare haath mein hai.','The cup is in your hand.'],
    text:[
      ['Philo|Ek ghoont toh lijiye, madam.','Philo|Just one sip, madam.'],
      ['4 March ko bhi kisi ne kisi ko paani diya tha. Pyaar se.','On 4 March, too, somebody handed somebody a glass of water. Kindly.']],
    goal:['Peeogi?','Do you drink it?'],
    timer:{sec:15,say:['Philo dekh rahi hai','Philo is watching'],goto:'paani',set:'c14_napiya'},
    actions:[
      A(['Ek ghoont lo','Take a sip'],'paani',{set:'c14_piya'}),
      A(['Cup wapas mez par rakh do','Put the cup back on the desk'],'paani',{set:'c14_napiya'})]}),

  S('paani',{time:'10:47',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{art:'view14_2',x:40,y:92,zoom:1.7},mood:'still',
    title:['Do cup paani','Two cups of water'],
    text:[['Philo ke chehre par kuch nahi badalta. Kabhi nahi badla.','Nothing changes in Philo’s face. It never has.']],
    variants:[
      {if:'c14_piya',text:[
        ['Paani thanda tha. Bas paani tha.','It was cold. It was only water.'],
        ['Philo ke chehre par kuch nahi badalta. Kabhi nahi badla.','Nothing changes in Philo’s face. It never has.']]},
      {if:'c14_napiya',text:[
        ['Philo tumhara bhara hua cup dekhti hai. Kuch nahi kehti.','Philo looks at your full cup. She says nothing.'],
        ['Uske chehre par kuch nahi badalta. Kabhi nahi badla.','Nothing changes in her face. It never has.']]}],
    goal:['Anjali ki chaar cheezein ek ek karke rakho. Dekho, mez par kya badalta hai.','Lay down Anjali’s four things, one by one. Watch what changes on the desk.'],
    hints:[
      ['Kaun si cheezein Ashok ki patni tak jaati hain? Tumhara kangan aur kisi ka phool nahi.','Which things lead to Ashok’s wife? Not your own bangle, and not a flower someone sent.'],
      ['Chaawal waali photo, seat ki slip, phone ka register, aur chaabi 19.','The rice photo, the seat slip, the phone register, and key 19.']],
    play:{type:'c14_paani',tall:true,need:4,
      cups:{you:['Tum','You'],her:['Philo','Philo']},
      drop:['Yahaan rakho','Put it here'],
      items:[
        {id:'rice',ok:true,ring:1,t:['Shaadi ki photo','Wedding photo'],say:['Philo|Kisi ki shaadi ki photo hai, madam. Achhi hai.','Philo|It is somebody’s wedding photo, madam. It is a nice one.']},
        {id:'kangan',free:true,t:['Tumhara kangan','Your bangle'],say:['Philo|Woh toh aapka hai, madam. Main roz sochti thi, aap kab poochhengi.','Philo|That is yours, madam. Every day I wondered when you would ask.']},
        {id:'seat',ok:true,ring:2,t:['Seat ki slip','The seat slip'],say:['Philo|Ek kursi khaali rahe toh kisi ka kya jaata hai, madam?','Philo|What harm does one empty chair do, madam?']},
        {id:'phool',t:['Laal phool','A red flower'],say:['Philo|Judge Sahab ne aapke liye bheja tha. Aap nahi thin, toh maine paani mein rakh diya.','Philo|The Judge sent it for you. You were not here, so I put it in water.']},
        {id:'phone',ok:true,ring:2,t:['Phone ka register','Phone register'],say:['Philo|Mare hue aadmi ka phone tha. Patni ko hi milna chahiye tha.','Philo|It was a dead man’s phone. It was right that his wife should have it.']},
        {id:'chaabi',ok:true,ring:3,t:['Chaabi 19','Key 19'],say:['Philo kuch nahi kehti. Ek boond mez par gir jaati hai.','Philo says nothing. A single drop falls on the desk.']}]},
    win:A(['Uski taraf dekho','Look at her'],'bolo',{quiet:true,head:['Jo sawaal usne nahi poochha','The question she didn’t ask'],learn:['Chaaron cheezein Anjali ki hain. Philo ne ek baar bhi nahi poochha ki ye tumhe kahaan se mili.','All four things are Anjali’s. Philo never once asked where you got them.']})}),

  // You catch her yourself: nobody says a word about the water, you touch it.
  S('bolo',{time:'10:51',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{draw:'c14_cups'},mood:'still',
    title:['Philo ka chehra shaant hai.','Philo’s face is calm.'],
    text:[['Philo|Aur kuch, madam?','Philo|Will there be anything else, madam?']],
    goal:['Is mez par kya shaant nahi hai? Usse chhuo.','What on this desk isn’t calm? Touch it.'],
    spots:[
      H(15,50,['Tumhara cup','Your cup'],null,{once:true,say:['Sheeshe jaisa. Poori khidki dikh rahi hai.','Flat as glass. You can see the whole window in it.']}),
      H(41,20,['Khuli diary','The open diary'],null,{once:true,say:['21:00. Mysa Sahay. Likhte waqt haath zara bhi nahi kaanpa.','21:00. Mysa Sahay. Her hand didn’t shake at all when she wrote it.']}),
      H(80,28,['Philo ka cup','Philo’s cup'],null,{once:true,set:'c14_dekha',say:['Lehrein. Mez ko kisi ne nahi chhua. Bas Philo ka haath cup par hai.','Rings. Nobody has touched the desk. Only her hand is on the cup.']})],
    actions:[
      A(['“Anjali.”','“Anjali.”'],'naam',{set:'c14_naam',if:'c14_dekha'}),
      A(['“Aapka naam kya hai?”','“What is your name?”'],'naam',{set:'c14_sawaal',if:'c14_dekha'}),
      A(['“Mrs Sawant.”','“Mrs Sawant.”'],null,{once:true,if:'c14_dekha',say:['Philo|Woh mere pati ka naam hai, madam. Mera bhi ek hai.','Philo|That is my husband’s name, madam. I have one of my own.']})]}),

  S('naam',{time:'10:52',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{art:'c14_chashma',x:60,y:34},mood:'still',
    title:['Philo chashma utaar ke rakh deti hai.','Philo takes off her glasses.'],
    text:[
      ['Philo|Ashok ke baad kisi ne is naam se nahi bulaaya.','Philo|No one has called me that since Ashok.'],
      ['Mysa|Solah saal, Philo.','Mysa|Sixteen years, Philo.'],
      ['Philo|Ji. Aap pehle bhi mujhse poochh sakti thin, madam.','Philo|Yes. You could have asked me before, madam.']],
    reveal:{key:'chautha',right:'philo',
      yes:['Tumne sahi socha tha. Phir bhi yahaan baithna aasaan nahi hai.','You were right. It doesn’t make it any easier to sit here.'],
      no:['Is naam par tumhara dhyaan hi nahi gaya. Solah saal se nahi gaya.','You never thought of her. You haven’t for sixteen years.']},
    actions:[A(['“List ke naam aap likhti thin?”','“Were you the one writing the names?”'],'confront')],
    variants:[{if:'c14_sawaal',text:[
      ['Philo|Anjali, madam. Shaadi ke din se. Kaagaz par Philomena.','Philo|Anjali, madam, since my wedding day. Philomena on paper.'],
      ['Mysa|Solah saal, Philo.','Mysa|Sixteen years, Philo.'],
      ['Philo|Ji. Aur poochha aapne aaj.','Philo|Yes. And today you asked.']]}]}),

  // Every wrong card is about today, and every answer pushes the thought one step nearer: whose hand was it, if not yours?
  S('confront',{time:'10:56',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:'c14_hercup',mood:'still',
    title:['Philo jhooth nahi bolti.','Philo doesn’t lie.'],
    goal:['Par ek baat sach nahi hai. Us par sahi kaagaz rakho.','But one thing isn’t true. Put the right paper on it.'],
    hints:[
      ['Uski lagbhag har baat sach hai. Aaj subah kaun si baat galat nikli?','Nearly everything she says is true. Which part turned out wrong this morning?'],
      ['Woh kehti hai kisi bekasoor ko nahi chhua. Batti tumse pehle kiske haath mein thi?','She says they’ve never touched an innocent person. Whose hands was the lamp in before yours?']],
    play:{type:'confront',quiet:true,who:'philo',lie:2,art:{draw:'c14_cups',alone:true},
      lines:[
        {t:['Solah saal aapki diary likhi hai, madam. Ek din bhi der se nahi aayi.','I have kept your diary for sixteen years, madam. I was never once late.'],press:['Philo|Har 3 June ko aadhe din ki chhutti leti thi. Aapne kabhi wajah nahi poochhi.','Philo|I took a half day every 3 June. You never asked me why.']},
        {t:['Naam main likhti thi. Teeno haan bolte the. Mugdha bhejti thi.','I wrote the names. The other three said yes. Mugdha sent them.'],press:['Philo|Meri haan hamesha aakhri hoti thi, madam. Sabse zyada main hi sochti thi.','Philo|Mine was always the last yes, madam. I was the one who thought about it longest.']},
        {t:['Par hum sirf unka naam likhte hain jinhone sach dabaya. Kisi bekasoor ko humne kabhi chhua tak nahi.','But we only write down people who buried the truth. We have never so much as touched an innocent person.'],press:['Philo|Galti Kunal jaise log karte hain, madam. Main har cheez do baar dekhti hoon.','Philo|It is people like Kunal who make mistakes, madam. I check everything twice.']},
        {t:['Aapki baari aaj nau baje hai. Jagah aur waqt maine khud chune hain.','Your turn is at nine tonight. I chose the place and the time myself.'],press:['Philo|Nau hi kyun, ye aapke apne phone mein likha hai. Papa ki chat mein.','Philo|Why nine? It is written in your own phone. In the chat with your father.']}],
      cards:['aaj','pench','slip','msgP'],proof:'slip',
      wrong:{
        aaj:['Philo|Haan, aapka naam hai. Aap bekasoor hain, madam?','Philo|Yes, that is your name. Are you innocent, madam?'],
        pench:['Philo|Datta ne khola tha. Aapke haath ke liye, madam. Kisi aur ke haath ke liye nahi.','Philo|Datta opened it. For your hand, madam. Nobody else’s hand.'],
        msgP:['Philo|“Seedha court mein.” Maine yahi likha tha, madam. Yahi hua hoga.','Philo|“Straight to court.” That is what I wrote, madam. That is what will have happened.'],
        slip:['Philo|Ye kis cheez ki slip hai, madam?','Philo|What is that a slip for, madam?']},
      miss:['Philo paani ka ek ghoont leti hai. “Aur kuch, madam?”','Philo takes a sip of water. “Anything else, madam?”'],
      win:[
        ['Mysa|07:10. Dadar. Sign, Mrs Sahay. Maa ne mujhse poochha, “Jala ke dekh loon?”','Mysa|07:10. Dadar. Signed, Mrs Sahay. My mother asked me, “Shall I switch it on?”'],
        ['Philo|Ghar? Use toh seedha court jaana tha. Maine… maine dekha nahi, madam.','Philo|Your home? It was to go straight to court. I… I did not see, madam.']]},
    win:A(['Slip mez par chhod do','Leave the slip on the desk'],'teesra',{quiet:true,head:['Ek haath jo diary mein nahi tha','A hand that wasn’t in the diary'],learn:['Batti tumhare haath ke liye bani thi. Raaste mein Maa ka haath aa gaya. Philo ne ye kahin nahi likha tha.','The lamp was made for your hand. Maa’s hand got there first. Philo had not written that down anywhere.']})}),

  // The heart of the season, in three breaths: her own words, your question, her answer. Then the water changes cups.
  S('teesra',{time:'10:58',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{draw:'c14_cups',alone:true,after:true},mood:'still',
    title:['Paani ab bhi beh raha hai.','The water is still running.'],
    text:[['Philo|Maa ji ne… haath lagaaya tha?','Philo|Maa ji… did she touch it?']],
    goal:['Ye pehla sawaal hai jiska jawaab Philo ko nahi pata.','It’s the first thing she’s ever asked you without knowing the answer.'],
    actions:[
      A(['“Mahim mein Kunal ne bhi yahi kaha tha.”','“That’s what Kunal said at Mahim.”'],'teesra',{set:'c14_bola'}),
      A(['“Maa theek hain.” Apna rumaal uski taraf badhao','“Maa’s all right.” Hold out your handkerchief'],'teesra',{set:'c14_rumaal'})],
    variants:[
      {if:'c14_bola',time:'10:59',title:['Philo apne hi lafz sunti hai.','Philo hears her own words.'],
        text:[['Philo|Ji. “Maine dekha nahi.” Theek yahi. Us din main darwaze ke bahar se sun rahi thi.','Philo|Yes. “I did not see.” Exactly that. I was listening from outside the door that day.']]},
      {if:'c14_rumaal',time:'10:59',title:['Philo apne hi lafz sunti hai.','Philo hears her own words.'],
        text:[['Philo|“Maine dekha nahi.” Ye toh Kunal ji ne kaha tha, madam. Us din main darwaze ke bahar se sun rahi thi.','Philo|“I did not see.” That is what Mr Kunal said, madam. I was listening from outside the door that day.']]},
      {if:{any:['c14_bola','c14_rumaal']},
        goal:['Ek baat tumne solah saal mein kabhi nahi poochhi.','There’s one thing you haven’t asked her in sixteen years.'],
        actions:[A(['“Phir aap mere hi paas kaam karne kyun aayin?”','“Then why did you come to work for me, of all people?”'],'teesra',{set:'c14_kyun'})]},
      {if:'c14_kyun',time:'11:00',art:{draw:'c14_cups',mine:true},title:['Interview, 2012','The interview, 2012'],
        text:[
          ['Philo|Us din aapne mujhe darwaze par rok diya tha. Socha, andar baithungi toh kabhi toh poochhengi, main kaun hoon.','Philo|That day you stopped me at the door. I thought, if I am inside, one day you will ask who I am.'],
          ['Philo|Interview mein aapne do sawaal kiye. “Typing aati hai?” “Kal se aa sakti hain?”','Philo|At the interview you asked two questions. “Can you type?” “Can you start tomorrow?”'],
          ['Philo|Teesre ka main solah saal se wait kar rahi hoon.','Philo|I have waited sixteen years for the third.']],
        goal:['Ab kis cup mein lehar hai? Chhuo.','Whose cup is trembling now? Touch it.'],
        spots:[
          H(15,50,['Tumhara cup','Your cup'],null,{once:true,if:'c14_sawaal',set:'c14_mera',say:['Tumhara. Pehli baar.\nPhilo|Teesra aaj aaya, madam. 10:51 par. Maine diary mein likh liya hai.','Yours. For the first time.\nPhilo|The third one came today, madam. At 10:51. I have put it in the diary.']}),
          H(15,50,['Tumhara cup','Your cup'],null,{once:true,unless:'c14_sawaal',set:'c14_mera',say:['Tumhara. Pehli baar.\nPhilo|Aaj bhi nahi aaya, madam. Aapne mera naam bataya. Poochha nahi.','Yours. For the first time.\nPhilo|It did not come today either, madam. You told me my name. You did not ask.']}),
          H(80,28,['Philo ka cup','Philo’s cup'],null,{once:true,say:['Sheeshe jaisa. Ab isme poori khidki dikh rahi hai.','Flat as glass. Now this one has the whole window in it.']})],
        actions:[A(['Cup se haath hata lo','Take your hand off the cup'],'gina',{if:'c14_mera'})]}]}),

  S('gina',{time:'11:03',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{art:'view14_2',x:16,y:36,zoom:1.7},mood:'tense',
    title:['Haath phir seedhe ho gaye.','Her hands are steady again.'],
    text:[mop,noName,chairNight],
    goal:['Jo solah saal mein nahi poochha, ab poochho.','Ask what you haven’t asked in sixteen years.'],
    actions:[
      A(['“Mere peeche aur kya kya kiya?”','“What else did you do behind my back?”'],null,{once:true,unless:'c8_jhooth',say:['Philo|Aapki almari se ek sheet li. Datta ko 17:39 par likha, “Office se kuch nahi. Vakeel chup hai.” Aur gali mein seedhi girayi. Woh galti se, madam.','Philo|I took a sheet from your cupboard. I wrote to Datta at 17:39, “Nothing from the office. Lawyer’s quiet.” And I knocked over the ladder in the lane. That one was an accident, madam.']}),
      A(['“Mere peeche aur kya kya kiya?”','“What else did you do behind my back?”'],null,{once:true,if:['c8_jhooth',{not:'c8_parking'}],say:['Philo|Aapki almari se ek sheet li. Datta ko 17:39 par likha, “Register main gate se. Office se pakka.” Aur gali mein seedhi girayi. Woh galti se, madam.','Philo|I took a sheet from your cupboard. I wrote to Datta at 17:39, “Register, main gate. Office confirms.” And I knocked over the ladder in the lane. That one was an accident, madam.']}),
      A(['“Mere peeche aur kya kya kiya?”','“What else did you do behind my back?”'],null,{once:true,if:['c8_jhooth','c8_parking'],say:['Philo|Aapki almari se ek sheet li. Datta ko 17:39 par likha, “Register parking se. Office se pakka.” Aur gali mein seedhi girayi. Woh galti se, madam.','Philo|I took a sheet from your cupboard. I wrote to Datta at 17:39, “Register, parking. Office confirms.” And I knocked over the ladder in the lane. That one was an accident, madam.']}),
      A(['“Mere cup mein kya tha?”','“What was in my cup?”'],null,{once:true,if:'c14_napiya',say:['Philo tumhara cup uthaati hai aur poora pee jaati hai.\nPhilo|Paani, madam.','Philo picks up your cup and drinks all of it.\nPhilo|Water, madam.']}),
      A(['“Maine aaj bhi pee liya.”','“I drank it. Even today.”'],null,{once:true,if:'c14_piya',say:['Philo|Ji. Solah saal mein aapne ek baar bhi cup ke andar nahi dekha.','Philo|Yes. In sixteen years you have not once looked inside the cup.']}),
      ...whyMe.map(([cond,say]) => A(['“Kursi mujhe kyun? Jhooth toh maine bhi bole hain.”','“Why me? I’ve told lies too.”'],null,{once:true,if:cond,say})),
      A(['“Kaun si kursi? Kis liye?”','“What chair? For what?”'],'offer',{note:'offer'})],
    variants:[
      {if:'c14_rumaal',text:[mopYours,noName,chairNight]},
      {if:'DOCTOR',text:[mop,wadhwa,chairNight]},
      {if:['DOCTOR','c14_rumaal'],text:[mopYours,wadhwa,chairNight]},
      {if:'WADHWA_DEAD',text:[mop,wadhwaDead,chairNight]},
      {if:['WADHWA_DEAD','c14_rumaal'],text:[mopYours,wadhwaDead,chairNight]}]}),

  S('offer',{time:'11:05',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],art:{paper:offer},mood:'tense',sfx:'paper',
    title:['Teesra raasta bahut aasaan hai.','The third road is very easy.'],
    text:[
      ['Mysa|Aap pakdi gayi hain, Philo.','Mysa|You’ve been caught, Philo.'],
      ['Philo|Ji. Akeli kyun jaaun, madam?','Philo|Yes. Why should I go alone, madam?'],
      ['Philo|Agle pandrah naam ledger mein hain. Padh lijiye. Aap toh vakeel hain.','Philo|The next fifteen names are in the ledger. Do read it. You are a lawyer.']],
    goal:['Teesre raaste ki asli keemat kis line mein chhupi hai?','Which line hides the real price of the third road?'],
    hints:[
      ['Teesre raaste mein tumhe kya milta hai? Aur kisi aur ka kya jaata hai?','What do you get on the third road? And what does somebody else lose?'],
      ['Neeche likha hai ki panne 31 se 45 kinke hain. Ab woh line dhoondho jo unke baare mein hai.','The bottom of the sheet says who pages 31 to 45 belong to. Find the line about them.']],
    play:{type:'line',paper:offer,desk:{art:'view14_2',x:30,y:92,zoom:1.7},ok:[6],
      why:{1:['Ye pehle raaste ki keemat hai. Taaliyaan.','That’s the price of the first road. The applause.'],3:['Ye doosre raaste ki keemat hai. Tumhare jhooth, sabke saamne.','That’s the price of the second road. Your lies, in public.'],5:['Ye tumhara fayda hai. Keemat koi aur dega.','That’s what you gain. Somebody else pays.'],4:['Itna sasta? Ek shabd? Aage padho.','That cheap? One word? Keep reading.']},
      miss:['Ye baaki do raaston ki baat hai. Teesre ko dekho.','That’s about the other two roads. Look at the third.']},
    win:A(['Kaagaz file mein rakho','Put the sheet in your file'],'naamlikho',{learn:['“Haazir” bola toh tum bach jaogi, aur pandrah logon par maut ki tareekh lag jaayegi. Baaki do raaste ledger police tak pahunchaate hain.','Say “Present” and you live, and fifteen people get a date to die. The other two roads get the ledger to the police.']})}),

  S('naamlikho',{time:'11:09',place:['Fort  /  Philo ki mez','Fort  /  Philo’s desk'],mood:'still',
    art:{paper:{style:'form c14-form',head:['Statement, 9 March','Statement, 9 March'],lines:[['Naam: ....................','Name: ....................'],['Kaam: Adv. Sahay ka office','Work: Adv. Sahay’s office'],['Kab se: 2012','Since: 2012'],['Maine naam likhe.','I wrote the names.']],mark:[0]}},
    title:['Naam ki jagah khaali hai.','The space for her name is empty.'],
    text:[
      ['Kulkarni subah se darwaze ke bahar baithi thi. Ab woh likh rahi hai.','Kulkarni has been sitting outside the door all morning. Now she’s writing.'],
      ['Kulkarni|Naam ke bina ye court mein nahi tikega. Kya likhun, madam? Philomena ya Anjali?','Kulkarni|Without a name it won’t hold up in court. What do I put, ma’am? Philomena or Anjali?']],
    goal:['Kulkarni tumse poochh rahi hai. Philo se nahi.','Kulkarni is asking you. Not Philo.'],
    actions:[
      A(['“Mujhse mat poochho. Unse poochho.”','“Don’t ask me. Ask her.”'],'jaana',{set:'c14_khaali',bond:{philo:1},toast:['Philo ko ye yaad rahega.','Philo will remember this.']}),
      A(['“Anjali Sawant. Ashok ne yahi likha tha.”','“Anjali Sawant. That’s what Ashok wrote.”'],'jaana',{set:'c14_likha',toast:['Philo ko ye yaad rahega.','Philo will remember this.']})]}),

  // She leaves. Her diary is still open, and this morning every page after tonight was blank.
  S('jaana',{time:'11:14',place:['Fort  /  Tumhara office','Fort  /  Your office'],art:{art:'view14_2',x:76,y:78,zoom:1.45,tint:'cold'},mood:'still',
    title:['Aaj pehli baar woh tumse pehle nikal rahi hai.','For the first time, she leaves before you do.'],
    text:[
      ['Philo|Naam ki line shaam tak khaali rehne dijiye. Main khud bolungi.','Philo|Leave that line empty until this evening. I will say it myself.'],
      ['Woh apne baalon ka clip tumhari hatheli par rakhti hai.','She puts her own hair clip in your palm.'],
      ['Philo|Shaam ko baal baandh lijiyega. Nau baje sab aapka chehra dekhenge.','Philo|Do tie your hair back this evening. At nine they will all be looking at your face.']],
    spots:[
      H(56,58,['Chaabiyon ki tashtari','The dish of keys'],null,{secret:true,once:true,say:['Chaabi 19 ab yahaan nahi hai. Philo saath le gayi.','Key 19 isn’t here any more. Philo has taken it with her.']}),
      H(16,72,['Mez ka kona','The corner of the desk'],null,{secret:true,once:true,if:'c14_rumaal',say:['Tumhara rumaal. Kone se kona mila ke rakha hai. Abhi bhi geela hai.','Your handkerchief. Folded corner to corner. Still wet.']})],
    actions:[A(['Haath band karo','Close your hand'],'jaana',{set:'c14_gayi'})],
    variants:[
      {if:'c14_likha',text:[
        ['Philo|Ashok se toh poochh liya aapne, madam. Mujhse nahi.','Philo|You asked Ashok, madam. You did not ask me.'],
        ['Woh apne baalon ka clip tumhari hatheli par rakhti hai.','She puts her own hair clip in your palm.'],
        ['Philo|Shaam ko baal baandh lijiyega. Nau baje sab aapka chehra dekhenge.','Philo|Do tie your hair back this evening. At nine they will all be looking at your face.']]},
      {if:'c14_gayi',time:'11:16',title:['Uski diary ab bhi khuli hai.','Her diary is still open.'],
        art:{paper:today(['10:51. Madam ne mera naam bataya','10:51. Madam told me my name'])},
        text:[['Subah isme 21:00 ke baad har panna khaali tha.','This morning every page after 21:00 was blank.']],
        goal:['Kone se panna palto.','Turn the page by its corner.'],
        spots:[H(91,88,['Agla panna','Next page'],'jaana',{set:'c14_palta'})],actions:[]},
      {if:['c14_gayi','c14_sawaal'],art:{paper:today(['10:51. Madam ne mera naam poochha','10:51. Madam asked my name'])}},
      {if:'c14_palta',sfx:'paper',title:['Kal ka panna','Tomorrow’s page'],goal:null,spots:[],
        art:{paper:tomorrow([['10:00. Kalkatte waale','10:00. The Calcutta people'],['- P','- P']])},
        text:[['Ye usne kab likha, tumne dekha nahi.','She must have written it just now. You didn’t see.']],
        actions:[A(['Diary band karo','Close the diary'],'kunal')]},
      {if:['c14_palta','c14_naam','c14_likha'],
        art:{paper:tomorrow([['.','.'],[' ',' ']])},
        text:[['Khaali. Bas syaahi ka ek nishaan, jahan pen ruka aur phir uth gaya.','Blank. Only a dot of ink, where a pen stopped and was lifted again.']]}]}),

  S('kunal',{time:'11:40',place:['Phone  /  Kunal','Phone  /  Kunal'],art:{art:'phoneMysa',x:55,y:45,zoom:1.2},mood:'quiet',sfx:'buzz',
    title:['Kunal ko khabar mil gayi.','Kunal has heard.'],
    goal:['Kunal ko kya bataogi?','What do you tell Kunal?'],
    play:{type:'chat',with:'kunal',head:['Kunal','Kunal'],wait:900,lines:[
      ['Kunal|police ka phone tha. mahim waale ki patni mil gayi','Kunal|police called. they found the mahim guy’s wife'],
      ['Mysa|Haan.','Mysa|Yes.'],
      ['Kunal|main usse kabhi mila hoon kya 😂','Kunal|have i ever met her 😂']]},
    actions:[
      A(['“Har baar. Bahar waali mez. Tera time wahi likhti thi.”','“Every time. The front desk. She booked you in.”'],null,{once:true,set:'c14_k1',unless:'c14_k1',say:['Kunal|usne mujhe har baar paani diya tha','Kunal|she gave me water every single time']}),
      A(['“Baad mein bataungi. Aaj nahi.”','“I’ll tell you later. Not today.”'],'p3',{unless:'c14_k1'}),
      A(['Phone rakh do','Put the phone down'],'p3',{if:'c14_k1'})],
    variants:[
      {if:'KUNAL_SAFE',play:{type:'chat',with:'kunal',head:['Kunal','Kunal'],wait:900,lines:[
        ['Kunal|police ka phone tha. mahim waale ki patni mil gayi','Kunal|police called. they found the mahim guy’s wife'],
        ['Mysa|Haan.','Mysa|Yes.'],
        ['Kunal|maine toh ab tak kuch likh ke bhi nahi diya 😂','Kunal|and i still haven’t written anything down 😂'],
        ['Kunal|main usse kabhi mila hoon kya','Kunal|have i ever met her']]}},
      {if:'KUNAL_HURT',title:['Kunal ke phone par koi aur','Somebody else on Kunal’s phone'],place:['Phone  /  Kunal, hospital se','Phone  /  Kunal, from the hospital'],
        goal:['Phone Seema ke haath mein hai. Kunal sun raha hai. Kya kahogi?','Seema has the phone. Kunal is listening. What do you say?'],
        play:{type:'chat',with:'seema',head:['Kunal','Kunal'],wait:900,lines:[
          ['Seema|madam main seema. phone main pakde hoon, woh sun raha hai','Seema|madam its seema. im holding the phone, he’s listening'],
          ['Seema|mahim waale ki patni mil gayi kya. woh roz yahi poochhta hai','Seema|did they find the mahim man’s wife. he asks that every single day'],
          ['Mysa|Haan. Mil gayi.','Mysa|Yes. They found her.']]},
        actions:[
          A(['“Kunal, tu use har baar mila hai. Bahar waali mez.”','“Kunal, you’ve met her every time. The front desk.”'],null,{once:true,set:'c14_k1',unless:'c14_k1',say:['Seema|ruko madam, woh khud likh raha hai\nKunal|har baar paani deti hai','Seema|wait madam, he’s typing it himself\nKunal|she always gives me water']}),
          A(['“Baad mein bataungi. Aaj nahi.”','“I’ll tell you later. Not today.”'],'p3',{unless:'c14_k1'}),
          A(['Phone rakh do','Put the phone down'],'p3',{if:'c14_k1'})]}]}),

  // ───────────── 3 · Teen thaali
  S('p3',{part:3,at:2,time:'13:50',art:'objP0803',mood:'quiet',
    jump:['Do baje, ghar par','Two o’clock, at home'],title:['Teen thaali','Three plates'],
    ask:['Aaj raat ke baad kya hai?','What comes after tonight?'],
    text:[
      ['Raat 21:00 mein saat ghante. Kadam ke log court mein doosri cheez dhoondh rahe hain. Abhi tak kuch nahi mila.','Seven hours to 21:00. Kadam’s people are searching the court for a second one. Nothing so far.'],
      ['Maa|Khaane aa ja. Jo aadmi roz neeche khada rehta hai, use bhi le aa.','Maa|Come and eat. And bring that man who’s always standing downstairs.'],
      ['Neeche do aadmi khade rehte hain. Maa ko dono chahiye the.','Two men stand downstairs. Maa meant both.']],
    actions:[A(['Dono ko upar bulao','Call them both up'],'ghanti')],
    variants:[
      {if:'c14_parchi',text:[
        ['Raat 21:00 mein saat ghante. Batti court pahunch gayi. Slip kisi ne padhi ya nahi, koi nahi bata raha.','Seven hours to 21:00. The lamp is at the court. Nobody will say if your slip has been read.'],
        ['Maa|Khaane aa ja. Jo aadmi roz neeche khada rehta hai, use bhi le aa.','Maa|Come and eat. And bring that man who’s always standing downstairs.'],
        ['Neeche do aadmi khade rehte hain. Maa ko dono chahiye the.','Two men stand downstairs. Maa meant both.']]},
      {if:'c14_taala',text:[
        ['Raat 21:00 mein saat ghante. Batti tumhari almaari mein band hai. Chaabi tumhari jeb mein.','Seven hours to 21:00. The lamp is locked in your cupboard. The key is in your pocket.'],
        ['Maa|Khaane aa ja. Jo aadmi roz neeche khada rehta hai, use bhi le aa.','Maa|Come and eat. And bring that man who’s always standing downstairs.'],
        ['Neeche do aadmi khade rehte hain. Maa ko dono chahiye the.','Two men stand downstairs. Maa meant both.']]}]}),

  S('ghanti',{time:'13:56',place:['Dadar  /  Darwaze par','Dadar  /  At the door'],art:{art:'view12_1',x:97,y:46,zoom:1.35,tint:'dawn'},mood:'quiet',sfx:'bell',
    title:['Do mehmaan. Ek khaake aaya hai.','Two guests. One has already eaten.'],
    text:[
      ['Maa|Aap hi teen line waale hain? Khaana khaya?','Maa|Are you the three-line man? Have you eaten?'],
      ['Kadam|13:56. Kha ke aaya. Beti ne khilaya.','Kadam|13:56. I’ve eaten. My daughter fed me.'],
      ['Maa|Kitni roti?','Maa|How many rotis?'],
      ['Kadam|Teen.','Kadam|Three.'],
      ['Maa|Chauthi main gin leti hoon. Baitho.','Maa|I’ll count the fourth. Sit.']],
    actions:[A(['Chimta uthao','Pick up the tongs'],'roti')]}),

  S('roti',{time:'13:58',place:['Dadar  /  Rasoi','Dadar  /  Kitchen'],art:{draw:'c14_roti'},mood:'quiet',
    title:['Phoolte hi palatna hai.','Turn it the moment it puffs up.'],
    text:[
      ['Maa|Tu palat. Main inse baat kar rahi hoon.','Maa|You turn it. I’m talking to him.'],
      ['Abhishek|Star dene ke liye main ready hoon.','Abhishek|I’m ready with the stars.']],
    goal:['Roti poori phoole, tab palto.','Turn the roti when it’s fully puffed.'],
    hints:[['Kinaare se bhaap nikle, tab.','When steam comes out at the edge.'],['Jab nishaan beech waale hisse mein ho, tab dabao.','Press when the marker is in the middle part.']],
    play:{type:'beat',zone:[.42,.6],label:['Roti phool rahi hai','The roti is puffing up'],button:['Palto','Turn it'],miss:['Maa|Itni jaldi kya hai? Kahin jaana hai?','Maa|What’s the rush? Got somewhere to be?']},
    win:A(['Khaane baitho','Sit down to eat'],'photo',{head:['Paanch star','Five stars'],learn:['Phooli hui roti Kadam ki plate mein gayi. Unhone kaha tha kha ke aaya hoon. Maa ne suna hi nahi.','The good one went on Kadam’s plate. He’d said he had eaten. Maa simply didn’t hear it.']})}),

  S('photo',{time:'14:00',place:['Dadar  /  Khaane ki mez','Dadar  /  Dining table'],art:{art:'plate',x:40,y:55,zoom:1.1},mood:'quiet',sfx:'buzz',
    title:['Woh saamne baitha hai. Phir bhi message.','He’s sitting right there. He texts anyway.'],
    goal:['Usse jawaab do. Phone par.','Answer him. On the phone.'],
    play:{type:'chat',with:'abhishek',head:['Abhishek','Abhishek'],wait:900,lines:[
      ['Abhishek|Aunty ne poochha kamaata kya hoon. Maine bola, neend.','Abhishek|Aunty asked what I earn. I said, sleep.'],
      ['Abhishek|Lock-up mein poori raat soya tha. Do star. Machhar.','Abhishek|I slept all night in the lock-up. Two stars. Mosquitoes.'],
      ['Abhishek|Tumne khaya, Vakeel sahiba?','Abhishek|Have you eaten, Vakeel sahiba?']]},
    actions:[
      A(['“Kha rahi hoon. Saamne dekho.”','“I’m eating. Look up.”'],'kal'),
      A(['“Nahi. Kisi ne meri roti le li.”','“No. Somebody took my roti.”'],'kal',{set:'c14_roti'})],
    variants:[{if:'EARLY11',play:{type:'chat',with:'abhishek',head:['Abhishek','Abhishek'],wait:900,lines:[
      ['Abhishek|Aunty ne poochha kamaata kya hoon. Maine bola, neend.','Abhishek|Aunty asked what I earn. I said, sleep.'],
      ['Abhishek|Lock-up mein shuru hi ki thi, tumne chhudwa liya. Ek star.','Abhishek|I’d just got started in the lock-up when you got me out. One star.'],
      ['Abhishek|Tumne khaya, Vakeel sahiba?','Abhishek|Have you eaten, Vakeel sahiba?']]}}]}),

  S('kal',{time:'14:20',place:['Dadar  /  Khaane ki mez','Dadar  /  Dining table'],art:{art:'morning',x:88,y:58,zoom:1.3},mood:'quiet',
    title:['Maa ne deewar ki taraf munh kar liya.','Maa has turned to face the wall.'],
    text:[
      ['Abhishek sach mein saamne dekhta hai. Maa itni jaldi munh pherti hain ki woh hans padta hai.','Abhishek really does look up. Maa turns away so fast that he laughs.'],
      ['Abhishek|Aaj ke baad kya karogi, Mysa?','Abhishek|What will you do after today, Mysa?'],
      ['Do hafte se “Vakeel sahiba”. Aaj pehli baar naam.','Two weeks of “Vakeel sahiba”. Your name, for the first time.'],
      ['Abhishek|Kal do baje main khud aaun?','Abhishek|Tomorrow at two. Can I come on my own?']],
    goal:['Dono phone ulte pade hain. Kya kahogi?','Both phones are face down. What do you say?'],
    actions:[
      A(['“Kal do baje. Bill main dungi.”','“Tomorrow at two. I’m paying.”'],'p4',{set:'c14_kal',bond:{abhishek:1},toast:['Abhishek kal do baje aayega.','Abhishek will be there at two tomorrow.']}),
      A(['“Aaj mujhse waada mat maango, Abhishek.”','“Don’t ask me for a promise today, Abhishek.”'],'p4',{set:'c14_na',toast:['Usne apni plate khud dho ke rakh di.','He washed his own plate and put it away.']})],
    variants:[{if:'c14_roti',text:[
      ['Abhishek aadhi roti tumhari plate mein rakhta hai. Maa itni jaldi munh pherti hain ki woh hans padta hai.','Abhishek puts half his roti on your plate. Maa turns away so fast that he laughs.'],
      ['Abhishek|Aaj ke baad kya karogi, Mysa?','Abhishek|What will you do after today, Mysa?'],
      ['Do hafte se “Vakeel sahiba”. Aaj pehli baar naam.','Two weeks of “Vakeel sahiba”. Your name, for the first time.'],
      ['Abhishek|Kal do baje main khud aaun?','Abhishek|Tomorrow at two. Can I come on my own?']]}]}),

  // ───────────── 4 · Papa ki diary
  S('p4',{part:4,at:3,time:'15:06',art:{art:'chair',x:60,y:50,zoom:1.05},mood:'still',
    jump:['Neeli syaahi','Blue ink'],title:['Papa ki aakhri diary','Papa’s last diary'],
    ask:['Kya Papa ne tumhare khilaaf likha tha?','Did Papa write against you?'],
    text:[
      ['Maa ek moti diary tumhare haath par rakhti hain. Asli waali.','Maa puts a thick diary in your hands. The real one.'],
      ['2020 mein ye tumhare office gayi thi, type hone. Type Philo ne ki thi.','In 2020 it went to your office to be typed up. Philo typed it.'],
      ['Maa|Jahan woh ruke the, wahin se padh.','Maa|Read from where he stopped.']],
    actions:[A(['Aakhri panna kholo','Open the last page'],'panna')]}),

  S('panna',{time:'15:08',place:['Dadar  /  Papa ka kamra','Dadar  /  Papa’s room'],art:{paper:page},mood:'tense',sfx:'paper',
    title:['Aakhri naam tumhara hai.','The last name is yours.'],
    text:[
      ['Mysa|Maa… Papa ne mujh par case likha tha?','Mysa|Maa… did Papa write a case against me?'],
      ['Maa|Dhyaan se padh. Tu vakeel hai ki nahi?','Maa|Read it properly. Are you a lawyer or not?'],
      ['Papa 23 February 2015 ko chale gaye the.','Papa died on 23 February 2015.']],
    goal:['Papa ne khud kya likha tha? Sirf unki teen lines chhuo.','What did Papa write himself? Touch only his three lines.'],
    hints:[
      ['Panne ko door se dekho. Syaahi ek jaisi nahi hai.','Look at the page from a distance. The ink isn’t all the same.'],
      ['Kaali likhaai par saal likha hai. Papa tab the?','There’s a year on the black writing. Was Papa still here?']],
    play:{type:'line',paper:page,desk:{art:'chair',x:20,y:88,zoom:1.7},ok:[0,1,2],need:3,
      why:{3:['2020. Tab Papa ko gaye paanch saal ho chuke the.','2020. He’d been gone five years by then.'],4:['Daksh ka case 2016 ka hai. Papa ne dekha hi nahi.','Daksh’s case was in 2016. Papa never saw it.'],5:['Kaali, moti likhaai. Ye Papa ka haath nahi hai.','Thick black writing. That isn’t Papa’s hand.']},
      miss:['Ye unki likhaai nahi hai.','That isn’t his writing.']},
    win:A(['Maa se poochho','Ask Maa'],'kyun',{note:'diary',learn:['Papa ne teen log likhe: Ashok, ek bachcha, aur “Meri beti”. Case waali list paanch saal baad kisi aur ne jodi. Court Room 6 yahin se bana.','Papa wrote down three people: Ashok, a baby, and “My daughter”. Someone else added the charges five years later. That’s how Court Room 6 began.']})}),

  S('kyun',{time:'15:20',place:['Dadar  /  Papa ka kamra','Dadar  /  Papa’s room'],art:{art:'album',x:70,y:32,zoom:1.35},mood:'still',
    title:['“Teen logon mein main kyun?”','“Why am I one of the three?”'],
    text:[['Maa|Ashok. Teen din ka ek bachcha. Aur tu. Bata, teenon mein kya ek jaisa hai?','Maa|Ashok. A three-day-old baby. And you. Tell me, what’s the same about all three?']],
    goal:['Maa ko jawaab do.','Give Maa an answer.'],
    actions:[
      A(['“Teenon ne kuch galat kiya.”','“We all did something wrong.”'],null,{once:true,unless:'c14_q1',say:['Maa|Teen din ke bachche ne?','Maa|A three-day-old baby?']}),
      A(['“Teenon ke saath kuch bura hua.”','“Something bad happened to all three.”'],null,{once:true,set:'c14_q1',say:['Maa|Pehli jeet ki raat tu khaate khaate so gayi. Haath mein pen tha. Main lene lagi toh neend mein boli, agla sawaal likhne do.','Maa|The night of your first win you fell asleep at dinner, pen in hand. I went to take it and you said in your sleep, let me write the next question.']}),
      A(['“Papa ko mujhse sharam aati thi?”','“Was Papa ashamed of me?”'],null,{once:true,if:'c14_q1',set:'c14_q2',say:['Maa|Sharam? Darr gaye the. Bole, hamari beti ke saath bhi kuch hua hai. Usne ab tak bataya nahi.','Maa|Ashamed? He was frightened. He said, something’s happened to our girl too. She just hasn’t told us.']}),
      A(['Panna palto','Turn the page over'],'waada',{if:['c14_q1','c14_q2']})]}),

  S('waada',{time:'15:31',place:['Dadar  /  Papa ka kamra','Dadar  /  Papa’s room'],art:{paper:{style:'diary c14-papa',hand:true,lines:[['Vakeel sahab,','Vakeel sahab,'],['………','………']]}},mood:'still',
    title:['Peeche ki line kisi ne chhupa di hai.','Someone has covered up the line on the back.'],
    text:[['Neeli syaahi ke upar pencil ghisi hui hai. Type ki hui copy mein ye panna tha hi nahi.','Someone has shaded over the blue ink in pencil. This page wasn’t in the typed copy at all.']],
    goal:['Pencil ko ungli se ragad ke mitao. Papa ki line padho.','Rub the pencil away with your finger. Read Papa’s line.'],
    hints:[['Ungli rakho aur kaagaz par ragdo.','Put your finger on the paper and rub.'],['Teeno line poori saaf karo.','Clear all three lines completely.']],
    play:{type:'redact',desk:{art:'chair',x:20,y:88,zoom:1.7},paper:{style:'diary c14-papa',hand:true,lines:[
      ['Vakeel sahab,','Vakeel sahab,'],
      ['jis din tum kisi witness ka','the day you ask a witness'],
      ['naam poochhogi,','their name,'],
      ['us din main court aaunga.','I’ll come to court.']]},hide:[1,2,3]},
    win:A(['Woh line zor se padho','Read the line out loud'],'awaaz',{quiet:true,note:'vaada',head:['Papa ka vaada','Papa’s promise'],learn:['Philo ne ye line pencil se chhupayi, pen se nahi. Phir tumse baar baar ek naam maanga. Aaj subah tumne naam bataya. Poochha nahi.','Philo hid this line in pencil, not ink. Then she kept asking you for one name. This morning you told her the name. You didn’t ask.']}),
    variants:[{if:'c14_sawaal',win:A(['Woh line zor se padho','Read the line out loud'],'awaaz',{quiet:true,note:'vaada',head:['Papa ka vaada','Papa’s promise'],learn:['Philo ne ye line pencil se chhupayi, pen se nahi. Phir baar baar tumse ek naam maangti rahi. Aaj subah tumne use poochh liya.','Philo hid this line in pencil, not ink. Then she kept asking you for one name. And this morning, you asked her for it.']})}]}),

  S('awaaz',{time:'15:49',place:['Dadar  /  Papa ka kamra','Dadar  /  Papa’s room'],mood:'still',
    art:{draw:'c14_awaaz',words:['Vakeel sahab, jis din tum kisi witness ka naam poochhogi, us din main court aaunga.','Vakeel sahab, the day you ask a witness their name, I’ll come to court.']},
    title:['Papa bolte kaise the?','How did Papa sound?'],
    text:[
      ['Tum woh line teen baar padhti ho. Unki awaaz yaad nahi aati.','You read the line three times. You can’t remember his voice.'],
      ['Mysa|Maa. Papa ye kaise bolte?','Mysa|Maa. How would Papa have said this?']],
    goal:['Papa ka chashma pakde raho. Maa ko bolne do.','Hold Papa’s glasses. Let Maa say it.'],
    hints:[['Ungli rakho aur mat uthao.','Put your finger down and don’t lift it.'],['Maa ko gala saaf karne mein time lagta hai. Ruko.','Maa needs a moment to clear her throat. Wait.']],
    play:{type:'hold',sec:7,label:['Chashma pakde raho','Hold the glasses'],slip:['Maa|Ruk na. Gala toh saaf karne de.','Maa|Wait, na. Let me clear my throat.']},
    win:A(['Sir uthao. Phone baj raha hai','Lift your head. The phone is ringing'],'ghadi',{quiet:true,head:['“Vakeel sahab.”','“Vakeel sahab.”'],learn:['Bilkul Papa. Terah saal baad, isi kamre mein. Maa tumhara sir apni god mein rakh leti hain.','It’s him. Thirteen years on, in this same room. Maa pulls your head into her lap.']})}),

  S('ghadi',{time:'15:54',place:['Phone  /  Papa ki chat','Phone  /  Papa’s chat'],art:{art:'phoneMysa',x:50,y:40,zoom:1.5,tint:'cold'},mood:'tense',sfx:'buzz',
    title:['Nau baje hi kyun?','Why nine o’clock?'],
    text:[
      ['Court ka ek number teesri baar baj raha hai. Tum kaat deti ho.','A number at the court rings for the third time. You cut it off.'],
      ['Tum har raat Papa ko ek line likhti ho. Maa unka phone charge karti hain. Kholti nahi. Unka hai.','You write Papa one line every night. Maa keeps his phone charged. She never opens it. It’s his.']],
    goal:['Peeche jao. Philo ne tumhari tareekh aur waqt kis message se liye?','Go back. Which message gave Philo your date and your time?'],
    hints:[
      ['Tareekh aur waqt, dono milne chahiye. 9 March aur 21:00.','The date and the time both have to match. 9 March and 21:00.'],
      ['Papa ke jaane ke ek saal baad. Tumhari sabse badi jeet ki raat.','One year after Papa died. The night of your biggest win.']],
    play:{type:'scrub',tall:true,ok:[2],button:['Yahi message','This one'],
      frames:[
        {at:'2015',art:papa('23 February 2015, 06:10','Papa?','Papa?'),t:['23 February 2015','23 February 2015']},
        {at:'2015',art:papa('19 July 2015, 21:00','Neeche ka darwaza kholo na. Chaabi bhool gayi.','Open the door downstairs. I forgot my key.'),t:['19 July 2015, 21:00','19 July 2015, 21:00']},
        {at:'2016',art:papa('9 March 2016, 21:00','Jeet gayi, Papa. Teeno chhoot gaye.','I won, Papa. All three walked free.'),t:['9 March 2016, 21:00','9 March 2016, 21:00']},
        {at:'2020',art:papa('20 March 2020, 22:40','Aapki diary type hoke aayi. Philo ne kitne pyaar se ki hai.','Your diary came back typed. Philo took such care over it.'),t:['20 March 2020','20 March 2020']},
        {at:'2024',art:papa('9 March 2024, 08:15','Aaj Maa ne aapki pasand ki bhindi banayi. Zyada namak.','Maa made bhindi the way you like it. Too much salt.'),t:['9 March 2024, 08:15','9 March 2024, 08:15']},
        {at:'2028',art:papa('22 February 2028, 23:58','Aaj kisi ne woh padh liya jo maine bheja hi nahi tha.','Today someone read a thing I never sent.'),t:['22 February 2028','22 February 2028']}],
      why:{1:['Waqt sahi hai. Tareekh nahi.','The time is right. The date isn’t.'],4:['Tareekh sahi hai. Waqt nahi.','The date is right. The time isn’t.'],3:['Philo ka naam yahaan hai. Par na tareekh hai, na waqt.','Philo’s name is here. But not the date, and not the time.']},
      miss:['9 March aur 21:00. Dono ek hi message mein chahiye.','9 March and 21:00. You need both in one message.']},
    win:A(['Chat band karo','Close the chat'],'coat',{quiet:true,note:'jeet',learn:['Jis minute tumne Papa ko apni sabse badi jeet bataayi thi, Philo ne wahi minute tumhari maut ke liye chuna.','You told Papa about your biggest win at 21:00 on 9 March. Philo picked that same minute for you to die.']})}),

  // The same boy, the same slip, another thing from Philo. This time everyone waits for your hands.
  S('coat',{time:'17:03',place:['Dadar  /  Darwaze par','Dadar  /  At the door'],art:{art:'view05_1',x:95,y:50,zoom:1.45},mood:'tense',sfx:'bell',
    title:['Wahi ladka. Ab ek coat lekar.','The same boy. This time with a coat.'],
    text:[
      ['Court ka ladka|Aapka coat, madam. Philo madam ne kal pack kiya tha.','Court runner|Your coat, ma’am. Philo madam packed it yesterday.'],
      ['Court ka ladka|Aur batti kab aayegi? Court mein koi baar baar poochh raha hai.','Court runner|And when’s the lamp coming? Somebody at the court keeps asking.'],
      ['Chaaron log lock-up mein hain. Phir batti kaun maang raha hai?','All four are in the lock-up. So who’s asking for the lamp?']],
    goal:['Philo ne pack kiya hai. Pehenne se pehle haath se tatolo. Teen jagah.','Philo packed it. Before you put it on, feel through it. Three places.'],
    hints:[
      ['Jahan kuch chhupaya ja sakta hai: jeb, andar waali jeb, baanh.','Places you could hide something: the pocket, the inside pocket, the sleeve.'],
      ['Coat ke seene par, neeche daayin taraf, aur baayin baanh ke sire par.','At the chest of the coat, low on the right, and at the end of the left sleeve.']],
    play:{type:'search',art:{art:'view05_1',x:95,y:50,zoom:1.45},dark:false,miss:['Kapda. Bas kapda.','Cloth. Only cloth.'],finds:[
      {x:69,y:38,r:9,name:['Andar waali jeb','The inside pocket'],say:['Kuch sakht. Kaagaz ki chhoti si pudiya. Upar likha hai: “21:00. - P”','Something hard. A tiny paper packet. Written on it: “21:00. - P”'],must:true,note:'goli'},
      {x:79,y:72,r:9,name:['Daayin jeb','The right pocket'],say:['Ghar ki chaabi. Tum samjhi thi kho gayi.','Your house key. You thought you’d lost it.'],must:true},
      {x:58,y:82,r:9,name:['Baanh ka sira','The end of the sleeve'],say:['Silaai khuli hui hai.\nMaa|Ruk. Chaar taanke. Do minute.','The seam has come open.\nMaa|Wait. Four stitches. Two minutes.'],must:true},
      {x:30,y:40,r:11,name:['Maa ki safed saree','Maa’s white sari'],say:['Maa ne apni safed saree sukhne daali hai. Matlab aaj woh bhi court aa rahi hain.','Maa has hung out her white sari. So she’s coming to the court tonight as well.'],secret:true}]},
    win:A(['Goli wapas jeb mein rakho. Coat pehno','Put the tablet back. Put the coat on'],'nikli',{quiet:true,head:['BP ki ek goli','One BP tablet'],learn:['Philo har case ke din yahi rakhti thi. Jis nau baje usne tumhari maut likhi, usi nau baje ki dawai bhi rakhi.','Philo packed you one for every day in court. She put down your death for nine o’clock. She also packed your nine o’clock tablet.']}),
    variants:[
      {if:'c14_parchi',text:[
        ['Court ka ladka|Aapka coat, madam. Philo madam ne kal pack kiya tha.','Court runner|Your coat, ma’am. Philo madam packed it yesterday.'],
        ['Mysa|Batti par meri slip thi. Police ne padhi?','Mysa|My slip was on the lamp. Did the police read it?'],
        ['Court ka ladka|Slip? Maine stage par rakhi, tab toh koi slip nahi thi.','Court runner|What slip? There wasn’t one when I put it on the stage.']]},
      {if:'c14_taala',text:[
        ['Court ka ladka|Aapka coat, madam. Philo madam ne kal pack kiya tha. Aur batti stage par lag gayi.','Court runner|Your coat, ma’am. Philo madam packed it yesterday. And the lamp’s up on the stage.'],
        ['Mysa|Kaunsi batti?','Mysa|What lamp?'],
        ['Maa|Unki. Doosri chaabi se khol ke de di. Stage par tera naam hai na.','Maa|His. I used the other key and gave it to them. It’s your name on that stage, after all.']]}]}),

  S('nikli',{time:'18:14',place:['Dadar  /  Seedhiyaan','Dadar  /  The stairs'],art:{art:'view15_2',x:40,y:60,zoom:1.2},mood:'quiet',sfx:'buzz',
    title:['Chaabi daayin jeb mein hai.','The key is in your right pocket.'],
    goal:['Neeche gaadi khadi hai. Upar Maa hain.','The car is waiting downstairs. Maa is upstairs.'],
    play:{type:'chat',with:'abhishek',head:['Abhishek','Abhishek'],wait:800,lines:[
      ['Abhishek|Nikli?','Abhishek|Left yet?'],
      ['Mysa|Seedhi tak. Chaabi nahi mil rahi.','Mysa|Got to the stairs. Can’t find my key.'],
      ['Abhishek|Daayin jeb dekho.','Abhishek|Try your right pocket.'],
      ['Mysa|Wahan nahi hai.','Mysa|It’s not there.'],
      ['Abhishek|Toh wapas jao. Aunty kholengi. Horn main der se bajwaunga.','Abhishek|Then go back up. Aunty will open the door. I’ll make them wait with the horn.']]},
    actions:[
      A(['Apne hi darwaze par do baar khat khat karo','Knock twice on your own front door'],'gale'),
      A(['Seedha gaadi mein baitho','Go straight to the car'],'p5',{set:'c14_seedha'})],
    variants:[{if:'c14_kal',play:{type:'chat',with:'abhishek',head:['Abhishek','Abhishek'],wait:800,lines:[
      ['Abhishek|Nikli?','Abhishek|Left yet?'],
      ['Mysa|Seedhi tak. Chaabi nahi mil rahi.','Mysa|Got to the stairs. Can’t find my key.'],
      ['Abhishek|Daayin jeb dekho.','Abhishek|Try your right pocket.'],
      ['Mysa|Wahan nahi hai.','Mysa|It’s not there.'],
      ['Abhishek|Toh wapas jao. Aunty kholengi. Horn main der se bajwaunga.','Abhishek|Then go back up. Aunty will open the door. I’ll make them wait with the horn.'],
      ['Abhishek|Kal do baje chaabi nahi, purse laana. Bill yaad hai na.','Abhishek|Tomorrow at two, never mind the key. Bring your purse. You’re paying.']]}}]}),

  S('gale',{time:'18:17',place:['Dadar  /  Ghar ka darwaza','Dadar  /  Your front door'],art:{draw:'c14_gale'},mood:'still',sfx:'door',
    title:['Maa ne darwaza khola.','Maa opens the door.'],
    text:[
      ['Tum jeb se chaabi nikaal ke dikhati ho.','You take the key out of your pocket and show her.'],
      ['Maa|Chaabi isliye di thi ki mujhe uthna na pade.','Maa|I gave you a key so I needn’t get up.'],
      ['Phir bhi woh thoda hat ke jagah banati hain.','All the same, she moves over a little, to make room.']],
    goal:['Maa ko pakde raho, horn bajne tak.','Hold on to Maa until the horn.'],
    hints:[['Ungli rakho aur mat uthao.','Put your finger down and don’t lift it.'],['Horn bajne tak ruko.','Wait for the horn.']],
    play:{type:'hold',sec:8,label:['Pakde raho','Hold on'],slip:['Maa|Bas? Itna hi?','Maa|That’s it? That’s all I get?']},
    win:A(['Neeche jao','Go downstairs'],'p5',{quiet:true,head:['Horn baj gaya','There’s the horn'],learn:['Horn dono ne suna. Haath pehle tumne hataye.','You both heard it. You were the one who let go first.']}),
    variants:[{if:'c14_haath',text:[
      ['Maa|Chaabi isliye di thi ki mujhe uthna na pade.','Maa|I gave you a key so I needn’t get up.'],
      ['Phir bhi woh thoda hat ke jagah banati hain.','All the same, she moves over a little, to make room.'],
      ['Subah tumne unka haath rokne ke liye pakda tha. Is baar aise hi.','This morning you took her hand to stop her. This time, just because.']]}]}),

  // ───────────── 5 · Room 6
  S('p5',{part:5,at:4,time:'19:20',art:{art:'view15_1',x:14,y:30,zoom:1.06},mood:'night',
    jump:['Do ghante se kam','Less than two hours'],title:['Nau baje ka darwaza','The door you go through at nine'],
    ask:['Nau baje tum kahaan khadi hogi?','Where will you be standing at nine?'],
    text:[
      ['Aaj Court Room 6 ki aakhri shaam hai. Do sau log tumhari teen jeet par taaliyaan bajaane aa rahe hain.','It’s Court Room 6’s last evening. Two hundred people are coming to applaud your three big wins.'],
      ['Philo ko police laayegi. Row 3, seat 8. Seat 9 khaali rahegi, seat 10 tumhari hai.','The police will bring Philo. Row 3, seat 8. Seat 9 stays empty. Seat 10 is yours.'],
      ['Corridor khaali hai. Kamre par taala hai. Aur andar koi chal raha hai.','The corridor is empty. The room is locked. And somebody is walking about inside.']],
    actions:[A(['Darwaze se kaan lagao','Put your ear to the door'],'andar')]}),

  S('andar',{time:'19:22',place:['Fort  /  Room 6 ke bahar','Fort  /  Outside Room 6'],art:{draw:'c14_door'},mood:'night',
    title:['Andar koi hai.','There’s someone in there.'],
    text:[['Na batti, na awaaz. Bas darwaze ke neeche ek torch ghoom rahi hai.','No lights, no voices. Just a torch moving under the door.']],
    goal:['Woh andar kya karne aaya hai? Woh ek awaaz chuno.','What did they go in there to do? Pick that one sound.'],
    hints:[
      ['Pair aate hain. Pair jaate hain. Beech mein haath ne kya kiya?','Footsteps come. Footsteps go. What did the hands do in between?'],
      ['Lakdi ki mez par kuch ho raha hai. Wahin jahan Papa ki batti rakhi jaani thi.','Something’s happening on the wooden table. Just where Papa’s lamp was meant to stand.']],
    play:{type:'listen',len:13,ok:[3],marks:[
      {at:1.4,kind:'step',t:['Koi stage par chadhta hai','Someone steps up on to the stage']},
      {at:4,kind:'tick',t:['Deewar ki ghadi','The clock on the wall']},
      {at:6.4,kind:'train',t:['Bahar se local guzri','A train goes by outside']},
      {at:9,kind:'door',t:['Lakdi par kuch bhaari sarka','Something heavy slides across wood']},
      {at:11.4,kind:'step',t:['Pair neeche utarte hain','Footsteps, coming down']}],
      why:{0:['Upar chadha. Par wahan kya karne gaya?','They went up there. But to do what?'],1:['Ye ghadi toh saalon se chal rahi hai.','That clock has been ticking for years.'],2:['Ye toh bahar ki awaaz hai.','That’s from outside.'],4:['Woh laut raha hai. Usse pehle kya kiya?','They’re on their way back. What did they do before that?']},
      miss:['Phir se suno. Mez ke paas kya hua?','Listen again. What happened at the table?']},
    win:A(['Darwaze se peechhe hato','Step back from the door'],'chhaya',{learn:['Papa ki batti stage par hai. Kisi ne use kitaab ke aur paas sarka diya. Theek wahan jahan tumhara haath jaata hai.','Papa’s lamp is on the stage. Someone has just slid it closer to the book. Right where your hand always goes.']}),
    variants:[{if:'LAMP_GONE',
      play:{type:'listen',len:13,ok:[3],marks:[
        {at:1.4,kind:'step',t:['Koi stage par chadhta hai','Someone steps up on to the stage']},
        {at:4,kind:'tick',t:['Deewar ki ghadi','The clock on the wall']},
        {at:6.4,kind:'train',t:['Bahar se local guzri','A train goes by outside']},
        {at:9,kind:'click',t:['Lakdi par ek haath. Kuch dhoondh raha hai','A hand patting wood. Feeling for something']},
        {at:11.4,kind:'step',t:['Pair ab tez hain','Footsteps, faster now']}],
        why:{0:['Upar chadha. Par wahan kya karne gaya?','They went up there. But to do what?'],1:['Ye ghadi toh saalon se chal rahi hai.','That clock has been ticking for years.'],2:['Ye toh bahar ki awaaz hai.','That’s from outside.'],4:['Pair tez kyun hue? Usse theek pehle kya hua?','Why faster? What happened just before that?']},
        miss:['Phir se suno. Mez ke paas kya hua?','Listen again. What happened at the table?']},
      win:A(['Darwaze se peechhe hato','Step back from the door'],'chhaya',{learn:['Koi andhere mein Papa ki batti dhoondh raha tha. Batti wahan nahi hai. Ab use pata chal gaya ki tumhe pata hai.','Someone was feeling for Papa’s lamp in the dark. It isn’t there. Now they know that you know.']})}]}),

  S('chhaya',{time:'19:24',place:['Fort  /  Room 6 ke bahar','Fort  /  Outside Room 6'],art:{art:'c14_room6',x:46,y:20,zoom:1.02},mood:'tense',sfx:'step',
    title:['Torch bujh gayi.','The torch goes out.'],
    text:[
      ['Darwaze ke neeche ab andhera hai.','It’s dark under the door now.'],
      ['Pair tumhari taraf aa rahe hain.','The footsteps are coming towards you.']],
    goal:['Kya karogi?','What do you do?'],
    timer:{sec:20,say:['Darwaze tak','Until they reach the door'],goto:'joote',set:'c14_jam'},
    actions:[
      A(['Bench ke peeche chhup jao','Hide behind the bench'],'joote',{set:'c14_chhupi'}),
      A(['“Kaun hai andar?”','“Who’s in there?”'],'joote',{set:'c14_poochha'})]}),

  S('joote',{time:'19:26',place:['Fort  /  Corridor','Fort  /  The corridor'],art:{art:'view08_1',x:88,y:62,zoom:2.3,tint:'night'},mood:'night',sfx:'door',
    title:['Batti ki jagah khaali hai.','The lamp’s place is empty.'],
    text:[...seen.c14_jam,...there],
    goal:['Darwaze ke paas dekho. Phir bench par baitho.','Look around the door. Then sit on the bench.'],
    spots:[
      H(62,80,['Farsh par kuch laal','Something red on the floor'],null,{secret:true,once:true,say:['Ek laal pankhudi. Bahar mala bechne waala bhi hai. Aur Judge Sahab roz aise hi phool bhejte the.','A red petal. There’s a man selling garlands outside. And the Judge used to send you flowers just like this.']}),
      H(34,82,['Darwaze ke neeche kaagaz','Paper under the door'],null,{once:true,if:'c14_parchi',say:['Tumhari slip. “Pehle police khole.” Kisi ne mod ke darwaze ke neeche phasa di hai, taaki awaaz na ho.','Your slip. “Police to open first.” Somebody folded it and wedged it under the door, so it wouldn’t bang.']})],
    actions:[A(['Bench par baitho. Bag kholo','Sit on the bench. Open your bag'],'bag')],
    variants:[
      {if:{not:'LAMP_GONE'},title:['Taala abhi bhi laga hai.','The door is still locked.']},
      ...corridor]}),

  S('bag',{time:'19:28',place:['Fort  /  Corridor ki bench','Fort  /  The corridor bench'],art:{art:'view08_1',x:18,y:86,zoom:2.1,tint:'night'},mood:'night',
    title:['Teen kaagaz. Do haath.','Three papers. Two hands.'],
    text:[
      ['Faisla nau baje hoga. Par haath wahi pakdega jo sabse upar hoga.','You decide at nine. But your hand will take whatever is on top.']],
    goal:['Ek kaagaz uthao aur sabse upar rakho.','Pick up one paper and lay it on top.'],
    hints:[
      ['Kaagaz ko chhuo, ya ungli se kheench ke beech mein rakho.','Tap a paper, or drag it to the middle.'],
      ['Mann badal jaaye toh doosra utha lo. Phir bag band karo.','Change your mind and pick another. Then close the bag.']],
    play:{type:'c14_upar',tall:true,close:['Bag band karo','Close the bag'],
      papers:[
        {id:'c14_kursi',seat:true,t:['Philo ke paas','Beside Philo'],s:['Row 3, seat 10','Row 3, seat 10'],say:['Philo ke paas baithna. Taaliyaan jaane do.','Sit beside Philo. Let the applause go.']},
        {id:'c14_complaint',t:['Complaint','Complaint'],s:['Chaaron ke naam. Mere jhooth.','All four names. My own lies.'],say:['Chaaron ke khilaaf complaint. Apne jhooth ke saath, sabke saamne.','The complaint against all four. With your own lies in it, in public.']},
        {id:'c14_haazir',dark:true,t:['Haazir','Present'],s:['Paanchvi kursi','The fifth chair'],say:['Ek shabd. Aaj raat tum bach jaogi. Pandrah log nahi.','One word. Tonight you live. Fifteen others don’t.']}],
      extra:[
        {id:'ratan',t:['Ratan ka message','Ratan’s message'],say:['Ratan|Beta, phool aa gaye hain. Aaj tumhari taareef main karunga. Ek minute.','Ratan|Beta, the flowers have come. I’ll be the one praising you tonight. One minute.']},
        {id:'ira',if:'STAY12',t:['Ira ki chitthi','A note from Ira'],say:['Ira|Ma’am, aaj jawaab aapko pehle se pata nahi hoga. Phir bhi poochhiyega.','Ira|Ma’am, tonight you won’t know the answers beforehand. Ask anyway.']},
        {id:'ira',if:'LEFT12',t:['Anjaan number','Unknown number'],say:['Ira|Ma’am, mujhe mat dhoondhiye. Aaj use suniyega.','Ira|Ma’am, don’t look for me. Tonight, listen to her.']}]},
    actions:[
      A(['Philo ke paas baithna. Taaliyaan jaane do','A seat beside Philo. Let the applause go'],'papa19',{set:'c14_kursi'}),
      A(['Complaint. Apne jhooth ke saath, sabke saamne','The complaint. With my own lies, in public'],'papa19',{set:'c14_complaint'}),
      A(['“Haazir.” Aaj raat main bach jaungi','“Present.” Tonight, I live'],'papa19',{set:'c14_haazir'})],
    win:A(['Bag band karo','Close the bag'],'papa19',{quiet:true,learn:['Ek kaagaz sabse upar hai. Faisla abhi baaki hai.','One paper is on top. You haven’t decided yet.']})}),

  S('papa19',{time:'19:29',place:['Phone  /  Papa','Phone  /  Papa'],art:{art:'screen',x:62,y:40,zoom:1.5,tint:'cold'},mood:'still',
    title:['Papa ko aaj ki line','Tonight’s line to Papa'],
    text:[['Papa ka phone Dadar mein hai. Maa raat ko use charge karti hain.','Papa’s phone is in Dadar. Maa puts it on to charge at night.']],
    goal:['Papa ko kya likhogi?','What do you write to Papa?'],
    play:{type:'chat',with:'papa',head:['Papa','Papa'],wait:700,lines:[
      ['Mysa|Jeet gayi, Papa. Teeno chhoot gaye.','Mysa|I won, Papa. All three walked free.'],
      ['Mysa|Baarah saal ho gaye is message ko.','Mysa|It’s been twelve years since I sent that.'],
      ['Mysa|Aaj phir wahi waqt hai. Main darr rahi hoon.','Mysa|It’s nearly that time again. I’m scared.']]},
    actions:[
      A(['“Aaj maine kisi ka naam yaad rakha.”','“Today I remembered somebody’s name.”'],'end',{set:'c14_m1',unless:'c14_sawaal'}),
      A(['“Aaj maine ek witness se uska naam poochha.”','“Today I asked a witness her name.”'],'end',{set:'c14_m2',if:'c14_sawaal'}),
      A(['“Aaj kisi ne haath pakda toh chhudaungi nahi.”','“If someone takes my hand tonight, I won’t pull away.”'],'end',{set:'c14_m3'}),
      A(['“Sab pata chalne ke baad bhi phone uthaoge?”','“Once you know everything, will you still pick up?”'],'end',{set:'c14_m4'})],
    variants:[{if:'c14_seedha',text:[
      ['Papa ka phone Dadar mein hai. Maa raat ko use charge karti hain.','Papa’s phone is in Dadar. Maa puts it on to charge at night.'],
      ['Maa se bye bolna reh gaya.','You never said bye to Maa.']]}]}),

  S('end',{end:true,time:'19:30',place:['Fort  /  Room 6 ke bahar','Fort  /  Outside Room 6'],mood:'still',
    art:last('Aaj maine kisi ka naam yaad rakha.','Today I remembered somebody’s name.'),
    title:['19:30','19:30'],
    text:[...ticks],
    next:['Raat 21:00. Do sau log khade honge. Teen raaste, ek minute, aur row 3 mein ek khaali kursi.','21:00 tonight. Two hundred people will stand up. Three roads, one minute, and an empty chair in row 3.'],
    variants:[
      {if:'c14_kursi',text:[['Bag mein sabse upar row 3, seat 10. Philo ke paas.','On top in your bag: row 3, seat 10. Beside Philo.'],...ticks]},
      {if:'c14_complaint',text:[['Bag mein sabse upar complaint. Pehla jhooth tumhara apna hai.','On top in your bag: the complaint. The first lie in it is your own.'],...ticks]},
      {if:'c14_haazir',text:[['Bag mein sabse upar ek shabd. Aur uske peeche pandrah log.','On top in your bag: one word. And behind it, fifteen people.'],...ticks]},
      {if:'c14_m2',art:last('Aaj maine ek witness se uska naam poochha.','Today I asked a witness her name.')},
      {if:'c14_m3',art:last('Aaj kisi ne haath pakda toh chhudaungi nahi.','If someone takes my hand tonight, I won’t pull away.')},
      {if:'c14_m4',art:last('Sab pata chalne ke baad bhi phone uthaoge?','Once you know everything, will you still pick up?')}]})
  ]}
})
