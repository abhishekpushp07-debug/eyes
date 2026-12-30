# Script diagnostics

| Code | Meaning and fix |
| --- | --- |
| `PARSE_BRANCH_NESTED` | A branch opens inside another branch. Close the first branch before opening the next. |
| `PARSE_BRANCH_STRAY` | The branch ending has no opening. Remove it or supply the corresponding branch. |
| `PARSE_BRANCH_UNCLOSED` | The branch reaches the end of the episode. Add a matching % END. |
| `PARSE_CHOICE_EMPTY` | The question has no answers. Add at least one option directly below it. |
| `PARSE_FLAG_EXPR` | Incomplete flag expression. Name a flag after every sign. |
| `PARSE_FLAG_LOOKALIKE` | Braced text resembles a flag. Use an uppercase flag or write the text without braces. |
| `PARSE_HEADER` | The episode header is incomplete or invalid. Supply its number, title, date and logline. |
| `PARSE_HEADER_POSITION` | An episode has a missing or misplaced header. Put exactly one header on its first nonempty line. |
| `PARSE_KEY_MISSING` | A required setting is missing. Supply its value in this table. |
| `PARSE_KEY_UNKNOWN` | Unrecognized setting. Check the key spelling and table. |
| `PARSE_LINE` | The line has no recognized form. Check its prefix or message time and speaker. If it looks right, type its spaces again. |
| `PARSE_OPTION` | The option has an invalid tag. Use ok, x or a valid pin tag. |
| `PARSE_OPTION_LABEL_EMPTY` | The answer has no label. Add visible words before the arrow. |
| `PARSE_OPTION_ORPHAN` | The option has no prompt. Put it directly after a prompt or its options. |
| `PARSE_PIN` | The pin is incomplete. Supply its ID, title and description. |
| `PARSE_QUOTE_UNBALANCED` | A quote has no partner. Close the quoted text. |
| `PARSE_TEXT_BOM` | An invisible mark stands before the first line. Save the file as UTF-8, not as UTF-8 with BOM. |
| `PARSE_TEXT_CONTROL` | Control character in text. Remove it from the source. |
| `PARSE_TEXT_CRLF` | Windows line endings detected. Save with LF line endings. |
| `PARSE_TEXT_LINE_LENGTH` | Line is too long. Split it into lines of at most 4,000 characters. |
| `PARSE_TEXT_NFC` | A letter and its accent are stored as two characters here. Delete the letter and type it again. |
| `PARSE_TEXT_TAB` | Tab in script. Replace it with spaces. |
| `PARSE_TEXT_UTF8` | Invalid UTF-8. Re-export from the original text using UTF-8. |
| `PARSE_TEXT_ZERO_WIDTH` | Invisible formatting character. Delete the stray zero-width character. |
| `PARSE_TIME` | Invalid time. Use 24-hour HH:mm. |
| `PARSE_TOML` | Malformed TOML. Check brackets, quotes and values at this location. |
| `PARSE_VALUE_INVALID` | Wrong value type. Follow the field format in the title template. |
| `SEMANTIC_APP_UNKNOWN` | An app ID is undeclared. Add the app or correct the reference. |
| `SEMANTIC_ART_UNBOUND` | The art note has no nearby target. Put it within three items after a media message or pin in the same context. |
| `SEMANTIC_BATTERY_RANGE` | Battery is out of range. Use a percentage from 0 to 100. |
| `SEMANTIC_BRANCH_FUTURE_FLAG` | The condition depends on a flag set later. Move the choice that sets it ahead of this branch. |
| `SEMANTIC_BRANCH_SPLIT_CHOICE` | A choice spans a branch boundary. Keep the prompt and every option in the same branch or move them all outside it. |
| `SEMANTIC_BRANCH_UNSATISFIABLE` | One branch both requires and excludes a flag. Remove one condition. |
| `SEMANTIC_CARD_DUPLICATE` | A card number repeats in its series. Give each card a unique number. |
| `SEMANTIC_CARD_GAP` | A card number is out of sequence. Count from one without gaps. |
| `SEMANTIC_CAST_ME` | The player is missing or repeated. Mark exactly one contact as ME. |
| `SEMANTIC_CHOICE_NO_RIGHT` | The question repeats until correct. Give it at least one right answer. |
| `SEMANTIC_CLOCK_BACK` | Time moves backwards. Check the order and day of both messages. |
| `SEMANTIC_CONTACT_NAME` | Blank contact name. Give the speaker a visible name. |
| `SEMANTIC_CONTACT_UNKNOWN` | A thread names an absent member. Add the contact or correct the member ID. |
| `SEMANTIC_CONTEXT_LEAK` | A thread heading inside a branch also affects later lines. Repeat the intended thread heading outside the branch. |
| `SEMANTIC_DUPLICATE_ALIAS` | Two contacts share a speaker name. Choose distinct names and aliases. |
| `SEMANTIC_DUPLICATE_ID` | An identifier is repeated. Give each entry a distinct ID. |
| `SEMANTIC_EMOJI_VERSION` | Newer emoji may appear blank. Choose an older equivalent or include a fallback. |
| `SEMANTIC_EPISODE_GAP` | The script number and season order disagree. Check both episode numbers. |
| `SEMANTIC_EPISODE_NO_ENDING` | The episode has no closing notification. End it with a ! line. |
| `SEMANTIC_EPISODE_SEQUENCE` | Episode numbers skip or repeat. Number each season consecutively from 1. |
| `SEMANTIC_FLAG_NEVER_SET` | No option sets this flag by the current episode. Set it in an earlier choice or correct its spelling. |
| `SEMANTIC_LEXICON_KEY_UNKNOWN` | Unknown lexicon key. Use an existing interface text key. |
| `SEMANTIC_MEDIA_TAG_UNKNOWN` | The bracketed media tag has no supported form. Use photo, screenshot, scan, video loop, location pin, voice note or forwarded. |
| `SEMANTIC_METER_RANGE` | The meter starts outside its limits. Put its start between the minimum and maximum. |
| `SEMANTIC_PACING_RANGE` | Pacing multiplier is out of range. Check the title pacing limits. |
| `SEMANTIC_PARTIAL_HAS_FLAG` | Remove story flags from a near miss that allows another try. |
| `SEMANTIC_PATTERN_INVALID` | Invalid event pattern. Check the regular expression and close its groups. |
| `SEMANTIC_PIN_DUPLICATE` | The season defines this pin ID twice. Give each pin a distinct ID. |
| `SEMANTIC_PIN_UNDEFINED` | The choice refers to a pin the player has not seen. Define the pin earlier or correct its ID. |
| `SEMANTIC_PROOF_ANCHOR_MISSING` | The proof has no target. Place its message before the prompt in the same thread. |
| `SEMANTIC_SCRIPT_MISSING` | A listed script is absent. Restore it or correct its filename. |
| `SEMANTIC_SCRIPT_UNLISTED` | A script has no episode entry. List it in its season or move it outside the title. |
| `SEMANTIC_SPEAKER_NOT_IN_THREAD` | The speaker is outside this one-to-one chat. Check the preceding thread heading. |
| `SEMANTIC_SPEAKER_UNDECLARED` | The message speaker is absent from the cast. Add the contact or correct the name or alias. |
| `SEMANTIC_THREAD_COLLISION` | Two headings produce the same thread ID. Rename one heading or use distinct declared IDs. |
| `SEMANTIC_THREAD_PREFIX_UNKNOWN` | Unknown channel prefix. Use a prefix declared by the title. |
| `SEMANTIC_THREAD_UNDECLARED` | The heading names an undeclared thread. Add a matching thread to the cast. |
| `SEMANTIC_TOKEN_UNKNOWN` | Unknown phone token. Check the token name against the supported list. |
| `SEMANTIC_TOOL_EMPTY` | A tool label is blank. Write a visible label. |
| `SEMANTIC_TYPING_RANGE` | Invalid typing speed or delay. Use a positive speed and ordered delays. |
| `SEMANTIC_VOICE_NO_TRANSCRIPT` | The voice note is missing an accessible transcript. Add a fully quoted message from the same speaker at the same time. |
