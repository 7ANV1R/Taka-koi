package com.takakoi.app.ledger

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Random

/**
 * Made-up demo inbox for README screenshots: ~2.5 months of everyday life ending now, in the banks' SMS formats.
 * Every number, name and account ending is invented. Balances chain correctly so nothing is flagged as fake.
 * `DEMO_DUMP=/path/sms_inbox.txt ./gradlew :app:testDebugUnitTest --tests "*DemoData*"`, then the debug import.
 */
class DemoData {
    @Test fun writeDemoDump() {
        val out = System.getenv("DEMO_DUMP")
        assumeTrue(out != null)
        val rows = ArrayList<Triple<String, Long, String>>()
        fun add(sender: String, t: Long, body: String) { rows += Triple(sender, t, body) }
        fun money(p: Long) = String.format(Locale.US, "%,.2f", p / 100.0)
        fun whole(p: Long) = money(p).substringBefore('.')
        fun plain(p: Long) = money(p).replace(",", "")
        val day = SimpleDateFormat("dd-MMM-yy", Locale.US)

        var city = 18_250_000L; var sc = 9_480_000L; var ebl = 20_000_000L; var ibbl = 6_315_000L; var bk = 342_000L
        val limit = 20_000_000L
        val rnd = Random(7)
        fun r(lo: Int, hi: Int) = (lo + rnd.nextInt(hi - lo + 1)) * 100L

        fun cityOut(t: Long, a: Long) { city -= a; add("CITY BANK", t, "${day.format(t)}\nCITYTOUCH TXN\nTk. ${whole(a)} Withdrawal\nTk. ${whole(city)} Balance\nA/C: 1203***3690") }
        fun cityIn(t: Long, a: Long) { city += a; add("CITY BANK", t, "${day.format(t)}\nTk. ${whole(a)} Deposit\nTk. ${whole(city)} Balance\nA/C: 1203***3690") }
        fun cityBuy(t: Long, a: Long, m: String) { add("CITY BANK", t, "OTP is 4821 for Tk. ${whole(a)} $m txn in Citytouch, validity 2 min."); cityOut(t + 60_000, a) }
        fun card(t: Long, a: Long, m: String) { ebl -= a; add("EBL", t, "EBL CARDS: Purchase txn BDT ${money(a)} from $m. Card 5210771100**4321 on ${day.format(t)} 06:01:26 PM BST. Balance: BDT ${money(ebl)}. EBL Helpline 16230") }
        fun cardPay(t: Long, a: Long) { ebl += a; add("EBL", t, "EBL CARDS: Payment of BDT ${money(a)} credited to Card 5210771100**4321 on ${day.format(t)} 11:00:53 AM. Balance: BDT ${money(ebl)}. Thank You.") }
        fun cardBill(t: Long) {
            val due = limit - ebl
            add("EBL", t, "Monthly bill 5210771100******4321 ${SimpleDateFormat("MMMyyyy", Locale.US).format(t).uppercase()}; Total Due: BDT ${money(due)}, Min Due: BDT ${money(due / 20)}, Last Pmt: ${day.format(t + 18 * DAY).uppercase()}. Statement link x")
        }
        fun pay(t: Long, a: Long, to: String) { bk -= a; add("bKash", t, "Payment of Tk ${money(a)} to $to is successful. Balance Tk ${money(bk)}. TrxID D${t % 100000} at 01/01/2026 10:00") }
        fun bkFromCity(t: Long, a: Long) { cityOut(t, a); bk += a; add("bKash", t + 120_000, "You have received deposit from iBanking of Tk ${money(a)} from City Bank. Fee Tk 0.00. Balance Tk ${money(bk)}. TrxID D${t % 100000} at 01/01/2026 10:00") }
        fun recv(t: Long, a: Long, from: String) { bk += a; add("bKash", t, "You have received Tk ${money(a)} from $from. Fee Tk 0.00. Balance Tk ${money(bk)}. TrxID D${t % 100000} at 01/01/2026 10:00") }
        fun atm(t: Long, a: Long) { ibbl -= a; add("IBBL", t, "Dear IBB PLC CH\nWithdrawn ${plain(a).substringBefore('.')} BDT\nATM/CRM: IBBL2041\nat 06.12.26 17:44\nCard ***1357\nAvl Bal: ${plain(ibbl)} BDT\nHelp:16259") }
        fun ibblBuy(t: Long, a: Long, m: String) { ibbl -= a; add("IBBL", t, "Dear IBB PLC CH\nPurchased ${plain(a)} BDT\nat $m, BD\non 06.12.26 10:49\nCard ***1357\nAvl Bal: ${plain(ibbl)} BDT\nHelp:16259") }
        fun scIn(t: Long, a: Long) { sc += a; add("StanChartBD", t, "Dear Client, BDT ${money(a)} was deposited to Acc. ending xxxxxxx6420 on ${day.format(t)}. Available balance is now BDT ${money(sc)}. For enquiries, please call 16233.") }

        val days = 75
        val start = System.currentTimeMillis() - days * DAY - 2 * HOUR
        for (d in 0 until days) {
            val t0 = start + d * DAY
            // Each day's events run in time order, so every account's balance chains the way real SMS do.
            val evs = ArrayList<Pair<Long, (Long) -> Unit>>()
            fun at(h: Int, f: (Long) -> Unit) { evs += (t0 + h * HOUR + rnd.nextInt(50) * MIN) to f }
            if (d % 30 == 2) at(10) { cityIn(it, 9_500_000) }                       // salary
            if (d % 30 == 16) at(15) { scIn(it, r(12_000, 25_000)) }                // freelance
            if (d % 7 == 3) at(9) { bkFromCity(it, 600_000) }                       // top up bKash
            if (rnd.nextInt(10) < 7) at(13) { pay(it, r(220, 780), listOf("Foodpanda", "Dhanmondi Cafe", "Burger Lab", "Kacchi Kitchen")[rnd.nextInt(4)]) }
            if (rnd.nextInt(10) < 6) at(8) { pay(it, r(90, 360), "Pathao") }
            if (d % 3 == 1) at(19) { card(it, r(900, 3_600), listOf("SHWAPNO", "AGORA SUPERSHOP", "MEENA BAZAR")[rnd.nextInt(3)]) }
            if (d % 9 == 5) at(21) { card(it, r(1_400, 6_500), "DARAZ BD") }
            if (d % 30 == 6) at(23) { card(it, 116_000, "NETFLIX.COM") }
            if (d % 30 == 8) at(11) { pay(it, 200_000, "DESCO Prepaid") }
            if (d % 15 == 4) at(20) { pay(it, 49_900, "Grameenphone") }
            if (d % 12 == 7) at(18) { pay(it, r(300, 1_500), "Lazz Pharma") }
            if (d % 10 == 0) at(17) { atm(it, listOf(300_000L, 500_000L)[rnd.nextInt(2)]) }
            if (d % 14 == 9) at(16) { cityBuy(it, r(2_000, 7_500), "AARONG") }
            if (d % 11 == 3) at(12) { ibblBuy(it, r(400, 1_800), "CITY PHARMA") }
            if (d % 19 == 10) at(21) { recv(it, r(500, 2_000), "01811111111") }
            if (d % 30 == 20) at(7) { cardBill(it) }
            if (d % 30 == 25) at(10) { val a = limit - ebl; cityOut(it, a); cardPay(it + 60_000, a) }
            evs.sortedBy { it.first }.forEach { (t, f) -> f(t) }
        }
        val l = buildLedger(rows.map { (s, t, b) -> com.takakoi.app.core.RawSms(com.takakoi.app.core.smsKey(s, t, b), s, t, b) }, emptyMap())
        println("DEMO sms=${rows.size} kinds=${l.txns.groupingBy { it.kind }.eachCount()} accounts=${l.accounts.map { it.name }}")
        org.junit.Assert.assertTrue("demo balances must chain", l.txns.none { it.kind == com.takakoi.app.core.TxnKind.FAKE })
        File(out).printWriter().use { w ->
            rows.sortedBy { it.second }.forEachIndexed { i, (s, t, b) -> w.print("Row: $i address=$s, date=$t, body=$b\n") }
        }
    }

    private companion object { const val DAY = 24 * HOUR }
}
