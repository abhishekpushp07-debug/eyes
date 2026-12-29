package studio.script.compiler.check

/** Words that anybody says on any day, folded. In a short season a count alone would take them for rare ones. */
internal object EverydayWords {
    operator fun contains(word: String): Boolean = word in all || (word.length <= HOUR && word.all(Char::isDigit))

    /** A longer number is a time of day, a room or an account, and that is worth a quotation. */
    private const val HOUR = 2

    private const val ENGLISH = """
        a about above across after again ago ahead all almost alone along already also always am an and another any anybody
        anymore anyone anything anyway are arent around as ask asked at away back bad be beautiful because bed been before
        behind being believe below best better between big bit both bring brother but buy by bye call called came can cant car
        care change child children close come comes coming cold could couldnt dad daughter day days dear did didnt different
        dinner do does doesnt doing done dont door down drink drive each early eat eight either eleven else end enough even
        evening ever every everybody everyone everything eyes face family far fast father feel few find fine first five food
        for forget found four friday friend friends from front full fun gave get gets getting girl boy give given go god goes
        going gone good got great guess guy had half hand hands happen happened happy hard has hasnt hate have havent having he
        head hear heard hello help her here hers hes hey hi him himself his hold home hope hot hour hours house how hows i id if
        ill im in inside into is isnt it its itself ive job just keep keeps kind knew know knows last late later leave leaves
        left less let lets life like little live long look looking looks lot love lunch made make man many may maybe me mean
        means meet men met might mind mine minute minutes mom mum monday money month months more morning most mother move much
        must my myself name need needs never new next nice night nights nine no nobody none noon not nothing now number of off
        often oh ok okay old on once one only open or other others our ours out outside over own pay people person phone place
        play please possible pretty problem promise put question quick quickly quite ready real really reason remember right
        road room run said same sat saturday saw say saying says school second see seem seems seen send sent seven she shes
        should shouldnt show since sister sit six sleep slow small so some somebody someone something sometimes somewhere son
        soon sorry sound speak stand start started stay still stop stopped street such sunday sure take taken takes talk
        talking tell ten than thank thanks that thats the their them then there theres these they theyre thing things think
        thinking this those though thought three through thursday time times tired to today together told tomorrow tonight too
        took trust try trying tuesday turn twelve twice two under understand until up us use used very wait waiting walk want
        wanted wants was wasnt watch water way we wednesday week weeks well went were werent weve what whatever whats when
        where wheres which while who whole whos why wife husband will wish with without woman women wont word words work
        working world worry would wouldnt write wrong yeah year years yes yesterday yet you youll young your youre yours
        yourself youve"""

    private const val HINGLISH = """
        aa aaj aao aap aapka aapke aapko aati aaya ab abhi accha acha achha agar aisa aise aur baad baat baba bahut baje bas beta
        bhai bhi bilkul bol bola bolo chal chalo chahiye chai char de dekh dekho der di didi din do dono ek gaya gayi ghar ha
        haan hai hain ham hain hi ho hoga hogi hona hota hoti hu hua hui hum hume humko humne is isko iska itna ja jaa jaana
        jaata jaldi jab jao jaise jo ka kab kaha kahan kal kaam kar karna karo karta karte karti kaun ke ki kisi kitna kiya ko
        koi kuch kya kyu kyun kyunki lekin liya lo log ma maa main mat matlab me mein mera mere meri mil milna milo milte milti milenge mujhe na nahi nahin
        ne ok paisa papa par pata pe phir phone pls raat raha rahe rahi ruk ruko sab sabko sach saath se shaam sirf so subah sun
        suno tab tak tera tere teri theek thik tha the thi to toh tu tujhe tum tumhara tumhare tumhari tumhe tumko tune un us
        usko uska uske usne vo wahan waisa wala wali woh wo yaar yaha yahan ye yeh"""

    private const val DEVANAGARI = """
        अब अभी अच्छा अगर आ आओ आज आप आपका आपके आपको आया इस इसका इसको उस उसका उसके उसको उसने एक ऐसा और कब कभी कर करना करो कल कहा कहां का काम कि कितना किया की कुछ
        के को कोई कौन क्या क्यों गई गया घर चलो चाय जब जल्दी जा जाओ जाना जो ठीक तक तब तुम तुम्हारा तुम्हे तू तो था थी थे दिन दे देखो दो नहीं नही ना ने पता पर पापा पे फिर फोन बजे बस बहुत बाद
        बात बोलो भाई भी मत मां मुझे में मेरा मेरी मेरे मैं मै मिलते मिलो यह यहां या ये रहा रही रहे रात रुको लेकिन लो लोग वह वहां वाला वो शाम सब साथ सुनो सुबह से हम हमने हमे हा है हैं हो होगा हूं हू"""

    private val all: Set<String> by lazy {
        listOf(ENGLISH, HINGLISH, DEVANAGARI).flatMapTo(mutableSetOf(), ::foldedWords)
    }
}
