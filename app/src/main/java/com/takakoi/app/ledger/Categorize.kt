package com.takakoi.app.ledger

import com.takakoi.app.core.Bank
import com.takakoi.app.core.Channel
import com.takakoi.app.core.TxnKind

private val expenseRules = listOf(
    "food" to "foodpanda|cafe|caffe|treat|restaurant|burger|pizza|kfc|kitchen",
    "groceries" to "shwapno|agora|meena|unimart|aci logistics|\\bmart\\b|grocery",
    "transport" to "uber|pathao|obhai|dtca|\\bbus\\b|rail|fuel|parking",
    "mobile" to "grameenphone|\\bgp\\b|robi|banglalink|skitto|teletalk|onnorokomweb|inspire|internet|prepaid",
    "bills" to "titas|desco|dpdc|wasa|electric|\\bgas\\b|bill",
    "health" to "pharma|hospital|labaid|clinic|medic|diagnostic",
    "subscriptions" to "youtube|google|apple|steam|netflix|spotify|microsoft|namecheap|openai|chatgpt",
    "shopping" to "daraz|aarong|shop|store|rokomari",
).map { (cat, p) -> cat to Regex(p) }

private val salary = Regex("\\bltd\\b|limited|technolog")
private val refund = Regex("cashback|refund|reversal")

internal fun categorize(w: Work): String? {
    val t = w.t
    if (t.kind == TxnKind.FEE) return "fee"
    if (t.kind != TxnKind.EXPENSE && t.kind != TxnKind.INCOME) return null
    val p = w.p ?: return null
    if (p.channel == Channel.DPS) return "savings"
    val text = listOfNotNull(p.merchant, p.counterparty).joinToString(" ").lowercase()
    if (!w.debit) return when {
        refund.containsMatchIn(text) -> "refund"
        p.channel == Channel.RECEIVED && salary.containsMatchIn(text) -> "salary"
        p.channel == Channel.RECEIVED -> "received"
        else -> "other_income"
    }
    return when {
        p.channel == Channel.ATM -> "cash"
        p.channel == Channel.BANK_CHARGE -> "fee"
        p.channel == Channel.LOAN || (w.bank == Bank.STANCHART && p.channel == Channel.PAYMENT) -> "loan"
        p.channel == Channel.TRANSFER -> "send"
        else -> expenseRules.firstOrNull { it.second.containsMatchIn(text) }?.first ?: "other"
    }
}
