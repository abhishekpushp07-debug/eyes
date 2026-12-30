TAREEKH.chapter(12, ({S,A,H}) => {
const trust = n => ({flag:'bond_ira',min:n})
const P = {
  subah:{paper:{style:'note',hand:true,head:['6 · III','6 · III'],lines:[['Pen bhar diya.','Pen’s filled.'],['Cap baayin taraf.','Cap’s on the left.']]}},
  court:{paper:{style:'note',hand:true,head:['3 · XII · 2015','3 · XII · 2015'],lines:[['Pata likh diya hai.','I’ve put the address.'],['Zor se mat padhna.','Don’t read it out.']]}},
  pass:{paper:{style:'card',head:['Pass · 22/2','Pass · 22/2'],lines:[['Ira Deshmukh','Ira Deshmukh'],['Waapas 20:57','Back 20:57']]}},
  register:{paper:{style:'register',head:['Duty · 6/3/28','Duty · 6/3/28'],lines:[['08:48 · Sameer','08:48 · Sameer'],['Ek bachchi','One child']]}},
  page:{style:'court',head:['3 December 2015','3 December 2015'],lines:[['Witness 1','Witness 1'],['Godavari Salunke','Godavari Salunke'],['Sawaal: M. Sahay, 131','Questions: M. Sahay, 131'],['Pata zor se na padha jaaye. Parchi dekhein.','Address not to be read out. See slip.']],stamp:['COPY','COPY']},
  report:{style:'form',head:['Beema report · 1 March 2016','Insurance report · 1 March 2016'],lines:[
    ['06:40 · Bandra. Patthar par chappal. Sookhi.','06:40 · Bandra. Sandals on a rock. Dry.'],
    ['Phone mila. Switch off.','Phone found. Switched off.'],
    ['Ladki nahi mili.','Girl not found.'],
    ['No anomaly. No claim.','No anomaly. No claim.'],
    ['Chai 14. Taxi, Bandra se Dadar bus stand, 140.','Tea 14. Taxi, Bandra to Dadar bus stand, 140.'],
    ['Kaam khatam 09:20.','Finished 09:20.']],foot:['Abhishek','Abhishek']},
  khate:(haath,maine) => ({paper:{style:'diary',hand:true,head:['Ma’am ka khata','Ma’am’s account'],lines:[['Pen. Roz.','Pen. Every day.'],['22 · II, 11:32. Aadha sandwich','22 · II, 11:32. Half a sandwich'],
    haath ? ['6 · III, 06:11. Chai mere haath se li','6 · III, 06:11. Took the tea from my hand'] : ['6 · III, 06:11. Chai mez par rakhwayi','6 · III, 06:11. Had me put the tea down'],
    maine ? ['6 · III, 21:00. Goli. Paani maine diya','6 · III, 21:00. Tablet. I gave the water'] : ['6 · III, 21:00. Goli. Apni bottle se','6 · III, 21:00. Tablet. Her own bottle']],foot:['Aakhri line: abhi nahi','Last line: not yet']}}),
  aakhri:{paper:{style:'diary',hand:true,head:['Ma’am ka khata · aakhri panna','Ma’am’s account · last page'],lines:[
    ['Diya:','Given:'],['Khaane ki photo, roz','A lunch photo, every day'],['Sunday, do plate','Sunday, two plates'],['Papa ka pen','Papa’s pen'],['Muskuraayin. 22 · II, 21:20','She smiled. 22 · II, 21:20'],['Lena hai:','To collect:'],['9 March: sab.','9 March: all of it.']],mark:[6]}}
}
const nine = [
  ['Mysa|Nau ko kya hoga?','Mysa|What happens on the ninth?'],
  ['Ira|Saamaan pehle se rakha hai. Kahaan, mujhe nahi batate.','Ira|It’s already in place. They won’t tell me where.']]
const shut = [
  ['Mysa|Nau ko kya hoga?','Mysa|What happens on the ninth?'],
  ['Ira|Woh police ko bataungi. Aap use saaf karke likh dengi.','Ira|I’ll tell the police that. You’d tidy it up.']]
return {
  title:['Chhe March','The sixth of March'], date:['Somvaar, 6 March','Monday, 6 March'],
  cover:{art:'c12_neeche'},
  hook:['Aaj Ira ki tareekh hai. Woh tumhare ghar mein so rahi hai.','Today is Ira’s date. She’s asleep in your home.'],
  threat:{label:['Ira','Ira'],time:'23:59'},
  recap:[
    ['List mein saatva naam Ira ka hai, tumhari junior. Uski tareekh 6 March hai. Isliye tum use apne ghar le aayi.','The seventh name on the list is Ira, your junior. Her date is 6 March. So you brought her home.'],
    ['Revaa 4 March ko Live ke beech paani peekar gir gayi. Do minute pehle ••417 ne use likha tha: “Is baar dekhna.”','On 4 March, Revaa drank some water during her live video and collapsed. Two minutes before, ••417 had written to her: “Watch this time.”'],
    ['2015 mein, Daksh ke case mein, tumne ek ladki se 131 sawaal poochhe the. Uska naam ek baar bhi nahi liya.','In 2015, on Daksh’s case, you asked a young woman 131 questions. You never once said her name.']],
  line:[['00:10',['••417 ko phone','A call to ••417']],['09:08',['Ghar ki purani film','An old home film']],['16:20',['Seedhi par do aadmi','Two men on the stairs']],['21:00',['Ghar mein raat','Night at home']],['23:02',['Do glass paani','Two glasses of water']]],
  sets:['STAY12','LEFT12'], defaults:{RIG:true,went:true,sleep:true,stay:true,yes:true,KUNAL_WROTE:true,LIED9:true,EARLY11:true},
  people:[
    {id:'sameer',names:['Sameer'],name:'Sameer',say:['Revaa ka pati','Revaa’s husband'],about:['Revaa ka pati. Do din se apni chhoti beti ko akele sambhaal raha hai.','Revaa’s husband. For two days he’s been looking after their little girl alone.']},
    {id:'kulkarni',names:['Kulkarni'],name:'Kulkarni',say:['constable, tumhare ghar par','constable, posted in your home'],about:['Kal raat se tumhare ghar ke andar duty par hai. Jo sunti hai, likh leti hai.','On duty inside your home since last night. Whatever she hears, she writes down.']}
  ],
  evidence:{
    msg417:{title:['••417 wala phone','The ••417 phone'],text:['••417 Ira ka doosra number hai. Usi se Revaa ko likha gaya tha: “Do minute mein paani doongi. Is baar dekhna.”','••417 is Ira’s second number. It sent Revaa this: “I’ll give you water in two minutes. Watch this time.”'],art:{screen:{head:['••417','••417'],sub:['4 March, 18:58','4 March, 18:58'],lines:[['Do minute mein paani doongi. Is baar dekhna.','I’ll give you water in two minutes. Watch this time.']]}}},
    parchi:{title:['Subah ki parchi','This morning’s note'],text:['Ira roz tumhara pen bharti hai aur ek parchi chhodti hai.','Ira fills your pen every morning and leaves a note.'],art:P.subah},
    film13:{title:['Ghar ki film, 2013','Home film, 2013'],text:['Revaa ki maa ne banayi thi. Do betiyon ke naam awaaz se kaat diye gaye hain.','Shot by Revaa’s mother. Two daughters’ names have been cut out of the sound.'],art:'c12_film'},
    witness1:{title:['2015 ki witness','The witness, 2015'],text:['Kaali patti ke neeche naam tha: Godavari Salunke. Revaa ki behen. Tumne usse 131 sawaal poochhe the.','The name under the black strip was Godavari Salunke. Revaa’s sister. You asked her 131 questions.'],art:{paper:P.page}},
    slip15:{title:['Witness ki parchi, 2015','The witness’s slip, 2015'],text:['Godavari ne court mein khud likhi thi, taaki uska pata zor se na padha jaaye.','Godavari wrote it herself in court, so her address wouldn’t be read out.'],art:P.court},
    naap:{title:['Dhaage ka naap','Measured with a thread'],text:['Peti se khambha teen metre. Gawde khambhe se hili nahi. Haath ki doori par sirf Ira thi.','Crate to pillar: three metres. Gawde never left the pillar. Only Ira was within arm’s reach.'],art:'ritual1'},
    report16:{title:['Abhishek ki 2016 ki report','Abhishek’s 2016 report'],text:['“No anomaly. No claim.” Aur neeche Dadar bus stand tak ki taxi ka bill.','“No anomaly. No claim.” And below it, a taxi bill to the Dadar bus stand.'],art:{paper:P.report}},
    nakhun:{title:['Neela nakhun, 20:55:26','A blue nail, 20:55:26'],text:['Mehmaan ki film. Peti ke kinaare ek haath, chhoti ungli ka nakhun neela.','The guest’s film. A hand on the edge of the crate, the nail of the little finger blue.'],art:{art:'c12_f3',x:20,y:28,zoom:2.8}},
    talaashi:{title:['4 March ki talaashi','The search on 4 March'],text:['“18:59. Ira Deshmukh. Phone jama. Pen jama. Haath khaali. Baayin chhoti ungli par syaahi.”','“18:59. Ira Deshmukh. Phone handed in. Pen handed in. Hands empty. Ink on left little finger.”'],art:{paper:{style:'register',head:['4 March · 18:59','4 March · 18:59'],lines:[['Ira Deshmukh','Ira Deshmukh'],['Phone jama. Pen jama.','Phone in. Pen in.'],['Haath khaali.','Hands empty.'],['Baayin chhoti ungli par syaahi.','Ink on left little finger.']]}}},
    khata12:{title:['Ma’am ka khata','Ma’am’s account'],text:['Do saal mein tumhari zindagi mein jo achha hua, Ira ne lagwaya. Aur har cheez likh li.','Everything good in your last two years, Ira arranged. And she wrote every bit of it down.'],art:'c12_panna'},
    aakhri:{title:['Khate ki aakhri line','The last line of the account'],text:['Upar likha hai kya diya. Neeche ek hi line: “Lena hai. 9 March: sab.”','At the top, what she gave. At the bottom, one line: “To collect. 9 March: all of it.”'],art:P.aakhri}
  },
  questions:[
    {q:['••417 kaun hai?','Who is ••417?'],from:'ring',to:'jaagi',a:['Ira. Ek hi phone mein do number.','Ira. Two numbers in one phone.']},
    {q:['Daksh ki chauthi bottle kiske haath ne badli?','Whose hand swapped Daksh’s fourth bottle?'],from:'bet',to:'maara2',a:['Ira ke haath ne. Revaa ka glass bhi usi ka kaam tha.','Ira’s. Revaa’s glass was her doing too.']},
    {q:['2015 ki witness ab kahaan hai?','Where is the 2015 witness now?'],from:'patti',to:'roti',a:['Tumhare Papa ke kamre mein. Woh Ira hai.','In your father’s room. She’s Ira.']},
    {q:['Film mein “Badi Di” bulane wali teesri behen kaun hai?','Who’s the third sister in the film, the one calling “Badi Di”?'],from:'awaaz'},
    {q:['Nau March ke liye kya rakha hai, aur kahaan?','What’s been put in place for 9 March, and where?'],from:'glass'}
  ],
  scenes:[
  // ---------------------------------------------------------------- 1 · 00:10
  S('p1',{part:1,at:0,time:'00:10',place:['Dadar  /  Tumhara ghar','Dadar  /  Your home'],art:{draw:'c12_ghar',lit:['rasoi'],rooms:{papa:['Papa ka kamra','Papa’s room'],kamra:['Tumhara kamra','Your room'],rasoi:['Rasoi','Kitchen'],baithak:['Baithak','Front room'],seedhi:['Seedhi','Stairs']},who:[
    {x:33,y:63,t:['Ira','Ira']},{x:54,y:130,cls:'you',t:['Tum','You']},{x:112,y:70,t:['Kulkarni','Kulkarni']},{x:92,y:133,t:['Maa','Maa']}]},mood:'night',jump:['Aadhi raat ke baad','Just past midnight'],title:['Ghar mein ek aur phone','One more phone in the house'],ask:['••417 kaun hai?','Who is ••417?'],text:[
    ['6 March lag gayi. List mein aaj Ira ka naam hai. Woh tumhare Papa ke kamre mein so rahi hai.','It’s 6 March now. Today the list says Ira. She’s asleep in your father’s room.'],
    ['Constable Kulkarni andar hai. Kundi lagi hai. Bahar se koi nahi aa sakta.','Constable Kulkarni is inside with you. The bolt’s on. Nobody can get in.'],
    ['Revaa ko aakhri message ••417 ne bheja tha. Tum abhi wahi number mila rahi ho.','••417 sent Revaa her last message. You’re calling that number right now.']],
    actions:[A(['Phone kaan se lagao','Hold the phone to your ear'],'ring')]}),
  S('ring',{time:'00:10',place:['Tumhara kamra','Your room'],art:{art:'dadar',x:40,y:38,zoom:1.12,tint:'night'},mood:'night',title:['Ghanti ja rahi hai','It’s ringing'],text:[
    ['Mysa|Utha. Utha na.','Mysa|Pick up. Come on.'],['Ghar mein sab so rahe hain.','Everyone in the house is asleep.']],
    goal:['Phone kaan se hatao. Kaunsi awaaz is ghar ki nahi hai?','Lower the phone. Which of these sounds doesn’t belong in this house?'],
    hints:[['Pankha, local aur nal is ghar mein roz bajte hain.','The fan, the train and the tap are here every night.'],['Tumhare kaan mein ghanti ja rahi hai. Jo awaaz usi ke saath aaye, woh suno.','It’s ringing in your ear. Listen for the sound that comes with it.']],
    play:{type:'listen',len:20,ok:[2],marks:[
      {at:2.5,kind:'tick',t:['Tik. Tik. Tik.','Tick. Tick. Tick.']},{at:7,kind:'train',t:['Dhad-dhad, dhad-dhad.','Clack-clack, clack-clack.']},{at:11.5,kind:'buzz',loud:.45,t:['Ghrr. Ghrr. Kapde ke neeche se.','Brr. Brr. From under some cloth.']},{at:16.5,kind:'water',t:['Tip. Tip.','Drip. Drip.']}],
      why:{0:['Pankhe ka taar. Har teesre chakkar par deewaar se lagta hai.','That’s the fan. Its wire taps the wall every third turn.'],1:['Aakhri local. Roz isi waqt jaati hai.','The last local. Same time every night.'],3:['Rasoi ka nal. Maa do baar theek karwa chuki hain.','The kitchen tap. Maa’s had it fixed twice.']},
      miss:['Ye awaaz toh yahaan roz hoti hai.','You hear that one every night.']},
    win:A(['Us awaaz ki taraf jao','Go towards it'],'torch',{learn:['••417 wala phone isi ghar mein baj raha hai. Papa ke kamre mein, jahaan Ira so rahi hai.','The ••417 phone is ringing in this house. In Papa’s room, where Ira is asleep.'],head:['Bahar se koi nahi aaya.','Nobody came in from outside.']})}),
  S('torch',{time:'00:12',place:['Papa ka kamra','Papa’s room'],mood:'night',sfx:'buzz',title:['Andhere mein ek phone','A phone in the dark'],text:[['Tumne call kaati nahi. Kamre mein phone phir baja.','You don’t hang up. In the room, the phone buzzes again.']],
    goal:['Torch ghumao. Phone dhoondho. Dekho kaun jaag raha hai.','Sweep the torch. Find the phone. See who’s awake.'],
    hints:[['Awaaz kapde ke neeche se aa rahi thi.','The sound was coming from under some cloth.'],['Bistar par takiya dekho. Phir kursi.','Check the pillow. Then the chair.']],
    play:{type:'search',art:'c12_papa',dark:true,finds:[
      {x:12,y:80,r:10,must:true,note:'msg417',name:['Takiye ke neeche roshni','A glow under the pillow'],say:['Screen par likha hai: “Ma’am calling.”','The screen says: “Ma’am calling.”']},
      {x:59,y:66,r:10,must:true,name:['Khaali kursi','An empty chair'],say:['Kulkarni yahaan nahi hai. Rasoi mein paani chal raha hai.','Kulkarni isn’t here. There’s water running in the kitchen.']},
      {x:42,y:88,r:8,secret:true,name:['Ira ka jhola','Ira’s bag'],say:['Neeli syaahi ki chhoti botal. Tumhare pen ke liye, roz.','A little bottle of blue ink. For your pen, every day.']}]},
    win:A(['Call kaat do','Hang up'],'jaagi',{learn:['••417 Ira ka phone hai. Us phone mein tumhara naam “Ma’am” hai.','••417 is Ira’s phone. In that phone, your name is “Ma’am”.']})}),
  S('jaagi',{time:'00:14',place:['Papa ka kamra','Papa’s room'],art:{art:'c12_jaagi',x:70,y:40},mood:'night',title:['Ira so nahi rahi thi','Ira wasn’t asleep'],text:[
    ['Ira|Mera hi hai, ma’am. Ek phone, do number.','Ira|It’s mine, ma’am. One phone, two numbers.'],
    ['Mysa|Revaa ko tumne likha tha? “Is baar dekhna”?','Mysa|You wrote to Revaa? “Watch this time”?'],
    ['Ira|Ji. Live mein unka gala sookh jaata tha. Main pehle bata deti thi ki paani aa raha hai.','Ira|Yes. Her throat went dry on live videos. I’d tell her beforehand that water was coming.']],
    goal:['Jawaab theek hai. Ab tum kya karogi?','It’s a good answer. What do you do now?'],
    actions:[A(['Uske saamne Kadam ko phone karo','Call Kadam, right in front of her'],'bet',{set:'c12_bataya',bond:{kadam:1},toast:['Ira ne tumhe number milate dekha.','Ira watched you dial.']}),
      A(['“So jao. Subah baat karenge.”','“Go back to sleep. We’ll talk in the morning.”'],'bet',{set:'c12_ruki',bond:{ira:1},toast:['Kadam ko ye kisi aur se pata chalega.','Kadam will hear about this from someone else.']})]}),
  S('bet',{time:'00:21',place:['Phone  /  Kadam','Phone  /  Kadam'],art:{art:'vikrant',x:58,y:6,zoom:1.75,tint:'night'},mood:'night',title:['Message likhna jurm nahi hai','Sending a message isn’t a crime'],text:[
    ['Kadam|00:21. Number Ira ka. Message mila. Message se koi nahi marta.','Kadam|00:21. Ira’s number. I have the message. A message doesn’t kill anyone.'],
    ['Kadam|Aaj din mein tent naapenge. Daksh ki bottle kisne badli, pata chalega.','Kadam|We measure the tent today. Then we’ll know who swapped Daksh’s bottle.']],
    goal:['Tumhara shaq kis par hai? Likho aur band karo.','Who do you suspect? Write it down and seal it.'],
    hints:[['Galat hone se darna mat. Ye sirf tumhare liye hai.','Don’t be afraid to be wrong. This is only for you.'],['Peti ki chauthi jagah khaali thi. Phir bhar gayi. Paas kaun tha?','Slot four was empty. Then it was full. Who was close by?']],
    variants:[{if:'c12_ruki',art:'c12_kundi',title:['“Ghar mein sab theek?”','“Everything all right at home?”'],text:[
      ['Kadam|00:21. Kundi lagi hai? Kulkarni andar hai? Ira so rahi hai?','Kadam|00:21. Bolt on? Kulkarni inside? Ira asleep?'],
      ['Mysa|Haan. Sab theek hai.','Mysa|Yes. All fine.'],
      ['Kadam|Aaj din mein tent naapenge. Daksh ki bottle kisne badli, pata chalega.','Kadam|We measure the tent today. Then we’ll know who swapped Daksh’s bottle.']]}],
    play:{type:'bet',key:'c12_haath',who:['datta','gawde','tambe','raju','ira'],ask:['Tent mein Daksh ki chauthi bottle kiske haath ne badli?','In the tent, whose hand swapped Daksh’s fourth bottle?'],seal:['Band. Aaj raat tak khulega.','Sealed. It opens tonight.']},
    win:A(['Subah tak jaago','Stay awake till morning'],'chai')}),
  S('chai',{time:'06:11',place:['Rasoi','Kitchen'],art:'c12_subah',mood:'quiet',title:['Chai, uske haath ki','Tea, made by her'],text:[
    ['Ira|Adrak wali, ma’am. Pen bhi bhar diya. Parchi neeche hai.','Ira|With ginger, ma’am. I’ve filled your pen too. There’s a note.'],
    ['Woh cup mez par nahi rakhti. Haath badha ke khadi hai.','She doesn’t put the cup down. She stands there, holding it out.']],
    goal:['Uske haath se cup logi?','Will you take the cup from her hand?'],
    spots:[H(53,86,['Parchi','The note'],null,{once:true,note:'parchi',say:['6 · III. Pen bhar diya. Cap baayin taraf.','6 · III. Pen’s filled. Cap’s on the left.']}),
      H(88,56,['Cheeni ka dabba','The sugar tin'],null,{secret:true,say:['Dabbe par neela dhabba. Ira apni chhoti ungli ponchhti hai. “Syaahi hai, ma’am.”','A blue smudge on the tin. Ira wipes her little finger. “It’s only ink, ma’am.”']})],
    actions:[A(['Cup uske haath se lo','Take the cup from her hand'],'chaiH',{set:'c12_haathse',bond:{ira:1},note:'parchi'}),
      A(['“Yahaan rakh do.”','“Put it down here.”'],'chaiT',{set:'c12_mezse',note:'parchi'})]}),
  S('chaiH',{time:'06:12',place:['Rasoi','Kitchen'],art:{art:'chai',x:31,y:74,zoom:1.9,tint:'dawn'},mood:'still',title:['Usne cup chhoda nahi','She hasn’t let go'],text:[
    ['Ira|Aaj chhe hai, ma’am. Aapki nau hai.','Ira|Today’s the sixth, ma’am. Yours is the ninth.'],
    ['Mysa|Nau ko kya dekhna hai tumhe?','Mysa|What do you want to see on the ninth?'],
    ['Ira|Ki aap kiski taraf dekhti hain.','Ira|Who you look at.']],
    goal:['Cup pakde raho jab tak woh chhod na de.','Hold the cup until she lets go.'],
    play:{type:'hold',sec:5,label:['Cup pakde raho','Hold the cup'],slip:['Ira|Sambhaal ke, ma’am. Maine abhi chhoda nahi.','Ira|Careful, ma’am. I haven’t let go yet.']},
    win:A(['Chai pi lo','Drink the tea'],'p2',{learn:['Chai mein sirf adrak aur cheeni thi. Cup chhodne se pehle Ira ne dekha ki tum use dekh rahi ho ya cup ko.','There was only ginger and sugar in it. Before she let go, Ira checked if you were looking at her or at the cup.']})}),
  S('chaiT',{time:'06:12',place:['Rasoi','Kitchen'],art:{art:'chai',x:24,y:100,zoom:1.15,tint:'dawn'},mood:'still',title:['Usne tumhare cup se ghoont liya','She drank from your cup'],text:[
    ['Ira ne cup mez par rakha. Phir usi mein se khud ek ghoont piya.','Ira puts the cup down. Then she takes a sip from it herself.'],
    ['Ira|Theek hai, ma’am. Cheeni bhi.','Ira|It’s fine, ma’am. So’s the sugar.'],
    ['Ira|Aaj chhe hai. Aapki nau hai. Main dekhna chahti hoon us din aap kiski taraf dekhti hain.','Ira|Today’s the sixth. Yours is the ninth. I want to see who you look at that day.']],
    actions:[A(['Thandi chai pi lo','Drink it cold'],'p2')]}),
  // ---------------------------------------------------------------- 2 · 08:48
  S('p2',{part:2,at:1,time:'08:48',place:['Dadar  /  Tumhara ghar','Dadar  /  Your home'],art:{art:'c12_band',x:50,y:30},mood:'quiet',jump:['Usi subah','The same morning'],title:['Baais second ki film','Twenty-two seconds of film'],ask:['2015 ki witness kaun thi?','Who was the witness in 2015?'],text:[
    ['••417 wala phone Ira ka nikla. Uske paas har baat ka jawaab hai.','The ••417 phone turned out to be Ira’s. She has an answer for everything.'],
    ['Revaa ka pati Sameer aaya hai, apni chhoti beti ke saath. Revaa ke saamaan mein ek purani film mili hai.','Revaa’s husband Sameer is here with their little girl. He’s found an old film among Revaa’s things.'],
    ['Ira Papa ke kamre mein hai. Darwaaza band hai.','Ira is in Papa’s room. The door’s shut.']],
    actions:[A(['Unhe andar bulao','Ask them in'],'bachchi')]}),
  S('bachchi',{time:'09:02',place:['Dadar  /  Baithak','Dadar  /  Front room'],art:{art:'c12_chappal',x:4,y:70},mood:'quiet',title:['“Do din se hansi nahi”','“She hasn’t laughed in two days”'],text:[
    ['Maa|Chappal bahar. Haan, tum bhi, chhoti madam.','Maa|Shoes outside. Yes, you too, little madam.'],
    ['Sameer|Revaa bhaagti hui bachchi ko bolti thi, “Dheere.” Isko mazaak lagta tha.','Sameer|Every time she ran, Revaa would say, “Slow down.” She thought it was a joke.']],
    goal:['Woh daudti hui aa rahi hai. Sahi waqt par bolo: “Dheere.”','She’s running at you. Say “Slow down” at just the right moment.'],
    play:{type:'beat',zone:[.42,.58],speed:1.1,label:['Dagmag, dagmag','Wobble, wobble'],button:['“Dheere.”','“Slow down.”'],miss:['Thoda ruko. Woh tumhara chehra dekh rahi hai.','Not yet. She’s watching your face.']},
    win:A(['Use god mein lo','Pick her up'],'awaaz',{learn:['Woh hans padi. Par tumne uska naam poochha, toh Sameer ne pehle Ira ke band darwaaze ko dekha.','She laughed. But when you asked her name, Sameer looked at Ira’s closed door first.']})}),
  S('awaaz',{time:'09:08',place:['Sameer ka phone','Sameer’s phone'],art:'c12_film',mood:'still',title:['Naam kahaan gaya?','Where did the name go?'],text:[
    ['Sameer|Revaa ki maa ne banayi thi, 2013 mein. Teen betiyaan taiyaar ho rahi hain.','Sameer|Revaa’s mother shot it in 2013. Her three girls are getting ready.'],
    ['Sameer|Kisi ne awaaz do jagah kaati hai.','Sameer|Someone’s cut the sound in two places.']],
    goal:['Maa doosri beti ko bulati hai. Uska naam kahaan kata? Woh awaaz chuno.','She calls her second girl. Where was that name cut out? Pick the sound.'],
    hints:[['Naam ki jagah ek chhota sa “tuk” hai. Do baar hai.','Where a name should be there’s a small “tk”. It happens twice.'],['Pehli kaajal lagwa rahi hai. Doosri ke haath mein sookha patta hai.','The first is having her eyes done. The second is holding a dry leaf.']],
    play:{type:'listen',len:22,ok:[3],marks:[
      {at:2,kind:'click',t:['Maa: “tuk… idhar dekh.”','Mother: “tk… look here.”']},{at:5.5,kind:'voice',t:['“Aai, kaajal ek hi aankh mein hua!”','“Aai, you’ve only done one eye!”']},{at:9,kind:'step',t:['Sookha patta tootta hai.','A dry leaf snaps.']},{at:12.5,kind:'click',t:['Maa: “tuk… tu bhi.”','Mother: “tk… you too.”']},{at:16,kind:'voice',t:['Camera ke paas se: “Badi Di, idhar!”','From behind the camera: “Badi Di, over here!”']},{at:19.5,kind:'water',t:['“Paani.” Glass bharta hai.','“Water.” A glass fills.']}],
      why:{0:['Yahaan pehli beti ka naam kata hai. Kaajal wali, yaani Revaa.','That’s the first girl’s name. The one with the kajal: Revaa.'],1:['Ye Revaa hai. Uski awaaz sab pehchaante hain.','That’s Revaa. Everyone knows that voice.'],2:['Patta. Paas hi koi khadi hai. Thoda aage suno.','A leaf. Somebody’s standing there. Listen a little further.'],4:['Ye teesri behen hai. Camera isi ke haath mein hai, isliye dikhti nahi.','That’s the third sister. She’s holding the camera, so you never see her.'],5:['Yahaan naam nahi hai. Sirf paani.','There’s no name here. Just water.']},
      miss:['Yahaan naam nahi kata.','No name was cut here.']},
    win:A(['Film chalne do','Let the film run'],'paani',{note:'film13',learn:['Kisi ne doosri behen ka naam kaata hai. Matlab woh naam aaj bhi kisi ko pakadwa sakta hai.','Someone cut out the second sister’s name. So that name can still give somebody away today.']})}),
  S('paani',{time:'09:16',place:['Dadar  /  Baithak','Dadar  /  Front room'],art:{art:'c12_paani',x:30,y:100,zoom:1.1},mood:'still',sfx:'latch',title:['“Paani”','“Water”'],text:[
    ['Film mein Revaa ne haath badhaya: “Paani.” Behen ne glass diya. Revaa ne dekha bhi nahi.','In the film, Revaa holds out her hand: “Water.” Her sister gives her a glass. Revaa doesn’t even look.'],
    ['Bachchi ne bhi haath badhaya: “Paani.”','The little girl holds out her hand too: “Water.”'],
    ['Papa ke kamre ka darwaaza khula. Ek glass zameen par rakha gaya.','The door to Papa’s room opens. Someone sets a glass on the floor.']],
    goal:['Bachchi glass ki taraf daud rahi hai. Rokogi?','The little girl’s running to the glass. Do you stop her?'],
    timer:{sec:15,say:['Usne glass utha liya','She’s picked it up'],goto:'patti',set:'c12_peene'},
    actions:[A(['Glass uske haath se le lo','Take the glass out of her hands'],'patti',{set:'c12_cheena',bond:{ira:-1}}),
      A(['Use peene do','Let her drink'],'patti',{set:'c12_peene',bond:{ira:1}})]}),
  S('patti',{time:'09:40',place:['Dadar  /  Khaane ki mez','Dadar  /  The dining table'],art:{art:'view02_2',x:30,y:50,zoom:1.5},mood:'still',title:['Kaali patti ke neeche','Under the black strip'],text:[
    ['Hira ne court ki copy bheji hai. Witness ke naam par kaali syaahi hai.','Hira has sent the court’s copy. There’s black ink over the witness’s name.'],
    ['Mysa|Do din iske saamne khadi rahi. Naam yaad hi nahi aa raha.','Mysa|I stood in front of her for two days. I can’t even remember her name.'],
    ['Bachchi ne peene se pehle upar dekha tha. Papa ke kamre ka darwaaza ab bhi zara sa khula hai.','The little girl looked up before she drank. Papa’s door is still open a crack.']],
    variants:[{if:'c12_cheena',text:[
      ['Hira ne court ki copy bheji hai. Witness ke naam par kaali syaahi hai.','Hira has sent the court’s copy. There’s black ink over the witness’s name.'],
      ['Mysa|Do din iske saamne khadi rahi. Naam yaad hi nahi aa raha.','Mysa|I stood in front of her for two days. I can’t even remember her name.'],
      ['Glass mein sirf paani tha. Darwaaza band hai. Uske neeche do pair ki parchhai hai.','There was only water in the glass. The door’s shut. Under it, the shadow of two feet.']]}],
    goal:['Ungli se kaali syaahi ragdo. Naam padho.','Rub the black ink off with your finger. Read the name.'],
    hints:[['Patti par ungli baayein se daayein phirao.','Drag your finger along the strip, left to right.'],['Poori patti ragdo, ek kona nahi.','Rub the whole strip, not just a corner.']],
    play:{type:'redact',hide:[1],paper:P.page},
    win:A(['Saath lagi parchi kholo','Unfold the slip pinned to it'],'likhaai',{note:['witness1','slip15'],quiet:true,learn:['Revaa ka asli naam Narmada Salunke tha. Witness thi Godavari Salunke. Do nadiyon ke naam. Do behenein.','Revaa’s real name was Narmada Salunke. The witness was Godavari Salunke. Two rivers. Two sisters.']})}),
  S('likhaai',{threat:null,time:'09:50',place:['Dadar  /  Khaane ki mez','Dadar  /  The dining table'],mood:'still',title:['Ye haath dekha hua hai','You know this handwriting'],text:[
    ['Parchi Godavari ne court mein khud likhi thi.','Godavari wrote the slip herself, in court.'],
    ['Mysa|Aise kaun likhta hai? Maine kahin dekha hai.','Mysa|Who writes like that? I’ve seen it somewhere.']],
    goal:['Kaunse do kaagaz ek hi haath ne likhe hain?','Which two of these were written by the same hand?'],
    hints:[['Kya likha hai, woh mat dekho. Tareekh kaise likhi hai, woh dekho.','Never mind what they say. Look at how the date is written.'],['Do kaagazon mein mahina number mein nahi hai.','On two of them the month isn’t a number.']],
    play:{type:'pick',need:2,button:['Ye do','These two'],cards:[
      {t:['Kulkarni ka register','Kulkarni’s register'],art:P.register,why:['Ye Kulkarni ne tumhare saamne likha tha. Mahina bhi number mein hai.','Kulkarni wrote that in front of you. And her month is a number.']},
      {t:['Witness ki parchi','The witness’s slip'],art:P.court,ok:true},
      {t:['Tent ka pass','The tent pass'],art:P.pass,why:['Naam Ira ka hai, par likha Gawde ne hai.','It’s Ira’s name, but Gawde wrote it.']},
      {t:['Subah ki parchi','This morning’s note'],art:P.subah,ok:true}]},
    win:A(['Band darwaaze ko dekho','Look at the closed door'],'roti',{head:['Ruko.','Wait.'],quiet:true,learn:['Dono mein mahina Roman mein hai: XII aur III. Godavari mari nahi thi. Woh do saal se tumhara pen bhar rahi hai.','Both write the month in Roman: XII and III. Godavari isn’t dead. She’s been filling your pen for two years.']})}),
  S('roti',{time:'12:28',place:['Rasoi','Kitchen'],art:'objP1201',mood:'quiet',title:['Yeh kaunsa zila hai?','Which district is this?'],text:[
    ['Maa|Ira, ye roti hai ya naksha? Kaunsa zila hai ye?','Maa|Ira, is this a roti or a map? Which district is it?'],
    ['Ira|Aunty, please.','Ira|Aunty, please.'],['Maa|Mysu, tu bata.','Maa|Mysu, you tell me.']],
    spots:[H(63,72,['Roti ka tedha kona','The crooked corner'],null,{secret:true,say:['Maa|Aur ye kona? Ye toh samandar mein nikal gaya.\nIra|Konkan hai, Aunty. Machhli saath mein.','Maa|And this corner? It’s gone out to sea.\nIra|That’s the Konkan, Aunty. Comes with fish.']})],
    goal:['Ira ko shaayad pata nahi ki tum jaan gayi ho. Mazaak mein shaamil ho jao.','Ira doesn’t know that you know. You hope. Join in the joke.'],
    actions:[A(['“Jalgaon.”','“Jalgaon.”'],null,{once:true,say:['Maa|Jalgaon thoda gol hota hai. Tujhe toh apna Dadar bhi poora nahi aata.','Maa|Jalgaon’s rounder than that. You still get lost in Dadar.']}),
      A(['“Gadchiroli.”','“Gadchiroli.”'],null,{once:true,say:['Ira|Aap log apni bana lo. Gadchiroli main khaa loongi.','Ira|You two make your own. I’ll eat Gadchiroli.']}),
      A(['Phone dekho. Philo ne likha hai','Look at your phone. Philo’s written'],null,{once:true,say:['Philo|Madam, Ira ne kuch khaya? Aur aapki Maa theek hain?\nMaa|Likh de, khaa bhi rahi hai, hansa bhi rahi hai.','Philo|Has Ira eaten something, madam? And is your mother keeping well?\nMaa|Tell her she’s eating, and she’s making us laugh.']}),
      A(['Sameer ko bhi bulao','Call Sameer to the table'],'naam')]}),
  S('naam',{time:'12:33',place:['Rasoi','Kitchen'],art:{art:'objP1201',x:52,y:100,zoom:2.1},mood:'still',title:['Film ka naam wala hissa','The part with the name'],text:[
    ['Sameer|Naam maine hi kaate the. Darr gaya tha. Poori film bhi hai. Chalaoon?','Sameer|I’m the one who cut the names out. I got scared. I have the whole film too. Shall I play it?'],
    ['Ira tumhari taraf dekhti hai. Mutthi mein khaali phaliyaan hain.','Ira looks at you. Her fist is full of empty pea pods.']],
    goal:['Baarah saal baad ye naam pehle kaun bolega?','After twelve years, who gets to say the name first?'],
    spots:[H(41,50,['Neeche gira ek matar','A pea on the floor'],null,{secret:true,say:['Ira ne matar uthaya, dhoya, aur Maa ki katori mein waapas rakh diya.','Ira picks up the pea, rinses it and puts it back in Maa’s bowl.']})],
    actions:[A(['Tum khud bolo: “Godavari.”','Say it yourself: “Godavari.”'],'mudin',{set:'c12_naamliya'}),
      A(['Phone Ira ke haath mein do','Put the phone in Ira’s hand'],'mudin',{set:'c12_poochha',bond:{ira:1}})]}),
  S('mudin',{time:'12:34',place:['Rasoi','Kitchen'],art:{art:'c12_dhoop',x:56,y:40},mood:'still',title:['Do Godavari','Two Godavaris'],text:[
    ['Mysa|Godavari.','Mysa|Godavari.'],
    ['Bachchi aur Ira ek saath mudin.','The little girl and Ira turn round together.'],
    ['Ira|Di ne iska naam ye rakha?','Ira|Di gave her that name?'],
    ['Sameer|Mujhse lad ke. Kehti thi, meri behen ka hai.','Sameer|She fought me for it. “It’s my sister’s,” she said.'],
    ['Bachchi ne Ira ki ungli pakad li.','The little girl takes hold of Ira’s finger.']],
    variants:[{if:'c12_poochha',text:[
      ['Ira ne film band kar di. Tabhi Sameer ne beti ko bulaya.','Ira turns the film off. Just then Sameer calls his daughter.'],
      ['Sameer|Godavari!','Sameer|Godavari!'],
      ['Bachchi aur Ira ek saath mudin.','The little girl and Ira turn round together.'],
      ['Ira|Di ne iska naam ye rakha?','Ira|Di gave her that name?'],
      ['Sameer|Mujhse lad ke. Kehti thi, meri behen ka hai.','Sameer|She fought me for it. “It’s my sister’s,” she said.']]}],
    actions:[A(['Ira ke paas jaake baith jao','Go and sit next to Ira'],'p3')]}),
  // ---------------------------------------------------------------- 3 · 16:10
  S('p3',{part:3,at:2,time:'16:10',place:['Dadar  /  Seedhiyaan','Dadar  /  The stairs'],art:{art:'view14_1',x:80,y:0},mood:'tense',jump:['Shaam se pehle','Late afternoon'],title:['Do aadmi, do kaagaz','Two men, two pieces of paper'],ask:['Ira ke baare mein pehle se kaun jaanta tha?','Who already knew about Ira?'],text:[
    ['Ira hi Godavari hai. 2016 mein police ne file band kar di thi: “samandar mein doob gayi.”','Ira is Godavari. In 2016 the police closed her file: “lost at sea.”'],
    ['Woh faisla do logon ne likha tha. Kadam ne police file mein, Abhishek ne beeme ki report mein.','Two men put that on paper. Kadam in the police file, Abhishek in an insurance report.'],
    ['Dono tumhari seedhi par khade hain. Phone neeche chhod ke, kyunki tumhare phone koi aur bhi padhta hai.','They’re both on your stairs. They’ve left their phones below, because someone else reads yours.']],
    actions:[A(['Darwaaza kholo','Open the door'],'dhaaga')]}),
  S('dhaaga',{time:'16:20',place:['Seedhi  /  Kadam','The stairs  /  Kadam'],mood:'tense',title:['Teen metre','Three metres'],text:[
    ['Kadam|16:20. Raat ko aapne phone kiya. Likh liya hai.','Kadam|16:20. You called me last night. It’s on record.'],
    ['Kadam|Film mein Gawde ka kandha peti se sata lagta hai. Farsh par chalk ke nishaan dekhiye. Ek chaukor, 60 centimetre.','Kadam|On film, Gawde’s shoulder looks right up against the crate. Now look at the chalk marks on the floor. One tile, 60 centimetres.']],
    variants:[{if:'c12_ruki',text:[
      ['Kadam|16:20. ••417 ka Kulkarni ne bataya. Aapne nahi.','Kadam|16:20. Kulkarni told me about ••417. You didn’t.'],
      ['Kadam|Film mein Gawde ka kandha peti se sata lagta hai. Farsh par chalk ke nishaan dekhiye. Ek chaukor, 60 centimetre.','Kadam|On film, Gawde’s shoulder looks right up against the crate. Now look at the chalk marks on the floor. One tile, 60 centimetres.']]}],
    goal:['Peti se har insaan tak dhaaga kheencho. Kiska haath pahunchta tha?','Pull the thread from the crate to each person. Whose arm could reach it?'],
    hints:[['Haath ek chaukor se thoda hi lamba hota hai.','An arm is only a little longer than one tile.'],['Gawde ka kandha poore waqt khambhe se laga tha. Khambha naapo.','Gawde’s shoulder never left the pillar. Measure to the pillar.']],
    play:{type:'c12_dhaaga',tall:true,arm:['Ek haath','One arm'],tile:60,reach:1.3,crate:{x:74,y:52,t:['Peti','Crate']},ok:'ira',need:4,button:['Iska haath pahunchta tha','This arm could reach'],people:[
      {id:'gawde',x:14,y:52,tiles:5,t:['Gawde, khambhe par','Gawde, at the pillar'],why:['Kadam|Paanch chaukor. Teen metre. Haath itna lamba nahi hota.','Kadam|Five tiles. Three metres. Nobody’s arm is that long.']},
      {id:'assistant',x:38,y:76,tiles:3.2,t:['Daksh ki assistant','Daksh’s assistant'],why:['Kadam|Teen chaukor. Haath mein phone. Video bana rahi thi.','Kadam|Three tiles. Phone in her hand. She was filming.']},
      {id:'tray',x:52,y:19,tiles:2.4,t:['Tray wala ladka','The boy with the tray'],why:['Kadam|Do chaukor se zyada. Dono haath tray ke neeche.','Kadam|More than two tiles. Both hands under the tray.']},
      {id:'ira',x:64,y:64,tiles:1,t:['Ira','Ira']}]},
    win:A(['“Toh sirf Ira.”','“So only Ira.”'],'bill',{note:'naap',learn:['Gawde teen metre door thi. Haath sirf Ira ka pahunchta tha. Par paas khade hona saboot nahi hai.','Gawde was three metres away. Only Ira could reach it. But standing close isn’t proof.']})}),
  S('bill',{time:'16:24',place:['Seedhi  /  2016 ki report','The stairs  /  The 2016 report'],mood:'still',title:['Nau din, aur ek report','Nine days, and one report'],text:[
    ['Kadam|2016. Nau din dhoondha. Phir maine uski maa se kaha, ab nahi aayegi.','Kadam|2016. I looked for nine days. Then I told her mother she wasn’t coming back.'],
    ['Kadam|Ye beeme ki report. Likhne wala aapke saamne khada hai.','Kadam|This is the insurance report. The man who wrote it is standing in front of you.']],
    goal:['Report kehti hai, kuch nahi mila. Kaunsi line kuch aur kehti hai?','The report says he found nothing. Which line says otherwise?'],
    hints:[['Abhishek har cheez ka bill banata hai. Har cheez ka.','Abhishek bills for everything. Everything.'],['Bandra mein kuch nahi mila, toh woh taxi lekar kahaan gaya?','If he found nothing at Bandra, where was he going in a taxi?']],
    play:{type:'line',ok:[4],need:1,paper:P.report,miss:['Isme kuch chhupa nahi hai. Aage dekho.','Nothing hidden there. Keep looking.'],why:{
      0:['Kadam ne bhi yahi likha tha. Sookhi chappal, bas.','Kadam wrote the same. A dry pair of sandals, that’s all.'],3:['Chaar shabd. Par ye uski raay hai, jo dekha woh nahi.','Four words. But that’s his opinion, not what he saw.'],5:['09:20. Theek. Par us waqt woh tha kahaan? Ek line oopar.','09:20. Fine. But where was he by then? One line up.']}},
    win:A(['Abhishek ki taraf mudo','Turn to Abhishek'],'seedhi',{note:'report16',learn:['Bandra mein kuch nahi mila. Phir subah subah Dadar bus stand ki taxi kyun li?','He found nothing at Bandra. So why take a taxi to the Dadar bus stand that early in the morning?']})}),
  S('seedhi',{time:'16:27',place:['Seedhi  /  Abhishek','The stairs  /  Abhishek'],mood:'tense',title:['Us subah ki baat','About that morning'],text:[
    ['Kadam|Main neeche hoon.','Kadam|I’ll be downstairs.'],['Mysa|Us subah ke baare mein batao.','Mysa|Tell me about that morning.']],
    goal:['Abhishek ki kaunsi baat jhooth hai? Zor do, phir saboot dikhao.','Which part is Abhishek lying about? Press him, then show the proof.'],
    hints:[['Usne kaam kahaan khatam kiya, ye uske bill mein hai.','His own bill says where he finished work.'],['“Ghar chala gaya” par uski report rakho.','Put his report down on “I went home”.']],
    play:{type:'confront',who:'abhishek',art:{art:'c12_ab',x:100,y:40},lie:2,proof:'report16',cards:['msg417','naap','slip15','report16'],stamp:['140 RUPAYE','140 RUPEES'],lines:[
      {t:['Chaar shabd likhe the, Vakeel sahiba. “No anomaly. No claim.”','I wrote four words, Vakeel sahiba. “No anomaly. No claim.”'],press:['Abhishek|Unhe bas ye jaanna tha ki Revaa ki film rukegi toh paisa kiska doobega. Ladki ka kisi ne nahi poochha.','Abhishek|They only wanted to know who’d lose money if Revaa’s film stopped. Nobody asked about the girl.']},
      {t:['Chappal mili, phone mila. Ladki nahi mili.','I found sandals and a phone. I didn’t find the girl.'],press:['Abhishek|Chappal sookhi thi. Kisi ne aaraam se utaar ke rakhi thi.','Abhishek|The sandals were dry. Someone had taken them off and set them down neatly.']},
      {t:['Phir main Bandra se seedha ghar chala gaya.','Then I went straight home from Bandra.'],press:['Abhishek|Haan, ghar. Mummy ne poha banaya tha. Do star.','Abhishek|Yes, home. Mummy had made poha. Two stars.']},
      {t:['Uske baad maine us case ko kabhi nahi chhua.','I never touched that case again.'],press:['Abhishek|Chhua nahi. Bhoola bhi nahi.','Abhishek|I didn’t touch it. I didn’t forget it either.']}],
      wrong:{slip15:['Abhishek|Ye uski likhaai hai. Isme main kahaan hoon?','Abhishek|That’s her handwriting. Where am I in it?'],naap:['Abhishek|Ye Daksh wali raat hai. Tum 2016 poochh rahi ho.','Abhishek|That’s the night Daksh died. You’re asking about 2016.'],msg417:['Abhishek|Ye number mera nahi hai. Mera toh tumne “bill mat dena” naam se save kiya hai.','Abhishek|That’s not my number. You’ve got mine saved as “no bill, please”.']},
      miss:['Abhishek|Ye baat sach hai. Itna toh maan lo.','Abhishek|That part’s true. Give me that much.'],
      win:[['Mysa|Toh Dadar bus stand ki taxi ka 140 kisne liya?','Mysa|Then who claimed 140 for a taxi to the Dadar bus stand?'],['Abhishek|Report mein jhooth likh sakta hoon. Bill mein nahi.','Abhishek|I can lie in a report. I can’t lie on a bill.'],['Abhishek|Woh Nashik ki bus mein chadhi. Zinda. Maine dekha, aur likha nahi.','Abhishek|She got on a bus to Nashik. Alive. I saw her, and I didn’t write it down.']]},
    win:A(['“Aur uske baad?”','“And after that?”'],'july',{learn:['Abhishek ko baarah saal se pata tha ki Godavari zinda hai. Usne kisi ko nahi bataya.','For twelve years Abhishek has known that Godavari was alive. He never told anyone.']})}),
  S('july',{time:'16:31',place:['Seedhi  /  Abhishek','The stairs  /  Abhishek'],art:{art:'view14_1',x:100,y:100,zoom:1.35,tint:'dawn'},mood:'still',title:['Bees mahine','Twenty months'],text:[
    ['Abhishek|Phir do saal pehle use dobara dekha. July mein. Tumhare office mein.','Abhishek|Then, two years ago, I saw her again. In July. In your office.'],
    ['Mysa|Bees mahine mein batane ke liye chai ki ek dukaan nahi mili?','Mysa|And in twenty months you couldn’t find one tea stall to tell me at?'],
    ['Abhishek|Mili thi. Main use tumse bacha raha tha.','Abhishek|I found one. I was protecting her from you.']],
    goal:['Woh ek seedhi neeche hai. Darwaaza tumhare haath mein.','He’s one step down. The door’s in your hand.'],
    actions:[A(['Darwaaza band karo. Kundi mat lagao','Close the door. Leave it unbolted'],'p4',{set:'c12_khula',bond:{abhishek:1}}),
      A(['Darwaaza band karo. Kundi lagao','Close the door. Bolt it'],'p4',{set:'c12_kundi',bond:{abhishek:-1},toast:['Chauthi seedhi par usne kundi ki awaaz suni.','On the fourth step he heard the bolt.']})]}),
  // ---------------------------------------------------------------- 4 · 21:00
  S('p4',{part:4,at:3,time:'21:00',place:['Dadar  /  Tumhara ghar','Dadar  /  Your home'],art:{art:'c12_khaali',x:60,y:20},mood:'night',jump:['Raat','Night'],title:['Khaali glass','The empty glass'],ask:['Ira ko bachana hai, ya Ira se bachna hai?','Are you keeping Ira safe, or keeping safe from Ira?'],text:[
    ['Revaa ko paani Ira ne diya tha. Daksh ki peti tak bhi sirf uska haath pahunchta tha.','Ira gave Revaa the water. And only her arm could reach Daksh’s crate.'],
    ['Kadam ke paas saboot nahi hai. Aaj raat bhi Ira yahin rahegi, tumhare saath.','Kadam has no proof. Ira’s staying here again tonight, with you.'],
    ['List kehti hai Ira aaj raat maregi. Teen ghante baaki hain. Bahar se koi nahi aa sakta.','The list says Ira dies tonight. There are three hours left, and nobody can get in from outside.']],
    actions:[A(['Khaane ki mez par baitho','Sit down at the table'],'goli')]}),
  S('goli',{time:'21:00',place:['Dadar  /  Khaane ki mez','Dadar  /  The dining table'],art:{art:'c12_khaali',x:58,y:52,zoom:1.5},mood:'still',title:['Nau baje ki goli','The nine o’clock tablet'],text:[
    ['Tumne goli nikaali aur aadat se khaali glass Ira ki taraf sarkaya.','You take out your tablet and, out of habit, slide the empty glass towards Ira.'],
    ['Dono ke haath wahin ruk gaye.','Both your hands stop there.'],
    ['Ira|Aapki bottle bagal mein hi hai, ma’am.','Ira|Your bottle’s right beside you, ma’am.']],
    goal:['Goli mutthi mein hai. Paani kahaan se logi?','The tablet’s in your hand. Where will you get the water?'],
    actions:[A(['Glass uski taraf aur sarkao','Push the glass closer to her'],'papa1',{set:'c12_bharwaya',bond:{ira:1},toast:['Ira ne glass bhara. Tumhare peene tak dekhti rahi.','Ira filled it. She watched until you’d drunk it.']}),
      A(['Apni bottle se piyo','Drink from your own bottle'],'papa1',{set:'c12_bottle',toast:['Ira ne khaali glass dhoya aur ulta rakh diya.','Ira washed the empty glass and turned it over.']})]}),
  S('papa1',{time:'22:31',place:['Phone  /  Papa','Phone  /  Papa'],art:{art:'chair',x:86,y:34,zoom:1.25,tint:'night'},mood:'night',title:['Papa ko ek line','A line to Papa'],text:[['Terah saal se roz raat ek line. Hamesha do grey tick, bas.','One line every night for thirteen years. Two grey ticks, that’s all you ever get.']],
    goal:['Aaj raat Papa ko kya likhogi?','What do you write to Papa tonight?'],
    play:{type:'chat',with:'papa',lines:[['Kal raat','Last night'],['Mysa|Papa, aapke kamre mein ek ladki ko sulaya hai. Theek kiya?','Mysa|Papa, I’ve put a girl in your room. Was that right?'],['✓✓','✓✓']]},
    actions:[A(['“Aap hote toh darwaaza kholte?”','“Would you have opened the door?”'],'papa2',{set:'c12_darwaaza'}),A(['“Mujhe apne hi ghar mein darr lag raha hai.”','“I’m scared in my own house.”'],'papa2',{set:'c12_darr'})]}),
  S('papa2',{time:'22:38',place:['Phone  /  Papa','Phone  /  Papa'],art:{draw:'c12_papa',head:['Papa','Papa'],state:['online','online'],at:'22:38',line:['Aap hote toh darwaaza kholte?','Would you have opened the door?']},mood:'still',sfx:'heart',title:['Papa · online','Papa · online'],text:[
    ['Do tick, dono grey. Par naam ke neeche likha hai: online.','Two ticks, both grey. But under his name it says: online.'],
    ['Mysa|Maa, Papa ka phone tumhare paas hai?','Mysa|Maa, have you got Papa’s phone?'],
    ['Maa|Mere haath geele hain. Unke kamre mein hoga. Main kholti nahi. Unki cheez hai.','Maa|My hands are wet. It’ll be in his room. I never open it. It’s his.'],
    ['Maa|Ye baah dekh. Ira ne chupke se si di.','Maa|Look at this sleeve. Ira mended it on the quiet.']],
    variants:[{if:'c12_darr',art:{draw:'c12_papa',head:['Papa','Papa'],state:['online','online'],at:'22:38',line:['Mujhe apne hi ghar mein darr lag raha hai.','I’m scared in my own house.']}}],
    actions:[A(['Phone uthao. Abhishek hai','Pick up. It’s Abhishek'],'tent')]}),
  S('tent',{time:'22:40',place:['Balcony  /  Abhishek','Balcony  /  Abhishek'],mood:'tense',title:['Mehmaan ki poori film','The guest’s whole film'],text:[
    ['Abhishek|Mehmaan ki poori film aa gayi. Peti par zoom kiya hai.','Abhishek|The guest’s full film came in. I’ve zoomed in on the crate.'],
    ['Abhishek|Ek jagah kuch hai. Main nahi bolunga. Tum dekho.','Abhishek|There’s something in one spot. I won’t say. You look.']],
    variants:[{if:'c12_kundi',text:[
      ['Abhishek|Kundi suni maine. Kaam na hota toh phone nahi karta.','Abhishek|I heard the bolt. I wouldn’t have called if it wasn’t work.'],
      ['Abhishek|Mehmaan ki poori film aayi hai. Ek jagah kuch hai. Tum dekho.','Abhishek|The guest’s full film came in. There’s something in one spot. You look.']]}],
    goal:['Apron ke peechhe peti par kya hota hai? Sahi pal par roko.','What happens at the crate behind the apron? Stop at the right moment.'],
    hints:[['Chauthi jagah kab khaali hai aur kab bhari, ye dekho.','Watch when slot four is empty and when it’s full.'],['Baayin taraf ki kaali aasteen par nazar rakho.','Keep your eye on the black sleeve on the left.']],
    play:{type:'scrub',ok:[3],button:['Yahin roko','Stop here'],frames:[
      {at:'20:54:06',art:'c12_f0'},{at:'20:54:41',art:'c12_f1'},{at:'20:55:12',art:'c12_f2'},{at:'20:55:26',art:'c12_f3'},{at:'20:55:49',art:'c12_f4'},{at:'20:56:11',art:'c12_f5'}],
      why:{0:['Chauthi jagah abhi khaali hai. Kuch hua nahi.','Slot four is still empty. Nothing’s happened yet.'],5:['Chauthi jagah bhar chuki hai. Haath jaa chuka hai. Thoda peechhe.','Slot four’s already full. The hand’s gone. Go back a little.']},
      miss:['Yahaan sirf apron hai.','That’s just the apron.']},
    win:A(['Ungli par zoom karo','Zoom in on the finger'],'syaahi',{note:'nakhun',learn:['20:55:26. Peti par ek haath. Chhoti ungli ka nakhun neela hai.','20:55:26. A hand on the crate. The nail on the little finger is blue.']})}),
  S('syaahi',{time:'22:50',place:['Rasoi','Kitchen'],mood:'night',title:['Ye neela kahaan dekha hai?','Where have you seen that blue?'],text:[
    
    ['Ira|[22:47] Papa ka phone Aunty ko de diya, ma’am. Charge ho raha hai.','Ira|[22:47] I’ve given Aunty your Papa’s phone, ma’am. It’s charging.'],
    ['Maa so gayi hain. Ira ke kamre ka darwaaza khula hai. Kamra khaali hai.','Maa’s gone to bed. The door to Ira’s room is open. There’s nobody in it.']],
    goal:['Torch se rasoi dekho. Ye neela rang aur kahaan hai?','Search the kitchen by torchlight. Where else is that blue?'],
    hints:[['Subah chai mein cheeni kisne daali thi?','Who put the sugar in your tea this morning?'],['Kulkarni apna register khidki par chhod gayi hai.','Kulkarni’s left her register by the window.']],
    play:{type:'search',art:'c12_rasoi',dark:true,miss:['Andhera. Aur kuch nahi.','Dark. Nothing else.'],finds:[
      {x:88.5,y:56,r:8,must:true,name:['Dabbe par neela nishaan','A blue mark on the tin'],say:['Chhoti ungli jitna. Pen ki syaahi. Aaj subah ka.','The size of a little finger. Pen ink. From this morning.']},
      {x:13,y:36,r:10,must:true,note:'talaashi',name:['Kulkarni ka register','Kulkarni’s register'],say:['4 March, Revaa ke kamre ke bahar: “Ira. Baayin chhoti ungli par syaahi.”','4 March, outside Revaa’s room: “Ira. Ink on left little finger.”']},
      {x:73.5,y:55,r:7,must:true,name:['Do glass','Two glasses'],say:['Dhule hue. Baaki bartanon se alag, saath rakhe hue.','Washed. Set apart from the rest, side by side.']},
      {x:61.5,y:47,r:6,secret:true,name:['Dhaki hui plate','A covered plate'],say:['Maa ki likhaai: “Ira ke liye. Garam karke khana.”','In Maa’s writing: “For Ira. Warm it up first.”']}]},
    win:A(['Peechhe mudo','Turn round'],'dehleez',{quiet:true,learn:['22 February, tent. 4 March, Revaa ke kamre ke bahar. Aaj subah, tumhara cheeni ka dabba.','22 February, the tent. 4 March, outside Revaa’s room. This morning, your sugar tin.']})}),
  S('dehleez',{time:'22:52',place:['Rasoi','Kitchen'],art:{art:'c12_dehleez',x:71,y:20},mood:'still',sfx:'step',title:['Darwaaze par','In the doorway'],text:[
    ['Ira darwaaze par khadi hai. Tumhari torch cheeni ke dabbe par hai.','Ira’s in the doorway. Your torch is on the sugar tin.'],
    ['Ira|Aapke Papa darwaaza khol dete, ma’am. Ab main baat kar loon?','Ira|Your Papa would have opened the door, ma’am. Can I talk now?'],['Kulkarni|Main bhi baithoon?','Kulkarni|Shall I sit in?']],
    variants:[{if:'c12_darr',text:[
      ['Ira darwaaze par khadi hai. Tumhari torch cheeni ke dabbe par hai.','Ira’s in the doorway. Your torch is on the sugar tin.'],
      ['Ira|Aaj ke baad aapko apne ghar mein darr nahi lagega, ma’am. Ab main baat kar loon?','Ira|You won’t be scared in your own house after tonight, ma’am. Can I talk now?'],['Kulkarni|Main bhi baithoon?','Kulkarni|Shall I sit in?']]}],
    goal:['Ira ki baat kaun sunega?','Who gets to hear what Ira says?'],
    actions:[A(['“Kulkarni ji, aap bahar baithiye.”','“Kulkarni, would you wait outside?”'],'p5',{set:'c12_akeli',bond:{ira:1},toast:['Jo Ira kahegi, sirf tum sunogi.','Only you will hear what Ira says.']}),
      A(['“Darwaaza khula rakhiye. Yahin baithiye.”','“Leave the door open. Sit right there.”'],'p5',{set:'c12_saath',toast:['Kulkarni ne pen nikaal liya.','Kulkarni takes out her pen.']})]}),
  // ---------------------------------------------------------------- 5 · 23:02
  S('p5',{part:5,at:4,time:'23:02',place:['Rasoi ki mez','The kitchen table'],art:{art:'c12_neeche',x:66,y:10},mood:'still',jump:['Ek ghanta baaki','One hour left'],title:['Do glass paani','Two glasses of water'],ask:['Ira tumhe kitna batayegi?','How much will Ira tell you?'],text:[
    ['Mez ke ek taraf tum. Doosri taraf Ira. Beech mein do glass paani, jo usne bhare hain.','You’re on one side of the table. Ira’s on the other. Between you, two glasses of water that she poured.'],
    ['Revaa ne bhi uske haath se paani liya tha.','Revaa took water from her hand too.'],
    ['Pankhe ka taar deewaar se lagta hai. Maa bagal ke kamre mein so rahi hain.','The fan’s wire taps the wall. Maa’s asleep in the next room.']],
    actions:[A(['Kursi par baitho','Sit down'],'haath')]}),
  S('haath',{time:'23:03',place:['Rasoi ki mez','The kitchen table'],mood:'still',title:['Do glass ke beech','Between two glasses'],text:[['Ira|Subah aapne chai mez par rakhwayi thi. Main samajh gayi thi, ma’am. Poochhiye.','Ira|This morning you made me put your tea on the table. I understood, ma’am. Ask me.']],
    variants:[{if:'c12_haathse',text:[['Ira|Subah aapne mere haath se chai li thi. Isliye baithi hoon, ma’am. Poochhiye.','Ira|This morning you took the tea from my hand. That’s why I’m sitting here, ma’am. Ask me.']]}],
    goal:['Dheere. Har baat par zor do. Jo sach nahi, uske saamne cheez rakho.','Quietly. Press each line. Where it isn’t true, put the proof down.'],
    hints:[['Paas baithna usne maana hai. Chhoona nahi maana.','She admits she sat next to it. She doesn’t admit touching it.'],['20:55:26 ki tasveer mein ek ungli hai.','There’s a finger in the picture from 20:55:26.']],
    play:{type:'confront',quiet:true,who:'ira',art:{art:'c12_ira_mez',x:56,y:36,zoom:1.08},lie:2,proof:'nakhun',cards:['naap','talaashi','nakhun','slip15'],lines:[
      {t:['Tent ke chaaron pass maine baante the. Teen waapas aaye.','I handed out the four tent passes. Three came back.'],press:['Ira|Chautha lifaafa aaj bhi khaali hai. Aapne us raat dekha tha.','Ira|The fourth envelope is still empty. You saw it that night.']},
      {t:['Daksh sir ne mujhe aadha peda diya. Sabke saamne.','Daksh sir gave me half a peda. In front of everyone.'],press:['Ira|Unhone meri aankhon mein dekha. Pehchana nahi.','Ira|He looked me in the eye. He didn’t recognise me.']},
      {t:['Peti mere bagal mein thi. Maine use chhua nahi.','The crate was right beside me. I didn’t touch it.'],press:['Ira|Bagal mein toh main aapke bhi roz hoti hoon, ma’am.','Ira|I’m right beside you every day too, ma’am.']},
      {t:['Gawde ji ne do baar gini. Gyaarah thi, gyaarah rahi.','Gawde counted twice. Eleven bottles both times.'],press:['Ira|Ginte sab hain, ma’am. Khaali jagah koi nahi dekhta.','Ira|Everyone counts, ma’am. Nobody looks at the empty slot.']}],
      wrong:{naap:['Ira|Paas hona jurm nahi hai, ma’am. Ye aapne hi sikhaya tha.','Ira|Being close by isn’t a crime, ma’am. You taught me that.'],slip15:['Ira|Haan. Woh main hoon. Isse peti nahi khulti.','Ira|Yes. That’s me. It doesn’t open the crate.'],talaashi:['Ira|Ye 4 March ki hai. Aap 22 February poochh rahi hain.','Ira|That’s from 4 March. You’re asking about 22 February.']},
      miss:['Ira|Ye sach hai, ma’am. Aage poochhiye.','Ira|That’s true, ma’am. Next question.'],
      win:[['Mysa|Ye tumhara haath hai.','Mysa|That’s your hand.'],['Ira|Aapka pen roz main bharti hoon, ma’am. Nishaan toh padega hi.','Ira|I fill your pen every morning, ma’am. It’s bound to leave a mark.'],['Ira|Baarah saal mein aapne pehli baar mera haath dekha.','Ira|In twelve years, that’s the first time you’ve looked at my hand.']]},
    win:A(['Kuch mat bolo','Don’t say anything'],'phone',{learn:['Woh na haan bolti hai, na nahi. Apna phone tumhari taraf sarka deti hai.','She doesn’t say yes. She doesn’t say no. She slides her phone across the table to you.'],quiet:true})}),
  S('phone',{time:'23:10',place:['Ira ka phone','Ira’s phone'],art:{art:'c12_mobile',x:50,y:0},mood:'still',title:['Saat minute','Seven minutes'],text:[
    ['Ira|Lock nahi hai. Saat minute. Bas khate ki aakhri line abhi mat padhna. Photo le lena.','Ira|There’s no lock. Seven minutes. Just don’t read the last line of the account yet. Take a photo of it.'],
    ['Woh phone nahi, tumhari aankhein dekh rahi hai.','She isn’t watching the phone. She’s watching your eyes.']],
    goal:['Pehle kya khologi?','What do you open first?'],
    actions:[A(['“Ma’am ka khata”','“Ma’am’s account”'],'khata',{set:'c12_apna'}),A(['“Di”','“Di”'],'di',{set:'c12_di',bond:{ira:1}}),
      A(['Gallery · 26 February, 14:04','Gallery · 26 February, 14:04'],null,{once:true,say:['Mandir mein Maa, peeche se. Beech ka hook khula.\nMysa|Ye photo tumne bheji thi?\nIra|Ji. Photo ke baad hook band kar diya tha.','Maa at the temple, from behind. The middle hook undone.\nMysa|You sent me this?\nIra|Yes. I did the hook up after I took it.']})],
   reveal:{key:'c12_haath',right:'ira',yes:['Subah hone se pehle tumne Ira ka naam likh diya tha. Phir uske haath ki chai bhi pi.','You wrote Ira’s name before it was even morning. Then you drank the tea she made.'],no:['Tumne kisi aur ka naam likha tha. Ira us waqt bagal ke kamre mein so rahi thi.','You wrote someone else’s name. Ira was asleep in the next room at the time.']}}),
  S('di',{time:'23:12',place:['Ira ka phone  /  Di','Ira’s phone  /  Di'],art:{art:'phoneIra',x:86,y:80,zoom:1.7,tint:'cold'},mood:'still',title:['Teen likhe, bheje nahi','Three she never sent'],
    play:{type:'chat',with:'ira',head:['Di','Di'],lines:[
      ['2016 · bheja nahi','2016 · not sent'],['Ira|Di, mujhe saari pehenni nahi aati. Pin toh aap lagati thi.','Ira|Di, I can’t put on a sari. You always did the pins.'],
      ['2020 · bheja nahi','2020 · not sent'],['Ira|Poster par aapka naam sabse oopar tha. Maine ungli se chhua.','Ira|Your name was at the top of the poster. I touched it.'],
      ['2027 · bheja nahi','2027 · not sent'],['Ira|Aapki beti hui hai?','Ira|You have a little girl?'],
      ['4 March 2028, 18:58 · bheja','4 March 2028, 18:58 · sent'],['Ira|Do minute mein paani doongi. Is baar dekhna.','Ira|I’ll give you water in two minutes. Watch this time.']]},
    goal:['Ira se kuch poochhna hai?','Is there something you want to ask her?'],
    actions:[A(['“Phir unhone dekha?”','“And did she look?”'],null,{once:true,say:['Ira|Haan. Peene ke baad.','Ira|Yes. After she drank it.']}),A(['Ab “Ma’am ka khata” kholo','Now open “Ma’am’s account”'],'khata')],
    variants:[{if:'c12_apna',time:'23:17',actions:[A(['“Phir unhone dekha?”','“And did she look?”'],null,{once:true,say:['Ira|Haan. Peene ke baad.','Ira|Yes. After she drank it.']}),A(['Phone ulta rakh do','Put the phone face down'],'nazar')]}]}),
  S('khata',{time:'23:13',place:['Ira ka phone  /  Notes','Ira’s phone  /  Notes'],art:{art:'c12_panna',x:18,y:20},mood:'still',title:['Ma’am ka khata','Ma’am’s account'],text:[['Do saal ka hisaab. Har line mein tum ho.','Two years of entries. You’re in every line.']],
    goal:['Tumhari zindagi ki har cheez Ira ki entry se jodo.','Match each thing in your life to Ira’s entry for it.'],
    hints:[['Har entry mein ek cheez hai: photo, plate ya nib.','Each entry has one thing in it: a photo, two plates or a nib.'],['“Sir” matlab Abhishek. “Aunty” matlab Maa.','“Sir” is Abhishek. “Aunty” is Maa.']],
    play:{type:'match',heads:[['Tumne socha tha','What you thought'],['Khate mein hai','What she wrote']],pairs:[
      [['Abhishek roz poochhta hai, “Tumne khaya?”','Abhishek always asks, “Have you eaten?”'],['“July. Sir ki thaali ki photo mujhe aayi. Kaha, ma’am ko bhejiye.”','“July. Sir’s lunch photo came to me. I said, send it to ma’am.”']],
      [['Har Sunday main Maa ke saath khaati hoon','I eat with Maa every Sunday'],['“September. Aunty se kaha: do plate.”','“September. Told Aunty: two plates.”']],
      [['Main Papa ke pen se likhti hoon','I write with Papa’s pen'],['“January. Nayi nib. Roz bharti hoon.”','“January. New nib. I fill it daily.”']]],
      wrong:['Ye dono ek hi cheez ke baare mein nahi hain.','Those two aren’t about the same thing.']},
    win:A(['Neeche jao','Scroll down'],'khata2',{note:'khata12',quiet:true,head:['July ki photo','The photo from July'],learn:['Mysa|Pehli photo toh tumhe aayi thi. Achhi nahi lagi?\nIra|Achhi lagi thi, ma’am. Isliye.','Mysa|The first photo came to you. Didn’t you like it?\nIra|I did, ma’am. That’s why.']})}),
  S('khata2',{time:'23:15',place:['Ira ka phone  /  Notes','Ira’s phone  /  Notes'],art:P.khate(true,true),mood:'still',title:['Jo likha nahi hai','What she didn’t write'],text:[
    ['Ira|Jo aapko diya, sab likha hai.','Ira|Everything I gave you is in there.'],['Mysa|Sab nahi.','Mysa|Not everything.']],
    goal:['Ira ne kaunsa kaam kiya, par khate mein nahi likha?','Which thing did Ira do but leave out of the account?'],
    hints:[['Khate mein sirf woh hai jo tumhe mila.','The account only lists what came to you.'],['Aaj raat Maa ne tumhe kuch dikhaya tha.','Maa showed you something tonight.']],
    play:{type:'pick',need:1,button:['Ye yahaan nahi hai','This one isn’t here'],cards:[
      {t:['Aadha sandwich mez par','Half a sandwich on my desk'],why:['Doosri line. Waqt ke saath likha hai.','Second line down. She even wrote the time.']},
      {t:['Maa ki baah seena','Mending Maa’s sleeve'],ok:true},
      {t:['Aaj subah ki chai','This morning’s tea'],why:['06:11 wali line dekho. Aaj ka bhi likh chuki hai.','Look at the 06:11 line. She’s already put today in.']},
      {t:['Roz pen bharna','Filling the pen every day'],why:['Sabse oopar wahi hai.','That’s right at the top.']}]},
    win:A(['Ab “Di” kholo','Now open “Di”'],'di',{quiet:true,head:['Khaali jagah','What’s missing'],learn:['Mysa|Maa ki baah tumne si thi.\nIra|Usse aapko kya mila?\nMysa|Mujhe? Kuch nahi.\nIra|Toh likhti kyun?','Mysa|You mended Maa’s sleeve.\nIra|What did you get out of that?\nMysa|Me? Nothing.\nIra|Then why would I write it down?']}),
    variants:[{if:['c12_haathse','c12_bottle'],art:P.khate(true,false)},{if:['c12_mezse','c12_bharwaya'],art:P.khate(false,true)},{if:['c12_mezse','c12_bottle'],art:P.khate(false,false)},{if:'c12_di',win:A(['Phone ulta rakh do','Put the phone face down'],'nazar',{quiet:true,head:['Khaali jagah','What’s missing'],learn:['Mysa|Maa ki baah tumne si thi.\nIra|Usse aapko kya mila?\nMysa|Mujhe? Kuch nahi.\nIra|Toh likhti kyun?','Mysa|You mended Maa’s sleeve.\nIra|What did you get out of that?\nMysa|Me? Nothing.\nIra|Then why would I write it down?']})}]}),
  S('nazar',{threat:null,time:'23:20',place:['Rasoi ki mez','The kitchen table'],mood:'still',title:['Is baar dekhna','Watch this time'],text:[
    ['Ira|Aapne pehle apna khata khola. Phir bhi aapke saamne boloongi.','Ira|You opened your own account first. I’ll still say it to your face.']],
    variants:[{if:'c12_di',text:[
      ['Ira|Aapne pehle Di ko khola. Isliye aapke saamne boloongi.','Ira|You opened Di first. That’s why I’ll say it to your face.']]}],
    goal:['Glass mat dekho. Apni nazar Ira ke chehre par rakho.','Don’t look at the glass. Keep your eyes on Ira’s face.'],
    hints:[['Ungli se roshni ko uske chehre par roke rakho.','Use your thumb to hold the light on her face.'],['Glass kheenchega. Ungli thodi oopar rakho.','The glass will pull at you. Keep your thumb a little higher.']],
    play:{type:'c12_nazar',tall:true,sec:4,face:{x:45,y:30,r:17},glass:{x:69,y:76},near:{x:60,y:81},pull:[.14,.25,.35],touch:['Yahaan ungli rakho aur oopar le jao','Put your thumb here and lift'],lines:[
      ['Aapne mujhse 131 sawaal poochhe the.','You asked me 131 questions.'],['Ek baar oopar dekha tha.','You looked up once.'],['Ab dekh rahi hain.','You’re looking now.']],
      slips:[['Ira|Glass mein kuch nahi hai, ma’am. Main yahaan hoon.','Ira|There’s nothing in the glass, ma’am. I’m over here.'],['Ira|Sab glass hi dekhte hain.','Ira|Everyone looks at the glass.'],['Ira|Di ne bhi mujhe nahi dekha tha.','Ira|Di didn’t look at me either.']]},
    win:A(['Dekhti raho','Keep looking'],'maara1',{quiet:true,head:['Is baar tumne dekha','This time, you looked'],learn:['Ira|Main maaf karti hoon.\nIra|Dekha, ma’am? Bol sakti thi. Di se yahi bolne wali thi.','Ira|I forgive you.\nIra|See, ma’am? I could have said it. I was going to say it to Di.']})}),
  S('maara1',{time:'23:27',place:['Rasoi ki mez','The kitchen table'],art:{draw:'c12_chuppi',sec:22},mood:'still',sfx:'tick',threat:null,title:['Pankha chal raha hai','The fan is still going'],text:[
    ['Ira|Daksh ko maine maara.','Ira|I killed Daksh.']],
    goal:['Bolna zaroori nahi hai.','You don’t have to say anything.'],
    variants:[{if:'c12_saath',text:[['Ira|Daksh ko maine maara.','Ira|I killed Daksh.'],['Darwaaze ke paas Kulkarni ka pen ruk gaya.','By the door, Kulkarni’s pen stops.']]}],
    actions:[A(['“Kyun?”','“Why?”'],'maara2',{set:'c12_boli'}),A(['“Bas. Apne vakeel ke bina kuch mat bolo.”','“Stop. Don’t say another word without your lawyer.”'],'maara2',{set:'c12_boli'}),A(['Chup raho','Stay silent'],'maara2',{set:'c12_chup',bond:{ira:1}})]}),
  S('maara2',{threat:null,time:'23:28',place:['Rasoi ki mez','The kitchen table'],art:{art:'c12_saaya',x:58,y:20},mood:'still',title:['Do naam','Two names'],text:[
    ['Ira|Meri baat mujhe bolne dijiye. Di ko bhi maine maara.','Ira|Let me say it for myself. I killed Di too.'],
    ['Ira|Us raat Di ne driver ko bhej diya. Mujhse kaha, gaadi rukegi.','Ira|That night Di sent the driver away. She told me the car would wait.'],
    ['Mysa|Aur maine likhwaya, “Woh apni marzi se ruki thi.”','Mysa|And I had them write, “She stayed of her own free will.”'],['Ira|Ji.','Ira|Yes.']],
    variants:[{if:'c12_chup',text:[
      ['Ira|Di ko bhi. Maine.','Ira|Di too. That was me.'],
      ['Ira|Us raat Di ne driver ko bhej diya. Mujhse kaha, gaadi rukegi.','Ira|That night Di sent the driver away. She told me the car would wait.'],
      ['Mysa|Aur maine likhwaya, “Woh apni marzi se ruki thi.”','Mysa|And I had them write, “She stayed of her own free will.”'],['Ira|Ji.','Ira|Yes.']]}],
    actions:[A(['Mez ki taraf dekho','Look down at the table'],'glass')]}),
  S('glass',{threat:null,time:'23:29',place:['Rasoi ki mez','The kitchen table'],art:'c12_kareeb',mood:'still',sfx:'heart',title:['Tumhara glass','Your glass'],text:[
    ['Ira ek glass tumhari taraf sarkati hai.','Ira slides one of the glasses towards you.'],
    ['Ira|Gala sookh gaya hoga. Pee lijiye, ma’am.','Ira|Your throat must be dry. Drink, ma’am.']],
    variants:[{if:'c12_peene',text:[
      ['Ira ek glass tumhari taraf sarkati hai.','Ira slides one of the glasses towards you.'],
      ['Ira|Subah bachchi ko aapne mera paani peene diya tha.','Ira|This morning you let the little one drink my water.'],
      ['Ira|Gala sookh gaya hoga. Pee lijiye, ma’am.','Ira|Your throat must be dry. Drink, ma’am.']]},
      {if:'c12_cheena',text:[
      ['Ira ek glass tumhari taraf sarkati hai.','Ira slides one of the glasses towards you.'],
      ['Ira|Subah bachchi ka glass aapne chheen liya tha. Ye aapka hai.','Ira|This morning you took the little one’s glass away. This one’s yours.'],
      ['Ira|Gala sookh gaya hoga. Pee lijiye, ma’am.','Ira|Your throat must be dry. Drink, ma’am.']]}],
    goal:['Glass uthana hai toh use chhuo. Nahi toh haath peechhe rakho.','To pick up the glass, touch it. Or keep your hands back.'],
    spots:[H(66,57,['Glass','The glass'],'piya',{set:'c12_uthaya',bond:{ira:1}})],
    actions:[A(['Haath mez ke neeche rakho','Keep your hands under the table'],'paudha',{set:'c12_nahi'})]}),
  S('piya',{threat:null,time:'23:30',place:['Rasoi ki mez','The kitchen table'],art:{art:'c12_honth',x:50,y:30},mood:'still',title:['Uska haath glass par','Her hand over the glass'],text:[
    ['Glass honthon tak aaya. Ira ne uske munh par haath rakh diya.','The glass gets as far as your lips. Ira covers it with her hand.'],
    ['Ira|Bas. Paani hi hai. Dekhna tha aap uthati hain ya nahi.','Ira|That’s enough. It’s just water. I wanted to see if you’d pick it up.'],...shut],
    variants:[{if:trust(4),text:[
      ['Glass honthon tak aaya. Ira ne uske munh par haath rakh diya.','The glass gets as far as your lips. Ira covers it with her hand.'],
      ['Ira|Bas. Paani hi hai. Dekhna tha aap uthati hain ya nahi.','Ira|That’s enough. It’s just water. I wanted to see if you’d pick it up.'],...nine]}],
    actions:[A(['“Gaadi bula lijiye, ma’am.” Unit 9 ko phone karo','“Call the car, ma’am.” Ring Unit 9'],'gaadi')]}),
  S('paudha',{threat:null,time:'23:30',place:['Rasoi ki khidki','The kitchen window'],art:{art:'dadar',x:0,y:0,zoom:1.5,tint:'cold'},mood:'still',title:['Khidki ka paudha','The plant on the sill'],text:[
    ['Ira ne tumhara glass uthaya aur khidki ke paudhe mein daal diya.','Ira picks up your glass and empties it into the plant on the sill.'],
    ['Ira|Paani hi tha. Subah dekh lijiyega, paudha hara hoga.','Ira|It was just water. Check in the morning. It’ll still be green.'],...shut],
    variants:[{if:trust(4),text:[
      ['Ira ne tumhara glass uthaya aur khidki ke paudhe mein daal diya.','Ira picks up your glass and empties it into the plant on the sill.'],
      ['Ira|Paani hi tha. Subah dekh lijiyega, paudha hara hoga.','Ira|It was just water. Check in the morning. It’ll still be green.'],...nine]}],
    actions:[A(['“Gaadi bula lijiye, ma’am.” Unit 9 ko phone karo','“Call the car, ma’am.” Ring Unit 9'],'gaadi')]}),
  S('gaadi',{time:'23:33',place:['Dadar  /  Darwaaza','Dadar  /  The front door'],art:{art:'c12_gaadi',x:63,y:100,zoom:1.14},mood:'tense',title:['“Meri marzi poochhengi?”','“Will you ask what I want?”'],text:[
    ['Kulkarni|Gaadi do minute mein.','Kulkarni|Car’s two minutes away.'],
    ['Ira jhola kandhe par daal chuki hai.','Ira already has her bag on her shoulder.'],
    ['Ira|Dopahar mein mera naam bhi aapne bola, bina poochhe. Main police ke paas khud jaoongi. Akeli. Rokengi?','Ira|You said my name at lunch too, without asking. I’ll go to the police myself. Alone. Will you stop me?']],
    variants:[{if:'c12_poochha',text:[['Kulkarni|Gaadi do minute mein.','Kulkarni|Car’s two minutes away.'],['Ira jhola kandhe par daal chuki hai.','Ira already has her bag on her shoulder.'],['Ira|Dopahar mein aapne phone mere haath mein diya tha. Ab bhi poochhengi? Main khud jaoongi. Akeli.','Ira|At lunch you put the phone in my hand. Will you ask me now too? I’ll go to the police myself. Alone.']]}],
    goal:['Use rokogi, ya is baar uski marzi chalegi?','Do you stop her, or is it her choice this time?'],
    timer:{sec:30,say:['Gaadi aa rahi hai','The car’s coming'],goto:'gayi',set:'LEFT12'},
    actions:[A(['“Ruko. Gaadi aane tak main saath baithti hoon.”','“Wait. I’ll sit with you till the car comes.”'],'baithi',{set:'STAY12'}),
      A(['“Is baar tumhari marzi.” Darwaaze se hat jao','“Your choice this time.” Step away from the door'],'gayi',{set:'LEFT12'})]}),
  S('baithi',{time:'23:36',place:['Dadar  /  Seedhiyaan','Dadar  /  The stairs'],art:{art:'view14_1',x:30,y:100,zoom:1.2,tint:'cold'},mood:'still',title:['Jhola god mein','The bag in her lap'],text:[
    ['Ira|Aaj bhi aapne tay kiya.','Ira|You decided for me again.'],['Mysa|Haan. Par is baar bagal mein baithi hoon.','Mysa|Yes. But this time I’m sitting next to you.'],
    ['Ira khud chal ke gaadi mein baithi.','Ira walks to the car on her own and gets in.'],
    ['Kulkarni|Kya boli woh? Mujhe toh bas pankha sunai diya.','Kulkarni|What did she say in there? All I heard was the fan.']],
    variants:[{if:'c12_saath',text:[
      ['Ira|Aaj bhi aapne tay kiya.','Ira|You decided for me again.'],['Mysa|Haan. Par is baar bagal mein baithi hoon.','Mysa|Yes. But this time I’m sitting next to you.'],
      ['Ira khud chal ke gaadi mein baithi.','Ira walks to the car on her own and gets in.'],
      ['Kulkarni|Maine sab likh liya. Do naam. Do baar “maine”.','Kulkarni|I’ve got it all down. Two names. “It was me,” twice.']]}],
    actions:[A(['Phone dekho. Group mein kuch aaya hai','Check your phone. There’s something in the group'],'sunwaai')]}),
  S('gayi',{time:'23:37',place:['Phone  /  Kadam','Phone  /  Kadam'],art:{art:'view15_2',x:46,y:92,zoom:1.2},mood:'tense',title:['Khaali gaadi','The empty car'],
    play:{type:'call',with:'kadam',lines:[
      ['Kadam|23:37. Gaadi khadi hai. Khaali hai. Ira kahaan hai?','Kadam|23:37. The car’s here. It’s empty. Where’s Ira?'],['Mysa|Khud aayegi. Usne kaha hai.','Mysa|She’ll come on her own. She said so.'],['Kadam|Kisse kaha?','Kadam|Said it to whom?'],['Mysa|Mujhse.','Mysa|To me.'],
      ['Kadam|2 March ko bhi maine sirf aapki baat maani thi.','Kadam|On 2 March I took your word for it too.']]},
    variants:[{if:'c12_saath',play:{type:'call',with:'kadam',lines:[
      ['Kadam|23:37. Gaadi khadi hai. Khaali hai. Ira kahaan hai?','Kadam|23:37. The car’s here. It’s empty. Where’s Ira?'],['Mysa|Khud aayegi. Usne kaha hai.','Mysa|She’ll come on her own. She said so.'],
      ['Kadam|Kulkarni ne likha hai. Do maut. Uske apne shabd. Aur aapne darwaaza chhod diya.','Kadam|Kulkarni wrote it down. Two deaths. Her own words. And you stepped away from the door.']]}}],
    actions:[A(['Phone rakho. Group mein kuch aaya hai','Hang up. There’s something in the group'],'sunwaai')]}),
  S('sunwaai',{time:'23:40',place:['Phone  /  Court Room 6','Phone  /  Court Room 6'],art:{art:'line',x:62,y:40,tint:'night'},mood:'tense',sfx:'buzz',title:['Saatva naam','The seventh name'],
    play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],lines:[
      ['~Khata|7. Ira Deshmukh. 6 March. Naam nahi kata.','~Khata|7. Ira Deshmukh. 6 March. Name not struck off.'],
      ['~Khata|Usne maanga hai ki uski baat suni jaaye. Manzoor.','~Khata|She has asked to be heard. Granted.'],
      ['~Khata|Kal raat, baarah baje. Phone par.','~Khata|Tomorrow night, twelve o’clock. By phone.'],
      ['~Khata|Paanchvi kursi Mysa Sahay ki. Darj.','~Khata|The fifth chair is for Mysa Sahay. Recorded.']]},
    actions:[A(['Woh photo kholo jo Ira ne dekhne se mana ki thi','Open the photo Ira told you not to look at'],'end',{note:'aakhri'})]}),
  S('end',{end:true,time:'23:44',place:['Rasoi ki mez','The kitchen table'],art:P.aakhri,mood:'still',title:['9 March: sab.','9 March: all of it.'],text:[
    ['Gaadi chali gayi. Mez par do glass hain.','The car’s gone. There are two glasses on the table.'],
    ['Maa ki baah is panne par nahi hai.','Maa’s sleeve isn’t on this page.'],
    ['Abhishek|Main seedhi par hoon. Tumne khaya, Vakeel sahiba?','Abhishek|I’m on the stairs. Have you eaten, Vakeel sahiba?']],
    variants:[
      {if:['STAY12','c12_kundi'],text:[
        ['Gaadi chali gayi. Mez par do glass hain.','The car’s gone. There are two glasses on the table.'],
        ['Maa ki baah is panne par nahi hai.','Maa’s sleeve isn’t on this page.'],
        ['Abhishek|Chauthi seedhi par hoon. Kundi rehne do. Tumne khaya, Vakeel sahiba?','Abhishek|I’m on the fourth step. Leave the bolt on. Have you eaten, Vakeel sahiba?']]},
      {if:['LEFT12','c12_khula'],text:[
        ['Kadam gali mein torch lekar ghoom rahe hain. Ira kahin nahi hai.','Kadam’s out in the lane with a torch. There’s no sign of Ira.'],
        ['Maa ki baah is panne par nahi hai.','Maa’s sleeve isn’t on this page.'],
        ['Abhishek|Main seedhi par hoon. Tumne khaya, Vakeel sahiba?','Abhishek|I’m on the stairs. Have you eaten, Vakeel sahiba?']]},
      {if:['LEFT12','c12_kundi'],text:[
        ['Kadam gali mein torch lekar ghoom rahe hain. Ira kahin nahi hai.','Kadam’s out in the lane with a torch. There’s no sign of Ira.'],
        ['Maa ki baah is panne par nahi hai.','Maa’s sleeve isn’t on this page.'],
        ['Abhishek|Chauthi seedhi par hoon. Kundi rehne do. Tumne khaya, Vakeel sahiba?','Abhishek|I’m on the fourth step. Leave the bolt on. Have you eaten, Vakeel sahiba?']]}],
    reveal:{key:'c1_who',right:'ira',
      yes:['22 February. Us raat tumne ek lifaafe mein Ira ka naam likha tha.\nUsi raat Ira ne apne khate mein likha: “Muskuraayin.”','22 February. That night you put Ira’s name in an envelope.\nThat same night, Ira wrote in her account: “She smiled.”'],
      no:['22 February, 21:45. Tumne ye naam likha tha.\nChaar minute pehle kisi ne tumhe bulaya tha: “Ma’am! Idhar. Laal parde ke peechhe.”','22 February, 21:45. This is the name you wrote.\nFour minutes earlier, someone had called you: “Ma’am! Here. Behind the red curtain.”'],
      none:['22 February ka lifaafa. Khaali hai.','The envelope from 22 February. It’s empty.']},
    next:['Kal raat baarah baje phone par hearing hai. Chaar line. Ek bhi naam nahi.','Tomorrow at midnight there’s a hearing by phone. Four lines. Not one name.']})
  ]}
})
