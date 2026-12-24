# P16.20 live list behaviour

This synthetic test depends on the list11 adapter and the C10 session and read implementations. A real two-thread session publishes an earlier row, then a group arrival. A semantic row tap opens the group, VisitViewport reports the displayed item and trackReadExposure sends the read acknowledgement. The test checks the unread boundary at 299 and 300 ms, then returns to the list and checks the first conversation remains unread. This focused case does not emulate a system shade or persist through a process restart.
