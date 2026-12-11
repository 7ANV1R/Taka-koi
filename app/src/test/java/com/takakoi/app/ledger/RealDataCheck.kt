package com.takakoi.app.ledger

import com.takakoi.app.core.Bank
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.TxnKind
import com.takakoi.app.core.formatTaka
import com.takakoi.app.core.parseSmsDump
import com.takakoi.app.parse.parse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Local-only: runs over the owner's real SMS dump if present. Prints masked text only; never writes files. */
class RealDataCheck {
    private val dump = File("../.private/sms_inbox.txt")
    private val txnLooking = Regex("""(?i)(tk|bdt|usd)\.?\s*[\d,]+.*(withdraw|purchase|paid|debited|credited|deposit|received|payment|send money|cash ?out|transfer)""", RegexOption.DOT_MATCHES_ALL)
    private val noise = Regex("""(?i)otp|etac|verification code|reminder|offer|cashback|voucher|ক|bill.*total due""")

    private fun mask(s: String) = s.replace(Regex("""\d"""), "9").replace("\n", " | ").take(170)

    @Test fun everyBankTxnSmsParses() {
        assumeTrue(dump.exists())
        val raws = parseSmsDump(dump.readText()).filter { Bank.of(it.sender) != null }
        val missed = raws.filter { parse(it.sender, it.body, owner) == ParsedSms.Ignore && txnLooking.containsMatchIn(it.body) && !noise.containsMatchIn(it.body) }
        println("bank sms=${raws.size} missed=${missed.size}")
        missed.distinctBy { it.sender + mask(it.body).take(40) }.take(30).forEach { println("MISSED ${it.sender} | ${mask(it.body)}") }
        assertTrue("unparsed transaction SMS: ${missed.size}", missed.isEmpty())
    }

    /** Real owner identity lives next to the real SMS, never in code: line 1 wallet numbers, line 2 names, comma separated. */
    private val owner: com.takakoi.app.core.Owner get() {
        val f = java.io.File(dump.parentFile, "owner.txt")
        if (!f.exists()) return com.takakoi.app.core.Owner()
        val (w, n) = (f.readLines() + "" + "").take(2).map { l -> l.split(',').map(String::trim).filter(String::isNotEmpty).toSet() }
        return com.takakoi.app.core.Owner(w, n)
    }

    @Test fun ledgerReconcilesWithBanks() {
        assumeTrue(dump.exists())
        val l = buildLedger(parseSmsDump(dump.readText()), emptyMap(), owner = owner)
        val day = java.text.SimpleDateFormat("MM-dd HH:mm")
        l.accounts.forEach { a -> println("ACCOUNT ${a.id} bal=${a.lastBalance?.let(::formatTaka)} at=${a.lastBalanceAt?.let { day.format(it) }} due=${a.totalDue?.let(::formatTaka)}") }
        println("KINDS " + l.txns.groupingBy { it.kind }.eachCount())
        println("HIDDEN FEES " + l.txns.count { it.id.endsWith("#hfee") } + " TRANSFER FEES " + l.txns.count { it.id.endsWith("#xfee") } + " REVERSED " + l.txns.count { it.reversed } + " ESTIMATED " + l.txns.count { it.estimated })
        l.txns.filter { it.kind == TxnKind.UNMATCHED || it.id.endsWith("fee") && !it.id.endsWith("#fee") }.forEach {
            println("CHECK ${it.kind} ${it.accountId} ${day.format(it.occurredAt)} ${formatTaka(it.amount)} | ${it.title}")
        }
        val unmatched = l.txns.count { it.kind == TxnKind.UNMATCHED }
        assertTrue("unmatched $unmatched of ${l.txns.size}", unmatched * 10 <= l.txns.size)
    }
}

