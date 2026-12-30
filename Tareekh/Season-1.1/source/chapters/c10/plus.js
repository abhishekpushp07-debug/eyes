// Version 1.1. No line to Papa in this chapter: that night she wrote nothing.
TAREEKH.plus(10,({c,at,act,addSet,quiet,after,before,keep,turn,echo,every}) => {
  // hide your own lie from him after you promised not to
  for (const a of act('beach',x => [].concat(x.set).includes('c10_hid'))) a.add = {n_lies:1}
  // what you told Daksh's mother
  echo('relief','c5_sach','Revaa|Aunty ne bataya, tumne unse 22 ki raat ka sach bola tha. Accha kiya, Counsel.','Revaa|Aunty says you told her the truth about the 22nd. Good for you, Counsel.',{at:2})
  echo('relief','c5_jhooth','Revaa|Aunty ko aaj bhi lagta hai ki us raat Daksh ne khaana khaya tha. Tumne kaha tha na?','Revaa|Aunty still thinks Daksh had eaten that night. You told her so, didn’t you?',{at:2})
  quiet('candle')
  // the promise, quoted back
  act('news','').filter(a => a.goto === 'p5').forEach(a => { a.goto = 'wada'; a.label = ['Group mein uska vaada dhoondho','Find its promise in the group'] })
  after('news',{id:'wada',time:'19:45',day:1,place:['Court Room 6','Court Room 6'],mood:'still',hush:true,title:['Us message par jawaab','A reply to that message'],play:{type:'chat',with:'khata',head:['Court Room 6','Court Room 6'],waits:[0,.8,1.6,2.6,1.6,2.8],lines:[
    ['18:30 · ~Khata: “Badi Di ko koi haath nahi lagaayega. Darj.”','18:30 · ~Khata: “Nobody lays a hand on Badi Di. Recorded.”'],['Mysa|Ye tumne likha tha.','Mysa|You wrote this.'],['~Khata likh raha hai…','~Khata is typing…'],['Ruk gaya.','It stops.'],['~Khata likh raha hai…','~Khata is typing…'],['Phir ruk gaya. Koi jawaab nahi.','It stops again. No answer.']]},actions:[{label:['Phone neeche rakho','Lower the phone'],goto:'p5'}]})
  // a comment worth keeping
  turn('scrub','tippani',['strike'])
  after('strike',{id:'tippani',time:'21:16',day:1,threat:{label:['DCP ka faisla','DCP decides'],time:'22:00',day:1},place:['Worli, Kadam ka ghar','Worli, Kadam’s flat'],art:{draw:'c10_frame',at:4.2},mood:'still',title:['Do lakh log dekh rahe the','Two hundred thousand people were watching'],text:[['Live ke comments ab bhi khule hain. Har comment par waqt likha hai.','The comments are still open. Every one has a time on it.']],goal:['Ek comment sambhaal kar rakho. Kal kaam aa sakta hai.','Keep one comment. You may need it tomorrow.'],actions:[
    {label:['00:04 · film_keeda: light aankh mein thi, ab theek hai','00:04 · film_keeda: the light was in her eyes, that’s better'],goto:'scrub',set:'c10_pin_light'},{label:['00:16 · tiffin_time: jisne paani diya usko ❤️','00:16 · tiffin_time: ❤️ to whoever got the water'],goto:'scrub',set:'c10_pin_paani'},{label:['00:26 · dadarwali: acting hai na ye','00:26 · dadarwali: she’s acting, right'],goto:'scrub',set:'c10_pin_acting'}]})
  // did you believe him? sealed before the frame changes hands
  turn('give','haath4',['link'])
  after('link',{id:'haath4',time:'21:44',day:1,threat:{label:['DCP ka faisla','DCP decides'],time:'22:00',day:1},place:['Worli, Kadam ka ghar','Worli, Kadam’s flat'],art:{draw:'c10_frame',at:4.2,big:true},mood:'still',title:['Sirf tumhare liye','For nobody but you'],text:[['Kadam phone par hai. Ye lifaafa unhe nahi dikhega.','Kadam’s on the phone. He won’t see this envelope.']],
    play:{type:'bet',key:'c10_haath',ask:['00:04 par Abhishek ka haath kya kar raha tha? Jo sach mein lagta hai, wahi.','What was Abhishek’s hand doing at 00:04? Write what you really believe.'],options:[['Glass ko light se hata raha tha','Moving a glass out of the light'],['Kuch chhupa raha tha','Hiding something'],['Mujhe sach mein nahi pata','I honestly don’t know']],seal:['Band. Kal khulega.','Sealed. It opens tomorrow.']},win:{label:['Kadam ko jawaab do','Answer Kadam'],goto:'give'}})
  // Kadam's doubt, if you have earned it
  echo('give',{flag:'bond_kadam',min:3},'Kadam|21:46. Aapne mujhse kam hi jhooth bola hai. Isliye seedha poochh raha hoon.','Kadam|21:46. You haven’t lied to me often. That’s why I’m asking you straight.',{at:1})
  // the jug that was tasted
  echo('jug','c10_sip_me','Ye jug subah tumne chakha tha.','You tasted this jug this morning.')
  echo('jug','c10_sip_tambe','Ye jug subah Tambe ne chakha tha.','Tambe tasted this jug this morning.')
  keep('c10_q_food','c10_sent','c10_ate','c10_print','c10_seat','c10_plate','c10_hid','c10_told','c10_pin_light')
})
