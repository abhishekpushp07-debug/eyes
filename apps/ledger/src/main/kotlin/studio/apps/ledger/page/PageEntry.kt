package studio.apps.ledger.page

import studio.engine.vm.Input

/** Keep one entry for the lifetime of a pending page, including the signing gesture. */
internal class PageEntry(
    val bank: WordBank,
    val draft: FillState,
    val commit: CommitPage,
) {
    val words: List<String?> get() = commit.signed ?: draft.values
}

internal fun LedgerPage.openEntry(
    unknownToken: String?,
    restored: List<String?>,
    dispatch: (Input.Fill) -> Unit,
): PageEntry? {
    val chips = chipBank(unknownToken) ?: return null
    val draft = FillState(chips, blanks, restored)
    // The display order may differ from the original, seeded pack order.
    val commit =
        CommitPage(draft) { words ->
            dispatch(Input.Fill(number, words.map(bank::indexOf)))
        }
    return PageEntry(chips, draft, commit)
}
