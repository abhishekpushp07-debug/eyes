# P16.08 header binding

The isolated overlay uses the existing SessionPhoneHost, threadHeader, ChatStrings and typing models. A cursor folds only delivered pills in the requested thread. A shorter history or a replaced prefix resets the fold. The cursor keeps a weak identity for the tail and does not retain the message history. Group and explicit presence labels therefore cannot read future VM state.

The optional shared TypingPresence lets a thread reuse its timeline indicator. If omitted, the binding consumes the matching selector's typing contact. The existing skin controls archive, SMS and anonymous displays. The adapter shows only explicit online and last-seen events. It does not supply an automatic presence linger or production screenshot evidence.

The scoped test uses the real session, a synthetic no-typing contact, fifty timestamped incoming messages and explicit online and seen events. Additional cases compare visible membership after additions, removals and prefix replacement and check that another contact's presence and unknown identities stay hidden.

## Verified scope

On public C10 revision 510acab9aae60d06d500b7d2b264c24e994f6c31 the named SessionHeaderTest suite passed all three tests in 49.505 seconds. The offline build took 3 minutes 13 seconds. The isolated overlay passed project ktlint and Detekt rules. The full project gate belongs to the integration checkout.
