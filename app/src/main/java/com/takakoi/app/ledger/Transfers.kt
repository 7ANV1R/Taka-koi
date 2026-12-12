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
        // Two accounts at one bank: the bank once, then each account's number.
        val title = if (d.bank == c.bank) "${d.accountName()} ••${d.t.accountId.substringAfter(':')} → ••${c.t.accountId.substringAfter(':')}"
        else "${d.accountName()} → ${c.accountName()}"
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
    // Only credits inside each send's ±48 h window are looked at, so years of SMS stay linear.
    val insByTime = ins.sortedBy { work[it].t.occurredAt }
    val inTimes = LongArray(insByTime.size) { work[insByTime[it]].t.occurredAt }
    val pairs = ArrayList<Pair<Int, Int>>()
    for (d in outs) {
        val a = work[d].t
        var k = firstAtOrAfter(inTimes, a.occurredAt - WINDOW)
        while (k < inTimes.size && inTimes[k] <= a.occurredAt + WINDOW) {
            val c = insByTime[k++]
            val b = work[c].t
            if (a.accountId != b.accountId && abs(a.amount - b.amount) <= MAX_GAP) pairs += d to c
        }
    }
    pairs.sortWith(compareBy(
        { (d, c) -> abs(work[d].t.occurredAt - work[c].t.occurredAt) },
        { (d, c) -> abs(work[d].t.amount - work[c].t.amount) },
        { (d, _) -> work[d].t.id }, { (_, c) -> work[c].t.id },
    ))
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
    // Money you add (card bill paid, wallet topped up) is never the bank taking a payment back.
    val credits = work.indices.filter { i ->
        val b = work[i]
        b.p != null && !b.debit && b.p.channel !in NOT_REFUNDS && !(b.bank.kind == AccountKind.WALLET && b.p.channel == Channel.DEPOSIT) && b.t.id !in unlinked
    }.sortedBy { work[it].t.occurredAt }.groupBy { work[it].t.accountId }
    val times = credits.mapValues { (_, l) -> LongArray(l.size) { work[l[it]].t.occurredAt } }
    val children = work.indices.filter { work[it].t.parentTxnId != null }.groupBy { work[it].t.parentTxnId }
    for (d in debits) {
        val a = work[d].t
        val refunds = setOf(a.amount, a.amount + (work[d].p?.fee ?: 0)) // City's refund returns the fee too
        val list = credits[a.accountId] ?: continue
        val ts = times.getValue(a.accountId)
        var k = firstAtOrAfter(ts, a.occurredAt)
        var c = -1
        while (k < ts.size && ts[k] - a.occurredAt <= 30 * MINUTE) {
            val i = list[k++]
            if (i !in used && work[i].t.amount in refunds) { c = i; break }
        }
        if (c < 0) continue
        used += d; used += c
        work[d] = work[d].copy(t = a.copy(reversed = true))
        work[c] = work[c].copy(t = work[c].t.copy(reversed = true))
        children[a.id]?.forEach { i -> work[i] = work[i].copy(t = work[i].t.copy(reversed = true)) }
    }
}

/** Index of the first time >= [t] in a sorted array. */
internal fun firstAtOrAfter(sorted: LongArray, t: Long): Int {
    var lo = 0; var hi = sorted.size
    while (lo < hi) { val mid = (lo + hi) ushr 1; if (sorted[mid] < t) lo = mid + 1 else hi = mid }
    return lo
}
