package studio.script.model.words

/** Field kit: a stakeout, a tail, a raid. Owner S11. */
public object P65Words {
    public const val SLOW: String = "field.form.slow"
    public const val TEXT: String = "field.form.text"
    public const val DOOR: String = "field.raid.door"

    internal val words =
        PhaseWords(
            "field.",
            SLOW to Line("Aaram se chalo", "आराम से चलो", "Take it slow"),
            TEXT to Line("Padh ke dekho", "पढ़ कर देखो", "Read it instead"),
            DOOR to Line("{door} pe {name}", "{door} पर {name}", "{name} at the {door}"),
        )
}
