package studio.script.model.words

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundSide

/** Audio instruments: layers, splices, the room. Owner S08. */
public object P62Words {
    public const val PLACE: String = "sound.place"
    public const val PLACE_SECONDS: String = "sound.place.seconds"
    public const val PLACE_MINUTES: String = "sound.place.minutes"
    public const val VOICE: String = "sound.layer.voice"
    public const val ROOM: String = "sound.layer.room"
    public const val BEHIND: String = "sound.layer.behind"
    public const val LEVEL: String = "sound.level"
    public const val MUTE: String = "sound.level.off"
    public const val BRING_BACK: String = "sound.level.back"
    public const val LEFT: String = "sound.side.left"
    public const val MIDDLE: String = "sound.side.middle"
    public const val RIGHT: String = "sound.side.right"
    public const val WRITTEN: String = "sound.written"
    public const val SOMETHING: String = "sound.written.something"
    public const val NOTHING: String = "sound.written.nothing"
    public const val SAID: String = "sound.written.said"
    public const val SAID_FROM: String = "sound.written.said.from"
    public const val HOURS: String = "sound.hour.lay"
    public const val HOUR: String = "sound.hour"
    public const val BEGAN: String = "sound.hour.began"
    public const val SPAN: String = "sound.hour.span"
    public const val OTHER: String = "sound.rooms.pick"
    public const val IN_TURN: String = "sound.rooms.turn"
    public const val STOP: String = "sound.rooms.stop"

    internal val words =
        PhaseWords(
            "sound.",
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
            LEFT to Line("baayein", "बाएँ", "left"),
            MIDDLE to Line("beech mein", "बीच में", "middle"),
            RIGHT to Line("daayein", "दाएँ", "right"),
            WRITTEN to Line("Jo sunai de, likh ke dikhao", "जो सुनाई दे, लिखकर दिखाओ", "Show sounds in words"),
            SOMETHING to Line("Awaaz ke peeche kuch hai", "आवाज़ के पीछे कुछ है", "Something behind the voice"),
            NOTHING to Line("Yahan kuch sunai nahi deta", "यहाँ कुछ सुनाई नहीं देता", "Nothing to hear here"),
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
            IN_TURN to Line("Baari baari suno", "बारी-बारी सुनो", "Hear them in turn"),
            STOP to Line("Bas", "बस", "Stop"),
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
