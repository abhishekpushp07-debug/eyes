package studio.script.model.words

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundSide

/** Audio instruments: layers, splices, the room. Owner S08. */
public object P62Words {
    public const val APART: String = "sound.apart"
    public const val PULL: String = "sound.apart.pull"
    public const val PLACE: String = "sound.place"
    public const val PLACE_SECONDS: String = "sound.place.seconds"
    public const val PLACE_MINUTES: String = "sound.place.minutes"
    public const val VOICE: String = "sound.layer.voice"
    public const val ROOM: String = "sound.layer.room"
    public const val BEHIND: String = "sound.layer.behind"
    public const val LEVEL: String = "sound.level"
    public const val MUTE: String = "sound.level.off"
    public const val BRING_BACK: String = "sound.level.back"
    public const val AS_SENT: String = "sound.whole"
    public const val SLIDE: String = "sound.level.slide"
    public const val LEFT: String = "sound.side.left"
    public const val MIDDLE: String = "sound.side.middle"
    public const val RIGHT: String = "sound.side.right"
    public const val WRITTEN: String = "sound.written"
    public const val SOMETHING: String = "sound.written.something"
    public const val NOTHING: String = "sound.written.nothing"
    public const val MUTED: String = "sound.muted"
    public const val GONE: String = "sound.gone"
    public const val SAID: String = "sound.written.said"
    public const val SAID_FROM: String = "sound.written.said.from"
    public const val HOURS: String = "sound.hour.lay"
    public const val HOUR: String = "sound.hour"
    public const val BEGAN: String = "sound.hour.began"
    public const val SPAN: String = "sound.hour.span"
    public const val OTHER: String = "sound.rooms.pick"
    public const val SENT: String = "sound.rooms.sent"
    public const val IN_TURN: String = "sound.rooms.turn"
    public const val STOP: String = "sound.rooms.stop"
    public const val PLAY: String = "sound.play"
    public const val PAUSE: String = "sound.pause"
    public const val MARK: String = "sound.mark"
    public const val ANSWER: String = "sound.mark.answer"
    public const val EARLIER: String = "sound.mark.earlier"
    public const val LATER: String = "sound.mark.later"
    public const val ROUND: String = "sound.mark.round"
    public const val TURN: String = "sound.turn"
    public const val AHEAD: String = "sound.turn.ahead"
    public const val HALFWAY: String = "sound.turn.half"
    public const val FROM_LEFT: String = "sound.turn.from.left"
    public const val FROM_RIGHT: String = "sound.turn.from.right"
    public const val NEXT_SOUND: String = "sound.next"
    public const val TRIED: String = "sound.tried"
    public const val MISS: String = "tool.miss.bench"

    internal val words =
        PhaseWords(
            "sound.",
            APART to Line("Awaazein alag karke suno", "आवाज़ें अलग करके सुनो", "Hear its sounds apart"),
            PULL to Line("Neeche kheencho", "नीचे खींचो", "Pull down"),
            PLACE to Line("Recording mein kahan", "रिकॉर्डिंग में कहाँ", "Place in the recording"),
            // A place and not a length: so one, many and 23.4 need no form of their own.
            PLACE_SECONDS to Line("Second {seconds}", "सेकंड {seconds}", "Second {seconds}"),
            PLACE_MINUTES to
                Line(
                    "Minute {minutes}, second {seconds}",
                    "मिनट {minutes}, सेकंड {seconds}",
                    "Minute {minutes}, second {seconds}",
                ),
            VOICE to Line("Awaaz", "आवाज़", "Voice"),
            ROOM to Line("Kamra", "कमरा", "Room"),
            BEHIND to Line("Peeche", "पीछे", "Behind"),
            LEVEL to Line("{level} percent", "{level} प्रतिशत", "{level} percent"),
            MUTE to Line("Band karo", "बंद करो", "Turn off"),
            BRING_BACK to Line("Wapas lao", "वापस लाओ", "Bring back"),
            AS_SENT to
                Line("Jaisi aayi thi, waisi karo", "जैसी आई थी, वैसी करो", "Put it back as it was sent"),
            SLIDE to Line("Baayein khiskao", "बाएँ खिसकाओ", "Slide left"),
            LEFT to Line("baayein", "बाएँ", "left"),
            MIDDLE to Line("beech mein", "बीच में", "middle"),
            RIGHT to Line("daayein", "दाएँ", "right"),
            WRITTEN to Line("Jo sunai de, likh ke dikhao", "जो सुनाई दे, लिखकर दिखाओ", "Show sounds in words"),
            SOMETHING to Line("Awaaz ke peeche kuch hai", "आवाज़ के पीछे कुछ है", "Something behind the voice"),
            NOTHING to Line("Yahan kuch sunai nahi deta", "यहाँ कुछ सुनाई नहीं देता", "Nothing to hear here"),
            MUTED to
                Line(
                    "Awaaz nahi: headphone nikla hai, ya call chal rahi hai",
                    "आवाज़ नहीं: हेडफ़ोन निकला है, या कॉल चल रही है",
                    "No sound: headphones are out, or a call is on",
                ),
            GONE to
                Line(
                    "Recording yahan chal nahi sakti. Usmein jo hai, woh likha hai.",
                    "रिकॉर्डिंग यहाँ चल नहीं सकती। उसमें जो है, वह लिखा है।",
                    "The recording cannot be played here. The words tell what is in it.",
                ),
            SAID to Line("{layer}: {text}", "{layer}: {text}", "{layer}: {text}"),
            SAID_FROM to Line("{layer}, {side}: {text}", "{layer}, {side}: {text}", "{layer}, {side}: {text}"),
            HOURS to Line("Jahan yeh sunai de, wahan rakho", "जहाँ यह सुनाई दे, वहाँ रखो", "Lay it where you hear it"),
            HOUR to Line("{text}, {time}", "{text}, {time}", "{text}, {time}"),
            BEGAN to Line("Shuru hui {time}", "शुरू हुई {time}", "Began {time}"),
            SPAN to
                Line(
                    "Shuru hui {from}, khatam hui {to}",
                    "शुरू हुई {from}, ख़त्म हुई {to}",
                    "Began {from}, ended {to}",
                ),
            OTHER to Line("Doosri recording chuno", "दूसरी रिकॉर्डिंग चुनो", "Pick another recording"),
            SENT to Line("{name}, {day}, {time}", "{name}, {day}, {time}", "{name}, {day}, {time}"),
            IN_TURN to Line("Baari baari suno", "बारी-बारी सुनो", "Hear them in turn"),
            STOP to Line("Bas", "बस", "Stop"),
            PLAY to Line("Chalao", "चलाओ", "Play"),
            PAUSE to Line("Roko", "रोको", "Pause"),
            MARK to Line("Yahan nishaan lagao", "यहाँ निशान लगाओ", "Mark here"),
            ANSWER to Line("Yahi hai: {place}", "यही है: {place}", "This is it: {place}"),
            EARLIER to Line("Thoda pehle", "थोड़ा पहले", "A little earlier"),
            LATER to Line("Thoda baad", "थोड़ा बाद", "A little later"),
            ROUND to Line("Baar baar suno", "बार-बार सुनो", "Round and round"),
            TURN to Line("Sir ghumao", "सिर घुमाओ", "Turn your head"),
            AHEAD to Line("Seedha saamne", "सीधा सामने", "Straight ahead"),
            HALFWAY to Line("Aadha {side}", "आधा {side}", "Halfway {side}"),
            FROM_LEFT to Line("Baayein se", "बाएँ से", "From the left"),
            FROM_RIGHT to Line("Daayein se", "दाएँ से", "From the right"),
            NEXT_SOUND to Line("Aage jo sunai de", "आगे जो सुनाई दे", "Next sound"),
            TRIED to Line("Pehle hi aazmaya", "पहले ही आज़माया", "Already tried"),
            // A place, a side, an hour or a recording: true for all four, and for whoever hears nothing.
            MISS to Line("Yeh nahi hai. Kuch aur aazmao.", "यह नहीं है। कुछ और आज़माओ।", "Not this one. Try another."),
        )

    public fun of(layer: LayerKind): String =
        when (layer) {
            LayerKind.VOICE -> VOICE
            LayerKind.ROOM -> ROOM
            LayerKind.BEHIND -> BEHIND
        }

    public fun of(side: SoundSide): String =
        when (side) {
            SoundSide.LEFT -> LEFT
            SoundSide.MIDDLE -> MIDDLE
            SoundSide.RIGHT -> RIGHT
        }
}
