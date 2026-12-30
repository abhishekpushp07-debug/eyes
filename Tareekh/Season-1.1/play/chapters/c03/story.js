// Chapter 3 · Kinaara · 24 February. Somebody is inside my phone.
TAREEKH.chapter(3, ({S,A,H}) => {
  // ---------- papers used more than once
  const parchiPaper = {style:'note',hand:true,head:['Phoolwaale ke liye','For the flower man'],stamp:['KALE L&T','KALE L&T'],lines:[
    ['Juhu. Camera 4 ke upar.','Juhu. Above Camera 4.'],
    ['Phoolon ka ek parda.','One curtain of flowers.'],
    ['Tray rakhte hi kholna.','Drop it when the tray goes down.'],
    ['Nau minute baad baandhna.','Tie it back after nine minutes.'],
    ['Shaadi waalon se paisa mat lena.','Don’t charge the wedding people.']]}
  const reportPaper = {style:'form',head:['Beema survey · 1 March 2016','Insurance survey · 1 March 2016'],foot:['Survey: Abhishek · Copy: Insp. V. Kadam','Survey: Abhishek · Copy to: Insp. V. Kadam'],lines:[
    ['2016 ka case. Witness raat se laapata.','The 2016 case. Witness missing overnight.'],
    ['Jagah: Bandra, 06:40','Place: Bandra, 06:40'],
    ['Mila: ek jodi chappal, ek phone','Found: a pair of slippers, a phone'],
    ['Photo kheenchi: 5 · Jama ki: 1','Photos taken: 5 · Handed in: 1'],
    ['Nateeja:','Finding:'],
    ['No anomaly. No claim.','No anomaly. No claim.']]}
  const stagePaper = {style:'notice',head:['Kunal ka show · 25 Feb','Kunal’s show · 25 Feb'],lines:[
    ['Samose · Tanvi Foods','Samosas · Tanvi Foods'],
    ['Rigging · Kale L&T, Sewri','Rigging · Kale L&T, Sewri'],
    ['Camera · Bunty Movies','Camera · Bunty Movies'],
    ['Singer · Kunal Sethi','Singer · Kunal Sethi']]}
  const boardBack = tall => ({style:'notice',lines:[
    ['Juhu · 22 Feb · kaam poora','Juhu · 22 Feb · work done'],
    tall ? ['Lower Parel · 25 Feb · 5′8″ · kaam poora','Lower Parel · 25 Feb · 5′8″ · work done'] : ['Lower Parel · 25 Feb · kaam poora','Lower Parel · 25 Feb · work done'],
    ['Matunga · 29 Feb · kaam poora','Matunga · 29 Feb · work done'],
    ['Vidaai · tareekh khaali','Farewell · no date'],
    ['Sahi: D. Kale','Signed: D. Kale']]})
  // the back of the board: tomorrow is already "done", and the signature has the name Raju gave
  const board = tall => ({type:'line',tall:true,desk:{draw:'c03_board'},paper:boardBack(tall),ok:[1,4],need:2,
    why:{0:['Juhu ho chuka. Woh Daksh ki shaadi thi.','Juhu’s over. That was Daksh’s wedding.'],2:['Matunga bhi. Par pehle kal ki tareekh.','Matunga as well. But tomorrow comes first.'],3:['Ek chauthi jagah. Na tareekh, na pata.','A fourth place. No date, no address.']},
    miss:['Ye nahi.','Not that one.']})

  // ---------- the lie I planted (two versions) and the chat it sits in
  const lieName = [['Mysa|Mahim waali patni ka naam mil gaya. Kisi ko batana mat.','Mysa|I’ve found the name of the Mahim widow. Don’t tell anyone.'],
    ['Abhishek|KYA. Kaise? Kahaan se? Ruko, shirt pehen raha hoon.','Abhishek|WHAT. How? Where? Hang on, I’m putting on a shirt.'],
    ['Mysa|Mil ke bataungi.','Mysa|I’ll tell you when I see you.'],
    ['Abhishek|Ye toh trailer hai. Aadha star. Film kab aayegi?','Abhishek|That’s a trailer. Half a star. When’s the film out?']]
  const lieShow = [['Mysa|Kunal kal ka show nahi karega. Usne mujhse waada kiya hai.','Mysa|Kunal isn’t doing tomorrow’s show. He’s promised me.'],
    ['Abhishek|Kunal ne waada kiya? Apne Kunal ne? Paanch star. Science fiction.','Abhishek|Kunal promised? Our Kunal? Five stars. Science fiction.'],
    ['Mysa|Kisi ko batana mat.','Mysa|Don’t tell anyone.'],
    ['Abhishek|Kisko bataun? Meri baat sirf Mummy sunti hai. Woh bhi aadhi.','Abhishek|Who would I tell? Only Mummy listens to me. And only to half of it.']]
  const abhiChat = lines => ({type:'chat',with:'abhishek',head:['Abhishek (bill mat dena)','Abhishek (no bill, please)'],lines})
  const trap = bait => ({type:'pick',need:1,button:['Yahin likha tha','I wrote it here'],cards:[
    {t:['Kunal · 14:05','Kunal · 14:05'],art:{screen:{head:['Kunal · 14:05','Kunal · 14:05'],lines:[['Kunal|lower parel. ye le 😂','Kunal|lower parel. here 😂']]}},why:['Kunal ko tumne ye baat kabhi nahi likhi.','You never wrote this to Kunal.']},
    {t:['Abhishek · 07:16','Abhishek · 07:16'],ok:true,art:{screen:{head:['Abhishek · 07:16','Abhishek · 07:16'],lines:[bait]}}},
    {t:['Kadam · 07:12','Kadam · 07:12'],art:{screen:{head:['Kadam · 07:12','Kadam · 07:12'],lines:[['Sirf phone call','Phone call only']]}},why:['Kadam se tumne phone par baat ki thi. Likha kuch nahi.','You spoke to Kadam on the phone. You never typed it.']},
    {t:['Court Room 6','Court Room 6'],art:{screen:{head:['Kal raat, 23:40','Last night, 23:40'],lines:[['~Khata|Uski patni ka naam likhein.','~Khata|Write his wife’s name.']]}},why:['Is group mein tumne kuch likha hi nahi tha.','You never wrote anything in this group.']}]})
  // ---------- the last thread: one line in the middle remembers what you did
  const lastChat = mid => ({type:'chat',tall:true,with:'kunal',wait:1700,head:['Kunal (raat ko mat uthana)','Kunal (don’t pick up at night)'],lines:[
    ['23:46 · Kunal live location bhej raha hai','23:46 · Kunal is sharing his live location'],
    ['Mysa|Ye kya hai? Tu kahaan jaa raha hai?','Mysa|What’s this? Where are you going?'],
    ['23:47 · Bandra se nikla','23:47 · Leaving Bandra'],
    mid,
    ['23:49 · Ruk gaya','23:49 · Stopped'],
    ['Kunal|aa ja.','Kunal|come.'],
    ['Kunal|akeli.','Kunal|alone.']]})
  // the quiet fight in the car. What the player found in his camera case can be shown to him too.
  const fight = (...found) => ({type:'confront',who:'abhishek',quiet:true,art:{art:'abEdit',x:80,y:34,zoom:1.9,tint:'cold'},lie:2,proof:'report16',cards:['report16',...found,'parchi','chaar'],lines:[
    {t:['Kal Kadam ko de deta ye report.','I’d have given Kadam that report tomorrow.'],press:['Abhishek|Haan, kal. Kal bhi yahi bolta. Jaanta hoon.','Abhishek|Yes, tomorrow. And tomorrow I’d have said the same. I know.']},
    {t:['Marker galti se lag gaya.','The marker was an accident.'],press:['Abhishek|Do line par. Bilkul seedha. Theek hai, galti nahi thi.','Abhishek|On two lines. Dead straight. Fine. It wasn’t an accident.']},
    {t:['Us subah jo dekha, sab likh diya tha.','I wrote down everything I saw that morning.'],press:['Abhishek|Pehla kaam tha mera. Unhe chaar shabd chahiye the. Chaar de diye.','Abhishek|It was my first job. They wanted four words. I gave them four.']},
    {t:['Tumhe aaj hi bataane waala tha.','I was going to tell you today.'],press:['Abhishek|Isiliye chai lene gaya tha. Raaste mein do baar bol ke dekha.','Abhishek|That’s why I went for tea. I practised it twice on the way.']}],
    wrong:{report16:['Abhishek|Haan, kaagaz wahi hai. Usse kab mana kiya?','Abhishek|Yes, that’s the paper. When did I say it wasn’t?'],
      parchi:['Abhishek|Ye toh Kale ka kaagaz hai. Mujhse meri baat karo.','Abhishek|That’s Kale’s paper. Talk to me about mine.'],chaar:['Abhishek|Datta ko beech mein mat laao. Ye tumhare aur mere beech hai.','Abhishek|Leave Datta out of it. This is between you and me.'],
      patti:['Abhishek|Woh… woh alag baat hai. Use wapas wahin rakh do. Please.','Abhishek|That… that’s something else. Put it back where it was. Please.'],
      chhatri:['Abhishek|Chhe saal se lautani hai. Mausam hi nahi bana.','Abhishek|I’ve been meaning to give it back for six years. It never rained at the right time.']},
    next:['Kuch mat bolo','Say nothing'],
    miss:['Abhishek|Isse nahi. Jo poochhna hai, seedha poochho.','Abhishek|Not with that. Whatever you want to ask, ask me.'],
    win:[
      ['Mysa|Paanch photo kheenchi. Ek di. Baaki chaar kahaan hain?','Mysa|You took five photos. You gave them one. Where are the other four?'],
      ['Abhishek|Mere paas. Baarah saal se.','Abhishek|I’ve got them. Twelve years now.'],
      ['Mysa|Aur mujhe kabhi bataya nahi.','Mysa|And you never told me.'],
      ['Abhishek|Ye report court mein tumne padhi thi. Chaar shabd. Neeche mera naam bhi likha tha.','Abhishek|You read this report out in court. Four words. My name was right underneath.']]})
  const truckClock = {label:['Aakhri truck','Last truck'],time:'18:50'}
  const contactK = ['Kunal (raat ko mat uthana)','Kunal (don’t pick up at night)'], contactA = ['Abhishek (bill mat dena)','Abhishek (no bill, please)']

  return {
  title:['Kinaara','The Edge'], date:['Guruvaar, 24 February','Thursday, 24 February'],
  cover:{art:'c03_set'}, hook:['Koi tumhare phone ke andar hai.','Somebody is inside your phone.'],
  threat:{label:['Kunal ki tareekh','Kunal’s date'],time:'00:00',day:1},
  recap:[
    ['Do din pehle tumhara client Daksh Raizada ek shaadi mein mara. Kisi ne uski paani ki peti chhedi thi.','Two days ago your client Daksh Raizada died at a wedding. Somebody had been at his water crate.'],
    ['~Khata ki list mein chhe naam hain. Agla Kunal ka hai: kal, 21:15. Aakhri naam tumhara hai.','~Khata’s list has six names. Kunal is next: tomorrow, 21:15. The last name is yours.'],
    ['Naam kat sakta hai, agar gunaah police ko likh kar do. Par ~Khata tumhari woh baatein bhi jaanta hai jo tumne bheji nahi.','A name can come off, if you give the police the truth in writing. But ~Khata even knows things you never sent.']],
  line:[['07:04',['Band dabba','The lunchbox']],['14:20',['Teen kaagaz','Three papers']],['18:05',['Sewri ka andhera','Dark at Sewri']],['19:14',['Chaar shabd','Four words']],['20:44',['Do call','Two calls']],['23:46',['Neela dot','A blue dot']]],
  defaults:{went:true},
  keep:['c3_asked','c3_kept','c3_cut','c3_both','c3_iracap','c3_mycap','c3_sign','c3_home','c3_police','c3_chilla','c3_gaana','c3_naapa'],
  people:[
    {id:'datta',names:['Datta'],name:'Datta',say:['stage ki light waala','did the stage lights'],about:['Juhu mein Daksh ke stage ki light isi ne lagayi thi. Light panel ki chaabi isi ke paas thi.','He put up the lights for Daksh’s stage in Juhu. He had the key to the light panel.']},
    {id:'raju',names:['Raju'],name:'Raju',say:['tent ka waiter','the waiter from the tent'],about:['Juhu ki shaadi mein khaana de raha tha. Kal Kadam se kaha ki usne kuch nahi dekha.','He was serving food at the Juhu wedding. Yesterday he told Kadam he saw nothing.']},
    {id:'watchman',link:false,names:['Watchman'],name:'Watchman',say:['studio ke gate par','at the studio gate'],about:['Sewri ke studio ka watchman. Uski kursi par raja ka taaj baitha hai.','The watchman at the Sewri studio. A king’s crown is sitting in his chair.']}],

  evidence:{
    tick:{title:['Dabbe mein band phone','The phone in the lunchbox'],text:['Tumhara phone band tha, steel ke dabbe mein. Phir bhi Maa ka message padha gaya.','Your phone was off, shut in steel. Maa’s message was read anyway.'],art:'objP0204'},
    nishaan:{title:['Stage par safed tape','White tape on the stage'],text:['24 February, dopahar. Light waale aadmi ne Lower Parel ke stage par ek safed lakeer lagayi. Kunal ko usi par khada kiya, aur uski lambai naapi.','24 February, afternoon. The light man laid a white line on the stage at Lower Parel. He stood Kunal on it and measured how tall he was.'],art:'c03_nishaan'},
    tray:{title:['Camera 4 · tray waala frame','Camera 4 · the tray'],text:['17:58:56 par Raju dhaki hui tray rakhta hai. Do second baad phool girne lagte hain.','At 17:58:56 Raju puts down a covered tray. Two seconds later the flowers start to fall.'],art:'V0104f0'},
    teen:{title:['Teen kaagaz, ek company','Three papers, one company'],text:['Kale Light & Truss. Daksh, Kunal aur Lata: teeno ki jagah.','Kale Light & Truss. Daksh’s place, Kunal’s place, Lata’s place.'],art:{paper:{style:'note',head:['Teeno jagah','All three places'],lines:[['Juhu · 22 Feb · Kale Light & Truss','Juhu · 22 Feb · Kale Light & Truss'],['Lower Parel · 25 Feb · Kale L&T','Lower Parel · 25 Feb · Kale L&T'],['Matunga · 29 Feb · M/s Kale','Matunga · 29 Feb · M/s Kale']]}}},
    takhta:{title:['Kale ka board','Kale’s board'],text:['Neeche sahi hai: D. Kale. Kone mein chalk se aadha chaand bana hai.','Signed at the bottom: D. Kale. A half moon is chalked in the corner.'],art:{paper:{style:'notice',head:['KALE LIGHT & TRUSS','KALE LIGHT & TRUSS'],foot:['Sahi: D. Kale','Signed: D. Kale'],lines:[['Sewri · Floor 3','Sewri · Floor 3'],['Saamaan 24 Feb ko waapas','Goods returned 24 Feb'],['Kone mein chalk se: aadha chaand','Chalked in the corner: a half moon']]}}},
    parchi:{title:['Phaada hua kaagaz','The torn paper'],text:['Ek apron ki jeb se mila. “Tray rakhte hi kholna. Nau minute baad baandhna.”','Found in an apron pocket. “Drop it when the tray goes down. Tie it back after nine minutes.”'],art:{paper:parchiPaper}},
    raju:{title:['Raju ne kya kiya','What Raju did'],text:['Khidki se haath daal ke ek bottle peti mein rakhi. Paanch sau rupaye mile. Raju apni har bottle par R likhta hai, taaki thekedaar ginti mein paise na kaate.','He reached in through the window and put a bottle in the crate, for five hundred rupees. Raju writes an R on all his bottles so the contractor can’t dock his pay.'],art:{art:'crate1',x:20,y:42,zoom:2.2}},
    datta:{title:['“Datta dada”','“Datta dada”'],text:['Raju ko paanch sau isi ne diye. Juhu mein Daksh ke stage ki light bhi isi ne lagayi thi.','He gave Raju the five hundred. He also put up the lights for Daksh’s stage in Juhu.'],art:'stage1'},
    chaar:{title:['Board ke peechhe chaar jagah','Four places on the back of the board'],text:['Teen jagah kaam poora, do ki tareekh abhi aayi bhi nahi. Chauthi ka naam “Vidaai” hai, bina tareekh ke.','Work done at three places, and two of those dates haven’t come yet. The fourth just says “Farewell”, with no date.'],art:{paper:{...boardBack(),head:['KALE LIGHT & TRUSS','KALE LIGHT & TRUSS'],mark:[1,4]}}},
    report16:{title:['Abhishek ki 2016 ki report','Abhishek’s report from 2016'],text:['1 March 2016, Bandra. Paanch photo kheenchi, ek jama ki. Nateeja chaar shabd ka: “No anomaly. No claim.”','1 March 2016, Bandra. Five photos taken, one handed in. The finding is four words: “No anomaly. No claim.”'],art:{paper:{...reportPaper,mark:[3,5]}}},
    patti:{title:['Photo ki kati hui patti','A strip cut off a photo'],text:['Safed saari, chaandi ki ek lat. Tum. Abhishek ne tumhe ek photo se kaat ke alag rakha hai.','A white sari, a silver streak. You. Abhishek cut you out of a photo and kept the piece.'],art:{draw:'c03_patti'}},
    chhatri:{title:['Chhatri waali parchi','The umbrella note'],text:['“2022. Kis ki chhatri li thi? Lauta doon.” Woh chhatri tumhari thi.','“2022. Whose umbrella did I borrow? Must return it.” It was yours.'],art:{paper:{style:'note',hand:true,head:['2022','2022'],lines:[['Kis ki chhatri li thi?','Whose umbrella did I borrow?'],['Lauta doon.','Must return it.']]}}},
    jhooth:{title:['Jhooth waapas aaya','The lie came back'],text:['Tumne ek jhooth sirf Abhishek ki chat mein likha tha. ~Khata ne raat 23:40 par wahi baat dohrayi.','You wrote a lie in one place only: Abhishek’s chat. At 23:40 ~Khata said it back to you.'],art:{screen:{head:['~Khata · 23:40','~Khata · 23:40'],lines:[['Jo tumhara phone padhta hai, uski baat yahaan pahunchti hai.','Whoever reads your phone, it ends up here.']]}}},
    pul:{title:['Pehli safed lakeer','The first white line'],text:['3 June 2011. Kunal ki gaadi Mahim ke pul par pehli safed lakeer ke paas khadi mili.','3 June 2011. Kunal’s car was found by the first white line on the bridge at Mahim.'],art:{draw:'c03_map',way:true}}},

  questions:[
    {q:['Tumhara phone kaun padhta hai, aur kahaan se?','Who reads your phone, and from where?'],from:'dabba'},
    {q:['1 March 2016 ko Abhishek ne aisa kya dekha jo likha nahi?','What did Abhishek see on 1 March 2016 that he never wrote down?'],from:'report'},
    {q:['Raju ki bottle mein kya tha?','What was in Raju’s bottle?'],from:'paisa'},
    {q:['Kale ki chauthi jagah, “Vidaai”, kahaan hai?','Where is Kale’s fourth place, “Farewell”?'],from:'truckS'},
    {q:['Tumhara jhooth kaun dohrayega?','Who will say your lie back to you?'],from:'chara',to:'pul',a:['~Khata. Jo phone padhta hai, uski baat wahin pahunchti hai.','~Khata. Whoever reads your phone, that’s where it goes.']},
    {q:['Kunal ke pair ke neeche tape kisne lagayi?','Who put the tape under Kunal’s feet?'],from:'nishaan',to:'p4',a:['Datta ne. Uske board par Kunal ka stage pehle hi “poora” likha tha.','Datta did. His board already had Kunal’s stage down as “done”.']},
    {q:['Camera 4 par phool kisne girwaaye?','Who made the flowers fall over Camera 4?'],from:'p2',to:'p4',a:['Datta ne. Raju ki tray ishaara thi.','Datta did. Raju’s tray was the signal.']},
    {q:['Kale kaun hai?','Who is Kale?'],from:'teen',to:'p4',a:['Datta. Wahi jisne Daksh ke stage ki light lagayi thi.','Datta. The man who lit Daksh’s stage.']}],

  scenes:[
  // ================= 1 · READ. The box comes first, the card after it.
  S('dabba',{time:'07:04',place:['Dadar / Rasoi','Dadar / The kitchen'],title:['Phone ko dabbe mein band karo','Shut your phone in a lunchbox'],art:'objP0204',mood:'still',
    text:[
      ['07:00:29 par kisi ne tumhare message padh liye. Tumne phone 07:01:04 par uthaya.','At 07:00:29 somebody read your messages. You picked up the phone at 07:01:04.'],
      ['Mysa|Phone band, is dabbe ke andar. Ab aap message bhejo, Maa.','Mysa|Phone off, into this box. Now you text it, Maa.'],
      ['Maa|Phone ko dabba? Bhookh lagi hai usko?','Maa|A lunchbox for the phone? Is it hungry?'],
      ['Maa|Ek aankh mein dawa hai, Mysu. Jo likha jaaye, wahi bhejungi.','Maa|I’ve got drops in one eye, Mysu. Whatever comes out, that’s what I’m sending.']],
    variants:[{if:'c2_dabba',text:[
      ['07:00:29 par kisi ne tumhare message padh liye. Tumne phone 07:01:04 par uthaya.','At 07:00:29 somebody read your messages. You picked up the phone at 07:01:04.'],
      ['Mysa|Phone band, is dabbe ke andar. Ab aap message bhejo, Maa.','Mysa|Phone off, into this box. Now you text it, Maa.'],
      ['Maa|Ye Daksh ka dabba hai. Lautaane ke liye dhoya tha.','Maa|That’s Daksh’s lunchbox. I washed it to give back.'],
      ['Maa|Ek aankh mein dawa hai meri. Jo likha jaaye, wahi bhejungi.','Maa|I’ve got drops in one eye. Whatever comes out, that’s what I’m sending.']]}],
    goal:['Phone band karo, dabbe mein daalo, dhakkan daba ke rakho. Phir tick dekho.','Switch it off, drop it in, hold the lid down. Then watch the ticks.'],
    hints:[['Pehle phone ka button dabaye rakho, jab tak screen kaali na ho jaaye.','First hold the button on the phone until the screen goes black.'],['Message bhejne ke baad dhakkan se ungli mat hatao. Neele tick ka intezaar karo.','Once the message is sent, keep your finger on the lid. Wait for the ticks to turn blue.']],
    play:{type:'c03_dabba',tall:true,hold:7.4,words:{
      off:['Button dabaye rakho: phone band','Hold the button: phone off'], drop:['Phone ko dabbe mein daalo','Drop the phone into the box'], lid:['Dhakkan neeche kheecho','Pull the lid down'],
      typed:['mysu dodh le aana','mysu get mlik'], send:['Maa ke phone se bhejo','Send it from Maa’s phone'], early:['Pehle phone andar jaayega.','The phone goes in first.'],
      keep:['Dhakkan daba ke rakho','Keep the lid down'], slip:['Ungli hat gayi. Dhakkan phir se dabao.','You let go. Press the lid again.'],
      one:['Ek tick. Phone band hai, toh message kahin nahi pahuncha.','One tick. The phone’s off, so it hasn’t arrived anywhere.'], two:['Do tick. Kahin toh pahuncha.','Two ticks. It’s arrived somewhere.'],
      slam:['PADHA GAYA','READ'], open:['Dhakkan kholo','Lift the lid'], black:['Tumhara phone ab bhi band hai.','Your phone is still switched off.'],
      after:['Maa|Padh toh liya kisi ne. Ab doodh bhi wahi laayega?','Maa|Well, somebody’s read it. Are they bringing the milk too?'], done:['“Maa, doodh baad mein.”','“Milk later, Maa.”']}},
    win:A(['Toh kaun padh raha hai?','So who’s reading it?'],'p1',{note:'tick',head:['Koi hai','Somebody’s there'],learn:['Phone band tha, steel ke dabbe mein. Phir bhi message padha gaya. Yaani phone nahi, koi insaan hai. Kahin aur baitha hai. Abhi.','Your phone was off, shut in steel. The message was still read. So it isn’t the phone. It’s a person, sitting somewhere else. Right now.']})}),

  S('p1',{part:1,at:0,jump:['Subah 07:08','07:08 in the morning'],title:['Padha gaya','Read'],art:{art:'dadar',x:44,y:100,zoom:1.25},mood:'quiet',
    ask:['Tumhare phone ke andar kaun hai?','Who is inside your phone?'],
    text:[
      ['Tum Mysa ho, ek vakeel. ~Khata ek anjaan number hai. Uski list mein chhe naam hain, chhe tareekhon ke saath.','You’re Mysa, a lawyer. ~Khata is an unknown number with a list: six names, six dates.'],
      ['Pehla naam Daksh ka tha. Woh mar chuka hai. Aaj raat baarah baje se Kunal ki tareekh hai. Aakhri naam tumhara hai.','The first name was Daksh. He’s dead. From midnight tonight it’s Kunal’s date. The last name is yours.'],
      ['Aur koi tumhari har chat padh raha hai. Phone band ho, tab bhi.','And somebody is reading every chat you have. Even with your phone switched off.']],
    actions:[A(['Inspector Kadam ko call karo','Call Inspector Kadam'],'salaah')]}),

  S('salaah',{time:'07:12',place:['Phone / Inspector Kadam','Phone / Inspector Kadam'],title:['“Usko padhne dijiye.”','“Let them read.”'],art:{art:'vikrant',x:34,y:10,zoom:1},mood:'quiet',
    text:[['Kal raat ~Khata ka sawaal: 2011 mein Mahim mein jo mara, uski patni ka naam? Tumhe pata nahi tha.','Last night ~Khata asked: the man who died at Mahim in 2011, what’s his wife’s name? You didn’t know.']],
    play:{type:'call',with:'kadam',lines:[
      ['Mysa|Mera phone steel ke dabbe mein band tha. Message phir bhi padha gaya.','Mysa|My phone was shut in a steel lunchbox. The message still got read.'],
      ['Kadam|07:12. Sign out mat kijiye. Usko padhne dijiye.','Kadam|07:12. Don’t sign out. Let them read.'],
      ['Mysa|Matlab main ek jhooth likhun, aur dekhen woh kahaan se nikalta hai?','Mysa|So I write a lie, and we see where it comes out?'],
      ['Kadam|Ek jhooth. Ek hi jagah. Kisi ko mat bataiye.','Kadam|One lie. In one place. Tell nobody.']]},
    goal:['Kadam ki suno. Phir chuno ki kya likhogi.','Hear Kadam out. Then choose what you’ll write.'],
    actions:[
      A(['“Mahim waali patni ka naam mil gaya.”','“I’ve found the name of the Mahim widow.”'],'chara',{set:'c3_name'}),
      A(['“Kunal kal ka show nahi karega.”','“Kunal isn’t doing tomorrow’s show.”'],'chara',{set:'c3_show'})]}),

  S('chara',{time:'07:16',place:['Abhishek ki chat','Your chat with Abhishek'],title:['Ek jhooth, ek hi jagah','One lie, in one place'],art:{art:'phoneMysa',x:50,y:50,zoom:1.15},mood:'quiet',
    play:abhiChat(lieName),
    goal:['Kya Abhishek maan jaayega? Aur kya tum use sach bataogi?','Will Abhishek buy it? And will you tell him the truth?'],
    actions:[
      A(['Jhooth rehne do. “Shaam ko bataungi.”','Let the lie stand. “I’ll tell you tonight.”'],'shart',{set:'c3_lied'}),
      A(['Call karke bata do: “Ye jaal hai.”','Ring him and say it: “It’s a trap.”'],'shart',{set:'c3_honest',bond:{kadam:-1}})],
    variants:[{if:'c3_show',play:abhiChat(lieShow)}]}),

  S('shart',{time:'07:20',place:['Dadar / Rasoi ki mez','Dadar / The kitchen table'],title:['Raat tak kaun bolega?','Who’ll say it by tonight?'],art:{art:'envelopes',x:88,y:50,zoom:1.8},mood:'still',
    text:[['Judge Sahab|Suprabhat. Jo chup rehkar sunta hai, use sab pata chal jaata hai. 🌸','Judge Sahab|Good morning. Sit quietly and listen, and everything comes to you. 🌸'],['Abhishek ko bhi nahi pata ki ye jhooth hai. Jo is baat ko dohrayega, usne tumhari chat padhi hai.','Even Abhishek doesn’t know it’s a lie. Whoever repeats it has read your chat.']],
    variants:[{if:'c3_honest',text:[['Judge Sahab|Suprabhat. Jo chup rehkar sunta hai, use sab pata chal jaata hai. 🌸','Judge Sahab|Good morning. Sit quietly and listen, and everything comes to you. 🌸'],['Ab Abhishek jaanta hai ki ye jaal hai. Koi aur is baat ko dohraye, toh usne tumhari chat padhi hai.','Now Abhishek knows it’s a trap. If anyone else repeats it, they’ve read your chat.']]}],
    play:{type:'bet',key:'c3_kaun',who:['abhishek','ira','philo','khata'],ask:['Raat tak tumhara jhooth kaun dohrayega?','By tonight, who’ll say your lie back to you?'],seal:['Lifaafa band. Aaj raat khulega.','Sealed. It opens tonight.']},
    win:A(['Office ke liye nikal jaao','Leave for the office'],'p2')}),

  // ================= 2 · NINE MINUTES OF FLOWERS =================
  S('p2',{part:2,at:1,jump:['Subah 10:00 se dopahar tak','From 10:00 into the afternoon'],title:['Nau minute ke phool','Nine minutes of flowers'],art:{art:'tent',x:0,y:0,zoom:1.15},mood:'quiet',
    ask:['Camera 4 par phool kisne girwaaye?','Who made the flowers fall over Camera 4?'],
    text:[
      ['Camera 4 Daksh ki paani ki peti dekh raha tha. 17:59 se 18:08 tak us par sirf phool dikhe.','Camera 4 was watching Daksh’s water crate. From 17:59 to 18:08 it saw nothing but flowers.'],
      ['Unhi nau minute mein ek haath tent ki khidki se andar aaya aur peti mein ek bottle rakh gaya. Ungliyon mein ek neela pen tha.','In those nine minutes a hand came in through the tent window and left a bottle in the crate. There was a blue pen between the fingers.'],
      ['Aur ab tumhari har chat do log padhte hain: jise bhejo, aur ek aur.','And now two people read every chat you send: the person you wrote to, and one more.']],
    actions:[A(['Abhishek ka video call uthao','Take Abhishek’s video call'],'cam4')]}),

  S('cam4',{time:'10:10',place:['Video call / Abhishek ka edit room','Video call / Abhishek’s edit room'],title:['Phoolon ko ishaara kisne diya?','What told the flowers to fall?'],mood:'quiet',
    text:[
      ['Abhishek|Camera 4 ki film. Hero: ek tray. Villain: genda phool. Aadha star.','Abhishek|Camera 4, the movie. Hero: a tray. Villain: some marigolds. Half a star.'],
      ['Mysa|Kadam ne tumse 2016 ki koi report maangi hai?','Mysa|Kadam says he’s asked you for some report from 2016.'],
      ['Abhishek|Haan. Woh baad mein. Pehle ye dekho.','Abhishek|Yes. Later. Watch this first.']],
    goal:['Kis pal ne phoolon ko ishaara diya? Film wahin roko.','Which moment told the flowers to fall? Stop the film there.'],
    hints:[['Phool girne lage, yaani ishaara mil chuka tha. Usse pehle dekho.','Once they’re falling, the signal’s already been given. Look before that.'],['Phool girne se do second pehle ladke ne kya kiya?','What did the boy do two seconds before they fell?']],
    play:{type:'scrub',button:['Yahi ishaara tha','That’s the signal'],ok:[1],frames:[
      {at:'17:58:40',art:{art:'V0104f0',x:1,y:25,zoom:2.4},t:['Khaane ki mez.','The buffet.']},
      {at:'17:58:56',art:'V0104f0',t:['Ek ladka dhaki hui tray rakhta hai.','A boy puts down a covered tray.']},
      {at:'17:58:58',art:'V0104f1',t:['Phool girne lage.','The flowers start falling.']},
      {at:'17:59:02',art:'V0104f2',t:['Sirf phool.','Nothing but flowers.']},
      {at:'18:08:02',art:{cctv:{cam:'CAM 4 / TENT',at:'18:08:02',art:{art:'tent',x:84,y:88,zoom:1.9}}},t:['Phool hat gaye. Peti wahin hai.','The flowers are gone. The crate’s still there.']}],
      why:{0:['Abhi toh kuch hua hi nahi.','Nothing’s happened yet.'],2:['Ab toh phool gir rahe hain. Ishaara isse pehle mila.','They’re already falling. The signal came before this.'],3:['Yahaan kuch nahi dikhta. Peechhe jaao.','You can’t see a thing here. Go back.'],4:['Nau minute nikal gaye. Bahut aage aa gayi.','Nine minutes later. You’ve gone too far.']},
      miss:['Ye nahi.','Not this one.']},
    win:A(['Kunal ko message karo','Message Kunal'],'kunal1',{note:'tray',learn:['Pehle tray rakhi gayi, do second baad phool gire. Tray waala ladka Raju hai, wahi waiter jisne Kadam se kaha ki usne kuch nahi dekha.','First the tray, then two seconds later the flowers. The boy is Raju, the waiter who told Kadam he saw nothing.']})}),

  S('kunal1',{time:'14:05',place:['Kunal ki chat','Your chat with Kunal'],title:['Kunal kal kahaan gaayega?','Where’s Kunal singing tomorrow?'],art:{draw:'c03_over',bg:'phoneMysa',side:'chit',sheet:stagePaper},mood:'quiet',
    play:{type:'chat',tall:true,with:'kunal',head:contactK,lines:[
      ['Mysa|Kal tu kahaan gaayega? Wahaan ka kaagaz bhej.','Mysa|Where are you singing tomorrow? Send me the sheet for the venue.'],
      ['Kunal|lower parel. ye le 😂','Kunal|lower parel. here 😂'],
      ['Kunal|abhi yahin hoon. sound check','Kunal|i’m here right now. sound check'],
      ['Kunal|samose waale ka naam mere upar hai yaar','Kunal|the samosa guy’s above me yaar'],
      ['Mysa|Kal teri tareekh hai, Kunal. List mein.','Mysa|Tomorrow’s your date, Kunal. On the list.'],
      ['Kunal|haan toh. us list mein bhi doosra hoon. kahin toh pehla aaun 😂','Kunal|i know. i’m second on that one too. let me come first somewhere 😂']]},
    goal:['Kunal se kal ke show ka kaagaz lo. Phir usko kya bologi?','Get the sheet for tomorrow’s show. Then what do you tell him?'],
    actions:[
      A(['“Kal mat jaa. Ghar baith.”','“Don’t go tomorrow. Stay home.”'],'teen',{set:'c3_stay'}),
      A(['“Kal main tere saath rahungi.”','“I’ll be with you tomorrow.”'],'teen',{set:'c3_with',bond:{kunal:1}})]}),

  S('teen',{time:'14:20',place:['Fort / Tumhari mez','Fort / Your desk'],title:['Teen log, teen jagah, teen kaagaz','Three people, three places, three papers'],mood:'still',
    text:[
      ['Lata|Madam, 29 ko meri raat ki duty hai. Gate par ye kaagaz laga hai. Theek hai na?','Lata|Madam, I’m on nights on the 29th. This is up on our gate. It’s all right, isn’t it?'],
      ['Ira|Ma’am, Juhu ka hisaab bhi laayi hoon. Teeno mez par hain.','Ira|Ma’am, I’ve brought the Juhu accounts too. They’re all on your desk.'],
      ['Mysa|Juhu mein Daksh mara. Lower Parel mein kal Kunal. Matunga mein 29 ko Lata.','Mysa|Daksh died in Juhu. Kunal’s in Lower Parel tomorrow. Lata’s in Matunga on the 29th.']],
    goal:['Teeno kaagaz palto. Kya koi teeno jagah tha?','Go through all three papers. Was anyone at all three places?'],
    hints:[['Naam har kaagaz par alag tareeke se likha ho sakta hai: poora, chhota, ya sirf ek hissa.','A name can be written differently each time: in full, shortened, or just a part of it.'],['Khaana aur camera chhodo. Dekho bijli aur light ka kaam kisne kiya.','Forget food and cameras. See who did the lights and the wiring.']],
    play:{type:'c03_teen',tall:true,ok:'kale',
      sheets:[
        {style:'register',tab:['Juhu','Juhu'],head:['Shaadi ka hisaab · 22 Feb','Wedding accounts · 22 Feb'],lines:[
          {t:['Khaana · Kusum Caterers','Food · Kusum Caterers'],c:'kusum'},{t:['Camera · Bunty Movies','Camera · Bunty Movies'],c:'bunty'},{t:['Light · Kale Light & Truss','Lights · Kale Light & Truss'],c:'kale'},{t:['Phool · Malhar Flowers','Flowers · Malhar Flowers'],c:'malhar'}]},
        {style:'notice',tab:['Lower Parel','Lower Parel'],head:stagePaper.head,lines:[
          {t:stagePaper.lines[0],c:'tanvi'},{t:stagePaper.lines[1],c:'kale'},{t:stagePaper.lines[2],c:'bunty'},{t:stagePaper.lines[3],c:'kunal'}]},
        {style:'form',tab:['Matunga','Matunga'],head:['Nursing home · 29 Feb ki raat','Nursing home · night of 29 Feb'],lines:[
          {t:['Canteen · Tanvi Foods','Canteen · Tanvi Foods'],c:'tanvi'},{t:['Phool · Malhar Flowers','Flowers · Malhar Flowers'],c:'malhar'},{t:['Safaai · Kusum Services','Cleaning · Kusum Services'],c:'kusum'},{t:['AC aur wiring · M/s Kale, Sewri','AC and wiring · M/s Kale, Sewri'],c:'kale'}]}],
      why:{kusum:['Kusum Lower Parel ke kaagaz par nahi hai.','Kusum isn’t on the Lower Parel paper.'],bunty:['Bunty Movies Matunga ke kaagaz par nahi hai.','Bunty Movies isn’t on the Matunga paper.'],tanvi:['Tanvi Foods Juhu ke kaagaz par nahi hai.','Tanvi Foods isn’t on the Juhu paper.'],malhar:['Malhar Flowers Lower Parel ke kaagaz par nahi hai.','Malhar Flowers isn’t on the Lower Parel paper.'],kunal:['Kunal toh sirf Lower Parel mein gaa raha hai.','Kunal’s only singing at Lower Parel.']},
      mixed:['Teeno par alag naam pakde hain. Ek hi naam dhoondho.','Those are three different names. Look for the same one.'],
      words:{next:['Agla kaagaz dekho','See the next paper'],pinned:['pakda','marked'],clear:['Phir se','Start over']}},
    win:A(['Kunal ko phone karo. Abhi.','Ring Kunal. Now.'],'nishaan',{note:'teen',learn:['Kale Light & Truss. Jahaan Daksh mara, jahaan kal Kunal hoga, jahaan 29 ko Lata hogi. Ek hi company. Aur Kunal abhi usi stage par hai.','Kale Light & Truss. Where Daksh died, where Kunal will be tomorrow, where Lata will be on the 29th. One company. And Kunal’s on that stage right now.']})}),

  S('nishaan',{time:'14:24',place:['Phone / Lower Parel ka hall','Phone / The hall, Lower Parel'],title:['“bole, pair isi lakeer par rakh”','“he says, feet on this line”'],art:{draw:'c03_over',bg:'c03_nishaan',side:'tape',clock:true},mood:'tense',
    play:{type:'call',with:'kunal',lines:[
      ['Kunal|hello hello. echo sun. kitna bada hall hai yaar','Kunal|hello hello. hear that echo. this hall’s huge yaar'],
      ['Mysa|Kunal, tere saath wahaan kaun hai?','Mysa|Kunal, who’s there with you?'],
      ['Kunal|light waale bhaiya. stage par safed tape laga di. bole kal bhi pair yahin rakhna','Kunal|the light guy. he’s put white tape on the stage. says my feet go right here tomorrow too'],
      ['Kunal|ab meri lambai naap rahe hain. darzi hain kya','Kunal|now he’s measuring how tall i am. what is he, a tailor']],ownTimer:true},
    goal:['Kunal ko us lakeer se hatao. Woh aadmi bhi sun raha hai.','Get Kunal off that line. The man can hear you too.'],
    timer:{sec:15,say:['Naap poora hone waala hai','He’s almost done measuring'],goto:'aapka',set:'c3_naapa',note:'nishaan'},
    actions:[
      A(['“Stage se utar, Kunal! Abhi!”','“Get off that stage, Kunal! Now!”'],'aapka',{set:'c3_chilla',note:'nishaan'}),
      A(['“Baahar aake gaana suna. Yahaan echo hai.”','“Come outside and sing to me. It echoes in there.”'],'aapka',{set:'c3_gaana',note:'nishaan'})]}),

  S('aapka',{time:'14:30',place:['Phone / Inspector Kadam','Phone / Inspector Kadam'],title:['“Teeno jagah ek naam aur hai.”','“There’s one more name in all three.”'],art:{draw:'c03_files'},mood:'tense',
    text:[
        ['Kunal|ho gaya. bhaiya bole perfect. tu chup kyun ho gayi thi','Kunal|all done. he says perfect. why did you go quiet'],
        ['Kadam|14:30. Hall mein ab koi nahi hai. Kale ka godown Sewri mein hai. Aakhri truck 18:50.','Kadam|14:30. The hall’s empty now. Kale has a warehouse in Sewri. Last truck out, 18:50.'],
        ['Kadam|Daksh, Kunal, Lata. Teeno ka vakeel bhi ek hi hai.','Kadam|Daksh, Kunal, Lata. All three had the same lawyer too.'],
        ['Mysa|Main.','Mysa|Me.']],
    variants:[
      {if:'c3_chilla',text:[
        ['Kunal|utar gaya. haath kaanp rahe hain. bhaiya seedhi chhod ke bhaag gaye','Kunal|i’m off it. my hands are shaking. the light guy ran, he left his ladder'],
        ['Kadam|14:30. Hall mein ab koi nahi hai. Kale ka godown Sewri mein hai. Aakhri truck 18:50.','Kadam|14:30. The hall’s empty now. Kale has a warehouse in Sewri. Last truck out, 18:50.'],
        ['Kadam|Daksh, Kunal, Lata. Teeno ka vakeel bhi ek hi hai.','Kadam|Daksh, Kunal, Lata. All three had the same lawyer too.'],
        ['Mysa|Main.','Mysa|Me.']]},
      {if:'c3_gaana',text:[
        ['Kunal|baahar hoon. bhaiya bole naap le liya. gaana udhaar raha','Kunal|i’m outside. he says he’s got my size. i owe you a song'],
        ['Kadam|14:30. Hall mein ab koi nahi hai. Kale ka godown Sewri mein hai. Aakhri truck 18:50.','Kadam|14:30. The hall’s empty now. Kale has a warehouse in Sewri. Last truck out, 18:50.'],
        ['Kadam|Daksh, Kunal, Lata. Teeno ka vakeel bhi ek hi hai.','Kadam|Daksh, Kunal, Lata. All three had the same lawyer too.'],
        ['Mysa|Main.','Mysa|Me.']]}],
    goal:['Abhishek ko Sewri bulao. Yaad rakho, chat do log padhte hain.','Get Abhishek to Sewri. Remember, two people read your chats.'],
    actions:[
      A(['Likh do, turant pahunchega: “Sewri. Floor 3. 18:00.”','Type it, he’ll see it at once: “Sewri. Floor 3. 18:00.”'],'p3',{set:'c3_typed'}),
      A(['Likho mat. Call karti raho, chahe der ho jaaye.','Don’t type. Keep ringing him, even if it makes you late.'],'p3',{set:'c3_called'})]}),

  // ================= 3 · THE PAPER MOON =================
  S('p3',{part:3,at:2,jump:['Sewri, shaam 18:00','Sewri, 18:00'],title:['Kaagaz ka chaand','The paper moon'],art:{art:'c03_set',x:60,y:50,zoom:1},mood:'tense',
    ask:['Kale kaun hai?','Who is Kale?'],
    text:[
      ['Kale ka godown Sewri ke ek film studio mein hai. Aaj wahaan ek gaane ka set utar raha hai.','Kale’s warehouse is inside a film studio in Sewri. They’re taking down a song set there today.'],
      ['18:50 par aakhri truck niklega. Uske saath Kale ka saara saamaan bhi.','The last truck leaves at 18:50. Everything Kale owns goes with it.'],
      ['Abhishek tumhare saath hai. Kadam ka constable Shinde bahar gate par hai.','Abhishek’s with you. Kadam’s constable, Shinde, is outside at the gate.']],
    actions:[A(['Gate par jaao','Go to the gate'],'gateC')],
    variants:[{if:'c3_typed',actions:[A(['Gate par jaao','Go to the gate'],'gateT')]}]}),

  S('gateT',{time:'17:52',place:['Sewri / Studio, Floor 3','Sewri / Studio, Floor 3'],title:['“Aap hi Vakeel madam hain?”','“You’re the lawyer madam?”'],art:'view03_1',threat:truckClock,mood:'tense',sfx:'door',
    text:[
      ['Watchman|Ek phone aaya tha. Bola, do log aayenge. Unko andar mat jaane dena.','Watchman|I got a phone call. It said two people would come. It said don’t let them in.'],
      ['Mysa|Ye baat maine sirf ek chat mein likhi thi.','Mysa|I only wrote that in one chat.'],
      ['Abhishek|Maine kisi ko nahi bataya. Mummy ko bhi nahi.','Abhishek|I didn’t tell anyone. Not even Mummy.']],
    goal:['Watchman raasta rok ke khada hai. Andar kaise jaogi?','The watchman’s in the way. How do you get in?'],
    spots:[H(50,70,['Darwaaze ke neeche ki roshni','The light under the door'],null,{once:true,say:['Gulaabi roshni ek pal ke liye kaali hui. Andar koi chal raha hai.','The pink light went dark for a second. Somebody’s walking about in there.']})],
    actions:[
      A(['Kursi se taaj uthao, Abhishek ko pehnao: “Raja aaya hai.”','Put the crown from the chair on Abhishek: “The king’s here.”'],'andhera',{set:'c3_taaj'}),
      A(['“Das minute do. Nahi toh police aayegi.”','“Give us ten minutes. Or I call the police.”'],'andhera',{set:'c3_das',bond:{kadam:1}})]}),

  S('gateC',{time:'18:02',place:['Sewri / Studio, Floor 3','Sewri / Studio, Floor 3'],title:['Watchman ki kursi par raja baitha hai','There’s a king in the watchman’s chair'],art:{art:'view03_1',x:10,y:70,zoom:1.35},threat:truckClock,mood:'tense',sfx:'door',
    text:[
      ['Watchman|Set utaarne aaye ho? Do ghante se khada hoon. Meri kursi par raja baitha hai.','Watchman|Here to take the set down? I’ve been on my feet two hours. There’s a king in my chair.'],
      ['Abhishek|Pehle aapko aazaad karaate hain.','Abhishek|Let’s set you free first.'],
      ['Watchman|Jaldi. Kale ka aadha maal toh nikal bhi gaya.','Watchman|Be quick. Half of Kale’s stuff has already gone.']],
    goal:['Kursi khaali karo, toh watchman andar jaane dega.','Clear his chair and he’ll let you in.'],
    spots:[H(33,64,['Taaj','The crown'],'andhera',{set:'c3_taaj'}),
      H(68,74,['Darwaaze ke neeche ki roshni','The light under the door'],null,{once:true,say:['Gulaabi roshni ek pal ke liye kaali hui. Andar koi chal raha hai.','The pink light went dark for a second. Somebody’s walking about in there.']})]}),

  S('andhera',{time:'18:05',place:['Sewri / Set ke peechhe','Sewri / Behind the set'],title:['Kisi ne andar ki light band kar di','Somebody’s put the lights out'],threat:truckClock,mood:'night',sfx:'whoosh',
    text:[
      ['Abhishek|Raja pehle jaata hai. Torch do.','Abhishek|The king goes first. Give me the torch.'],
      ['Set ki deewaar abhi khadi hai. Uske peechhe koi saamaan chhod gaya hai.','The set wall’s still standing. Somebody’s left things behind it.']],
    variants:[{if:'c3_das',text:[
      ['Watchman|Das minute. Main baahar gin raha hoon.','Watchman|Ten minutes. I’m counting them out here.'],
      ['Set ki deewaar abhi khadi hai. Uske peechhe koi saamaan chhod gaya hai.','The set wall’s still standing. Somebody’s left things behind it.']]}],
    goal:['Torch ghumao. Teen cheezein dhoondho jo set ki nahi hain.','Sweep the torch. Find three things that don’t belong to the set.'],
    hints:[['Koi cheez chhupani ho toh deewaar par nahi, uske peechhe rakhte hain.','If you wanted to hide something you’d put it behind the wall, not on it.'],['Neeche ka panel. Daayin taraf ka lakdi ka frame. Baayin taraf ka khula darwaaza.','The bottom panel. The wooden frame on the right. The open doorway on the left.']],
    play:{type:'search',art:{draw:'c03_over',bg:'c03_deewar'},dark:true,miss:['Rang aur lakdi. Bas.','Paint and wood. That’s all.'],finds:[
      {x:42,y:89,r:10,must:true,note:'takhta',name:['Kale ka board','Kale’s board'],say:['Panel ke peechhe ek board. KALE LIGHT & TRUSS. Sahi: D. Kale. Kone mein chalk se aadha chaand.','A board behind the panel. KALE LIGHT & TRUSS. Signed D. Kale. A half moon chalked in the corner.']},
      {x:77,y:46,r:10,must:true,name:['Safed apron','A white apron'],say:['Frame ke peechhe thoosa hua apron. Jeb mein phate kaagaz ke tukde.','An apron stuffed behind the frame. Bits of torn paper in the pocket.']},
      {x:5,y:72,r:10,must:true,name:['Chai ka gilaas','A glass of tea'],say:['Darwaaze ke peechhe chai ka gilaas. Abhi garam hai.','A glass of tea behind the doorway. It’s still warm.']},
      {x:51,y:17,r:9,secret:true,name:['Gol nishaan','A round patch'],say:['Yahaan ghadi thi. Baaki deewaar se ye gola solah saal jawaan hai.','A clock hung here. This circle is sixteen years younger than the rest of the wall.']}]},
    win:A(['Phate tukde nikaalo','Take out the torn pieces'],'tukde',{learn:['Board Kale ka hai. Ek kaagaz kisi ne phaad ke chhupaya. Aur chai garam hai, yaani woh aadmi abhi yahin hai.','The board is Kale’s. Somebody tore up a paper and hid it. And the tea’s warm, so whoever it was is still in here.']})}),

  S('tukde',{time:'18:12',place:['Sewri / Torch ki roshni mein','Sewri / By torchlight'],title:['Jeb se chhe tukde','Six pieces from a pocket'],threat:truckClock,mood:'night',
    text:[['Abhishek|Jaldi. Chai garam hai, toh chai waala bhi paas hi hoga.','Abhishek|Quick. If the tea’s warm, so is whoever was drinking it.']],
    goal:['Kaagaz jodo. Isme aisa kya likha tha jo phaadna pada?','Put it back together. What was worth tearing up?'],
    hints:[['Bade akshar waali line sabse upar aati hai.','The heading goes along the top.'],['Mohar neeche daayin taraf hai. Usse shuru karo.','The stamp belongs at the bottom right. Start with that.']],
    play:{type:'tear',paper:parchiPaper,cols:3,rows:2},
    win:A(['Torch bujhao. Koi aa raha hai.','Torch off. Someone’s coming.'],'saans',{note:'parchi',learn:['Phool galti se nahi gire. Kale ne likh kar diya tha: tray rakhte hi camera ko dhak do, nau minute ke liye.','The flowers didn’t fall by accident. Kale put it in writing: when the tray goes down, cover the camera for nine minutes.']})}),

  S('saans',{time:'18:16',place:['Sewri / Andhera','Sewri / In the dark'],title:['Chaand ke peechhe koi khada hai','Someone’s standing behind the moon'],art:{draw:'c03_saans'},threat:truckClock,mood:'night',sfx:'step',
    text:[
      ['Jooton ki awaaz aayi. Phir ruk gayi. Beech mein sirf woh bada kaagaz ka chaand hai.','Footsteps. Then they stopped. There’s only the big paper moon between you.'],
      ['Abhishek|Mat hilna.','Abhishek|Don’t move.']],
    variants:[{if:'c3_typed',sfx:'buzz',art:{draw:'c03_saans',phone:true},text:[
      ['Jooton ki awaaz ruk gayi. Aur tabhi andhere mein tumhara phone jal utha.','The footsteps stopped. And right then your phone lit up in the dark.'],
      ['Kunal|tu kahaan hai 😂','Kunal|where are you 😂'],
      ['Abhishek|Phone. Chhupao.','Abhishek|The phone. Hide it.']]}],
    goal:['Saans rok ke button dabaye rakho, jab tak woh na jaaye.','Hold the button and don’t breathe until they’ve gone.'],
    hints:[['Ungli mat uthao, hilao bhi mat.','Don’t lift your finger. Don’t slide it either.'],['Gola poora hone tak dabaye rakho.','Keep holding until the ring closes.']],
    play:{type:'hold',sec:7,label:['Saans roko','Hold your breath'],slip:['Tumne saans li. Us taraf bhi kisi ne saans li.','You breathed. So did somebody on the other side.']},
    win:A(['Torch jalao','Torch on'],'raju',{head:['Khatt. Phir chhapaak.','Clang. Then a splash.'],learn:['Us taraf waale ke haath se paani ka jug gir gaya. Woh tumse zyada dara hua hai.','Whoever’s over there just dropped a jug of water. They’re more scared than you are.']})}),

  S('raju',{time:'18:18',place:['Sewri / Torch ke saamne','Sewri / In the torchlight'],title:['“Main nahi hoon!”','“I’m not here!”'],threat:truckClock,mood:'tense',sfx:'glass',shake:true,
    text:[
      ['Raju|Main nahi hoon!','Raju|I’m not here!'],
      ['Abhishek|Kaun nahi hai?','Abhishek|Who’s not here?'],
      ['Raju|Raju.','Raju|Raju.'],
      ['Mutthi mein naya paanch sau ka note. Kaan par neela pen.','A brand new five-hundred note in his fist. A blue pen behind his ear.']],
    goal:['Uski baatein suno. Jo jhooth hai, us par sahi saboot rakho.','Hear him out. Put the right proof on the line that’s a lie.'],
    hints:[['Phool kaise gire, is par Raju ki baat dhyaan se suno. Kisi ne pehle se kuch likha tha.','Listen to what Raju says about the flowers. Somebody had written something down beforehand.'],['“Apne aap gire” waali line chuno. Phir phaada hua kaagaz dikhao.','Pick the line “They fell by themselves.” Then show him the torn paper.']],
    play:{type:'confront',who:'raju',art:{draw:'c03_raju'},lie:2,proof:'parchi',cards:['tray','teen','takhta','parchi'],lines:[
      {t:['Main khaana deta hoon, madam. Paani mera kaam hi nahi hai.','I serve food, madam. Water isn’t even my job.'],press:['Raju|Haan, paani ki parchi par mera naam hai. Kyunki… likhai achhi hai meri.','Raju|Yes, my name’s on the water slip. That’s because… I’ve got nice handwriting.']},
      {t:['Tray rakhi aur nikal gaya. Do second ka kaam tha.','I put the tray down and left. It took two seconds.'],press:['Raju|Chaalees samose the usme. Ginti mein untaalees nikle. Us baare mein main kuch nahi jaanta.','Raju|There were forty samosas on it. They counted thirty-nine. I know nothing about that.']},
      {t:['Phool? Woh toh apne aap gire. Main khud darr gaya tha.','The flowers? They fell by themselves. Gave me a fright too.'],press:['Raju|Hawa thi, madam. Samundar ke paas hawa hoti hai. School mein padha hai.','Raju|It was the wind, madam. You get wind by the sea. We did it in school.']},
      {t:['Ye paanch sau? Tip hai. Shaadi thi na.','This five hundred? It’s a tip. It was a wedding.'],press:['Raju|Kisne di? Ek bahut khush aadmi ne.','Raju|Who from? A very happy man.']}],
      wrong:{
        tray:['Raju|Haan, ye main hoon. Tray rakhi, phir phool gire. Toh? Main hawa hoon kya?','Raju|Yes, that’s me. Tray went down, then the flowers fell. So? What am I, the wind?'],
        teen:['Raju|Light ki company? Madam, main samose ki line mein hoon.','Raju|A lighting company? Madam, I’m in samosas.'],
        parchi:['Raju|Kaagaz? Tray maine rakhi, mana kiya kya? Phoolon ka mujhe kya pata.','Raju|A paper? I put the tray down. Did I say I didn’t? What would I know about flowers?'],
        takhta:['Raju|Itna bada board? Mere haath dekhiye. Main toh jug bhi gira deta hoon.','Raju|A board that size? Look at my arms. I can’t even hold on to a jug.']},
      next:['Raju ko saans lene do','Let Raju breathe'],
      miss:['Raju|Dekha? Kuch nahi hai aapke paas. Main jaaun?','Raju|See? You’ve got nothing. Can I go?'],
      win:[
        ['Mysa|“Tray rakhte hi kholna.” Ye kisne likha, Raju?','Mysa|“Drop it when the tray goes down.” Who wrote this, Raju?'],
        ['Raju|Par ye toh maine phaad diya tha!','Raju|But I tore that up!'],
        ['Abhishek|Paanch star.','Abhishek|Five stars.'],
        ['Raju|Madam… maine abhi zor se bola kya?','Raju|Madam… did I say that out loud?'],
        ['Mysa|Haan, Raju. Zor se.','Mysa|Yes, Raju. Out loud.']]},
    win:A(['Ab bottle ke baare mein poochho','Now ask him about the bottle'],'pen',{learn:['Raju ko pehle se pata tha ki uski tray rakhte hi phool girenge. Camera nau minute andha rahe, isliye.','Raju knew the flowers would drop as soon as he put the tray down. It was all to blind the camera for nine minutes.']})}),

  S('pen',{time:'18:22',place:['Sewri / Torch ke saamne','Sewri / In the torchlight'],title:['“Kisi ka bhi haath ho sakta hai.”','“That could be anyone’s hand.”'],art:{draw:'c03_raju',bare:true},threat:truckClock,mood:'tense',
    text:[
      ['Mysa|Phoolon se camera andha hua. Phir peti mein bottle kisne rakhi?','Mysa|The flowers blinded the camera. Then who put the bottle in the crate?'],
      ['Raju|Khidki se? Mujhe kya pata. Kisi ka bhi haath ho sakta hai.','Raju|Through the window? How would I know? That could be anyone’s hand.'],
      ['Mysa|Khidki ka naam maine nahi liya, Raju.','Mysa|I never said anything about a window, Raju.']],
    goal:['Khidki waale haath mein kuch tha. Wahi cheez Raju ke paas dhoondho.','The hand at the window was holding something. Find it on Raju.'],
    spots:[
      H(69,40,['Uski mutthi','His fist'],null,{once:true,say:['Raju|Ye note? Khidki waale haath mein note thodi tha… matlab, mujhe kya pata.','Raju|This note? There was no note in the hand at the window… I mean, how would I know.']}),
      H(56,13,['Kaan ke peechhe','Behind his ear'],'paisa',{set:'c3_pen'}),
      H(26,64,['Jug','The jug'],null,{once:true,say:['Raju|Jug khaali hai, madam. Aadha paani aapke jooton par hai.','Raju|The jug’s empty, madam. Half of it’s on your shoes.']})]}),

  S('paisa',{time:'18:26',place:['Sewri / Set ke peechhe','Sewri / Behind the set'],title:['“Maine maara kya?”','“Did I kill him?”'],art:{art:'crate1',x:20,y:42,zoom:2.2},threat:truckClock,mood:'still',
    text:[
      ['Raju|Datta dada ne bola, ek bottle kam hai. Khidki se rakh de. Paanch sau.','Raju|Datta dada said they’re one short, put it in through the window. Five hundred.'],
      ['Raju|Main ye note lautane aaya tha. Dada mile hi nahi.','Raju|I came here to give him the note back. He wasn’t here.'],
      ['Uski hatheli mein uske apne naakhunon ke chaar nishaan hain.','His own nails have left four marks in his palm.'],
      ['Raju|Madam… Daksh sir ko maine maara kya?','Raju|Madam… did I kill Daksh sir?']],
    spots:[H(34,43,['Dhakkan par R','The R on the cap'],null,{secret:true,once:true,say:['Raju|Woh meri waali hai. Har bottle par R likhta hoon, nahi toh thekedaar paise kaat leta hai.','Raju|That one’s mine. I put an R on every bottle, or the contractor takes it out of my pay.']})],
    goal:['Tumhe sach mein nahi pata. Raju ko kya bologi?','You honestly don’t know. What do you tell Raju?'],
    actions:[
      A(['“Mujhe nahi pata. Police ko aaj hi sab batao.”','“I don’t know. Tell the police everything. Tonight.”'],'truck',{set:'c3_police',note:['raju','datta'],bond:{kadam:1}}),
      A(['“Ghar jaao. Kal subah main tumhare saath chalungi.”','“Go home. I’ll go with you in the morning.”'],'truck',{set:'c3_home',note:['raju','datta']})]}),

  S('truck',{time:'18:48',place:['Sewri / Studio ka gate','Sewri / The studio gate'],title:['Do truck, ek constable','Two trucks, one constable'],art:{draw:'c03_over',bg:'c03_truck',engine:true,pick:true},threat:truckClock,mood:'tense',sfx:'engine',shake:true,
    text:[
      ['Board gayab hai. Kisi ne use truck mein chadha diya. Dono truck chalu ho gaye.','The board’s gone. Somebody’s loaded it. Both trucks have started up.'],
      ['Shinde|Madam, main ek hi rok sakta hoon! Kaunsa?','Shinde|Madam, I can only stop one! Which one?']],
    goal:['Kale ka board kis truck mein hai? Ek hi rukega.','Which truck has Kale’s board? You only get one.'],
    timer:{sec:25,say:['Gate khul raha hai','The gate’s opening'],goto:'truckG',set:'c3_sign'},
    variants:[
      {if:'c3_called',timer:{sec:18,say:['Pehla truck gate par hai','The first truck’s at the gate'],goto:'truckG',set:'c3_sign'}},
      {if:'c3_chilla',timer:{sec:18,say:['Pehla truck gate par hai','The first truck’s at the gate'],goto:'truckG',set:'c3_sign'},text:[
        ['Board gayab hai. Kisi ne use truck mein chadha diya. Dono truck chalu ho gaye.','The board’s gone. Somebody’s loaded it. Both trucks have started up.'],
        ['Shinde|Dopahar se bhaagne ki jaldi mein hain, madam! Main ek hi rok sakta hoon. Kaunsa?','Shinde|They’ve been rushing to get out since this afternoon, madam! I can only stop one. Which?']]}],
    actions:[
      A(['Bartan waala. Bade bade pateele chadhe hain.','The one loaded with cooking pots.'],'truckG',{set:'c3_sign'}),
      A(['Set waala. Upar kaagaz ka aadha chaand hai.','The one with the set. There’s a paper half moon on top.'],'truckS',{set:'c3_moon'})]}),

  S('truckG',{time:'18:50',place:['Sewri / Studio ka gate','Sewri / The studio gate'],title:['Chaand gate se nikal gaya','The moon’s gone through the gate'],threat:truckClock,mood:'tense',sfx:'whoosh',
    art:{draw:'c03_over',bg:'c03_gaya',sheet:{style:'form',head:['Truck rokne ki request','Request to stop a truck'],lines:[['Naam: ________________','Name: ________________'],['Intezaar ka kharcha main doongi.','I will pay for the waiting time.'],['Copy: gate, police, malik','Copies: gate, police, owner']]}},
    text:[
      ['Shinde|Aage kaante par rukwa sakta hoon. Par kisi ko apna naam likhna padega.','Shinde|I can have it held at the weighbridge. But somebody has to put their name to it.'],
      ['Mysa|Aur copy malik ko jaayegi. Yaani Datta ko.','Mysa|And a copy goes to the owner. To Datta.']],
    actions:[A(['Apna poora naam likho: Mysa Sahay','Sign it in full: Mysa Sahay'],'truckS')]}),

  S('truckS',{time:'18:50',place:['Sewri / Studio ka gate','Sewri / The studio gate'],title:['Board ke peechhe','The back of the board'],threat:truckClock,mood:'tense',sfx:'sting',
    text:[
      ['Do aadmiyon ne kaagaz ka chaand beech hawa mein rok liya. Neeche Kale ka board mila.','Two men stopped the paper moon in mid-air. Kale’s board was underneath.'],
      ['Abhishek|Ulta karo. Peechhe kisi ki lambai likhi hai.','Abhishek|Turn it over. Somebody’s height is written on the back.']],
    variants:[
      {if:'c3_sign',time:'18:58',place:['Sewri / Kaante par','Sewri / The weighbridge'],text:[
        ['Truck kaante par ruka. Kaagaz par tumhara poora naam hai. Board mil gaya.','The truck’s been held at the weighbridge. Your full name’s on the form. You’ve got the board.'],
        ['Abhishek|Ulta karo. Peechhe kisi ki lambai likhi hai.','Abhishek|Turn it over. Somebody’s height is written on the back.']]},
      {if:'c3_chilla',play:board(false),text:[
        ['Do aadmiyon ne kaagaz ka chaand beech hawa mein rok liya. Neeche Kale ka board mila.','Two men stopped the paper moon in mid-air. Kale’s board was underneath.'],
        ['Abhishek|Ulta karo. Peechhe bhi kuch likha hai.','Abhishek|Turn it over. There’s writing on the back.']]},
      {if:['c3_chilla','c3_sign'],text:[
        ['Truck kaante par ruka. Kaagaz par tumhara poora naam hai. Board mil gaya.','The truck’s been held at the weighbridge. Your full name’s on the form. You’ve got the board.'],
        ['Abhishek|Ulta karo. Peechhe bhi kuch likha hai.','Abhishek|Turn it over. There’s writing on the back.']]}],
    goal:['Do line chhuo: kal ki tareekh, aur woh aadmi jiska naam Raju ne liya.','Tap two lines: tomorrow’s date, and the man Raju named.'],
    hints:[['Aaj 24 February hai. Kal ke kaam ke aage kya likha hai?','Today is 24 February. What does it say next to tomorrow’s job?'],['Raju ne “Datta dada” kaha tha. Board par sahi kisne ki hai?','Raju said “Datta dada”. Who signed this board?']],
    play:board(true),
    win:A(['Kadam ko call karo: “Kunal ka stage abhi khulwaiye.”','Ring Kadam: “Take Kunal’s stage apart. Now.”'],'p4',{note:'chaar',head:['Kaam poora','Work done'],learn:['“Datta dada” hi D. Kale hai. Dopahar ko Kunal ke pair ke neeche tape usi ne lagayi thi. Kunal ka show kal hai, par uska kaam poora ho chuka hai.','“Datta dada” is D. Kale. He put that tape under Kunal’s feet this afternoon. The show’s tomorrow. His work on it is already done.']})}),

  // ================= 4 · FOUR WORDS =================
  S('p4',{part:4,at:3,jump:['Shaam 19:05','19:05 that evening'],title:['Chaar shabd','Four words'],art:{art:'wait',x:26,y:12,zoom:1.05},mood:'night',
    ask:['Abhishek 2016 ki report ki baat kyun taal raha hai?','Why does Abhishek keep dodging that 2016 report?'],
    text:[
      ['Kadam Kunal ka stage abhi khulwa rahe hain. Kal tak doosri company naya stage lagayegi.','Kadam’s having Kunal’s stage pulled down right now. A different company will have a new one up by tomorrow.'],
      ['Datta ghar par nahi mila. Police se das minute pehle kisi ne use khabar de di thi.','Datta wasn’t at home. Somebody had tipped him off ten minutes before the police got there.'],
      ['Tumne subah se kuch khaya nahi. Abhishek ki gaadi mein ek dabba hai.','You haven’t eaten since this morning. There’s a lunchbox in Abhishek’s car.']],
    actions:[A(['Gaadi mein baitho','Get in the car'],'khaana')]}),

  S('khaana',{time:'19:05',place:['Sewri / Abhishek ki gaadi','Sewri / Abhishek’s car'],title:['“Tumne khaya, Vakeel sahiba?”','“Have you eaten, Vakeel sahiba?”'],art:{art:'objP0308',x:92,y:12,zoom:1.05},mood:'quiet',
    text:[
      ['Abhishek|Pyaaz alag katori mein hai. Isliye aadha star kam.','Abhishek|The onions are in a separate bowl. I’ve taken off half a star.'],
      ['Mysa|Tumhe kaise pata mujhe pyaaz pasand nahi?','Mysa|How do you know I don’t like onions?'],
      ['Abhishek|Baarah saal se dekh raha hoon.','Abhishek|I’ve been watching for twelve years.'],
      ['Tumhara phone jala. Kunal: “tu akeli hai?”','Your phone lights up. Kunal: “are you alone?”']],
    goal:['Kunal ka ajeeb message. Abhishek bhi tumhari screen dekh raha hai.','An odd message from Kunal. Abhishek can see your screen too.'],
    actions:[
      A(['“Nahi. Kyun?” Phone ulta rakho, khaana khao.','“No. Why?” Put the phone face down and eat.'],'box',{set:'c3_notalone',bond:{abhishek:1}}),
      A(['“Haan, akeli hoon. Bol.”','“Yes, I’m alone. Talk to me.”'],'box',{set:'c3_akeli',bond:{kunal:1}})]}),

  S('box',{time:'19:12',place:['Abhishek ki gaadi / Peechhe ki seat','Abhishek’s car / The back seat'],title:['Camera ka box','The camera case'],art:'phoneAbhishek',mood:'night',sfx:'buzz',
    text:[
      ['Abhishek|Do chai laata hoon. Kadam ki file main khud dhoondh lunga, tum rehne do.','Abhishek|I’ll get two teas. Leave Kadam’s file, I’ll find it myself.'],
      ['Woh gaya. Uska phone do baar baja.','He went. His phone buzzed twice.']],
    variants:[{if:'c3_akeli',text:[
      ['Abhishek|Akeli ho? Theek hai. Phir bhi do chai laata hoon.','Abhishek|Alone, are you? Fine. I’ll get two teas anyway.'],
      ['Abhishek|Kadam ki file main khud dhoondh lunga, tum rehne do.','Abhishek|And leave Kadam’s file. I’ll find it myself.'],
      ['Woh gaya. Uska phone do baar baja.','He went. His phone buzzed twice.']]}],
    goal:['Usne kaha, rehne do. Phir bhi: file kahaan hai?','He said leave it. All the same, where’s the file?'],
    spots:[
      H(42,34,['Phone','Phone'],null,{once:true,say:['Kadam|19:11. 2016 ki report. Teesri baar poochh raha hoon.','Kadam|19:11. The 2016 report. This is the third time I’m asking.']}),
      H(76,80,['Dhakkan ke neeche','Under the lid'],'report'),
      H(11,30,['Headphone ke neeche','Under the headphones'],null,{secret:true,once:true,set:'c3_chhatri',note:'chhatri',say:['Ek chhoti parchi: “2022. Kis ki chhatri li thi? Lauta doon.” Woh chhatri tumhari thi.','A small tag: “2022. Whose umbrella did I borrow? Must return it.” It was yours.']}),
      H(86,23,['Laal batti ke peechhe','Behind the red lights'],null,{secret:true,once:true,set:'c3_patti',note:'patti',say:['Kisi photo ki kati hui patti. Safed saari, chaandi ki ek lat. Ye tum ho. Usne tumhe photo se kaat diya hai.','A strip cut off a photo. A white sari, a silver streak. It’s you. He’s cut you out of a picture.']})]}),

  S('report',{time:'19:14',place:['Abhishek ki gaadi / Peechhe ki seat','Abhishek’s car / The back seat'],title:['Syaahi abhi geeli hai','The ink’s still wet'],mood:'still',
    text:[['Plastic ke cover mein ek purani report. Do line par kaala marker hai. Aaj ka. Ungli par lag raha hai.','An old report in a plastic sleeve. Two lines have been blacked out. Today. It’s coming off on your finger.']],
    goal:['Ungli se ragdo. Abhishek ne kya chhupaya hai?','Rub it with your finger. What’s Abhishek hiding?'],
    hints:[['Kaali patti par ungli aage peechhe chalao.','Move your finger back and forth over the black strip.'],['Do patti hain. Dono ko ek sire se doosre sire tak ragdo.','There are two strips. Rub each one from end to end.']],
    play:{type:'redact',desk:{art:'phoneAbhishek',x:84,y:96,zoom:1.9},paper:reportPaper,hide:[3,5]},
    win:A(['Gaadi ka darwaaza khula','The car door opens'],'dochai',{note:'report16',head:['Chaar shabd','Four words'],learn:['Witness gayab thi. Abhishek ne paanch photo kheenchi, ek jama ki, aur likha: koi gadbad nahi. Talaash ruk gayi. Aur tum case jeet gayi.','The witness was missing. Abhishek took five photos, handed in one, and wrote that nothing was wrong. The search stopped. And you won.']})}),

  S('dochai',{time:'19:17',place:['Abhishek ki gaadi','Abhishek’s car'],title:['Baarah saal. Usne kuch nahi bataya.','Twelve years, and he never said'],art:{art:'wait',x:53,y:100,zoom:2.5},mood:'still',
    text:[
      ['Abhishek|Ek bina shakkar. Chaar star. Chai waala khud apni chai pee raha tha.','Abhishek|One without sugar. Four stars. The tea man was drinking his own tea.'],
      ['Report ab bhi tumhare haath mein hai. Usne abhi dekha nahi.','The report’s still in your hand. He hasn’t noticed yet.']],
    goal:['Abhi poochhogi, ya use khud bataane ka mauka dogi?','Do you ask him now, or give him the chance to tell you?'],
    actions:[
      A(['“Ye kya hai, Abhishek?”','“What is this, Abhishek?”'],'ladai',{set:'c3_asked'}),
      A(['Report waapas rakho. Chai le lo.','Put the report back. Take the tea.'],'syaahi',{set:'c3_kept'})]}),

  S('ladai',{time:'19:18',place:['Abhishek ki gaadi','Abhishek’s car'],title:['“Purana kaagaz hai, bas.”','“It’s just an old piece of paper.”'],mood:'tense',
    text:[
      ['Abhishek|Pehle tum batao. Subah ka message jhooth tha na?','Abhishek|You first. That message this morning was a lie, wasn’t it?'],
      ['Mysa|Haan. Ab tumhari baari.','Mysa|Yes. Your turn.']],
    variants:[
      {if:'c3_honest',text:[
        ['Abhishek|Subah tumne mujhe sach bata diya tha. Main poora din himmat hi nahi kar paaya.','Abhishek|You told me the truth this morning. I’ve been trying to do the same all day.'],
        ['Mysa|Toh ab bolo.','Mysa|Then say it now.']]},
      {if:'c3_patti',play:fight('patti')},{if:'c3_chhatri',play:fight('chhatri')},{if:['c3_patti','c3_chhatri'],play:fight('patti','chhatri')}],
    goal:['Suno. Uski kaunsi baat report se mel nahi khaati?','Hear him out. Which line doesn’t match the report?'],
    hints:[['Report par do line kaali thi. Upar waali phir se yaad karo.','Two lines were blacked out. Think back to the upper one.'],['Paanch photo kheenchi, ek jama ki. “Sab likh diya tha” par report rakho.','Five photos taken, one handed in. Put the report on “I wrote down everything.”']],
    play:fight(),
    win:A(['Chai dashboard par rakho. Utar jaao.','Leave the tea on the dashboard. Get out.'],'p5',{quiet:true,head:['Neeche ka naam','The name underneath'],learn:['Woh chaar shabd court mein tumne zor se padhe the. Neeche kiska naam hai, ye tumne kabhi dekha hi nahi.','You read those four words out loud in court. You never looked to see whose name was underneath.']})}),

  S('syaahi',{time:'19:18',place:['Abhishek ki gaadi','Abhishek’s car'],title:['Dono ne chai pee','You both drank your tea'],art:{art:'c03_syaahi',x:24,y:100,zoom:1.22},mood:'still',
    text:[
      ['File ka naam kisi ne nahi liya.','Neither of you mentioned the file.'],
      ['Abhishek|Haath dho lena, Vakeel sahiba.','Abhishek|You should wash your hands, Vakeel sahiba.'],
      ['Tumhare angoothe par kaali syaahi hai. Usne dekh li.','There’s black ink on your thumb. He’s seen it.']],
    actions:[A(['Haath jeb mein daal lo','Put your hand in your pocket'],'p5')]}),

  // ================= 5 · TWO CALLS =================
  S('p5',{part:5,at:4,jump:['Raat 20:40','20:40 at night'],title:['Do call','Two calls'],art:{art:'mysa',x:80,y:8,zoom:1.05,tint:'night'},mood:'night',
    ask:['Kunal aaj itni ajeeb baatein kyun kar raha hai?','Why is Kunal being so strange today?'],
    text:[
      ['2011 mein Kunal ki gaadi se Mahim mein ek aadmi mara. 2012 mein tumne Kunal ko bacha liya.','In 2011 Kunal’s car killed a man at Mahim. In 2012 you got him off.'],
      ['Agar Kunal woh sach likh kar police ko de de, toh uska naam list se kat sakta hai.','If Kunal gives the police the truth in writing, his name can come off the list.'],
      ['Raju ne Kadam ko sab bata diya. Uske thekedaar ne use usi waqt kaam se nikaal diya.','Raju told Kadam everything. His contractor sacked him on the spot.']],
    variants:[{if:'c3_home',text:[
      ['2011 mein Kunal ki gaadi se Mahim mein ek aadmi mara. 2012 mein tumne Kunal ko bacha liya.','In 2011 Kunal’s car killed a man at Mahim. In 2012 you got him off.'],
      ['Agar Kunal woh sach likh kar police ko de de, toh uska naam list se kat sakta hai.','If Kunal gives the police the truth in writing, his name can come off the list.'],
      ['20:10 par Raju ka message aaya: “madam, gali mein ek aadmi khada hai. mere ghar ko dekh raha hai.”','At 20:10 Raju messaged: “madam, there’s a man standing in the lane. he’s looking at my house.”']]}],
    actions:[A(['Kunal ka naya message kholo','Open Kunal’s new message'],'kunal2')]}),

  S('kunal2',{time:'20:41',place:['Kunal ki chat','Your chat with Kunal'],title:['“tu likh de na”','“you write it for me”'],art:{art:'fort',x:3,y:4,zoom:1.2},mood:'night',
    text:[['Zarine abhi ghar gayi. Office mein ab sirf tum ho.','Zarine’s just gone home. There’s only you in the office now.']],
    play:{type:'chat',with:'kunal',head:contactK,lines:[
      ['Kunal|ab toh akeli hai na','Kunal|you’re alone now right'],
      ['Kunal|police waala kaagaz tu likh de na. tu achha likhti hai','Kunal|you write the police thing for me. you’re good at writing'],
      ['Mysa|Nahi. Tere haath ka likha chahiye.','Mysa|No. It has to be in your own hand.'],
      ['Kunal|haan haan. ek baat bata','Kunal|yeah yeah. tell me something'],
      ['Kunal|mahim ke pul par woh safed lakeer ab bhi hai kya','Kunal|is that white line still there on the bridge at mahim']]},
    variants:[{if:'c3_akeli',play:{type:'chat',with:'kunal',head:contactK,lines:[
      ['Kunal|shaam ko tu akeli thi. bula leti toh aa jaata yaar','Kunal|you were alone this evening. i’d have come if you’d called yaar'],
      ['Kunal|police waala kaagaz tu likh de na. tu achha likhti hai','Kunal|you write the police thing for me. you’re good at writing'],
      ['Mysa|Nahi. Tere haath ka likha chahiye.','Mysa|No. It has to be in your own hand.'],
      ['Kunal|haan haan. ek baat bata','Kunal|yeah yeah. tell me something'],
      ['Kunal|mahim ke pul par woh safed lakeer ab bhi hai kya','Kunal|is that white line still there on the bridge at mahim']]}}],
    goal:['Kal Mahim ka pata, aaj sadak ki ek lakeer. Kya bologi?','Yesterday it was an address in Mahim. Now it’s a line on the road. What do you say?'],
    actions:[
      A(['“Tujhe woh lakeer yaad hai?”','“You remember that line?”'],'doghanti',{set:'c3_line',bond:{kunal:1}}),
      A(['“Woh sab chhod. Kaagaz likh.”','“Leave that. Write the paper.”'],'doghanti',{set:'c3_push'})]}),

  S('doghanti',{time:'20:44',place:['Fort / Office mein tum akeli','Fort / Alone in the office'],title:['Dono ek saath call kar rahe hain','They’re both ringing at once'],mood:'tense',sfx:'ring',shake:true,
    art:{draw:'c03_ring',a:contactK,b:contactA},
    text:[
      ['Abhishek ne gaadi waali baat ke baad pehli baar phone kiya hai.','It’s the first time Abhishek has rung since the car.'],
      ['“Raat ko mat uthana.” Kunal ka naam tumne khud aise save kiya tha.','“Don’t pick up at night.” You saved Kunal under that name yourself.'],
      ['Jiska call chhodogi, woh aaj raat dobara nahi karega.','Whoever you leave ringing won’t try again tonight.']],
    variants:[{if:'c3_kept',text:[
      ['Abhishek ne pehle ek line likhi: “Ek baat batani hai. Aaj hi.”','Abhishek wrote first: “I have to tell you something. Tonight.”'],
      ['“Raat ko mat uthana.” Kunal ka naam tumne khud aise save kiya tha.','“Don’t pick up at night.” You saved Kunal under that name yourself.'],
      ['Jiska call chhodogi, woh aaj raat dobara nahi karega.','Whoever you leave ringing won’t try again tonight.']]}],
    goal:['Kiska call uthaogi?','Whose call do you take?'],
    timer:{sec:15,say:['Ghanti band hone waali hai','They’re about to ring off'],goto:'nocall',set:'c3_none'},
    actions:[A(['Kunal ka call','Kunal’s call'],'kcall',{set:'c3_k'}),A(['Abhishek ka call','Abhishek’s call'],'acall',{set:'c3_a'})]}),

  S('kcall',{time:'20:45',place:['Phone / Kunal','Phone / Kunal'],title:['“ek line likhi. phir kaat di”','“i wrote one line. then i crossed it out”'],art:{art:'chai',x:86,y:18,zoom:1.7,tint:'night'},mood:'night',
    play:{type:'call',with:'kunal',lines:[
      ['Kunal|police waale ke jooton mein ghanti laga do yaar. main har baar darr jaata hoon','Kunal|put a bell on this cop’s shoes yaar. he makes me jump every time'],
      ['Mysa|Kuch likha?','Mysa|Have you written anything?'],
      ['Kunal|ek line likhi. phir kaat di','Kunal|one line. then i crossed it out'],
      ['Kunal|us raat main bhaag gaya tha. kitna bhaaga, kabhi gina nahi','Kunal|i ran that night. i never counted how far'],
      ['Kunal|tune bola ghar baith. ghar mein bahut awaaz hai yaar','Kunal|you said stay home. it’s so loud at home yaar']]},
    variants:[{if:'c3_with',play:{type:'call',with:'kunal',lines:[
      ['Kunal|police waale ke jooton mein ghanti laga do yaar. main har baar darr jaata hoon','Kunal|put a bell on this cop’s shoes yaar. he makes me jump every time'],
      ['Mysa|Kuch likha?','Mysa|Have you written anything?'],
      ['Kunal|ek line likhi. phir kaat di','Kunal|one line. then i crossed it out'],
      ['Kunal|us raat main bhaag gaya tha. kitna bhaaga, kabhi gina nahi','Kunal|i ran that night. i never counted how far'],
      ['Kunal|tune bola tha kal saath rahegi. kal se pehle bhi raat hoti hai yaar','Kunal|you said you’d be with me tomorrow. there’s a night before tomorrow yaar']]}}],
    goal:['Abhishek ki ghanti band ho gayi. Kunal ko kya bologi?','Abhishek’s call has rung out. What do you say to Kunal?'],
    actions:[
      A(['“Wahi line phir se likh. Bas wahi ek.”','“Write that line again. Just that one.”'],'taxi',{set:'c3_ksoft',bond:{kunal:1}}),
      A(['“Mujhe mat bata. Kadam ko bata.”','“Don’t tell me. Tell Kadam.”'],'taxi',{set:'c3_khard'})]}),

  S('acall',{time:'20:45',place:['Phone / Abhishek','Phone / Abhishek'],title:['“Raaz mera nahi hai.”','“It isn’t my secret.”'],art:{art:'abhicall',x:38,y:22,zoom:1.35,tint:'night'},mood:'night',
    play:{type:'call',with:'abhishek',lines:[
      ['Abhishek|Tumhari chai ab bhi dashboard par hai. Thandi.','Abhishek|Your tea’s still on the dashboard. Cold.'],
      ['Mysa|Jo bolna hai, bolo.','Mysa|Say what you rang to say.'],
      ['Abhishek|Baaki chaar photo phaad sakta tha. Nahi phaadi.','Abhishek|I could have torn up those four photos. I didn’t.'],
      ['Mysa|Unmein kya hai?','Mysa|What’s in them?'],
      ['Abhishek|Ek mein kisi aur ka raaz hai. Mera hota toh aaj bata deta.','Abhishek|One of them is somebody else’s secret. If it were mine, I’d tell you now.']]},
    variants:[{if:'c3_kept',play:{type:'call',with:'abhishek',lines:[
      ['Abhishek|Syaahi nikli?','Abhishek|Did the ink come off?'],
      ['Mysa|Nahi.','Mysa|No.'],
      ['Abhishek|Main chahta tha tum mujhse suno. Kaagaz se nahi.','Abhishek|I wanted you to hear it from me. Not from a piece of paper.'],
      ['Mysa|Paanch photo kheenchi, ek di. Baaki chaar?','Mysa|You took five and gave them one. The other four?'],
      ['Abhishek|Ek mein kisi aur ka raaz hai. Mera hota toh aaj bata deta.','Abhishek|One of them is somebody else’s secret. If it were mine, I’d tell you now.']]}}],
    goal:['Kunal ki ghanti band ho gayi. Abhishek intezaar kar raha hai.','Kunal’s call has rung out. Abhishek’s waiting.'],
    actions:[
      A(['“Us case mein chup main bhi rahi thi.”','“I kept quiet about that case too.”'],'taxi',{set:'c3_both',bond:{abhishek:1}}),
      A(['“Kal se mujhe kaam ke liye phone mat karna.”','“From tomorrow, don’t ring me about work.”'],'taxi',{set:'c3_cut',bond:{abhishek:-1}})]}),

  S('nocall',{time:'20:45',place:['Fort / Office mein tum akeli','Fort / Alone in the office'],title:['Do missed call','Two missed calls'],mood:'still',
    art:{screen:{head:['20:45','20:45'],sub:['Do missed call','Two missed calls'],lines:[['Kunal|rehne de','Kunal|forget it'],['Abhishek|Ms. Sahay. Report attached.','Abhishek|Ms. Sahay. Report attached.']]}},
    text:[
      ['Tumne dono ko bajne diya. Kisi ne dobara nahi milaya.','You let them both ring out. Neither one tried again.'],
      ['Abhishek ne tumhe kabhi “Ms. Sahay” nahi likha tha.','Abhishek has never called you “Ms. Sahay” before.']],
    actions:[A(['Neeche jaao. Ira taxi rok ke khadi hai.','Go down. Ira’s holding a taxi.'],'taxi')]}),

  S('taxi',{time:'21:00',place:['Taxi / Fort se Dadar','Taxi / Fort to Dadar'],title:['“Paani khol doon?”','“Shall I open the water?”'],art:{art:'c03_paani',x:47,y:10,zoom:1},mood:'still',
    text:[
      ['Ira|21:00, Ma’am. Aapki goli.','Ira|21:00, Ma’am. Your tablet.'],
      ['Do raat pehle tumne ek bottle kholi thi. Seal tootne ki awaaz nahi aayi thi.','Two nights ago you opened a bottle. You didn’t hear the seal break.'],
      ['Ira|Paani khol doon?','Ira|Shall I open the water?']],
    variants:[{if:'far',text:[
      ['Ira|21:00, Ma’am. Aapki goli.','Ira|21:00, Ma’am. Your tablet.'],
      ['Do raat pehle Daksh ne aisi hi ek bottle se paani piya tha.','Two nights ago Daksh drank from a bottle just like this one.'],
      ['Ira|Paani khol doon?','Ira|Shall I open the water?']]}],
    goal:['Bottle Ira ke haath mein hai. Uska angootha dhakkan par hai.','Ira’s holding the bottle. Her thumb is on the cap.'],
    actions:[
      A(['“Khol do.”','“Go ahead.”'],'online',{set:'c3_iracap',bond:{ira:1}}),
      A(['“Do. Main kholti hoon.”','“Give it here. I’ll do it.”'],'online',{set:'c3_mycap'})]}),

  S('online',{time:'21:15',place:['Taxi / Fort se Dadar','Taxi / Fort to Dadar'],title:['Likhta hai, mita deta hai','He types. He deletes.'],mood:'night',sfx:'buzz',
    art:{draw:'c03_online',name:contactK},
    text:[
      ['Kunal|haan, lakeer yaad hai. roz yaad aati hai','Kunal|yeah i remember the line. every single day'],
      ['Phir teen message aaye. Teeno mita diye.','Three more came. He deleted all three.'],
      ['Ira|21:15, Ma’am. Kal isi waqt.','Ira|21:15, Ma’am. This time tomorrow.']],
    variants:[{if:'c3_push',text:[
      ['Kunal|likh raha hoon baba. bas jagah theek nahi hai','Kunal|i’m writing it ok. it’s just the wrong place for it'],
      ['Phir teen message aaye. Teeno mita diye.','Three more came. He deleted all three.'],
      ['Ira|21:15, Ma’am. Kal isi waqt.','Ira|21:15, Ma’am. This time tomorrow.']]}],
    goal:['Woh do second ke liye online aata hai. Usi waqt call lagao.','He’s online for two seconds at a time. Ring him right then.'],
    hints:[['Nishaan ko do baar aate jaate dekho, phir dabao.','Watch the marker go across twice before you press.'],['Beech ka hissa “online” hai. Har galti ke baad woh thoda bada ho jaata hai.','The middle part is “online”. It gets a little wider every time you miss.']],
    play:{type:'beat',zone:[.42,.58],speed:1.05,label:['Beech mein: online','In the middle: online'],button:['Call lagao','Ring him'],miss:['Last seen 21:15. Woh chala gaya.','Last seen 21:15. He’s gone again.']},
    win:A(['Taxi ghar par ruki','The taxi stops at home'],'ghar',{head:['Baarah second ki call','A twelve-second call'],learn:['Kunal|tu akeli hai?\nMysa|Taxi mein hoon. Tu kahaan hai?\nKunal|matlab akeli nahi hai\nCall kat gaya. Peechhe gaadi ka indicator chal raha tha. Tik. Tik.','Kunal|are you alone?\nMysa|I’m in a taxi. Where are you?\nKunal|so you’re not alone\nHe hung up. Behind him a car’s indicator was going. Tick. Tick.']})}),

  S('ghar',{time:'22:06',place:['Dadar / Tumhara ghar','Dadar / Home'],title:['“Teri ma’am gin rahi hai.”','“Your ma’am is counting.”'],art:{art:'chair',tint:'night'},mood:'train',
    text:[
      ['Taxi mein seal saaf tooti thi. Kat. Dhakkan Ira ki mutthi mein hi reh gaya.','The seal broke cleanly in the taxi. Click. Ira kept the cap in her fist.'],
      ['Maa|Is ladki ne meri baah si di. Tune baarah saal mein ek button nahi lagaya.','Maa|This girl’s mended my sleeve. Twelve years, and you’ve never sewn on a button.'],
      ['Maa|Ek roti aur le, beta. Teri ma’am gin rahi hai.','Maa|Have another roti, beta. Your ma’am is counting.']],
    variants:[{if:'c3_mycap',text:[
      ['Ira|Taxi mein seal ki awaaz maine bhi suni thi, Ma’am.','Ira|I heard the seal in the taxi too, Ma’am.'],
      ['Maa|Is ladki ne meri baah si di. Tune baarah saal mein ek button nahi lagaya.','Maa|This girl’s mended my sleeve. Twelve years, and you’ve never sewn on a button.'],
      ['Maa|Ek roti aur le, beta. Teri ma’am gin rahi hai.','Maa|Have another roti, beta. Your ma’am is counting.']]}],
    goal:['Tumhara jhooth abhi tak kisi ne nahi dohraya. Aur Kunal phone nahi utha raha.','Nobody’s repeated your lie yet. And Kunal isn’t picking up.'],
    spots:[
      H(36,50,['Raju ka message','Message from Raju'],null,{if:'c3_home',once:true,say:['Raju|madam woh aadmi Tambe saheb nikle. mummy ne unko chai pilayi, unhone humko biscuit khilaye','Raju|madam the man was Tambe saheb. mummy gave him tea and he gave us biscuits']}),
      H(36,50,['Kadam ka message','Message from Kadam'],null,{if:'c3_police',once:true,say:['Kadam|22:04. Raju ne do plate khaya. So gaya. Uski mummy ko maine khud phone kiya.','Kadam|22:04. Raju ate two plates. He’s asleep. I rang his mother myself.']}),
      H(17,68,['Papa ka chashma','Papa’s glasses'],null,{secret:true,once:true,say:['Papa ka chashma. Terah saal ho gaye. Maa ne aaj bhi saaf kiya hai.','Papa’s glasses. It’s been thirteen years. Maa cleaned them again today.']}),
      H(66,74,['Akhbaar ke neeche','Under the newspaper'],null,{secret:true,once:true,say:['Ek purani photo. 2012, court ki seedhi. Kunal hans raha hai. Tum khaali seedhi ko dekh rahi ho. Papa doosri taraf se nikal gaye the.','An old photo. 2012, the court steps. Kunal’s laughing. You’re looking at an empty step. Papa had left by the other side.']})],
    actions:[A(['Constable Shinde ko phone karo','Ring Constable Shinde'],'khata')]}),

  S('khata',{time:'23:40',place:['Court Room 6','Court Room 6'],title:['~Khata ka naya message','A new message from ~Khata'],mood:'tense',sfx:'sting',
    text:[
      ['Shinde Kunal ke ghar par duty par hai. Uska phone bajta raha. Kisi ne nahi uthaya.','Shinde’s on duty at Kunal’s place. His phone rang and rang. Nobody picked up.'],
      ['~Khata|Naam mil gaya hai. Likhein.','~Khata|You have found the name. Write it.']],
    variants:[
      {if:['c3_name','c3_sign'],text:[
        ['Shinde Kunal ke ghar par duty par hai. Uska phone bajta raha. Kisi ne nahi uthaya.','Shinde’s on duty at Kunal’s place. His phone rang and rang. Nobody picked up.'],
        ['~Khata|Mysa Sahay ne truck rukwaaya. Darj.','~Khata|Mysa Sahay stopped a truck. Recorded.'],
        ['~Khata|Naam mil gaya hai. Likhein.','~Khata|You have found the name. Write it.']]},
      {if:['c3_show','-c3_sign'],text:[
        ['Shinde Kunal ke ghar par duty par hai. Uska phone bajta raha. Kisi ne nahi uthaya.','Shinde’s on duty at Kunal’s place. His phone rang and rang. Nobody picked up.'],
        ['~Khata|Kunal Sethi kal show nahi karega. Tareekh phir bhi nahi badlegi.','~Khata|Kunal Sethi is not doing tomorrow’s show. The date still does not change.']]},
      {if:['c3_show','c3_sign'],text:[
        ['Shinde Kunal ke ghar par duty par hai. Uska phone bajta raha. Kisi ne nahi uthaya.','Shinde’s on duty at Kunal’s place. His phone rang and rang. Nobody picked up.'],
        ['~Khata|Mysa Sahay ne truck rukwaaya. Darj.','~Khata|Mysa Sahay stopped a truck. Recorded.'],
        ['~Khata|Kunal Sethi kal show nahi karega. Tareekh phir bhi nahi badlegi.','~Khata|Kunal Sethi is not doing tomorrow’s show. The date still does not change.']]},
      {if:'c3_show',play:trap(['Abhishek|Paanch star. Science fiction.','Abhishek|Five stars. Science fiction.'])}],
    goal:['~Khata ko ye baat kahaan se pata chali? Woh chat chuno.','Where did ~Khata get that from? Pick the chat.'],
    hints:[['~Khata ki aakhri line dobara padho. Ye baat sach hai kya?','Read ~Khata’s last line again. Is it even true?'],['Ye tumhara hi subah ka jhooth hai. Tumne kise likha tha?','It’s your own lie from this morning. Who did you write it to?']],
    play:trap(['Abhishek|Ye toh trailer hai. Aadha star.','Abhishek|That’s a trailer. Half a star.']),
    win:A(['~Khata phir likh raha hai','~Khata is typing again'],'pul',{note:'jhooth',head:['Jaal chal gaya','The trap worked'],learn:['Ye jhooth tumne sirf ek chat mein likha tha. Jo tumhara phone padhta hai, uski baat seedha ~Khata tak pahunchti hai.','You wrote that lie in one chat only. Whoever is reading your phone, it goes straight to ~Khata.']})}),

  S('pul',{time:'23:42',place:['Court Room 6 / Purani file','Court Room 6 / The old file'],title:['Gaadi kahaan ruki thi','Where the car stopped'],mood:'night',
    reveal:{key:'c3_kaun',right:'khata',
      yes:['Lifaafe mein yahi naam tha. Jhooth ~Khata ne dohraya.','That’s the name you wrote. The lie came back from ~Khata.'],
      no:['Lifaafe mein koi aur naam tha. Jhooth ~Khata ne dohraya.','You’d written another name. The lie came back from ~Khata.'],
      none:['Jhooth ~Khata ne dohraya.','The lie came back from ~Khata.']},
    text:[
      ['~Khata|2011. Mahim. Gaadi jahaan ruki, woh jagah likhein.','~Khata|2011. Mahim. Write down where the car stopped.'],
      ['File: Dadar, Shivaji Park, pul ka chadhaav, takkar. Gaadi aage jaake ruki. Kahaan, woh line kati hui hai.','The file: Dadar, Shivaji Park, slope of the bridge, collision. It stopped further on. The line saying where is crossed out.']],
    goal:['Dadar se chalo. Jahaan gaadi khadi mili, wahaan tak raasta banao.','Start at Dadar. Draw the way to where the car was found.'],
    hints:[['Aaj raat Kunal ne tumse Mahim ki ek cheez ke baare mein poochha tha.','Tonight Kunal asked you about one particular thing at Mahim.'],['Dadar, Shivaji Park, pul ka chadhaav, aur phir Kunal waali safed lakeer.','Dadar, Shivaji Park, the slope of the bridge, then Kunal’s white line.']],
    art:{draw:'c03_map'},
    play:{type:'route',nodes:[
      {id:'dadar',x:16,y:86,t:['Dadar','Dadar']},{id:'park',x:30,y:66,t:['Shivaji Park','Shivaji Park']},{id:'chadhaav',x:43,y:48,t:['Pul ka chadhaav','Slope of the bridge']},{id:'lakeer',x:56,y:32,t:['Pehli safed lakeer','First white line']},{id:'bandra',x:78,y:13,t:['Bandra','Bandra']},{id:'matunga',x:50,y:80,t:['Matunga','Matunga']},{id:'dharavi',x:74,y:54,t:['Dharavi','Dharavi']}],
      edges:[['dadar','park'],['park','chadhaav'],['chadhaav','lakeer'],['lakeer','bandra'],['dadar','matunga'],['matunga','dharavi'],['dharavi','bandra'],['park','matunga']],
      path:['dadar','park','chadhaav','lakeer'],
      wrong:['File mein likha hai: Shivaji Park hote hue, pul ke chadhaav se.','The file says: past Shivaji Park, then up the slope of the bridge.']},
    win:A(['Kunal ka message','A message from Kunal'],'jaao',{note:'pul',learn:['Takkar ke baad gaadi pehli safed lakeer tak gayi. File mein ye jagah kati hui hai. Phir bhi Kunal ko ye lakeer yaad hai.','The car went on to the first white line after it hit him. The file has that crossed out. Kunal remembers the line all the same.']})}),

  S('jaao',{time:'23:46',place:['Kunal ki chat','Your chat with Kunal'],title:['Kunal ki live location','Kunal’s live location'],art:{draw:'c03_dot',sec:9},mood:'night',sfx:'buzz',
    play:lastChat(['Kunal|tune uthaya nahi. koi baat nahi. ghar baitha nahi gaya','Kunal|you didn’t pick up. it’s ok. i couldn’t sit at home']),
    variants:[
      {if:['-c3_k','-c3_with','c2_promise'],play:lastChat(['Kunal|tune bola tha mahim saath chalenge','Kunal|you said we’d go to mahim together'])},
      {if:['-c3_k','c3_with'],play:lastChat(['Kunal|tune bola tha saath rahegi. phone bhi nahi uthaya','Kunal|you said you’d be with me. you didn’t even pick up'])},
      {if:'c3_ksoft',play:lastChat(['Kunal|woh ek line wahin jaake likhni hai mujhe','Kunal|i have to go there to write that one line'])},
      {if:'c3_khard',play:lastChat(['Kunal|kadam ko baad mein. pehle tujhe dikhana hai','Kunal|kadam later. i want to show you first'])},
      {if:'c3_k',text:[['20:46 par Abhishek ne likha tha: “Ms. Sahay. Report attached.” Usne tumhe kabhi aise nahi bulaya.','At 20:46 Abhishek wrote: “Ms. Sahay. Report attached.” He’s never called you that.']]},
      {if:'c3_both',text:[['Abhishek|Jaag rahi ho? Main bhi.','Abhishek|Are you awake? Me too.']]},
      {if:'c3_cut',text:[['Abhishek ka naam sabse upar hai. Tumne hi use phone karne se mana kiya tha.','Abhishek’s name is at the top of the list. You’re the one who told him not to ring.']]}],
    goal:['Neele dot ko dekho. Kunal kahaan jaa raha hai?','Watch the blue dot. Where is Kunal going?'],
    actions:[
      A(['“Aa rahi hoon.” Kisi ko mat batao.','“I’m coming.” Don’t tell anyone.'],'end',{set:'c3_alone',bond:{kunal:1}}),
      A(['Taxi lo. Kadam ko phone par batao, likho kuch nahi.','Take a taxi. Tell Kadam out loud. Type nothing.'],'end',{set:'c3_told',bond:{kadam:1}})]}),

  S('end',{end:true,time:'23:49',place:['Mahim ka pul','The bridge at Mahim'],title:['Kisi ko bataana nahi pada','You didn’t have to tell anyone'],art:{draw:'c03_dot',still:true,said:true,who:'~Khata',lines:[['Mysa Sahay. Mahim.','Mysa Sahay. Mahim.'],['Akeli. Darj.','Alone. Recorded.']]},mood:'night',sfx:'heart',
    text:[['Tumne kisi ko nahi bataya. ~Khata ko phir bhi pata hai.','You didn’t tell a soul. ~Khata knows anyway.']],
    variants:[{if:'c3_told',text:[['Tumne kuch nahi likha tha. Par Kunal ne likha tha.','You didn’t type a word. But Kunal did.']]}],
    next:['21:15 par Kunal ki baari hai. Usse sach likhwao, ya uske naye stage par chhupa hua jaal dhoondho.','At 21:15 it’s Kunal’s turn. Get him to write the truth, or find what’s hidden on his new stage.']})
  ]}
})
