package studio.script.model.story

/** Story facts that travel as system events. The compiler writes them, the engine reads them, nobody ever sees one. */
public object StoryEvents {
    /** The phone changes hands. */
    public const val HANDOVER: String = "phone.handover"
}
