// Two books that are written while the player plays.
//   led   ~Khata's ledger: what it writes about Mysa every night at 23:40. Only things it could know: typed, said near Ira, or put in a police file.
//   papa  her one line to Papa. Chapter 10 has none: that night she wrote nothing. The line of chapter 11 is the one she reads again in chapter 12.
// An entry holds when its condition holds at the end of the chapter. lie:1 marks the ones the court counts in chapter 13.
;(root => {
  'use strict'
  const TK = root.TAREEKH, L = (c,hi,en,lie) => ({if:c,line:[hi,en],...(lie ? {lie:1} : {})}), P = (hi,en) => ({line:[hi,en]})
  // the date of each chapter, for a page that is read aloud
  TK.books.days = {1:'22 February',2:'23 February',3:'24 February',4:'25 February',5:'26 February',6:'27 February',7:'29 February',8:'1 March',9:'2 March',10:'4 March',11:'5 March',12:'6 March',13:'7 March'}
  TK.books.led = {
    1:[
      L('c1_lied','Police ne poocha, sab theek? Usne kaha, haan.','The police asked if all was well. She said yes.',1),
      L('c1_told','Police ko voice note ke baare mein khud bataya.','Told the police about the voice note without being asked.'),
      L('yes','Daksh ko likha: “Main saath chalungi.” Nahi gayi.','Wrote to Daksh: “I’ll come with you.” Did not go.'),
      L('delay','Daksh ko likha: “Kal subah.” Subah nahi aayi.','Wrote to Daksh: “Tomorrow morning.” There was no morning.'),
      L('no','Daksh ko sach bolne se roka.','Told Daksh not to tell the truth.'),
      L('c1_wrong','List dekh kar boli: galat number.','Saw the list and said: wrong number.'),
      L('c1_left','List dekh kar group chhoda.','Saw the list and left the group.'),
      L('c1_quiet','List dekhi. Kuch nahi bola. Screenshot liya.','Saw the list. Said nothing. Took a screenshot.')],
    2:[
      L('c2_denied','Kadam ne poocha, message poora hai? Usne kaha, haan. Nahi tha.','Kadam asked if that was the whole message. She said yes. It was not.',1),
      L('c2_dodge','Kadam ko likha: “Abhi kuch nahi kahungi.” Naam pata tha.','Wrote to Kadam: “No comment yet.” She had the name.',1),
      L('c2_named','Ratan ka naam police ko diya. Apna saal 2016 bhi khul gaya.','Gave the police Ratan’s name. It opened her own 2016 as well.'),
      L({flag:'n_naam',min:1},'Ek aurat ka naam {n_naam} second dhoondha. Nahi mila.','Looked for a woman’s name for {n_naam} seconds. Did not find it.'),
      L('c2_shut','Kunal ko likha: “Woh case band hai.”','Wrote to Kunal: “That case is closed.”'),
      L('c2_promise','Kunal ko likha: “Saath chalenge.”','Wrote to Kunal: “We’ll go together.”')],
    3:[
      L('c3_name','Likha: “Mahim waali widow ka naam mil gaya.” Nahi mila tha.','Wrote: “I’ve found the name of the Mahim widow.” She had not.',1),
      L('c3_show','Likha: “Kunal kal show nahi karega.” Woh karega.','Wrote: “Kunal isn’t doing tomorrow’s show.” He is.',1),
      L('c3_typed','Jahan ja rahi thi, wahan ka pata khud likh diya.','Typed the address of where she was going.'),
      L('c3_told','Aadhi raat ko nikli. Kahaan, ye nahi likha.','Left at midnight. Did not type where.'),
      L('c3_alone','Aadhi raat ko akeli nikli. Kisi ko nahi bataya.','Left at midnight, alone. Told nobody.')],
    4:[
      L('c4_denied','Hira ko likha: “Maine kab bola?” Bola tha.','Wrote to Hira: “When did I ever say that?” She had.',1),
      L('c4_crop','Raseed bheji. Apni line kaat kar.','Sent the receipt. Cut her own line off first.',1),
      L('c4_full','Raseed bheji. Apni line ke saath.','Sent the receipt with her own line on it.'),
      L('KUNAL_WROTE','Kunal Sethi ne likh diya. Kaata.','Kunal Sethi wrote it down. Struck off.'),
      L('KUNAL_SAFE','Kunal Sethi ne nahi likha. Tareekh nikal gayi.','Kunal Sethi did not write. The date has passed.'),
      L('KUNAL_HURT','Kunal Sethi ne nahi likha.','Kunal Sethi did not write.')],
    5:[
      L('c5_jhooth','Ek maa se kaha: “Usne khaya tha.” Nahi khaya tha.','Told a mother: “He ate.” He had not.',1),
      L('c5_sach','Ek maa se kaha: “Usne nahi khaya tha.” Sach.','Told a mother that he had not eaten. True.'),
      L('c5_likha','Apna 2014 waala jhooth khud likha. Police ke saamne.','Wrote down her own lie from 2014. In front of the police.'),
      L('c5_latalikhe','2014 ka jhooth Lata se likhwaya.','Let Lata write down the lie from 2014.'),
      L('DOCTOR','Is list par ek naam likha. Apni likhaai mein.','Wrote a name on this list. In her own hand.'),
      L(['-DOCTOR','c5_apna'],'Naam maanga gaya. Usne apna likha.','Was asked for a name. Wrote her own.'),
      L(['-DOCTOR','-c5_apna'],'Naam maanga gaya. Nahi diya.','Was asked for a name. Gave none.')],
    6:[
      L('c6_OODH','Abhishek ko likha: “Padh liya tha.” Nahi padha tha.','Told Abhishek she had read his message. She had not.',1),
      L('c6_TYPED','Phone par ek naam likha: Anjali.','Typed a name on the phone: Anjali.'),
      L('c6_HELD','Naam poocha gaya. Phone par nahi likha.','Was asked for a name. Would not type it.'),
      L('c6_GAVE','Hira ka naam de diya.','Gave up Hira.'),
      L('c6_KEPT','Naam maanga: kisne dikhaya? Nahi bataya.','Was asked who showed her. Did not say.')],
    7:[
      L('c7_chup','Police ko likhne diya ki Yash ka message usne padha hi nahi.','Let the police write that she never read Yash’s message.',1),
      L('c7_yash','Police ko likhwaya: Yash ka message 11:02 par padha tha.','Had the police write it down: she read Yash’s message at 11:02.'),
      L('c7_likha','Ek bachche ka naam sheeshe par likha.','Wrote a child’s name on a pane of glass.'),
      L('c7_lata_boli','Ek bachche ka naam Lata se bulwaya.','Let Lata say a child’s name aloud.'),
      L('WADHWA_DEAD','Dr Wadhwa ki line band.','Dr Wadhwa’s line is closed.')],
    8:[
      L('c8_jhooth','Abhishek ko likha ki register uske darwaaze se niklega. Nahi nikla.','Told Abhishek the register would leave by his door. It did not.',1),
      L('c8_sai','Ek bachchi ko likha: “Maushi thodi late aayegi.” Nahi aayegi.','Told a child her aunt would be a bit late. She is not coming.',1),
      L('c8_naa','Kursi di gayi. Nahi li.','Was offered a chair. Would not take it.'),
      L('DIYA','Police ki van rukwayi. Ek diya jalaya.','Stopped a police van. Lit a lamp.')],
    9:[
      L({flag:'n_ruki',min:1},'Police ko jhooth likh kar diya. Kalam {n_ruki} baar ruki. Phir bhi poora kiya.','Gave the police a lie in writing. The pen stopped {n_ruki} times. She finished it.',1),
      L({not:{flag:'n_ruki',min:1}},'Police ko jhooth likh kar diya. Kalam ek baar bhi nahi ruki.','Gave the police a lie in writing. The pen did not stop once.',1)],
    10:[
      L('c10_kept','Glass par haath kiska tha, dekh liya. Kadam se kaha: kuch nahi mila.','Saw whose hand was on the glass. Told Kadam she found nothing.',1),
      L('c10_gave','Glass par haath kiska tha, dekh liya. Bata diya.','Saw whose hand was on the glass. Said so.'),
      L('c10_askedlie','Ira ko likha: “Likh do ki maine poocha tha.” Nahi poocha tha.','Told Ira to write that she had been asked. She had not.',1),
      L('c10_truth','Apna jhooth waapas liya. Ira se sach likhne ko kaha.','Took back her lie. Told Ira to write the truth.')],
    11:[
      L('c11_chhupa','List par Ira ka naam dekha. Ira se kaha: “Aa rahi hoon.” Bas.','Saw Ira’s name on the list. Told Ira only: “I’m nearly home.”',1),
      L('c11_told','List par Ira ka naam dekha. Ira ko bata diya.','Saw Ira’s name on the list. Told her.')],
    12:[
      L('STAY12','Gaadi aane tak uske saath baithi rahi.','Sat with her until the car came.'),
      L('LEFT12','Darwaaze se hat gayi. Faisla uska tha.','Stepped away from the door. Left it to her.')]
  }
  TK.books.papa = {
    1:[P('Aaj haar gayi, Papa.','I lost today, Papa.'),P('Maine uski maa se jhooth bola.','I lied to his mother.'),P('Khat nahi hua tha. Main chup rahi.','It didn’t click. I said nothing.'),P('Main door khadi dekhti rahi.','I stood far off and watched.')],
    2:[P('Aapke liye ek saal aur le liya.','I got you one more year.'),P('Kunal ko nahi bacha payi toh?','What if I can’t save Kunal?'),P('Ek naam yaad nahi aa raha, Papa.','There’s a name I can’t remember, Papa.')],
    3:[P('Abhishek ne ek baat chhupayi thi.','Abhishek was hiding something.'),P('Aaj ek bachcha mujhse dar gaya.','A boy was scared of me today.'),P('Kunal phone nahi utha raha.','Kunal isn’t picking up.')],
    4:[P('Kunal so gaya hoga. Ummeed hai.','I hope Kunal’s asleep.'),P('Sattaaees kadam hote hain, Papa.','It’s twenty-seven steps, Papa.'),P('Main gaadi mein so gayi thi.','I fell asleep in the car.')],
    5:[P('Lata sach bol rahi thi.','Lata was telling the truth.'),P('Maine aaj tak poocha hi nahi.','I never even asked.'),P('Maa ki photo kisi ne kheenchi.','Somebody took a photo of Maa.')],
    6:[P('Aaj main naachi.','I danced today.'),P('Koi hamari chat padhta hai, Papa.','Someone reads our chat, Papa.'),P('Mera office khaali nahi tha.','My office wasn’t empty.')],
    7:[P('132va sawaal: tumhara naam kya hai?','Question 132: what is your name?'),P('Aaj 29 February hai. Chaar saal mein ek baar.','It’s 29 February. Once in four years.'),P('Ek baap raat bhar sheeshe par khada raha.','A father stood at that glass all night.')],
    8:[P('Unhone mere liye kursi rakhi hai.','They’re keeping a chair for me.'),P('Aaj ek naam register mein chadha.','A name went into the register today.'),P('Us bachche ka naam Ganesh tha.','That boy’s name was Ganesh.')],
    9:[P('Aaj maine likh kar jhooth bola.','Today I lied in writing.'),P('Ira kuch din yahin rahegi, Papa.','Ira’s staying with us for a few days, Papa.'),P('Do ungliyaan, phir poora haath.','Two fingers, then the whole hand.')],
    11:[P('Papa, aapke kamre mein ek ladki ko sulaya hai. Theek kiya?','Papa, I’ve put a girl in your room. Was that right?')],
    12:[P('Aap hote toh darwaaza kholte?','Would you have opened the door?'),P('Mujhe apne hi ghar mein darr lag raha hai.','I’m scared in my own house.')],
    13:[P('Aadhi raat ko ek mara hua aadmi phone karega.','At midnight a dead man is going to ring me.'),P('Kaash aap sun rahe hote.','I wish you were listening.'),P('Aaj sach bolna padega.','Tonight I’ll have to tell the truth.')]
  }
})(typeof window === 'undefined' ? globalThis : window)
