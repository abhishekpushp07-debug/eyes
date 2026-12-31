from after import *
run = runner(); R = 'e410340cd'; C = 'apps/chat/src/main/kotlin/studio/apps/chat'
breaks(run, 'P53.18', R, ':apps:chat', ['WatchReceiptsTest', 'OpenedBadgeShotsTest', 'SignSessionTest', 'WatchedRoadTest'],
    ('X1 the ring stands only when every unread message was opened elsewhere', [(f'{C}/list/ThreadRow.kt', '.unreadBadge(data.opened > ZERO, palette)', '.unreadBadge(data.opened == data.unread, palette)')]),
    ('X2 the page opens with grey ticks and turns them a moment later', [(f'{C}/live/DirectorReceipts.kt', 'if (enabled) playback.ticksNow(thread) else DirectorState()', 'DirectorState()')]))
proof.clean()
