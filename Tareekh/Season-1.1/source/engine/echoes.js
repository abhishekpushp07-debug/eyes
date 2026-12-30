// Choices that come back in a later chapter.
// One short line for one scene, added by TK.view when the flag was carried over in the season save.
//   if    the flag (same rules as a variant)
//   at    where the line goes (left out: at the end)      swap  the line it replaces
// A scene takes one echo only: the first that fits. Somebody who starts in the middle of the season has no flags, so sees none.
;(root => {
  'use strict'
  root.TAREEKH.echoes = {
    2:{
      face:[
        {if:'c1_lied',at:1,line:['Kadam|20:57 par maine poochha, “Sab theek?” Aapne kaha, “Haan.” Woh bhi likha hai.','Kadam|At 20:57 I asked if everything was all right. You said yes. I wrote that down too.']},
        {if:'c1_told',at:1,line:['Kadam|20:57 par aapne khud voice note ka bataaya. Isliye aaj aapko kursi di hai.','Kadam|At 20:57 you told me about the voice note yourself. That’s why you got a chair today.']}],
      ratan:[
        {if:'c1_hide',line:['Ratan uncle|Kal Yash ka naam liya toh tumne phone ulta rakh diya. Main bhi padh leta hoon, beta.','Ratan uncle|Yesterday I said Yash’s name and you turned your phone over. I can read that too, beta.']},
        {if:'c1_show',line:['Ratan uncle|Kal tumne Yash ka message mujhe khud padhaaya. Toh main bhi seedhi baat karta hoon.','Ratan uncle|Yesterday you let me read Yash’s message. So I’ll be straight with you too.']}],
      genda:[
        {if:['c1_home','-c2_hid'],at:1,line:['Gawde|Raat waali cab ka driver subah phir aaya tha. Bas poochhne.','Gawde|That cab driver came back this morning. Just to ask.']}],
      papa:[
        {if:'c1_papa1',line:['Upar kal ki line hai: “Aaj haar gayi, Papa.”','Above them is last night’s line: “I lost today, Papa.”']},
        {if:'c1_papa2',line:['Upar kal ki line hai: “Maine uski maa se jhooth bola.”','Above them is last night’s line: “I lied to his mother.”']},
        {if:'c1_papa3',line:['Upar kal ki line hai: “Khat nahi hua tha. Main chup rahi.”','Above them is last night’s line: “It didn’t click. I said nothing.”']},
        {if:'c1_papa4',line:['Upar kal ki line hai: “Main door khadi dekhti rahi.”','Above them is last night’s line: “I stood far off and watched.”']}]},
    4:{
      rail:[
        {if:'c3_chilla',at:2,line:['Kunal|kal tune stage se chilla ke utaara tha. aaj mat chilla','Kunal|yesterday you yelled me off a stage. don’t yell today']},
        {if:'c3_gaana',at:2,line:['Kunal|kal bola tha na, bahar aake ga. aa gaya bahar','Kunal|yesterday you said, come outside and sing. so i’m outside']}],
      blank:[
        {if:'c2_write',swap:1,line:['Kunal|tune bola tha likh de. likh diya. poora panna. khush?','Kunal|you said write it. so i did. the whole page. happy?']},
        {if:'c2_wait',swap:1,line:['Kunal|tune bola tha ruk. ruka. ab poora panna bhar diya. khush?','Kunal|you told me to wait. i waited. now i’ve filled the whole page. happy?']}],
      poster:[
        {if:'c3_cut',swap:2,line:['Abhishek|Phone kaam ke liye mana hai. Khaane ke liye nahi. Tumne khaya, Vakeel sahiba? Raat ko gaadi main laata hoon.','Abhishek|You said no calls about work. This is about food. Have you eaten, Vakeel sahiba? I’ll bring the car tonight.']},
        {if:'c3_both',swap:2,line:['Abhishek|Chup hum dono rahe the. Bhookhe kyun rahein? Tumne khaya, Vakeel sahiba? Raat ko gaadi main laata hoon.','Abhishek|We both kept quiet back then. We needn’t both go hungry. Have you eaten, Vakeel sahiba? I’ll bring the car tonight.']}],
      register:[
        {if:'c3_home',at:1,line:['Kadam|Raju subah apni mummy ke saath aaya tha. Poochh raha tha, madam nahi aayin?','Kadam|Raju came in this morning with his mother. He asked where you were.']},
        {if:'c3_police',at:1,line:['Kadam|Raju subah ghar gaya. Jaate jaate bola, madam ko thank you bol dena.','Kadam|Raju went home this morning. On his way out he said to thank you.']}]},
    5:{
      group:[
        {if:['KUNAL_WROTE','c4_owned'],at:2,line:['Kunal|mysa ne bhi apni chit mujhe dikhayi thi. tab likha gaya mujhse','Kunal|mysa showed me her own slip first. that’s when i could write mine']}],
      kadam:[
        {if:['KUNAL_WROTE','c4_crop'],at:1,line:['Kadam|Raseed se aapne apni line kaat di thi. Aaj kaagaz mere haath mein rahega.','Kadam|You cut your own line off that receipt. Tonight the paper stays in my hand.']}]},
    9:{
      p2:[
        {if:'c1_seal',at:2,line:['Us subah tumne use kaha tha: “Paani sirf seal waala.”','That morning you’d told him, “Sealed water only.”']}],
      teenline:[
        {if:'c8_naa',at:5,line:['Mysa|Maine unhe likha tha, “Kursi khaali rahegi.”','Mysa|I’d written to them, “The chair stays empty.”']}],
      paani:[
        {if:'c3_iracap',swap:1,line:['Ira|Taxi mein bhi maine hi khola tha, Ma’am. Pee lijiye.','Ira|I opened it in the taxi too, Ma’am.']},
        {if:'c3_mycap',swap:1,line:['Ira|Taxi mein aapne khud khola tha, Ma’am.','Ira|In the taxi you opened it yourself, Ma’am.']}],
      jhooth2:[
        {if:'c7_yash',swap:0,line:['Kadam|Meri notebook, 29 ka panna: “11:02. Padha tha. Khud bataya.” Woh sach tha. Ye phir se boliye.','Kadam|My notebook, the 29th: “11:02. She read it.” That was true. Say it again.']},
        {if:'c7_chup',swap:0,line:['Kadam|Meri notebook, 29 ka panna: “Message padha tha? Jawaab nahi diya.” Aaj boli hain. Phir se boliye.','Kadam|My notebook, the 29th: “Message read? No answer.” Now you’ve answered. Say it again.']}]},
    10:{
      call:[
        {if:'c9_decide',at:1,line:['Revaa|Kal mera faisla tumne liya tha. Aaj main bata rahi hoon.','Revaa|Yesterday you decided for me. Today I’m the one telling you.']},
        {if:'c9_bench',at:1,line:['Revaa|Kal tum bas mere saath baithi rahi. Isliye pehle tumhe bata rahi hoon.','Revaa|Yesterday you just sat there with me. So you’re the first to know.']}],
      beach:[
        {if:'c8_jhooth',at:2,line:['Abhishek|Budhvaar waale do constable bhi sirf tumne dekhe the.','Abhishek|On Wednesday you saw two constables nobody else did.']}],
      lamp:[
        {if:'c9_thaama',at:2,line:['Abhishek|Wahi haath hai jo tumne theatre mein pakda tha. Sambhaal ke rakha hai.','Abhishek|It’s the one you held at the theatre. I’m taking good care of it.']}],
      ira:[
        {if:'c9_poochha',line:['Ira|Guruvaar ko aapne poochha tha, din kaisa tha. Aaj raat bataane ko bahut hoga.','Ira|On Thursday you asked how my day was. Tonight I’ll have a lot to tell you.']}],
      office:[
        {if:'c9_akeli',at:1,line:['Philo|Unhone kaha, aapne sahi sirf apne naam se ki thi.','Philo|She said you had signed only for yourself.']},
        {if:'c9_firm',at:1,line:['Philo|Aapne sahi poore office ke naam se ki thi.','Philo|You had signed for the whole office.']}]},
    11:{
      bayaan:[
        {if:'c10_gave',line:['Kazi|00:04 waala frame aapne diya tha. Sach tha. Usi par woh andar hai.','Kazi|You gave them the frame from 00:04. It was the truth. It’s also why he’s in there.']},
        {if:'c10_kept',line:['Kazi|Aapne kaha tha, kuch nahi mila. Frame unhe mil gaya. Ab woh dono par shak karte hain.','Kazi|You told them you’d found nothing. They found the frame. Now they doubt you both.']}],
      khaya:[
        {if:'c10_q_food',line:['Kadam|14.02. Kehta hai, kal raat pehle aapne poochha tha.','Kadam|14.02. He says you asked him first. Last night.']}]},
    12:{
      nazar:[
        {if:'c9_roka',line:['Ira|Gaadi ki khidki par aapne kaha tha, “Ira. Bas.” Aaj mat rokiyega.','Ira|At the car window you said, “Ira. Enough.” Don’t stop me tonight.']}],
      maara2:[
        {if:'c10_heart',swap:3,line:['Ira|Ji. Aur 00:16 par aapka bheja hua dil Di ki screen par aaya tha.','Ira|Yes. Your heart came up on Di’s screen, 00:16.']}],
      glass:[
        {if:'c9_piya',at:1,line:['Ira|2 March ko aapne mera poora glass pee liya tha. Dekha bhi nahi tha.','Ira|On 2 March you drank my whole glass. You didn’t even look.']}]},
    13:{
      gali:[
        {if:'c10_q_food',swap:2,line:['Abhishek|Doosri baar poochha tumne. Pichhli baar main giraftaar ho raha tha. Paanch star.','Abhishek|That’s twice you’ve asked me. Last time I was being arrested. Five stars.']}],
      abhi:[
        {if:'c9_sign',at:3,line:['Abhishek|Ek kaagaz bachaya hai. Jis par mere naam ke neeche tumhara hai.','Abhishek|I kept one piece of paper. The one with your name under mine.']}]},
    14:{
      warn:[
        {if:'c10_kadam_stay',at:1,line:['Kadam|4 March ko aapke kehne par ek order toda tha. Ye doosra hai.','Kadam|On the fourth I broke an order because you asked. This makes two.']}],
      copy:[
        {if:'c13_naram',line:['Hira|Mangal ko aapne poochha tha, woh theek hai kya. Aaj tak kisi ne nahi poochha.','Hira|On Tuesday you asked if that person was all right. Nobody ever had.']},
        {if:'c13_zor',line:['Hira|Mangal ko bhi aapne sirf naam maanga tha. Haal nahi poochha.','Hira|On Tuesday you only wanted the name. Not how they were.']}]},
    15:{
      dabba:[
        {if:'c5_jhooth',line:['Mrs Raizada|Us din jhooth mere liye tha. Aaj mat bolna.','Mrs Raizada|That day you lied for me, beta. Not tonight.']},
        {if:'c5_sach',line:['Mrs Raizada|Us din sabke saamne sach bola tha. Aaj phir.','Mrs Raizada|You told them the truth that day. Again tonight.']}],
      thali:[
        {if:'c14_rumaal',at:1,line:['Uski god mein tumhara rumaal hai, tah kiya hua.','Your handkerchief is in her lap, folded.']}],
      sawaal:[
        {if:['c14_piya','-c15_check'],at:1,line:['Philo|Subah aapne mera paani piya tha. Hisaab barabar.','Philo|This morning you drank my water. So we are even.']},
        {if:['c14_napiya','c15_check'],at:1,line:['Philo|Subah aapne bhi mera paani nahi piya tha.','Philo|This morning you did not drink my water either.']}],
      lata:[
        {if:['c15_paani','c7_likha'],at:1,line:['Lata|Us raat aapne kaha tha, “Chup raho, Lata.” Aaj nahi rahungi.','Lata|That night you told me, “Stay quiet, Lata.” Not tonight.']},
        {if:['c15_paani','c7_lata_boli'],at:1,line:['Lata|Us raat aapne kaha tha, “Lata, tum hi bolo.” Toh bolne aayi hoon.','Lata|That night you said, “Lata, you tell him.” So I’ve come to say it.']}]}
  }
})(typeof window === 'undefined' ? globalThis : window)
