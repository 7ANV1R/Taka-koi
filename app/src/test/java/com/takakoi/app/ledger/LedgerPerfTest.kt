package com.takakoi.app.ledger

import com.takakoi.app.core.RawSms
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** How long a full rebuild takes as the SMS pile grows. Made-up SMS with consistent balances, ~15 a day. */
class LedgerPerfTest {
    private fun money(p: Long) = String.format(Locale.US, "%,.2f", p / 100.0)

    private fun years(y: Int): List<RawSms> {
        val out = ArrayList<RawSms>()
        var bk = 5_000_000L; var city = 50_000_000L; var ebl = 100_000_000L; var sc = 80_000_000L
        val rnd = java.util.Random(42)
        var min = 0L
        repeat(y * 365 * 15) { i ->
            min += 60 + rnd.nextInt(120)
            val amt = (rnd.nextInt(5000) + 50) * 100L
            when (i % 6) {
                0 -> { bk -= amt.coerceAtMost(bk); out += bkashPay(min, money(amt), "Shop$i", money(bk)) }
                1 -> { bk += amt; out += bkashRecv(min, money(amt), "0170000${i % 10000}", money(bk)) }
                2 -> { city -= amt; out += cityOut(min, money(amt).substringBefore('.'), money(city).substringBefore('.')) }
                3 -> { city += amt; out += cityIn(min, money(amt).substringBefore('.'), money(city).substringBefore('.')) }
                4 -> { ebl -= amt; out += eblBuy(min, money(amt), "MERCHANT $i", money(ebl)) }
                else -> { sc -= amt; out += scOut(min, money(amt), money(sc)) }
            }
        }
        return out
    }

    @Test fun rebuildTime() {
        testLedger(years(1)) // warm up the JIT
        val lines = listOf(1, 2, 5, 10).map { y ->
            val raws = years(y)
            val t0 = System.nanoTime()
            val l = testLedger(raws)
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("PERF ${y}y sms=${raws.size} txns=${l.txns.size} ms=$ms")
            ms
        }
        assertTrue("5 years must rebuild in under 5 s on a laptop, took ${lines[2]} ms", lines[2] < 5_000)
    }
}
