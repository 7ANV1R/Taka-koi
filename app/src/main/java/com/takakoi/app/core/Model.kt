package com.takakoi.app.core

/** Every supported SMS sender. Adding one (Nagad, Rocket, …) is an entry here plus its parser; nothing else names a bank. */
enum class Bank(val senders: Set<String>, val label: String, val kind: AccountKind) {
    CITY(setOf("CITY BANK"), "City Bank", AccountKind.BANK),
    STANCHART(setOf("StanChartBD"), "StanChart", AccountKind.BANK),
    EBL(setOf("EBL"), "EBL Card", AccountKind.CREDIT_CARD),
    IBBL(setOf("IBBL", "IslamiBank"), "Islami Bank", AccountKind.BANK),
    BKASH(setOf("bKash"), "bKash", AccountKind.WALLET);

    companion object {
        val allSenders: Set<String> = entries.flatMap { it.senders }.toSet()
        fun of(sender: String?): Bank? = entries.firstOrNull { b -> b.senders.any { it.equals(sender?.trim(), ignoreCase = true) } }
    }
}

/** key = sha256("$sender|$date|$body") hex. */
data class RawSms(val key: String, val sender: String, val date: Long, val body: String)

/** CASH_IN = cash put in at a wallet agent: never the other side of a bank transfer. */
enum class Channel { PURCHASE, ATM, TRANSFER, DEPOSIT, CASH_IN, CARD_PAYMENT, BANK_CHARGE, PAYMENT, RECEIVED, LOAN, DPS }

sealed interface ParsedSms {
    /** amount and fee in poisha of [currency]; balanceAfter in BDT poisha. */
    data class Txn(
        val debit: Boolean,
        val amount: Long,
        val currency: String = "BDT",
        val balanceAfter: Long? = null,
        val mask: String? = null,
        val merchant: String? = null,
        val channel: Channel,
        val fee: Long = 0,
        val counterparty: String? = null,
        val ownTarget: Boolean = false,
    ) : ParsedSms

    data class Otp(val amount: Long, val merchant: String) : ParsedSms
    data class CardBill(val mask: String, val totalDue: Long, val minDue: Long, val dueDate: String) : ParsedSms
    data class BalanceOnly(val balance: Long) : ParsedSms
    data object Ignore : ParsedSms
}

enum class AccountKind { BANK, CREDIT_CARD, WALLET }
/** FAKE: a text that looks like a bank SMS but doesn't fit the bank's own balances. Shown, never counted. */
enum class TxnKind { EXPENSE, INCOME, TRANSFER_OUT, TRANSFER_IN, FEE, UNMATCHED, FAKE }

data class LedgerAccount(
    val id: String,
    val bank: Bank,
    val mask: String?,
    val kind: AccountKind,
    val name: String,
    val lastBalance: Long?,
    val lastBalanceAt: Long?,
    val totalDue: Long? = null,
    val minDue: Long? = null,
    val dueDate: String? = null,
    /** Card only: what you owe right now, the unpaid statement plus swipes since it. */
    val owed: Long? = null,
    /** Card only: every monthly statement seen, oldest first, packed by [packStatements] so Room keeps it in one column. */
    val bills: String? = null,
) {
    val statements: List<CardStatement> get() = bills.orEmpty().split(';').mapNotNull { e ->
        val f = e.split(',')
        if (f.size == 4) CardStatement(f[0].toLong(), f[1].toLong(), f[2].toLong(), f[3]) else null
    }
}

/** One monthly card bill SMS: when it came, the statement's total and minimum, and the due date as the bank wrote it ("10-DEC-26"). */
data class CardStatement(val at: Long, val totalDue: Long, val minDue: Long, val dueDate: String)

fun packStatements(s: List<CardStatement>): String? = s.takeIf { it.isNotEmpty() }?.joinToString(";") { "${it.at},${it.totalDue},${it.minDue},${it.dueDate}" }

data class LedgerTxn(
    val id: String,
    val accountId: String,
    val smsKey: String?,
    val kind: TxnKind,
    val amount: Long,
    val originalAmount: Long?,
    val originalCurrency: String?,
    val estimated: Boolean,
    val balanceAfter: Long?,
    val occurredAt: Long,
    val title: String,
    val merchant: String?,
    val categoryId: String?,
    val transferGroupId: String?,
    val parentTxnId: String?,
    val excluded: Boolean,
    val reversed: Boolean,
    val smsBody: String?,
    /** Money left the account. */
    val outflow: Boolean = false,
) {
    val countsInTotals: Boolean
        get() = kind in setOf(TxnKind.EXPENSE, TxnKind.FEE, TxnKind.INCOME, TxnKind.UNMATCHED) && !excluded && !reversed
}

data class TxnEdit(
    val txnId: String,
    val title: String? = null,
    val categoryId: String? = null,
    val excluded: Boolean? = null,
    val unlinked: Boolean = false,
    val linkWith: String? = null,
)

data class Ledger(val accounts: List<LedgerAccount>, val txns: List<LedgerTxn>)
