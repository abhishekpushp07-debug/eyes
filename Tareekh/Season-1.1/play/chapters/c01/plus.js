// Version 1.1. The curtain comes first; the film and “who you are” follow once there is a question.
TAREEKH.plus(1,({c,at,act,addSet,after,first,keep,turn}) => {
  first('open'); turn('wing','p1',['open']); act('p1','')[0].goto = 'wing'
  Object.assign(at('p1'),{title:['Parde ke peechhe','Behind the curtain'],ask:['Yahan kya hua tha?','What happened here?'],text:[
    ['Daksh stage ke peechhe zameen par pada hai.','Daksh is on the floor behind the stage.'],
    ['Bahar do sau log abhi bhi taali baja rahe hain. Unhe nahi pata.','Outside, two hundred people are still clapping. They don’t know.'],
    ['Thodi der mein yahan pochha lag jaayega. Jo dekhna hai, abhi dekho.','In a few minutes somebody will mop this floor. Whatever you want to see, see it now.']]})
  act('p1','')[0].label = ['Torch nikaalo','Get out your torch']
  // Kadam's statement, in the player's own sentence. Nobody says if it is right. Chapter 9 opens it again.
  turn('hospital','bayaan1',['proof'])
  after('proof',{id:'bayaan1',time:'21:54',place:['Juhu · Tumhara bayaan','Juhu · Your statement'],art:{art:'evidence',x:40,y:50,zoom:1.4},mood:'still',title:['Ek line, tumhare shabdon mein','One line, in your words'],
    text:[['Kadam|Peti tak kaun pahunch sakta tha? Aur kab? Apne shabdon mein boliye.','Kadam|Who could have reached that crate? And when? Tell me in your own words.']],
    goal:['Do khaali jagah bharo. Jo tumhe lagta hai, wahi.','Fill the two gaps with what you believe.'],
    play:{type:'build',tall:true,free:true,by:1,line:['Peti tak {0} pahuncha, {1}.','The crate was reached by {0}, {1}.'],
      chips:[['17:59 se 18:08 ke beech','between 17:59 and 18:08'],['koi staff ka aadmi','somebody on the staff'],['show shuru hone ke baad','after the show began'],['koi jise sab pehchaante hain','somebody everyone here knows'],['kisi aise waqt jo mujhe nahi pata','at a time I can’t be sure of']],
      gives:{0:'c1_t_nau',2:'c1_t_show',4:'c1_t_nahi'},flags:['c1_t_nau','c1_t_show','c1_t_nahi'],button:['Likh lijiye','Write that down']},
    win:{label:['Kadam ko sahi karke do','Sign it for Kadam'],goto:'hospital',quiet:true,learn:['Kadam|Theek. Jaisa aapne kaha, waisa likha. Galat nikla toh yahi line phir khulegi.','Kadam|All right. Written the way you said it. If it’s wrong, this is the line we’ll come back to.']}})
  act('papa','').forEach(a => { const i = ['c1_papa1','c1_papa2','c1_papa3','c1_papa4'].indexOf(a.set); if (i >= 0) addSet(a,{papa_1:String(i)}) })
  keep('c1_wrong','c1_left','c1_quiet','c1_nine','c1_whoru','c1_put','c1_owned','c1_mum','c1_t_nau','c1_t_show','c1_t_nahi')
})
