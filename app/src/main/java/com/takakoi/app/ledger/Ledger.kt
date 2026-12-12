package com.takakoi.app.ledger

import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.Bank
import com.takakoi.app.core.CardStatement
import com.takakoi.app.core.packStatements
import com.takakoi.app.core.Channel
import com.takakoi.app.core.Ledger
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.Owner
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import com.takakoi.app.parse.parse
import kotlin.math.abs

/** One entry while the ledger is built. [p] is null for derived rows (fees, gaps). [debit] = money left the account. */
internal data class Work(val t: LedgerTxn, val p: ParsedSms.Txn?, val bank: Bank, val debit: Boolean)

/** OTP texts that name a money move rather than a shop or biller. */
private val TRANSFER_WORDS = Regex("""transfer|npsb|beftn|rtgs|fund|card bill|credit card""", RegexOption.IGNORE_CASE)

/**
 * Which account an SMS belongs to. A bank whose SMS only ever name one account number (or none) is one account,
 * "$bank:main", so SMS without a number land there too. A bank whose SMS name two or more gets one account per
 * number; its SMS without a number go to the number seen most often. A number seen in only one SMS (a typo, a spoofed
 * text) doesn't make a new bank account. Cards are always "$bank:<number>".
 * ponytail: an unnumbered SMS at a bank with 2+ accounts is a guess (most-used account). Match by balance if that ever misplaces one.
 */
private fun accountIds(parsed: List<Triple<RawSms, Bank, ParsedSms>>): (Bank, String?) -> String {
    val seen = parsed.mapNotNull { (_, b, p) -> (p as? ParsedSms.Txn)?.mask?.let { b to it } }.groupingBy { it }.eachCount()
        .entries.filter { it.key.first.kind == AccountKind.CREDIT_CARD || it.value >= 2 }
        .sortedWith(compareBy({ -it.value }, { it.key.second })).groupBy({ it.key.first }, { it.key.second })
    return { bank, mask ->
        val masks = seen[bank].orEmpty()
        val key = when {
            bank.kind != AccountKind.CREDIT_CARD && masks.size <= 1 -> "main"
            mask != null && mask in masks -> mask
            else -> masks.firstOrNull() ?: "card"
        }
        "$bank:$key"
    }
}

/**
 * Rebuilds every account and entry from all raw SMS plus the owner's edits. Pure and deterministic.
 * ponytail: full rebuild on every sync, O(n) over all SMS; fine for years of SMS (thousands). Go incremental per account if it ever shows up in a profile.
 */
fun buildLedger(raws: List<RawSms>, edits: Map<String, TxnEdit>, usdRatePoisha: Long = 13000, owner: Owner = Owner()): Ledger {
    val sorted = dedupe(raws.sortedWith(compareBy<RawSms>({ it.date }, { it.key })))
    val parsed = sorted.mapNotNull { r -> Bank.of(r.sender)?.let { Triple(r, it, runCatching { parse(r.sender, r.body, owner) }.getOrDefault(ParsedSms.Ignore)) } }
    val otps = parsed.filter { it.second == Bank.CITY && it.third is ParsedSms.Otp }
    val usedOtps = HashSet<String>()
    val otpAt = LongArray(otps.size) { otps[it].first.date }
    val idOf = accountIds(parsed)

    val work = ArrayList<Work>()
    for ((r, bank, p) in parsed) {
        if (p !is ParsedSms.Txn) continue
        var tx = p
        if (bank == Bank.CITY && tx.debit && (tx.channel == Channel.TRANSFER || tx.channel == Channel.PURCHASE)) {
            val net = tx.amount - tx.fee
            // Newest unused OTP in the 10 minutes before this debit. Walk back from a binary search: a scan over every OTP was quadratic.
            var otp: Triple<RawSms, Bank, ParsedSms>? = null
            var k = firstAtOrAfter(otpAt, r.date + 1) - 1
            while (k >= 0 && r.date - otpAt[k] <= 10 * MINUTE) {
                val (o, _, op) = otps[k]; op as ParsedSms.Otp
                if (o.key !in usedOtps && (abs(op.amount - tx.amount) < 100 || abs(op.amount - net) < 100)) { otp = otps[k]; break } // City rounds to whole taka
                k--
            }
            if (otp != null) {
                usedOtps += otp.first.key
                val merchant = (otp.third as ParsedSms.Otp).merchant
                // Topping up a mobile wallet from Citytouch is always the owner's own wallet (owner's rule).
                val wallet = Bank.entries.firstOrNull { it.kind == AccountKind.WALLET && merchant.equals(it.label, ignoreCase = true) }
                tx = if (wallet != null) tx.copy(counterparty = wallet.label, ownTarget = true)
                else if (TRANSFER_WORDS.containsMatchIn(merchant)) tx // a fund transfer or card bill: may be your own move, let pairing decide
                else tx.copy(merchant = merchant, channel = if (tx.channel == Channel.TRANSFER) Channel.PAYMENT else tx.channel)
            }
        }
        work += baseRows(r, bank, tx, idOf(bank, tx.mask), usdRatePoisha)
    }

    flagFakes(work)
    markReversals(work, edits)
    linkTransfers(work, edits)
    reconcile(work)

    val finished = work.map { w ->
        val t = w.t.copy(categoryId = categorize(w))
        val e = edits[t.id] ?: return@map t
        t.copy(title = e.title ?: t.title, categoryId = e.categoryId ?: t.categoryId, excluded = e.excluded ?: t.excluded)
    }.sortedWith(compareBy({ it.occurredAt }, { it.id }))

    val bills = parsed.mapNotNull { (r, _, p) -> (p as? ParsedSms.CardBill)?.let { r.date to it } }
    val balances = parsed.mapNotNull { (r, bank, p) -> (p as? ParsedSms.BalanceOnly)?.let { Triple(idOf(bank, null), r.date, it.balance) } }
    return Ledger(accounts(work, bills, balances), finished)
}

private fun baseRows(r: RawSms, bank: Bank, tx: ParsedSms.Txn, accountId: String, usdRate: Long): List<Work> {
    val usd = tx.currency == "USD"
    val main = LedgerTxn(
        id = r.key,
        accountId = accountId,
        smsKey = r.key,
        kind = if (tx.debit) TxnKind.EXPENSE else TxnKind.INCOME,
        amount = when {
            usd -> tx.amount * usdRate / 100
            bank == Bank.CITY -> tx.amount - tx.fee // City's withdrawal includes the stated fee
            else -> tx.amount
        },
        originalAmount = if (usd) tx.amount else null,
        originalCurrency = if (usd) "USD" else null,
        estimated = usd,
        balanceAfter = tx.balanceAfter,
        occurredAt = r.date,
        title = tx.merchant ?: tx.counterparty ?: label(tx),
        merchant = tx.merchant,
        categoryId = null,
        transferGroupId = null,
        parentTxnId = null,
        excluded = tx.channel == Channel.DPS,
        reversed = false,
        smsBody = r.body,
        outflow = tx.debit,
    )
    val rows = mutableListOf(Work(main, tx, bank, tx.debit))
    if (tx.fee > 0) rows += Work(feeRow(main, tx.fee, "${main.id}#fee"), null, bank, true)
    return rows
}

internal fun feeRow(parent: LedgerTxn, amount: Long, id: String) = parent.copy(
    id = id, smsKey = null, kind = TxnKind.FEE, amount = amount, originalAmount = null, originalCurrency = null,
    estimated = false, balanceAfter = null, title = "Fee · ${parent.title}", merchant = null, categoryId = null,
    transferGroupId = null, parentTxnId = parent.id, excluded = false, reversed = false, smsBody = null, outflow = true,
)

private fun label(tx: ParsedSms.Txn) = when (tx.channel) {
    Channel.ATM -> "ATM Withdrawal"
    Channel.DEPOSIT -> "Deposit"
    Channel.CASH_IN -> "Cash In"
    Channel.TRANSFER -> "Online Transfer"
    Channel.CARD_PAYMENT -> "Card Bill Payment"
    Channel.BANK_CHARGE -> "Bank Charge"
    Channel.PURCHASE -> "Card Purchase"
    Channel.PAYMENT -> if (tx.debit) "Payment" else "Credit"
    Channel.RECEIVED -> "Received"
    Channel.LOAN -> "Loan EMI"
    Channel.DPS -> "DPS Closed"
}

/**
 * The latest balance an SMS stated (a transaction's or a "Balance is" message), moved by every real money
 * movement after it whose SMS carried no balance. Refunds and owner-excluded rows still moved money, so they count here.
 */
private fun currentBalance(id: String, work: List<Work>, balances: List<Triple<String, Long, Long>>): Pair<Long, Long>? {
    val fromTxn = work.filter { it.t.accountId == id && it.t.balanceAfter != null }.maxWithOrNull(compareBy({ it.t.occurredAt }, { it.t.id }))
        ?.let { it.t.occurredAt to it.t.balanceAfter!! }
    val fromMsg = balances.filter { it.first == id }.maxByOrNull { it.second }?.let { it.second to it.third }
    val (at, bal) = listOfNotNull(fromTxn, fromMsg).maxByOrNull { it.first } ?: return null
    val after = work.filter { w ->
        w.t.accountId == id && w.t.occurredAt > at && w.t.balanceAfter == null && w.t.kind != TxnKind.FAKE && (w.t.smsKey != null || w.t.parentTxnId != null)
    }
    val moved = after.sumOf { if (it.t.outflow) -it.t.amount else it.t.amount }
    return (after.maxOfOrNull { it.t.occurredAt } ?: at).coerceAtLeast(at) to bal + moved
}

private fun accounts(work: List<Work>, bills: List<Pair<Long, ParsedSms.CardBill>>, balances: List<Triple<String, Long, Long>>): List<LedgerAccount> {
    val groups = work.filter { it.p != null }.groupBy { it.t.accountId }
    val perBank = groups.values.groupingBy { it.first().bank }.eachCount()
    return groups.map { (id, ws) ->
        val bank = ws.first().bank
        val mask = ws.mapNotNull { it.p?.mask }.groupingBy { it }.eachCount().maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
        val now = currentBalance(id, work, balances)
        val mine = if (bank.kind == AccountKind.CREDIT_CARD) bills.filter { it.second.mask == mask } else emptyList()
        val (billAt, bill) = mine.lastOrNull() ?: (0L to null)
        // What's still owed: the statement's due minus card payments that arrived after it.
        val paid = ws.filter { it.p?.channel == Channel.CARD_PAYMENT && it.t.occurredAt > billAt }.sumOf { it.t.amount }
        val swiped = work.filter {
            it.t.accountId == id && it.t.occurredAt > billAt && !it.t.reversed && (it.t.kind == TxnKind.EXPENSE || it.t.kind == TxnKind.FEE)
        }.sumOf { it.t.amount }
        LedgerAccount(
            id = id, bank = bank, mask = mask,
            kind = bank.kind,
            // Two accounts at one bank need their numbers to tell apart, on every screen.
            name = if ((perBank[bank] ?: 0) > 1 && mask != null) "${bank.label} ••$mask" else bank.label,
            lastBalance = now?.second, lastBalanceAt = now?.first,
            totalDue = bill?.let { maxOf(0, it.totalDue - paid) }, minDue = bill?.let { maxOf(0, it.minDue - paid) }, dueDate = bill?.dueDate,
            owed = bill?.let { maxOf(0, it.totalDue + swiped - paid) },
            bills = packStatements(mine.map { (at, b) -> CardStatement(at, b.totalDue, b.minDue, b.dueDate) }),
        )
    }.sortedWith(compareBy({ it.bank.ordinal }, { it.mask }))
}
