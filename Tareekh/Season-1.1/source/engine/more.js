// The season around the chapters: opening cards, who pours the tea, the calendar, roads not taken, the wall of clues, the second reading.
// Only data. The web game draws it in plus.js; Kotlin gets the same data in shared/more.json.
;(root => {
  'use strict'
  const TK = root.TAREEKH, M = TK.more = {}
  // ---------- opening cards: one picture for each line of “the story so far”, then today
  M.cards = {1:['phoneMysa','P01f0','lawn'],2:['c01_neck','phoneMysa','screen','morning'],3:['c02_kaid','phoneMysa','V0104f0','stage1'],4:['c03_hawa','c03_truck','line','c04_seats'],5:['c04_safe','c04_clasp','c05_board','c05_haar'],6:['c05_mandir','c05_ward','phoneMysa','c06_board'],7:['c06_khidki','c06_neeli','c07_photo2','c07_clock'],8:['c07_dark','c07_ward','c08_vardi','c08_dabba'],9:['c08_datta','c08_kursi','c08_dehleez','c09_2056'],10:['c09_pen','c09_bottles','c09_dehleez','c10_flat'],11:['c10_live','c10_hand','c11_lockup','c11_room'],12:['c11_flower','c11_film','c11_ghar','c12_papa'],13:['c12_ira_mez','c12_panna','c12_mez','c13_dar'],14:['c13_ghar2','c13_parda','c07_hall','c14_lampnow'],15:['c14_table','c14_ticket','c14_chashma','c15_hall']}
  // ---------- the tea break is a place with somebody in it. cup: whose flask it is; the season counts those quietly.
  const h = (who,hi,en,o = {}) => ({who,line:[hi,en],...o})
  M.hosts = {
    1:{2:h('abhishek','Thermos bhara hai. Kahin atko toh ek cup lo, main ishara de dunga.','The flask’s full. If you get stuck, take a cup and I’ll give you a hint.',{art:'desk'}),
       3:h('abhishek','Do minute baitho. Jo point haath mein hain, unhe jama kar lo. Phir koi galti unhe nahi legi.','Sit for two minutes. Bank the points in your hand, and no mistake can take them.',{art:'chai'}),
       4:h('ira','Ma’am, baith jaiye. Kadam sir aa rahe hain. Main yahin hoon.','Sit down, ma’am. Kadam sir’s on his way. I’m right here.',{art:'tent',cup:'ira'})},
    2:{2:h('maa','Bina khaye nikal gayi tu. Phone par chilla nahi sakti, isliye likh rahi hoon.','You left without eating. I can’t shout on the phone, so I’m writing it down.',{art:'morning'}),
       3:h('philo','Madam, flask bhej diya hai. Do cheeni. Aap bhool jaati hain, main nahi bhoolti.','I’ve sent the flask, madam. Two sugars. You forget. I don’t.',{art:'chai',cup:'philo'}),
       4:h('abhishek','Bees minute ka kaam bacha hai aur ek samosa. Samosa mera hai.','There’s twenty minutes of work left and one samosa. The samosa’s mine.',{art:'edit'}),
       5:h('maa','Prasad thanda ho raha hai. Kha le, phir phone dekhna.','The prasad’s getting cold. Eat, then look at your phone.',{art:'chair'})},
    3:{2:h('abhishek','Tumne group mein kya likha, main sab padh raha hoon. Awaaz sun kar bharosa hota hai.','I read everything you write. I only believe it when I hear your voice.',{art:'edit'}),
       3:h('kunal','biscuit bhej raha hoon. tension mein akele kha gaya, do bache hain','sending you biscuits. i was stressed and ate the rest. two left',{art:'plate'}),
       4:h('abhishek','Ek bachcha jug gira ke hamse zyada darr gaya. Pehle paani piyo.','The boy dropped a jug and he’s more scared than we are. Have some water first.',{art:'c03_set'}),
       5:h('abhishek','Gaadi mein khaana mana hai. Aaj chalega.','No eating in the car. Except today.',{art:'dadar'}),
       6:h('ira','Main thermos le aayi, ma’am. Taxi neeche khadi hai, bhaagegi nahi.','I brought the flask, ma’am. The taxi’s downstairs. It’s not going anywhere.',{art:'chai',cup:'ira'})},
    4:{2:h('maa','Raat ko do baje aayi hai. Main so rahi thi. Aankhein khuli thi bas.','You came in at two. I was asleep. My eyes just happened to be open.',{art:'chair'}),
       3:h('philo','Madam, flask reception par rakha hai. Aaj lambi shaam hai.','The flask is at reception, madam. You have a long evening.',{art:'chai',cup:'philo'}),
       4:h('seema','Kunal darta hai toh angoothi bajata hai. Aap darti hain toh ghadi dekhti hain.','When Kunal’s scared he taps his ring. When you’re scared you look at your watch.',{art:'c04_roshan'}),
       6:h('abhishek','Gaadi mein heater kharab hai, kambal nahi. So jaao.','The heater’s broken. The blanket isn’t. Go to sleep.',{art:'dadar'})},
    5:{2:h('lata','Duty par chai kabhi garam nahi milti. Aaj mili. Shukriya.','You never get a hot cup of tea on duty. I got one today. Thank you.',{art:'c05_ward'}),
       4:h('ira','Ma’am, do minute. File kahin nahi ja rahi.','Two minutes, ma’am. The file isn’t going anywhere.',{art:'chai',cup:'ira'}),
       5:h('kadam','Mere paas chai nahi hai. Kursi hai. Baithiye.','I’ve got no tea. I’ve got a chair. Sit.',{art:'morning'})},
    6:{2:h('mummy','Operation aankh ka hai, kaan ka nahi. Sab sun rahi hoon. Kha ke jaana.','They’re doing my eye, not my ears. I can hear you leaving. Eat first.',{art:'plate'}),
       3:h('hira','Mera chaiwala ek ghante mein aata hai. Roz. Aaj bhi.','My tea man comes on the hour. Every day. Today too.',{art:'c06_dibba'}),
       4:h('mummy','Comfortable shoes pehne? Dikhao. Haan. Ab chai.','Comfortable shoes? Show me. Good. Now, tea.',{art:'chai'}),
       5:h('abhishek','Meri saans phool rahi hai. Kisi ko batana mat.','I’m out of breath. Don’t tell anyone.',{art:'c06_ledge'}),
       6:h('maa','Naach ke aayi hai? Pairon se pata chalta hai. Baith.','You’ve been dancing. I can tell by your feet. Sit.',{art:'chair'})},
    7:{2:h('philo','Madam, itni raat ko bhi flask bhara hai. Aap aayengi, mujhe laga tha.','Even this late the flask is full, madam. I thought you’d come.',{art:'chai',cup:'philo'}),
       3:h('abhishek','Tiffin mein aadha mera hai. Tumhari Maa ne likha hai.','Half the tiffin’s mine. Your mother wrote it on the lid.',{art:'tiffin'}),
       4:h('lata','Yahaan bachche so rahe hain. Isliye chai bhi chup se peete hain.','The babies are asleep. We even drink tea quietly here.',{art:'c07_ward'}),
       6:h('kadam','Raat ke teen baje hain. Is waqt ki chai kisi kaam ki nahi hoti. Phir bhi.','It’s three in the morning. Tea does nothing at this hour. Even so.',{art:'c07_seedhi'})},
    8:{2:h('kadam','Paanch minute. Uske baad main phir se police hoon.','Five minutes. After that I’m a policeman again.',{art:'c08_kamra'}),
       3:h('philo','Madam, aaj flask do bheje hain. Ek aapke liye, ek Inspector saab ke liye.','I’ve sent two flasks today, madam. One for you and one for the Inspector.',{art:'chai',cup:'philo'}),
       4:h('abhishek','Main ab bhi usi darwaaze par khada hoon. Koi mujhe chai toh de do.','I’m still standing at that door. Somebody bring me some tea.',{art:'c08_corridor'}),
       5:h('kadam','Uski beti so gayi hogi ab tak. Chaliye. Aakhri kaagaz.','Her little girl will be asleep by now. Come on. One last paper.',{art:'c08_mez'}),
       6:h('maa','Dabba khaali aana chahiye. Main ginti hoon.','That box had better come back empty. I count.',{art:'tiffin'})},
    9:{2:h('abhishek','Local mein seat mili? Phir aaj ka din achha hai.','You got a seat on the local? Then it’s a good day.',{art:'line'}),
       3:h('ira','Ma’am, adrak waali. Aaj aapki awaaz baithi hui hai.','With ginger, ma’am. Your voice is going.',{art:'chai',cup:'ira'}),
       4:h('maa','Woh ladki bhi khaayegi? Achha. Do plate laga rahi hoon.','Is that girl eating too? Good. I’ll put out two plates.',{art:'plate'}),
       6:h('ira','Tablet kha lijiye, ma’am. Nau baj ke chaalis ho gaye.','Take your tablet, ma’am. It’s nine forty.',{art:'chai',cup:'ira'})},
    10:{2:h('philo','Madam, Vashi door hai. Flask gaadi mein rakhwa diya hai.','Vashi is a long way, madam. I’ve had the flask put in the car.',{art:'chai',cup:'philo'}),
       3:h('sai','AAPKI KURSI PAR MAINE BISCUIT RAKHA HAI. KHA LENA.','I PUT A BISCUIT ON YOUR CHAIR. EAT IT.',{art:'c10_chair'}),
       4:h('ira','Sab taiyaar hai, ma’am. Aap baith jaiye.','Everything’s ready, ma’am. Sit down.',{art:'c10_flat',cup:'ira'}),
       5:h(null,'Aaj chai kisi ne nahi banayi.','Nobody made tea tonight.',{art:'c10_candle',bare:true})},
    11:{2:h('mini','Bhaiya ka dabba maine fridge mein rakh diya hai. Aap mera waala kha lo.','I put his lunch in the fridge. You can have mine.',{art:'plate'}),
       3:h('philo','Madam, aaj office band hai. Flask phir bhi bhar diya.','The office is closed today, madam. I filled the flask anyway.',{art:'chai',cup:'philo'}),
       4:h('kazi','Aapne chai chhui nahi. Main gin rahi hoon, aapki teesri hai.','You haven’t touched that tea. It’s your third. I’ve been counting.',{art:'c11_wood'}),
       5:h('kadam','Woh bahar aa raha hai. Baal theek kar lijiye.','He’s coming out. Fix your hair.',{art:'c11_room'})},
    12:{2:h('maa','Kitne din baad ghar mein itne log hain. Cup kam pad gaye.','It’s been so long since we had this many people. I’ve run out of cups.',{art:'c12_rasoi'}),
       3:h('sameer','Aapki chai mein shakkar meri beti ne daali hai. Maaf kijiyega.','My daughter put the sugar in your tea. I’m sorry in advance.',{art:'c12_subah'}),
       4:h('abhishek','Main seedhiyon par hoon. Darwaaza kholne ki zaroorat nahi hai. Bas bata raha hoon.','I’m on the stairs. You don’t have to open the door. I’m only telling you.',{art:'view14_1'}),
       5:h('ira','Pee lijiye, ma’am. Thandi ho jaayegi.','Drink, ma’am. It’s getting cold.',{art:'c12_mez',cup:'ira',bare:true,last:true})},
    13:{2:h('hira','Mere yahaan chai muft hai. Kaagaz ke paise lagte hain.','Tea’s free here. It’s the paper that costs money.',{art:'c06_type'}),
       3:h('philo','Madam, main nikal rahi hoon. Flask aapki mez par hai.','I’m leaving, madam. The flask is on your desk.',{art:'chai',cup:'philo'}),
       4:h('abhishek','“Paanch minute ka break. Darj.” Matlab woh log bhi chai peete hain.','“Five minutes’ recess. Recorded.” So they drink tea too.',{art:'edit'}),
       5:h('abhishek','Main line par nahi hoon. Par yahin hoon. Paani piyo.','I’m not on the line. I’m right here, though. Have some water.',{art:'edit'}),
       6:h('abhishek','Vada pav. Raat ke ek baje. Poocho mat kahaan se.','Vada pav. At one in the morning. Don’t ask where from.',{art:'plate'})},
    14:{2:h('maa','Tere haath thande the subah. Ye pakad. Peena zaroori nahi hai.','Your hands were cold this morning. Hold this. You don’t have to drink it.',{art:'c12_rasoi'}),
       3:h('kadam','Aapki Maa ne bulaya hai. Mana karne ki himmat mujhme nahi hai.','Your mother sent for me. I’m not brave enough to say no.',{art:'c14_tawa'}),
       4:h('maa','Woh dono ghar gaye. Ab sirf hum hain. Aa.','They’ve both gone. It’s just us now. Come.',{art:'chair'}),
       5:h('abhishek','Main court ke bahar hoon. Do cup. Ek tumhara. Thanda bhi chalega.','I’m outside the court with two cups. One’s yours. I don’t mind if it goes cold.',{art:'gate'})},
    15:{2:h('kadam','Bees minute hain. Main darwaaze par hoon. Aaj koi mujhe hata nahi sakta.','You’ve got twenty minutes. I’m on the door. Nobody moves me tonight.',{art:'view15_1'}),
       3:h('maa','Dabba khol ke dekhna. Woh aurat subah chaar baje uthi thi.','Open that lunch box. She was up at four to make it.',{art:'c15_dabba'}),
       4:h('abhishek','Main Maa ke paas hoon. Woh mujhe line yaad kara rahi hain ki tumhe kya bolna chahiye.','I’m with your mother. She’s teaching me what you ought to say.',{art:'c15_nazar'}),
       5:h('ira',null,null,{skip:true}),
       6:h('maa','Subah ho gayi.','It’s morning.',{art:'c15_mez',bare:true})}
  }
  delete M.hosts[15][5]
  // ---------- the three rules, always one tap away in the diary. at: the scene where each is read out.
  M.rules = [
    {at:'2:rule1',t:['Tareekh nahi badlegi.','The date will not change.']},
    {at:'2:rule2',t:['Naam tabhi kata hai jab sach likh kar police ko diya jaaye.','A name comes off only when the truth is written down and handed to the police.']},
    {at:'2:rule3',t:['Jo jhooth bol kar mujrim ko bachaye, uska naam list mein aata hai.','Whoever saves a guilty person with a lie goes on the list.']}]
  M.ruleAt = {'4:blank':2,'4:struck':2,'5:jagah':1,'9:naam':3,'10:struck':2,'10:retract':3}
  // ---------- roads: what each night could have been. A door opens when that road was played; the others keep their question.
  const door = (c,t,q) => ({if:c,t,q})
  M.doors = {
    4:{back:'photo',doors:[door('KUNAL_WROTE',['Usne likh diya','He wrote it down'],['Agar tum apni chit bhi dikha deti?','What if you’d shown him your slip as well?']),door('KUNAL_SAFE',['Khaali haath stage par','On stage with nothing in his hands'],['Agar woh dabba stage par na jaata?','What if that box had never gone on stage?']),door('KUNAL_HURT',['Dabba stage par gaya','The box went on stage'],['Us raat ek aur anjaam tha.','That night had one more ending.'])]},
    7:{back:'5:jagah',doors:[door('DOCTOR',['List par doctor ka naam tha','The doctor’s name was on the list'],['Woh raat, jab list par uska naam tumhari likhaai mein tha.','The night the list had his name in your writing.']),door('-DOCTOR',['List par koi naam nahi tha','There was no name on the list'],['Woh raat, jab list par koi naam nahi tha.','The night the list had no name on it.'])]},
    11:{back:'do',doors:[door('c11_fed',['Mummy ki thaali','Mummy’s table'],['Andheri mein ek plate lagi hui thi.','There was a plate waiting in Andheri.']),door('c11_rush',['Do sketch','Two sketches'],['Do sketch the jo tumne nahi dekhe.','There were two sketches you never looked at.'])]},
    15:{back:'minute',room:true,doors:[
      door('c15_anjali',['Neeche ka mic: uska naam','Lower mic: her name'],['Neeche waale mic par ek naam bola ja sakta tha.','There was a name to say at the lower mic.']),
      door('c15_beti',['Neeche ka mic: apna sach','Lower mic: your own truth'],['Usi mic par tum apni baat bhi keh sakti thi.','You could have spoken about yourself there.']),
      door(['c15_chaar',{any:['LAMP_GONE','c15_batti']}],['Upar ka mic: chaar naam','Top mic: four names'],['Upar waale mic par ek kaagaz khul sakta tha.','A paper could have been unfolded at the top mic.']),
      door('c15_row',['Seat 10','Seat 10'],['Teesri row mein ek seat khaali thi.','There was an empty seat in the third row.']),
      door('c15_kursi',['Paanchvi kursi','The fifth chair'],['Paanchvi kursi par kisi ne baith kar nahi dekha.','Nobody sat in the fifth chair.']),
      door({not:{any:['c15_anjali','c15_beti','c15_chaar','c15_row','c15_kursi']}},['Minute nikal gaya','The minute ran out'],['Aur agar tum ruki hi nahi?','And if you hadn’t stopped anywhere?']),
      door(['c15_chaar',{not:{any:['LAMP_GONE','c15_batti']}}],['Andhera','The dark'],['Ek raasta andhere mein khatam hota hai.','One road ends in the dark.'])]}
  }
  // where the rings of light stand on the plan of the hall, in percent
  M.room = [[36,36],[50,36],[64,24],[30,66],[74,58],[50,86],[86,30]]
  // ---------- the calendar: every day from the first name to the last
  M.days = {list:{'22 Feb':['Daksh','21:40'],'25 Feb':['Kunal','21:15'],'29 Feb':['Lata','02:00'],'4 Mar':['Revaa','19:00'],'9 Mar':['Mysa','21:00']},
    notes:[{day:'27 Feb',t:['Sunday. Court band hai.','Sunday. The court is shut.']},{day:'29 Feb',after:5,if:'DOCTOR',t:['Yahaan tumne ek naam likha.','You wrote a name here.']},{day:'29 Feb',after:5,if:['-DOCTOR','c5_apna'],t:['Yahaan tumne apna naam likha.','You wrote your own name here.']},{day:'29 Feb',after:5,if:'-DOCTOR',t:['“29 February khaali nahi rahegi.”','“29 February will not stay empty.”']},{day:'5 Mar',after:10,t:['Abhishek · 22:00','Abhishek · 22:00']},{day:'6 Mar',after:11,t:['Ira','Ira']},{day:'9 Mar',after:8,chair:true,t:['Kursi rakhi hui hai.','Being kept.']}]}
  // ---------- the guess that can be changed. at the end of these chapters
  M.rethink = {c1_who:[1,4,8]}
  // ---------- one wall for the whole season. The player ties the strings; a wrong one hangs until a later chapter cuts it.
  M.wall = {
    cards:[
      {id:'daksh',from:'1:p5',t:['Daksh · 22 Feb','Daksh · 22 Feb'],art:'c01_neck'},{id:'kunal',from:'1:p5',t:['Kunal · 25 Feb','Kunal · 25 Feb'],art:'c04_seats'},{id:'lata',from:'1:p5',t:['Lata · 29 Feb','Lata · 29 Feb'],art:'c05_board'},{id:'revaa',from:'1:p5',t:['Revaa · 4 March','Revaa · 4 March'],art:'c10_live'},{id:'ratan',from:'1:p5',t:['Ratan · 9 March','Ratan · 9 March'],art:'envelopes'},{id:'mysa',from:'1:p5',t:['Tum · 9 March','You · 9 March'],art:'screen'},
      {id:'kale',from:'3:teen',t:['Kale Light & Truss','Kale Light & Truss'],art:'c03_truck'},{id:'office',from:'7:desk',t:['Tumhara office','Your office'],art:'phoneMysa'},{id:'mahim',from:'4:ink',t:['Mahim · 2011','Mahim · 2011'],art:'line'},{id:'ira',from:'12:tent',t:['Ira','Ira'],art:'c12_ira_mez'},{id:'machine',from:'14:copy',t:['Machine 19','Machine 19'],art:'c14_key19'}],
    strings:[
      {from:'3:teen',pair:['kale','daksh'],t:['Shaadi ki light Kale ne lagayi thi.','Kale did the lights at the wedding.']},{from:'3:teen',pair:['kale','kunal'],t:['Kunal ke stage par bhi Kale ka hi saamaan hai.','The kit on Kunal’s stage is Kale’s too.']},{from:'3:teen',pair:['kale','lata'],t:['29 ko Lata ke ward mein bhi Kale ka kaam hai.','Kale has a job in Lata’s ward on the 29th.']},
      {from:'4:ink',pair:['mahim','kunal'],t:['2011 mein Mahim mein Ashok Sawant ki maut. Kunal ka case.','Ashok Sawant was killed at Mahim in 2011. Kunal’s case.']},{from:'7:desk',pair:['office','mysa'],t:['Tumhara poora account tumhare hi office ki ek screen par khula tha.','Your whole account was open on a screen in your own office.']},
      {from:'10:ratan2',pair:['ratan','revaa'],t:['Ratan ne Revaa ko teen filmein di thi, ek hi din mein.','Ratan gave Revaa three films in one day.']},{from:'12:tent',pair:['ira','daksh'],t:['Peti par haath Ira ka tha.','The hand on the crate was Ira’s.']},{from:'12:khata',pair:['ira','revaa'],t:['Revaa uski badi behen thi.','Revaa was her older sister.']},{from:'14:link',pair:['mahim','machine'],t:['Machine 19 ki chaabi Ashok ki patni ke paas honi chahiye thi.','Ashok’s wife should have had the key to machine 19.']},{from:'14:desk',pair:['machine','office'],t:['Woh chaabi solah saal se tumhare office mein padi hai.','That key has been in your office for sixteen years.']}],
    blanks:[
      {key:'pin_letter',from:'4:buyer',t:['Teesri row. Chhe ticket. Bas ek akshar.','Row 3. Six tickets. Just one letter.']},{key:'pin_132',from:'7:office',t:['Sawaal 132: tumhara naam kya hai?','Question 132: what is your name?']},{key:'pin_1739',from:'8:sach',t:['17:39 ka message. Tumhare office se.','The message at 17:39. From your office.']}],
    faces:['hira','ratan','abhishek','ira','philo','gawde','zarine','mugdha','kadam'], answer:'philo', opened:'14:naam'}
  // ---------- the second reading. Their notes in the margin: [who, hi, en]. Shown only after the season is finished.
  const I = (hi,en) => ['ira',hi,en], P = (hi,en) => ['philo',hi,en]
  M.margins = {
    1:{seal:P('Usne bhi naam band kiya. Sab karte hain.','She sealed a name as well. They all do.'),list:P('06:01. Do neeli tick. Usne padh liya.','06:01. Two blue ticks. She has read it.'),goli:P('Kal raat waali patte mein hi reh gayi thi. Main roz ginti hoon.','Last night’s tablet was still in the strip. I count them every day.'),contract:I('Do cheezein. Usne do hi chuni. Main bhi yahi chunti.','Two things. She picked the same two I did.'),erase:P('20:41. Likha. Mitaya. Mere paas hai.','20:41. Written. Deleted. I have it.'),crate:I('Usne khaana 4 dekha. Khaana 12 bhi. Kaleja munh mein tha.','She looked at slot 4. Then at 12. I couldn’t breathe.'),tent:I('22 · II. Usne meri taraf dekha aur muskurayi.','22 · II. She looked at me and smiled.'),papa:P('Ye line roz raat aati hai. Main roz padhti hoon.','This line comes every night. I read it every night.')},
    2:{face:P('Usne nabz nahi chhodi. Achhi vakeel hai.','She kept her pulse down. She’s a good lawyer.'),iracall:I('Usne sun liya aur kaha, “Haan, batana chahiye tha.” Meri galti apne sar le li.','She heard it and said, “I should have told you.” She took my mistake as hers.'),keyboard:P('14:20. Keyboard gaya. Account nahi.','14:20. The keyboard is gone. The account isn’t.'),philo:P('Usse yaad nahi aaya. Darj.','She did not remember. Recorded.'),temple:P('Ek saal aur. Usne line zinda rakhi hai. Theek hai.','One more year. She has kept the line alive. Good.'),naam:P('{n_naam} second. Solah saal mein pehli baar kisi ne dhoondha.','{n_naam} seconds. The first time in sixteen years anybody looked.')},
    3:{dabba:P('Phone band tha. Meri screen nahi.','Her phone was off. My screen wasn’t.'),shart:P('Usne mera bhi photo lagaya. Phir haath hata liya.','She had my face up there too. Then she moved on.'),khata:P('Chaara tha. Maine kha liya.','It was bait. I took it.'),taxi:I('Maine kholi. Usne dekha tak nahi ki khat hua ya nahi.','I opened it. She never checked if it clicked.')},
    4:{ink:P('Us chitthi ki likhaai meri hai.','The handwriting on that letter is mine.'),seat:P('Teesri row. Seat 9. Har show.','Third row. Seat 9. Every show.'),pen:P('Usne likh diya. Maine pehli baar apne haath se line kaati aur haath nahi kaanpa.','He wrote it. I struck him off, and for once my hand was steady.'),buyer:P('Bas ek akshar. Usse zyada kabhi kisi ne poocha nahi.','One letter. Nobody ever asked for more.')},
    5:{dabba:I('Usne us maa ko dekha. Main usse dekh rahi thi.','She was watching that mother. I was watching her.'),tukde:P('Usne phaada, phir lautkar aayi. Aath kadam. Maine gin liye the.','She tore it and came back for it. Eight steps. I counted.'),pen:P('Apni likhaai mein. Mujhe laga tha woh nahi likhegi.','In her own hand. I didn’t think she would.'),ghar:I('26 · II. Hook laga diya. Unhe pata nahi chala. Khata mein nahi likha.','26 · II. Did up the hook. She never noticed. Left it out of the account.')},
    6:{c3:P('Chaawal ka daana Hira ke paas reh gaya tha.','So Hira kept the grain of rice.'),c6:P('09:58. Mera naam meri hi screen par aaya.','09:58. My name came up on my own screen.'),f6:P('Main uth gayi. Do second mein pata chala ki galti ho gayi.','I stood up. Two seconds later I knew what I’d done.'),n2:P('Usne Hira ka naam poocha nahi. Mera poocha.','She didn’t ask about Hira. She asked about me.')},
    7:{desk:P('Screen khuli chhod aayi. Solah saal mein pehli baar.','I left the screen on. The first time in sixteen years.'),office:P('132. Usne sawaal likh diya.','132. She wrote the question down.'),naam_glass:P('Kisi ne us bachche ka naam likha. Mujhe Datta ne bataya, rote hue.','Somebody wrote that boy’s name. Datta told me. He was crying.')},
    8:{phone:P('17:39. Woh message mera tha.','17:39. That message was mine.'),khata:P('Usne kursi nahi li. Main khush hui. Kisi ko nahi bataya.','She wouldn’t take the chair. I was glad. I told nobody.')},
    9:{kata:I('Woh line kaat di thi. Usne phir bhi padh li.','I’d crossed that line out. She read it anyway.'),paani:I('Usne glass dekha. Phir mujhe. 21:36.','She looked at the glass. Then at me. 21:36.'),haath:I('Do minute. Usne theek order mein rakh diye. Mera naam nahi liya.','Two minutes. She put them in the right order. She didn’t say my name.'),jhooth2:I('Woh mere liye jhooth likh rahi hai. Main usse rok sakti thi.','She’s writing a lie for me. I could have stopped her.')},
    10:{list:P('“Naam hataya, haath hataya.” Maine sach likha tha.','“Name off, hands off.” I meant it.'),room:I('Sab apni jagah par. Meri jagah kisi ne nahi poochhi.','Everybody has a place. Nobody asked about mine.'),struck:P('18:30. Kaata. Sach mein kaata tha.','18:30. Struck off. I really had.'),news:P('Ye mera likha hua nahi hai.','This is not something I wrote.'),office:P('Usne poocha, meri kursi logi? Maine kaha, ji madam.','She asked if I’d take her chair. I said, yes, madam.')},
    11:{phool:P('Phool roz Rege saab bhejte hain. Main paani badalti hoon.','Judge Rege sends the flower. I change the water.'),khula:I('Usne mujhe bataya, ya nahi bataya. Main dono taraf se jaag rahi thi.','Whether she told me or not, I wasn’t going to sleep.')},
    12:{chai:I('Usne cup liya. Meri aankhon mein dekha, cup mein nahi.','She took the cup. She looked at my eyes, not at the tea.'),glass:I('Sirf paani tha.','It was only water.')},
    13:{philo:P('Khidki band rakhiye, madam. Ye maine use bachane ke liye kaha tha.','Please keep the window shut, madam. I said it to protect her.'),chautha:P('Usne mera naam nahi liya. Main saans roke khadi thi.','She didn’t say my name. I was holding my breath.')}
  }
})(typeof window === 'undefined' ? globalThis : window)
