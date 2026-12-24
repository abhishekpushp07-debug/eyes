# Arrival cues

Each cell gives the sound followed by the vibration. A dash means quiet. The two-note chime belongs to reminders.
The second message tone distinguishes group activity when the player is away from that conversation.

| Arrival | In the open conversation | Elsewhere on the phone | Locked |
| --- | --- | --- | --- |
| Direct message | Tick / — | Notify / Soft | Notify / Long soft |
| Group message | Tick / — | Group / Soft | Group / Long soft |
| Reminder | Chime / Pair | Chime / Pair | Chime / Pair |
| Missed call | Missed / Knock | Missed / Knock | Missed / Knock |
| Dialing | Dial / — | Dial / — | Dial / — |
| Ended call | End / Soft | End / Soft | End / Soft |
| App | Tick / — | App / Soft | App / Long soft |
| Group removal | Thud / Thud | Thud / Thud | Thud / Thud |
| Burst line | Tick / — | Tick / — | Tick / — |

A title may replace one cell. Device settings apply last. Vibrate mode removes all sounds and keeps the selected
vibration. Silent mode suppresses both. Test the balance at ordinary listening volume on a phone before approval.

Use the same key in the phone profile’s sound and haptic sets. For example, `notice.direct.locked=ui.reminder`
in the sound set and `notice.direct.locked=pair` in the haptic set give a locked direct message the reminder
pattern. A blank value silences that channel. An omitted or unknown value preserves its default.
Keys combine `notice`, the event name and `focused`, `elsewhere` or `locked` with dots. The event names are
`direct`, `group`, `reminder`, `missed_call`, `dialing`, `call_ended`, `app`, `removal` and `burst`.
The haptic names are `soft`, `long_soft`, `pair`, `knock` and `thud`.

The [phone adapter](../ui/phone/src/main/kotlin/studio/ui/phone/notify/NotificationHaptics.kt) resolves
Tick to `ui.receive`, Group to `ui.receive.other`, Notify and App to `ui.notify`, Chime to `ui.reminder`,
Missed, Dial and End to `ui.call`, and Thud to `ui.removed`. The title can replace a cell before lookup.
The [vibration guide](haptics.md) lists the exact patterns. Sound balance and physical feel need a phone.

## Conversation controls

| Event | Sound | Haptic |
| --- | --- | --- |
| Send | `ui.send` | `confirm` |
| Receive in focus | `ui.receive` | — |
| Save a pin | `ui.pin` | `confirm` |
| Choose a reply | — | `tick` |
| Arm a swipe | — | `tick` |
| Select by long press | — | `tick` |

The phone profile selects the sound and haptic sets. An item binding replaces both defaults for its event, including an explicitly quiet channel. Only the active conversation requests the in-focus receive token. Background notifications own their own playback. Receipts and idle reminders are silent. Evidence outcomes belong to the evidence controls.
