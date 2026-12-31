from after import *
run = runner(); R = 'cdcc2c607'; O = f'{E}/query/VisibleToolOptions.kt'; add = patch(f'{OUT}/patches2/P70.06.patch')
edit = [(O, '''    option !in
        frame.view.raw.pending
            .attempt(prompt.index)
            .tried && namedInput(frame, prompt, option) != null''', '    namedInput(frame, prompt, option) != null')]
run.step('P70.06', 'PATCH the way out after his last paper', R, ':engine', ['RoomWayOutTest', 'VisibleToolOptionsTest'], add, GREEN)
run.step('P70.06', 'PATCH and BREAK X1', R, ':engine', ['RoomWayOutTest', 'VisibleToolOptionsTest'], lambda: add() or proof.broken('P70.06', 'X1', edit), RED)
proof.clean()
