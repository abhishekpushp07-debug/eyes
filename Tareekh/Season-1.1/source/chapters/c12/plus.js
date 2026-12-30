// Version 1.1
TAREEKH.plus(12,({c,at,act,addSet,quiet,after,before,keep,turn,echo,every}) => {
  echo('jaagi','c11_told','Ira|Aapne hi bataya tha, list mein mera naam hai.','Ira|You told me my name was on the list.',{at:0})
  echo('jaagi','c11_chhupa','Ira|Aap kuch chhupa rahi thin. Isliye jaag rahi hoon.','Ira|You were hiding something from me. So I’m awake.',{at:0})
  echo('seedhi','c3_asked','Abhishek|Gaadi mein tumne ek baar poochha tha. Maine aadha bataya.','Abhishek|You asked me once, in the car. I told you half.')
  echo('seedhi','c3_kept','Abhishek|Report tumne wapas rakh di thi. Maine dekha tha. Tab se wait kar raha hoon ki tum poochho.','Abhishek|You put that report back. I saw you. I’ve been waiting for you to ask ever since.')
  // what you wrote tonight is one of the lines you will scroll through in chapter 14
  act('papa1','').forEach(a => { addSet(a,{papa_11:'0',papa_12:a.set === 'c12_darr' || [].concat(a.set).includes('c12_darr') ? '1' : '0'}) })
  // lines only this player could have earned
  const kh = [['c3_mycap','“24 · II. Taxi mein dhakkan khud khola. Mujhe nahi dene diya.”','“24 · II. Opened the cap herself in the taxi. Wouldn’t let me.”'],['c3_iracap','“24 · II. Taxi mein dhakkan mujhe kholne diya.”','“24 · II. Let me open the cap in the taxi.”'],
    ['c9_roka','“2 · III. Client ke saamne: Ira. Bas.”','“2 · III. In front of the client: Ira. Enough.”'],['c9_piya','“2 · III. Paani piya. Poora.”','“2 · III. Drank the water. All of it.”'],['c9_bhara','“2 · III. Paani nahi piya. Kaha, bhool gayi.”','“2 · III. Didn’t drink the water. Said she forgot.”'],
    ['c9_khola','“2 · III. Mera jhola khola. Chain theek se band nahi ki.”','“2 · III. Went through my bag. Zipped it badly.”'],['c9_nahikhola','“2 · III. Haath mere jhole par tha. Hata liya.”','“2 · III. Her hand was on my bag. She took it away.”']]
  for (const [k,hi,en] of kh) echo('khata',k,hi,en)
  // the note that was cut off
  for (const p of [at('khata2'),...at('khata2').variants || []].flatMap(v => [v.art?.paper,v.play?.paper]).filter(Boolean)) p.size = 3.5
  at('khata2').reveals = [{key:'c5_hook',right:['0','3'],yes:['26 February ko tumne socha tha, hook kisne lagaya. Ira ne. Photo lene ke baad.','On 26 February you wondered who did up the hook. It was Ira, after she took the photo. You had it right.'],no:['26 February ko tumne socha tha, hook kisne lagaya. Ira ne. Photo lene ke baad.','On 26 February you wondered who did up the hook. It was Ira, after she took the photo.']}]
  // two more envelopes on the last page
  at('end').reveals = [{key:'c9_slot4',right:'1',yes:['2 March. Tumne uska naam likh kar band kiya. Usi raat police ko likh kar diya ki woh saaf hai.','2 March. You wrote her name and sealed it. The same night you told the police in writing that she was clear.'],no:['2 March. Tumne kisi aur ka naam likha. Phir police ke saamne Ira ke liye khadi ho gayi.','2 March. You wrote another name. Then you spoke up for her.']}]
  keep('c12_khula','c12_naamliya','c12_poochha')
})
