package com.takakoi.app.ledger

import com.takakoi.app.core.Bank
import com.takakoi.app.core.ParsedSms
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
        val missed = raws.filter { parse(it.sender, it.body) == ParsedSms.Ignore && txnLooking.containsMatchIn(it.body) && !noise.containsMatchIn(it.body) }
        println("bank sms=${raws.size} missed=${missed.size}")
        missed.distinctBy { it.sender + mask(it.body).take(40) }.take(30).forEach { println("MISSED ${it.sender} | ${mask(it.body)}") }
        assertTrue("unparsed transaction SMS: ${missed.size}", missed.isEmpty())
    }
}

