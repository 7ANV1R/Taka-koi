package com.takakoi.app.ledger

import com.takakoi.app.core.AccountKind
import com.takakoi.app.core.Bank
import com.takakoi.app.core.Channel
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.TxnKind
import kotlin.math.abs

private val NOT_REFUNDS = setOf(Channel.RECEIVED, Channel.CARD_PAYMENT, Channel.CASH_IN)
private const val MAX_GAP = 2000L // Tk 20
private const val WINDOW = 48 * HOUR_MS

private fun Work.isOutCandidate() = p != null && debit && p.channel == Channel.TRANSFER && (p.counterparty == null || p.ownTarget) && t.kind == TxnKind.EXPENSE && !t.reversed
private fun Work.isInCandidate() = p != null && !debit && (p.channel == Channel.DEPOSIT || p.channel == Channel.CARD_PAYMENT) && t.kind == TxnKind.INCOME && !t.reversed
private fun Work.accountName() = bank.label

/** Joins own-account transfers. Manual links first, then closest-in-time auto pairs, then one-sided own transfers. */
internal fun linkTransfers(work: MutableList<Work>, edits: Map<String, TxnEdit>) {
    val unlinked = edits.values.filter { it.unlinked }.map { it.txnId }.toSet()
    val index = work.withIndex().associate { it.value.t.id to it.index }
    val linked = HashSet<String>()

    fun link(di: Int, ci: Int) {
        val d = work[di]; val c = work[ci]
        val gap = d.t.amount - c.t.amount
        val title = "${d.accountName()} → ${c.accountName()}"
        var dAmt = d.t.amount; var cAmt = c.t.amount
        when {
            abs(gap) < 100 && d.bank == Bank.CITY -> dAmt = cAmt // City rounds to whole taka; trust the exact side
            abs(gap) < 100 && c.bank == Bank.CITY -> cAmt = dAmt
            gap > 0 -> { dAmt = cAmt; work += Work(feeRow(d.t, gap, "${d.t.id}#xfee"), null, d.bank, true) }
        }
        work[di] = d.copy(t = d.t.copy(kind = TxnKind.TRANSFER_OUT, amount = dAmt, transferGroupId = d.t.id, title = title))
        work[ci] = c.copy(t = c.t.copy(kind = TxnKind.TRANSFER_IN, amount = cAmt, transferGroupId = d.t.id, title = title))
        linked += d.t.id; linked += c.t.id
    }

    for (e in edits.values) {
        val a = index[e.txnId] ?: continue
        val b = index[e.linkWith ?: continue] ?: continue
        if (e.txnId in linked || e.linkWith in linked || e.txnId in unlinked || e.linkWith in unlinked) continue
        if (work[a].debit && !work[b].debit) link(a, b) else if (!work[a].debit && work[b].debit) link(b, a)
    }

    val outs = work.indices.filter { work[it].isOutCandidate() && work[it].t.id !in unlinked && work[it].t.id !in linked }
    val ins = work.indices.filter { work[it].isInCandidate() && work[it].t.id !in unlinked && work[it].t.id !in linked }
    val pairs = outs.flatMap { d -> ins.map { c -> d to c } }.filter { (d, c) ->
        val a = work[d].t; val b = work[c].t
        a.accountId != b.accountId && abs(a.amount - b.amount) <= MAX_GAP && abs(a.occurredAt - b.occurredAt) <= WINDOW
    }.sortedWith(compareBy(
        { (d, c) -> abs(work[d].t.occurredAt - work[c].t.occurredAt) },
        { (d, c) -> abs(work[d].t.amount - work[c].t.amount) },
        { (d, _) -> work[d].t.id }, { (_, c) -> work[c].t.id },
    ))
    // ponytail: O(outs × ins) pairing; a few hundred transfers a year keeps this in microseconds. Sort by time and window it if that grows.
    for ((d, c) in pairs) if (work[d].t.id !in linked && work[c].t.id !in linked) link(d, c)

    for (i in outs) {
        val w = work[i]
        if (w.t.id in linked || w.p?.ownTarget != true) continue
        work[i] = w.copy(t = w.t.copy(kind = TxnKind.TRANSFER_OUT, transferGroupId = w.t.id, title = "${w.accountName()} → ${w.p.counterparty ?: "own account"}"))
    }

    // A card bill paid from an account we get no SMS for: still a transfer, never income (the swipes already counted).
    for (i in work.indices) {
        val w = work[i]
        if (w.t.id in linked || w.p?.channel != Channel.CARD_PAYMENT || w.t.reversed) continue
        work[i] = w.copy(t = w.t.copy(kind = TxnKind.TRANSFER_IN, transferGroupId = w.t.id, title = "Card bill payment"))
    }
}

/** Same account, a debit then a credit of the same amount within 30 min: the bank took it back. Both stay visible, neither counts. */
internal fun markReversals(work: MutableList<Work>, edits: Map<String, TxnEdit>) {
    val unlinked = edits.values.filter { it.unlinked }.map { it.txnId }.toSet()
    val used = HashSet<Int>()
    val debits = work.indices.filter { work[it].p != null && work[it].debit && work[it].t.id !in unlinked }.sortedBy { work[it].t.occurredAt }
    for (d in debits) {
        val a = work[d].t
        val refunds = setOf(a.amount, a.amount + (work[d].p?.fee ?: 0)) // City's refund returns the fee too
        val c = work.indices.filter { i ->
            val b = work[i]
            // Money you add (card bill paid, wallet topped up) is never the bank taking a payment back.
            i !in used && b.p != null && !b.debit && b.p.channel !in NOT_REFUNDS && !(b.bank.kind == AccountKind.WALLET && b.p.channel == Channel.DEPOSIT) &&
                b.t.id !in unlinked &&
                b.t.accountId == a.accountId && b.t.amount in refunds &&
                b.t.occurredAt >= a.occurredAt && b.t.occurredAt - a.occurredAt <= 30 * MINUTE
        }.minByOrNull { work[it].t.occurredAt } ?: continue
        used += d; used += c
        work[d] = work[d].copy(t = a.copy(reversed = true))
        work[c] = work[c].copy(t = work[c].t.copy(reversed = true))
        for (i in work.indices) if (work[i].t.parentTxnId == a.id) work[i] = work[i].copy(t = work[i].t.copy(reversed = true))
    }
}
