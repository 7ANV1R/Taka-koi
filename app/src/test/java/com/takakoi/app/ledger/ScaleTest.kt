package com.takakoi.app.ledger

import com.takakoi.app.core.RawSms
import com.takakoi.app.core.smsKey
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Made-up SMS for scale checks, with the mix a heavy user sees (~15 a day): OTPs before City debits, own moves
 * between City and bKash, card bills and card payments, refunds. Balances stay consistent. Ends at [end].
 */
internal fun heavyUser(years: Int, end: Long = T0): List<RawSms> {
    fun money(p: Long) = String.format(Locale.US, "%,.2f", p / 100.0)
    fun whole(p: Long) = money(p).substringBefore('.')
    val out = ArrayList<RawSms>()
    var bk = 5_000_000L; var city = 50_000_000L; var ebl = 100_000_000L; var sc = 80_000_000L; var ibbl = 30_000_000L
    val rnd = java.util.Random(42)
    val n = years * 365 * 15
    var min = 0L
    for (i in 0 until n) {
        min += 60 + rnd.nextInt(73) // ~96 minutes apart
        val amt = (rnd.nextInt(5000) + 50) * 100L
        when (i % 12) {
            0, 11 -> { bk -= amt.coerceAtMost(bk); out += bkashPay(min, money(amt), "Shop${i % 500}", money(bk)) }
            1 -> { bk += amt; out += bkashRecv(min, money(amt), "0170000${i % 1000}", money(bk)) }
            2 -> { city -= amt; out += cityOtp(min, money(amt), "Store ${i % 300}"); out += cityOut(min + 1, whole(amt), whole(city)) }
            3 -> { city += amt * 4; out += cityIn(min, whole(amt * 4), whole(city)) }
            4 -> { ebl -= amt; out += eblBuy(min, money(amt), "MERCHANT ${i % 400}", money(ebl)) }
            5 -> { sc -= amt; out += scOut(min, money(amt), money(sc)) }
            6 -> { sc += amt; out += scIn(min, money(amt), money(sc)) }
            7 -> { ibbl -= amt; out += ibblAtm(min, whole(amt).replace(",", ""), money(ibbl).replace(",", "")) }
            8 -> { // own move: City to bKash, paired by amount and time
                city -= amt; bk += amt
                out += cityOut(min, whole(amt), whole(city)); out += bkashIn(min + 2, money(amt), "City Bank", money(bk))
            }
            9 -> { ibbl -= amt; out += ibblBuy(min, money(amt).replace(",", ""), "BDT", "SHOP ${i % 200}", money(ibbl).replace(",", "")) }
            10 -> { // card payment from City, plus a bill every ~month
                city -= amt; ebl += amt
                out += cityOut(min, whole(amt), whole(city)); out += eblPay(min + 30, money(amt), money(ebl))
                if (i % 444 == 10) out += eblBill(min + 40, money(100_000_000L - ebl), money(50_000), "05-JAN-27")
            }
        }
        if (i % 97 == 0) { // a refund: paid and got it back a few minutes later
            bk -= 10_000; out += bkashPay(min + 3, "100.00", "Shop$i", money(bk))
            bk += 10_000; out += bkashRecv(min + 8, "100.00", "Shop$i", money(bk))
        }
    }
    val shift = end - out.maxOf { it.date } // move the whole history so the last SMS lands at [end]
    return out.map { val d = it.date + shift; RawSms(smsKey(it.sender, d, it.body), it.sender, d, it.body) }
}

class ScaleTest {
    /** Rebuild time and rough peak heap as history grows. Prints one line per size. */
    @Test fun rebuildTimeAndMemory() {
        testLedger(heavyUser(1)) // warm up the JIT
        val ms = listOf(1, 5, 10, 20).associateWith { y ->
            val raws = heavyUser(y)
            val rt = Runtime.getRuntime()
            System.gc(); Thread.sleep(100)
            val base = rt.totalMemory() - rt.freeMemory()
            var peak = base
            val done = java.util.concurrent.atomic.AtomicBoolean(false)
            val sampler = Thread { while (!done.get()) { peak = maxOf(peak, rt.totalMemory() - rt.freeMemory()); Thread.sleep(2) } }.apply { start() }
            val t0 = System.nanoTime()
            val l = testLedger(raws)
            val took = (System.nanoTime() - t0) / 1_000_000
            done.set(true); sampler.join()
            val kinds = l.txns.groupingBy { it.kind }.eachCount()
            println("SCALE ${y}y sms=${raws.size} txns=${l.txns.size} ms=$took peakHeapMb=${(peak - base) / 1_048_576} kinds=$kinds")
            took
        }
        assertTrue("10 years must rebuild in under 5 s on a laptop, took ${ms[10]} ms", ms.getValue(10) < 5_000)
        // Grows linearly: matching each City debit to its OTP used to scan every OTP (quadratic, 17 s on a phone at 10y).
        assertTrue("20 years must rebuild in under 1.5 s on a laptop, took ${ms[20]} ms", ms.getValue(20) < 1_500)
    }

    /** Writes `adb shell content query`-style dumps for the debug import. Runs only with PERF_DUMP_DIR set. */
    @Test fun writeDumps() {
        val dir = System.getenv("PERF_DUMP_DIR")
        assumeTrue(dir != null)
        val end = System.currentTimeMillis() - 60 * MIN
        listOf(1, 5, 10, 20, 40).forEach { y ->
            File(dir, "sms_${y}y.txt").printWriter().use { w ->
                heavyUser(y, end).forEachIndexed { i, r -> w.print("Row: $i address=${r.sender}, date=${r.date}, body=${r.body}\n") }
            }
        }
    }
}
