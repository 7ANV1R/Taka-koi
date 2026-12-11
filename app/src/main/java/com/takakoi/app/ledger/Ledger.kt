package com.takakoi.app.ledger

import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.Bank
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

internal fun accountIdOf(bank: Bank, mask: String?) = if (bank.kind == AccountKind.CREDIT_CARD) "$bank:${mask ?: "card"}" else "$bank:main"

/**
 * Rebuilds every account and entry from all raw SMS plus the owner's edits. Pure and deterministic.
 * ponytail: full rebuild on every sync, O(n) over all SMS; fine for years of SMS (thousands). Go incremental per account if it ever shows up in a profile.
 */
fun buildLedger(raws: List<RawSms>, edits: Map<String, TxnEdit>, usdRatePoisha: Long = 13000, owner: Owner = Owner()): Ledger {
    val sorted = dedupe(raws.sortedWith(compareBy<RawSms>({ it.date }, { it.key })))
    val parsed = sorted.mapNotNull { r -> Bank.of(r.sender)?.let { Triple(r, it, runCatching { parse(r.sender, r.body, owner) }.getOrDefault(ParsedSms.Ignore)) } }
    val otps = parsed.filter { it.second == Bank.CITY && it.third is ParsedSms.Otp }
    val usedOtps = HashSet<String>()

    val work = ArrayList<Work>()
    for ((r, bank, p) in parsed) {
        if (p !is ParsedSms.Txn) continue
        var tx = p
        if (bank == Bank.CITY && tx.debit && (tx.channel == Channel.TRANSFER || tx.channel == Channel.PURCHASE)) {
            val net = tx.amount - tx.fee
            val otp = otps.lastOrNull { (o, _, op) ->
                op as ParsedSms.Otp
                o.key !in usedOtps && o.date <= r.date && r.date - o.date <= 10 * MINUTE &&
                    (abs(op.amount - tx.amount) < 100 || abs(op.amount - net) < 100) // City rounds to whole taka
            }
            if (otp != null) {
                usedOtps += otp.first.key
                val merchant = (otp.third as ParsedSms.Otp).merchant
                // Topping up a mobile wallet from Citytouch is always the owner's own wallet (owner's rule).
                val wallet = Bank.entries.firstOrNull { it.kind == AccountKind.WALLET && merchant.equals(it.label, ignoreCase = true) }
                tx = if (wallet != null) tx.copy(counterparty = wallet.label, ownTarget = true)
                else tx.copy(merchant = merchant, channel = if (tx.channel == Channel.TRANSFER) Channel.PAYMENT else tx.channel)
            }
        }
        work += baseRows(r, bank, tx, usdRatePoisha)
    }

    markReversals(work, edits)
    linkTransfers(work, edits)
    reconcile(work)

    val finished = work.map { w ->
        val t = w.t.copy(categoryId = categorize(w))
        val e = edits[t.id] ?: return@map t
        t.copy(title = e.title ?: t.title, categoryId = e.categoryId ?: t.categoryId, excluded = e.excluded ?: t.excluded)
    }.sortedWith(compareBy({ it.occurredAt }, { it.id }))

    val bills = parsed.mapNotNull { (r, _, p) -> (p as? ParsedSms.CardBill)?.let { r.date to it } }
    return Ledger(accounts(work, bills), finished)
}

private fun baseRows(r: RawSms, bank: Bank, tx: ParsedSms.Txn, usdRate: Long): List<Work> {
    val usd = tx.currency == "USD"
    val main = LedgerTxn(
        id = r.key,
        accountId = accountIdOf(bank, tx.mask),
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
    Channel.TRANSFER -> "Online Transfer"
    Channel.CARD_PAYMENT -> "Card Bill Payment"
    Channel.BANK_CHARGE -> "Bank Charge"
    Channel.PURCHASE -> "Card Purchase"
    Channel.PAYMENT -> if (tx.debit) "Payment" else "Credit"
    Channel.RECEIVED -> "Received"
    Channel.LOAN -> "Loan EMI"
    Channel.DPS -> "DPS Closed"
}

private fun accounts(work: List<Work>, bills: List<Pair<Long, ParsedSms.CardBill>>): List<LedgerAccount> =
    work.filter { it.p != null }.groupBy { it.t.accountId }.map { (id, ws) ->
        val bank = ws.first().bank
        val mask = ws.mapNotNull { it.p?.mask }.lastOrNull()
        val last = ws.filter { it.t.balanceAfter != null }.maxWithOrNull(compareBy({ it.t.occurredAt }, { it.t.id }))
        val (billAt, bill) = (if (bank.kind == AccountKind.CREDIT_CARD) bills.lastOrNull { it.second.mask == mask } else null) ?: (0L to null)
        // What's still owed: the statement's due minus card payments that arrived after it.
        val paid = ws.filter { it.p?.channel == Channel.CARD_PAYMENT && it.t.occurredAt > billAt }.sumOf { it.t.amount }
        val swiped = work.filter {
            it.t.accountId == id && it.t.occurredAt > billAt && !it.t.reversed && (it.t.kind == TxnKind.EXPENSE || it.t.kind == TxnKind.FEE)
        }.sumOf { it.t.amount }
        LedgerAccount(
            id = id, bank = bank, mask = mask,
            kind = bank.kind,
            name = bank.label,
            lastBalance = last?.t?.balanceAfter, lastBalanceAt = last?.t?.occurredAt,
            totalDue = bill?.let { maxOf(0, it.totalDue - paid) }, minDue = bill?.let { maxOf(0, it.minDue - paid) }, dueDate = bill?.dueDate,
            owed = bill?.let { maxOf(0, it.totalDue + swiped - paid) },
        )
    }.sortedBy { it.bank.ordinal }
