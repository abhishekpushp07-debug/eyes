package studio.apps.ledger.page

/** Overrides can omit the unknown token. Never synthesize a chip with no corresponding VM index. */
internal fun LedgerPage.chipBank(unknownToken: String?): WordBank? {
    val entries = bank.distinct()
    val last = unknownToken?.takeIf { it in entries } ?: entries.lastOrNull() ?: return null
    return WordBank(entries, last)
}
