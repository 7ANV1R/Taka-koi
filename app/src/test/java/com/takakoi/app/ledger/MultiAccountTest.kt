package com.takakoi.app.ledger

import com.takakoi.app.core.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Two accounts at one bank stay apart only when the SMS name two account numbers. Made-up masks only. */
class MultiAccountTest {
    private fun cityOutAt(acc: String, min: Long, amt: String, bal: String) =
        sms("CITY BANK", min, "01-Dec-2026\nCITYTOUCH TXN\nTk. $amt Withdrawal\nTk. $bal Balance\nA/C: 2304***$acc")
    private fun cityInAt(acc: String, min: Long, amt: String, bal: String) =
        sms("CITY BANK", min, "01-Dec-2026\nTk. $amt Deposit\nTk. $bal Balance\nA/C: 2304***$acc")
    private fun scOutAt(acc: String, min: Long, amt: String, bal: String) =
        sms("StanChartBD", min, "Dear Client, BDT $amt was withdrawn from Acc. ending xxxxxxx$acc on 03-Dec-26. Your available balance is now BDT $bal")
    private fun scPaid(min: Long, amt: String, shop: String) =
        sms("StanChartBD", min, "Dear Client, BDT $amt have been paid at $shop using VISA Debit Card No. 4706xxxxxxxx9128 on 22-Jul-26.")

    @Test fun twoMasksAreTwoAccounts() {
        val l = testLedger(listOf(
            cityOutAt("4001", 0, "100", "10,100"), cityOutAt("4001", 1, "100", "10,000"),
            cityOutAt("4002", 5, "200", "5,200"), cityOutAt("4002", 6, "200", "5,000"),
        ))
        assertEquals(listOf("CITY:4001", "CITY:4002"), l.accounts.map { it.id })
        assertEquals(listOf(1000000L, 500000L), l.accounts.map { it.lastBalance })
        assertEquals(listOf("City Bank ••4001", "City Bank ••4002"), l.accounts.map { it.name })
    }

    @Test fun oneMaskKeepsOneAccount() {
        val l = testLedger(listOf(scOutAt("0501", 0, "5,000.00", "14,595.90"), scPaid(10, "383.00", "Shop A"), scNps(20, "Jane Doe", "2,000.00")))
        assertEquals(listOf("STANCHART:main"), l.accounts.map { it.id })
        assertEquals("StanChart", l.accounts.single().name)
        assertEquals(3, l.txns.count { it.accountId == "STANCHART:main" && it.smsKey != null })
    }

    @Test fun unmaskedGoesToMostUsedAccount() {
        val raws = listOf(
            scOutAt("0501", 0, "100.00", "9,900.00"), scOutAt("0501", 10, "100.00", "9,800.00"),
            scOutAt("0777", 20, "50.00", "950.00"), scOutAt("0777", 25, "50.00", "900.00"), scPaid(30, "383.00", "Shop A"),
        )
        val l = testLedger(raws)
        assertEquals(listOf("STANCHART:0501", "STANCHART:0777"), l.accounts.map { it.id })
        assertEquals("STANCHART:0501", l.txns.single { it.merchant == "Shop A" }.accountId)
        assertEquals(l, testLedger(raws.shuffled()))
    }

    @Test fun oneStrayNumberDoesNotSplitTheBank() {
        // a single SMS naming another number (a typo, a spoofed text) is not a second account yet
        val l = testLedger(listOf(cityOutAt("4001", 0, "100", "10,000"), cityOutAt("4001", 5, "100", "9,900"), cityOutAt("4999", 9, "50", "500")))
        assertEquals(listOf("CITY:main"), l.accounts.map { it.id })
    }

    @Test fun sameBankTransferPairs() {
        val l = testLedger(listOf(
            cityOutAt("4001", 0, "100", "15,000"), cityOutAt("4001", 10, "5,000", "10,000"),
            cityInAt("4002", 5, "100", "2,000"), cityInAt("4002", 12, "5,000", "7,000"),
        ))
        val out = l.txns.single { it.kind == TxnKind.TRANSFER_OUT && it.amount == 500000L }
        val inn = l.txns.single { it.kind == TxnKind.TRANSFER_IN && it.amount == 500000L }
        assertEquals("CITY:4001", out.accountId); assertEquals("CITY:4002", inn.accountId)
        assertEquals(out.id, inn.transferGroupId)
        assertEquals("City Bank ••4001 → ••4002", out.title)
    }

    @Test fun cardKeepsEveryStatement() {
        val l = testLedger(listOf(eblBill(0, "25332.71", "8510.28", "10-DEC-26"), eblBuy(30, "1,000.00", "SHOP", "100000.00"), eblBill(60, "1000.00", "500.00", "10-JAN-27")))
        val s = l.accounts.single().statements
        assertEquals(listOf(2533271L, 100000L), s.map { it.totalDue })
        assertEquals(listOf(851028L, 50000L), s.map { it.minDue })
        assertEquals(listOf("10-DEC-26", "10-JAN-27"), s.map { it.dueDate })
        assertEquals(listOf(T0, T0 + 60 * MIN), s.map { it.at })
    }
}
