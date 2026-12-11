package com.takakoi.app.ledger

import com.takakoi.app.core.Bank
import com.takakoi.app.core.TxnKind
import kotlin.math.abs

private fun Work.effect() = if (debit) -t.amount else t.amount

/**
 * Makes each account's entries add up to the bank's own balances. Between two balance checkpoints:
 * one USD entry takes the real taka drop; an unexplained credit that matches a one-sided own transfer becomes
 * its receiving side; a small extra drop on a debit becomes a linked fee; anything else becomes an Unmatched
 * row, shown but left out of totals.
 */
internal fun reconcile(work: MutableList<Work>) {
    val mains = work.withIndex().filter { it.value.p != null }
        .sortedWith(compareBy({ it.value.t.occurredAt }, { it.value.t.id }))
        .groupBy { it.value.t.accountId }

    // Fee rows hang off their parent; worked out once, not at every checkpoint.
    val children = work.filter { it.p == null }.groupBy { it.t.parentTxnId }
    for ((_, entries) in mains) {
        var prev: Long? = null
        val pending = ArrayList<IndexedValue<Work>>()
        for ((k, e) in entries.withIndex()) {
            pending += e
            val bal = e.value.t.balanceAfter ?: continue
            // Banks send a batch of SMS that all show the balance after the whole batch (StanChart 1.96 + 13.04 → 102.79).
            val next = entries.getOrNull(k + 1)?.value?.t
            if (next != null && next.balanceAfter == bal && next.occurredAt - e.value.t.occurredAt <= 2 * MINUTE) continue
            if (prev != null) settle(work, children, pending, bal - prev)
            prev = bal
            pending.clear()
        }
    }
}

/**
 * A text sent from a spoofed sender name can copy a bank's wording but not its balance. When an SMS fits neither the
 * balance before it nor the one after, and the next SMS carries straight on from the one before, the bank never saw it.
 * ponytail: catches made-up balances only, and only once the next real SMS arrives; a faker who knows your exact balance gets through.
 */
internal fun flagFakes(work: MutableList<Work>) {
    val children = work.filter { it.p == null }.groupBy { it.t.parentTxnId }
    fun Work.total() = effect() + (children[t.id]?.sumOf { it.effect() } ?: 0)
    val chains = work.withIndex().filter { it.value.p != null && it.value.t.balanceAfter != null }
        .sortedWith(compareBy({ it.value.t.occurredAt }, { it.value.t.id }))
        .groupBy { it.value.t.accountId }
    for ((_, e) in chains) for (k in 1 until e.size - 1) {
        val (a, b, c) = Triple(e[k - 1].value, e[k].value, e[k + 1].value)
        val tolerance = if (b.bank == Bank.CITY) 100 else 0
        fun fits(from: Work, to: Work) = abs(to.t.balanceAfter!! - from.t.balanceAfter!! - to.total()) <= tolerance
        if (!fits(a, b) && !fits(b, c) && fits(a, c)) {
            val i = e[k].index
            work[i] = b.copy(t = b.t.copy(kind = TxnKind.FAKE, excluded = true, balanceAfter = null, transferGroupId = null), p = null)
            children[b.t.id]?.forEach { ch -> val j = work.indexOf(ch); work[j] = ch.copy(t = ch.t.copy(excluded = true)) }
        }
    }
}

private fun settle(work: MutableList<Work>, children: Map<String?, List<Work>>, pending: List<IndexedValue<Work>>, change: Long) {
    fun Work.total() = effect() + (children[t.id]?.sumOf { it.effect() } ?: 0)
    val usd = pending.filter { it.value.t.originalCurrency == "USD" }.singleOrNull()
    val drop = -(change - pending.filter { it != usd }.sumOf { it.value.total() })
    // The real taka cost replaces the estimate only when it is near it; otherwise something else moved the balance too.
    val takeUsd = usd != null && drop > 0 && abs(drop - usd.value.t.amount) <= usd.value.t.amount / 4
    val gap = if (takeUsd) 0 else -drop - (usd?.value?.total() ?: 0)
    val last = pending.last().value
    val tolerance = if (last.bank == Bank.CITY) 100 else 0 // City states whole taka: amount and balance each round
    when {
        takeUsd -> {
            val (i, w) = usd!!
            work[i] = w.copy(t = w.t.copy(amount = drop, estimated = false))
        }
        abs(gap) <= tolerance -> Unit
        gap > 0 && inferTransferIn(work, last, gap) -> Unit
        gap < 0 && last.debit && -gap <= maxOf(5000L, last.t.amount * 5 / 100) ->
            work += Work(feeRow(last.t, -gap, "${last.t.id}#hfee"), null, last.bank, true)
        else -> work += Work(
            last.t.copy(
                id = "${last.t.id}#gap", smsKey = null, kind = TxnKind.UNMATCHED, amount = abs(gap), originalAmount = null,
                originalCurrency = null, estimated = false, balanceAfter = null, title = "Balance changed without an SMS", merchant = null,
                transferGroupId = null, parentTxnId = last.t.id, excluded = true, reversed = false, smsBody = null, outflow = gap < 0,
            ),
            null, last.bank, gap < 0,
        )
    }
}

/** An own transfer sent with no SMS from the receiving side (bank → own wallet) shows up here as unexplained money in. */
private fun inferTransferIn(work: MutableList<Work>, checkpoint: Work, gap: Long): Boolean {
    val here = checkpoint.t
    val received = work.filter { it.t.kind == TxnKind.TRANSFER_IN }.mapNotNull { it.t.transferGroupId }.toSet()
    val out = work.filter { w ->
        val p = w.p ?: return@filter false
        val t = w.t
        // A send that names a wallet ("bKash ••1392") can only land in that wallet's account.
        val wallet = Bank.entries.firstOrNull { it.kind == com.takakoi.app.core.AccountKind.WALLET && p.counterparty?.startsWith(it.label, ignoreCase = true) == true }
        val target = wallet == null || here.accountId == accountIdOf(wallet, null)
        t.kind == TxnKind.TRANSFER_OUT && p.ownTarget && t.transferGroupId !in received && t.accountId != here.accountId && target &&
            t.occurredAt - here.occurredAt <= 30 * MINUTE && here.occurredAt - t.occurredAt <= 48 * HOUR_MS && abs(t.amount - gap) <= 2000
    }.maxByOrNull { it.t.occurredAt } ?: return false
    work += Work(
        out.t.copy(
            id = "${out.t.id}#in", accountId = here.accountId, smsKey = null, kind = TxnKind.TRANSFER_IN, amount = gap,
            balanceAfter = null, occurredAt = out.t.occurredAt, merchant = null, parentTxnId = null, smsBody = null, outflow = false,
        ),
        null, checkpoint.bank, false,
    )
    return true
}
