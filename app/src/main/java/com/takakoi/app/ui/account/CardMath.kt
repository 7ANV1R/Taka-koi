package com.takakoi.app.ui.account

import com.takakoi.app.core.CardStatement
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnKind
import com.takakoi.app.ui.dayKey
import com.takakoi.app.ui.endMillis
import com.takakoi.app.ui.startMillis
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/**
 * One row of a card's bill table, newest first. [bill] null: spending not billed yet, or a calendar month when no bill SMS exists.
 * [spent] null: the oldest bill, whose spending started before the SMS history.
 */
data class CardCycle(val from: Long, val to: Long, val bill: CardStatement?, val spent: Long?, val paid: Long)

/** The same rules the ledger uses for what you owe: swipes and fees not refunded, and card payments that came by SMS. */
private fun LedgerTxn.isSwipe() = (kind == TxnKind.EXPENSE || kind == TxnKind.FEE) && !reversed
private fun LedgerTxn.isCardPayment() = kind == TxnKind.TRANSFER_IN && smsKey != null

/**
 * With bill SMS: first what you spent since the last bill, then one row per bill with the spending it covers
 * (since the bill before) and what you paid after it (until the next bill). Without: one row per calendar month.
 * ponytail: the bill SMS time stands in for the statement's closing date; a swipe in the hours between can land a row late.
 */
fun cardCycles(txns: List<LedgerTxn>, statements: List<CardStatement>): List<CardCycle> {
    fun spent(from: Long, to: Long) = txns.filter { it.isSwipe() && it.occurredAt > from && it.occurredAt <= to }.sumOf { it.amount }
    fun paid(from: Long, to: Long) = txns.filter { it.isCardPayment() && it.occurredAt > from && it.occurredAt <= to }.sumOf { it.amount }
    if (statements.isEmpty()) {
        return txns.map { YearMonth.from(dayKey(it.occurredAt)) }.distinct().sortedDescending().map { m ->
            val (from, to) = m.startMillis() - 1 to m.endMillis() - 1
            CardCycle(from, to, null, spent(from, to), paid(from, to))
        }
    }
    val s = statements.sortedBy { it.at }
    val open = CardCycle(s.last().at, Long.MAX_VALUE, null, spent(s.last().at, Long.MAX_VALUE), 0)
    val billed = s.indices.reversed().map { i ->
        val from = s.getOrNull(i - 1)?.at ?: Long.MIN_VALUE
        val next = s.getOrNull(i + 1)?.at ?: Long.MAX_VALUE
        CardCycle(from, s[i].at, s[i], if (i == 0) null else spent(from, s[i].at), paid(s[i].at, next))
    }
    return listOfNotNull(open.takeIf { (it.spent ?: 0) > 0 }) + billed
}

private val dueFmt = DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yy").toFormatter(Locale.ENGLISH)

/** The due date as the bank wrote it ("10-DEC-26"), or null if it isn't in that shape. */
fun dueDay(s: String): LocalDate? = runCatching { LocalDate.parse(s, dueFmt) }.getOrNull()
