package studio.script.compiler.bind

internal const val SECOND_STORY = "seasons/s1/e2.story"
internal const val FOURTH_STORY = "seasons/s1/e4.story"
internal const val AT_LAID = """'e4 message(olm, 08:43, "And this is what you laid down")'"""
internal const val ON_NAMED = """e4 message(olm, 08:44, "Yes. For himself")"""
internal const val ON_NOBODY = """e4 message(olm, 08:44, "No. Nobody else")"""
internal const val AT_WROTE = """'e4 message(olm, 08:41, "Here is what you wrote")'"""
private const val LAST_CASE = "[[choice]]\nat = \"CASE · Say it once\""
private const val WEDNESDAY = "[[seal]]\nid = \"wednesday\""
private const val AT_DRAWER = "e2 Put a name in the drawer."

/** Without a seal nothing may stand on any papers at all. */
internal val REST = "against(self, grounds(*))" to "against(self, grounds(pin(P07)))"
internal val OWN = "against(other, grounds(*))" to "against(other, grounds(pin(P07)))"

internal fun sealed(vararg changes: Pair<String, String>) = WrittenTitle().change(SEALS, *changes)

private const val BOTH = "Give both the same, or let the difference come behind the opening."
private const val FOR_SOMEBODY = "For example: e3 line 28 > He took it for somebody"

/** What the writer did, what he is told, and the title in which he did it. */
internal val badSeals: Map<String, Pair<String, () -> WrittenTitle>> =
    mapOf(
        "no question" to
            Pair("case.toml:3 Only a question can be sealed.") { sealed(AT_DRAWER to "e2 pin(P05)") },
        "comes back" to
            Pair(
                "case.toml:8 This question comes back until he is right, or can be left open, and that tells him. " +
                    "Give it resolve = \"commit\".",
            ) { thirdCase(LAST_CASE to "$LAST_CASE\nresolve = \"retry\"") },
        "other replies" to
            Pair(
                "case.toml:3 \"Tarn\" and \"Wick\" are answered differently, and that tells him before it opens. " +
                    BOTH,
            ) {
                WrittenTitle().change(
                    SECOND_STORY,
                    "Tarn => The drawer closes on it." to "Tarn => Olm: \"Ah.\"",
                    "Wick => The drawer closes on it." to "Wick => Olm: \"Oh.\"",
                )
            },
        "read too early" to
            Pair(
                "case.toml:3 SAID_O, which only some of the options set, is read at e4 line 11, before it opens. " +
                    "What stands there tells him. For example: e2 line 20 > Somebody else",
            ) {
                sealed(AT_WROTE to """'e4 message(olm, 08:43, "And this is")'""")
            },
        "opens before it is asked" to
            Pair("case.toml:4 It opens (e2 line 5) before it is asked (e2 line 20).") {
                sealed(AT_WROTE to """'e2 message(tarn, 08:31, "Here is the list")'""")
            },
        "asked on one road only" to
            Pair(
                "case.toml:4 On the road -QUIET it opens (e4 line 10), but he was never asked (e2 line 21). " +
                    "For example: e1 line 12 > Say: \"Did you ask the others too?\"",
            ) {
                WrittenTitle().change(
                    SECOND_STORY,
                    "? Put a name" to "% IF QUIET | He can keep silent\n? Put a name",
                    "08:44 Olm" to "% END\n08:44 Olm",
                )
            },
        "opens on one road only" to
            Pair(
                "case.toml:9 On the road -FOR_SELF it never opens. $FOR_SOMEBODY\n" +
                    "case.toml:8 FOR_OTHER, which only some of the options set, is read at e4 line 21, " +
                    "before it opens. " +
                    "What stands there tells him. $FOR_SOMEBODY",
            ) { sealed(AT_LAID to "'$ON_NAMED'") },
        "opens twice on one road" to
            Pair(
                "case.toml:9 On one road it opens twice (e4 line 17 and e4 line 26). " +
                    "For example: e1 line 12 > Say: \"I will tell nobody that you asked.\"",
            ) {
                sealed(AT_LAID to "$AT_LAID, 'e4 message(floor, 08:50, \"Nobody told you\")'")
            },
        "opens at a pin" to
            Pair("case.toml:9 It opens at a pin, and nobody can read there. Take the line before or behind it.") {
                sealed(AT_LAID to "'e4 pin(P11)'")
            },
        "moves a meter" to
            Pair(
                "case.toml:3 \"Tarn\" and \"Wick\" move the meters differently, and that tells him before it opens. " +
                    BOTH,
            ) {
                WrittenTitle()
                    .change(
                        "title.toml",
                        "[phone]" to
                            "[[meters]]\nid = \"trust\"\nup = \"M+\"\ndown = \"M-\"\nstart = 0\nmin = 0\nmax = 2\n[phone]",
                    ).change(SECOND_STORY, "{SAID_W}" to "{SAID_W} {M+}")
            },
        "the phone shows it" to
            Pair("case.toml:3 SAID_W, which only some of the options set, changes the phone in title.toml at once.") {
                WrittenTitle().change(
                    "title.toml",
                    "[phone]" to "[phone]\nindicators = [{icon=\"dot\", label=\"dot\", condition=\"SAID_W\"}]",
                )
            },
        "a widget shows it" to
            Pair("case.toml:3 SAID_T, which only some of the options set, changes the phone in title.toml at once.") {
                WrittenTitle().change(
                    "title.toml",
                    "[phone]" to "[phone]\nwidgets = [{key=\"drawer\", value=\"closed\", condition=\"SAID_T\"}]",
                )
            },
        "a promise shows it" to
            Pair("case.toml:3 SAID_T, which only some of the options set, opens or keeps a promise at once.") {
                WrittenTitle().change(THREADS, "\"Nobody told you\")'" to "\"Nobody told you\")', \"flag SAID_T\"")
            },
        "another paper" to
            Pair(
                "case.toml:8 He may also show pin(P01) here, and no option takes it. " +
                    "The refusal would tell him. Give an option for it.",
            ) { sealedProof("P08") },
        "sealed twice" to
            Pair(
                "case.toml:8 This question is sealed twice. One envelope can open at several lines: opens = [.., ..].",
            ) {
                sealed(WEDNESDAY to "[[seal]]\nid = \"again\"\nat = \"$AT_DRAWER\"\nopens = [$AT_WROTE]\n$WEDNESDAY")
            },
        "a hand that nobody takes" to
            Pair(
                "case.toml:8 What fits no option would come back, and that tells him it is wrong. " +
                    "Let an option take the rest: against(other, grounds(*)).",
            ) { WrittenTitle().change(THIRD, OWN) },
    )

/** The number says the same to both of his replies of the second evening. */
internal fun sealedReply(vararg changes: Pair<String, String>): WrittenTitle =
    sealed(AT_DRAWER to "e2 Reply", *changes)
        .change(SECOND_STORY, "Somebody who had to leave too." to "Closer than you think.")

/** On the third evening he also lays one paper into the drawer. The second option takes [others]. */
internal fun sealedProof(others: String): WrittenTitle {
    val options = "- [pin P10] The day sheet => Olm: \"Good.\"\n- [pin $others x] Another one => Olm: \"Good.\"\n"
    val seal = "[[seal]]\nid = \"paper\"\nat = \"e3 One paper for the drawer.\"\nopens = [$AT_WROTE]\n"
    val binding = "[[choice]]\nat = \"One paper for the drawer.\"\nresolve = \"commit\"\n"
    return thirdCase(LAST_CASE to "$binding$LAST_CASE")
        .change(THIRD_STORY, "08:50 Olm: One more" to "? One paper for the drawer.\n${options}08:50 Olm: One more")
        .change(SEALS, WEDNESDAY to "$seal$WEDNESDAY")
}

/** The first evening comes again in a second season, so every line needs the name of its season. */
internal fun twoSeasons(vararg changes: Pair<String, String>): WrittenTitle {
    val more = "[[seasons]]\nid = \"s2\"\nname = \"Ground Floor\"\n"
    val episodes = "episodes = [{id=\"again\", number=1, file=\"e1.story\", name=\"Again\"}]\n"
    return WrittenTitle()
        .change("title.toml", "\n[vocab]" to "$more$episodes\n[vocab]")
        .copy(FIRST_STORY, "seasons/s2/e1.story")
        .remove(THREADS)
        .remove(SUSPECTS)
        .change(
            SEALS,
            "e2 Put" to "s1 e2 Put",
            "e3 CASE" to "s1 e3 CASE",
            "e4 message(olm, 08:43" to "s1 e4 message(olm, 08:43",
        ).change(SEALS, *changes)
}
