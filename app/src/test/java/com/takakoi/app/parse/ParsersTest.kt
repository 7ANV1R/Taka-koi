package com.takakoi.app.parse

import com.takakoi.app.core.Channel
import com.takakoi.app.core.ParsedSms
import com.takakoi.app.core.ParsedSms.Ignore
import com.takakoi.app.core.Owner
import com.takakoi.app.ledger.ME
import org.junit.Assert.assertEquals
import org.junit.Test

class ParsersTest {
    private fun txn(sender: String, body: String) = parse(sender, body) as ParsedSms.Txn

    // ---- City Bank
    @Test fun cityCitytouch() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 18000, balanceAfter = 1661500, mask = "4001", channel = Channel.TRANSFER),
        parse("CITY BANK", "11-Dec-2026\nCITYTOUCH TXN\nTk. 180 Withdrawal\nTk. 16,615 Balance\nA/C: 2304***4001\nPlease rate us: https://x.y/s/abc"),
    )

    @Test fun cityNpsbFee() {
        val t = txn("CITY BANK", "28-Oct-2026\nCITYTOUCH TXN\nTk. 25,010 Withdrawal\nTk. 33,461 Balance\nA/C: 2304***4001\nNPSB Fee: Tk 10")
        assertEquals(2501000L, t.amount); assertEquals(1000L, t.fee); assertEquals(Channel.TRANSFER, t.channel)
    }

    @Test fun cityAtm() = assertEquals(Channel.ATM, txn("CITY BANK", "10-Dec-2026\nATM TXN\nTk. 5,000 Withdrawal\nTk. 16,795 Balance\nA/C: 2304***4001").channel)

    @Test fun cityPos() {
        val t = txn("CITY BANK", "29-Jun-2026\nE-COMM/POS TXN\nTk. 372 Purchased\nTk. 107 Balance\nA/C: 2304***4001")
        assertEquals(true, t.debit); assertEquals(Channel.PURCHASE, t.channel); assertEquals(37200L, t.amount); assertEquals(10700L, t.balanceAfter)
    }

    @Test fun cityDeposit() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 5000000, balanceAfter = 5012800, mask = "4001", channel = Channel.DEPOSIT),
        parse("CITY BANK", "30-Nov-2026\nTk. 50,000 Deposit\nTk. 50,128 Balance\nA/C: 2304***4001"),
    )

    @Test fun cityOtpMerchant() = assertEquals(
        ParsedSms.Otp(18000, "Grameenphone Prepaid"),
        parse("CITY BANK", "OTP is 6458 for Tk. 180.00 Grameenphone Prepaid txn in Citytouch, validity 2 min. Please don't input this OTP anywhere if the amount doesn't match. abc"),
    )

    @Test fun cityOtpBkash() = assertEquals(
        ParsedSms.Otp(102000, "bKash"),
        parse("CITY BANK", "For Tk. 1,020.00 bKash txn in Citytouch, OTP is 2028, validity 2 min. Please don't input this OTP anywhere if the amount doesn't match."),
    )

    @Test fun cityCardOtp() = assertEquals(
        ParsedSms.Otp(41930, "Foodpanda Bangladesh Limited"),
        parse("CITY BANK", "For BDT 419.30 transaction at Foodpanda Bangladesh Limited, OTP is 1234 for Card 371**033. Expires in 2 minutes. Don't input OTP if amount doesn't match. Details:16234"),
    )

    @Test fun cityDps() {
        val t = txn("CITY BANK", "Dear Customer,\nYour DPS account XXX1234**004  for Installment Amount BDT 7,000.00 has been closed and fund has been credited to your desired Account.")
        assertEquals(false, t.debit); assertEquals(700000L, t.amount); assertEquals(Channel.DPS, t.channel); assertEquals(null, t.balanceAfter)
    }

    @Test fun cityNotice() = assertEquals(Ignore, parse("CITY BANK", "Dear MD. X, your Citytouch Login PIN has been changed as per your request."))

    // ---- StanChart
    @Test fun scWithdrawn() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 500000, balanceAfter = 1459590, mask = "0501", channel = Channel.ATM),
        parse("StanChartBD", "Dear Client, BDT 5,000.00 was withdrawn from Acc. ending xxxxxxx0501 on 03-Dec-26. Your available balance is now BDT 14,595.90"),
    )

    @Test fun scAtmNoBalance() {
        val t = txn("StanChartBD", "Dear Client, BDT 20000.00 were withdrawn from Account No. xxxxxxx0501 on 01-Dec-26 using an ATM. Thank you for using our VISA Debit Card!")
        assertEquals(2000000L, t.amount); assertEquals(Channel.ATM, t.channel); assertEquals(null, t.balanceAfter); assertEquals("0501", t.mask)
    }

    @Test fun scDeposit() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 700000, balanceAfter = 8959590, mask = "0501", channel = Channel.DEPOSIT),
        parse("StanChartBD", "Dear Client, BDT 7,000.00 was deposited to Acc. ending xxxxxxx0501 on 30-Nov-26. Available balance is now BDT 89,595.90. For enquiries, please call 16233."),
    )

    @Test fun scDebited() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 564882, balanceAfter = 88590, mask = "0501", channel = Channel.PAYMENT),
        parse("StanChartBD", "Dear Client, BDT 5,648.82 was debited from Acc. ending xxxxxxx0501 on 28-Nov-26. Available balance is now BDT 885.90. For enquiries, please call 16233."),
    )

    @Test fun scCardPurchase() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 38300, merchant = "Foodpanda Bangladesh Li", channel = Channel.PURCHASE),
        parse("StanChartBD", "Dear Client, BDT 383.00 have been paid at Foodpanda Bangladesh Li using VISA Debit Card No. 4706xxxxxxxx9128 on 22-Jul-26."),
    )

    @Test fun scNpsOwn() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 3800000, channel = Channel.TRANSFER, counterparty = "Owner CityBank", ownTarget = true),
        parse(ME, "StanChartBD", "Dear Customer,Your NPS transfer request to Owner CityBank amount BDT 38,000.00 has been processed successfully."),
    )

    @Test fun scNpsOther() {
        val t = txn("StanChartBD", "Dear Customer,Your NPS transfer request to Jane Doe amount BDT 2,000.00 has been processed successfully.")
        assertEquals(false, t.ownTarget); assertEquals("Jane Doe", t.counterparty); assertEquals(200000L, t.amount)
    }

    @Test fun scEtacIgnored() = assertEquals(Ignore, parse("StanChartBD", "Your Online Transaction to -, 1234567894001 in Online Banking initiated. Your eTAC is 123456. If you have not performed this, please contact the bank."))
    @Test fun scReminderIgnored() = assertEquals(Ignore, parse("StanChartBD", "This is gentle reminder to pay your StanChart Personal Loan's instalment of BDT 5648.82 on due date. For queries please contact 16233."))

    // ---- EBL
    @Test fun eblPurchase() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 37525, balanceAfter = 10739776, mask = "0966", merchant = "Foodpanda Limi", channel = Channel.PURCHASE),
        parse("EBL", "EBL CARDS: Purchase txn BDT 375.25 from Foodpanda Limi12345671111. Card 1234561353**0966 on 07-Dec-26 06:01:26 PM BST. Balance: BDT 107397.76. EBL Helpline 16230"),
    )

    @Test fun eblPurchaseMerchantWithSpaces() =
        assertEquals("TASTY TREAT DHAKA BD", txn("EBL", "EBL CARDS: Purchase txn BDT 900 from TASTY TREAT DHAKA BD. Card 1234561353**0966 on 06-Dec-26 07:45:04 PM BST. Balance: BDT 107773.01. EBL Helpline 16230").merchant)

    @Test fun eblPayment() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 2533272, balanceAfter = 10130801, mask = "0966", channel = Channel.CARD_PAYMENT),
        parse("EBL", "EBL CARDS: Payment of BDT 25332.72 credited to Card 1234561353**0966 on 01-Dec-26 11:00:53 AM. Balance: BDT 101308.01. Thank You. EBL Helpline 16230"),
    )

    @Test fun eblBill() = assertEquals(
        ParsedSms.CardBill("0966", 2533271, 851028, "10-DEC-26"),
        parse("EBL", "Monthly bill 1234561353******0966 NOV2026; Total Due: BDT 25332.71, Min Due: BDT 8510.28, Last Pmt: 10-DEC-26. Statement link https://x.y"),
    )

    @Test fun eblOtpIgnored() = assertEquals(Ignore, parse("EBL", "The OTP request is for a transaction at Foodpanda Bangla. To complete your transaction BDT 375.25 at Foodpanda Bangla with Card#441***966, use OTP: 123456 . Helpline: 16230"))

    // ---- IBBL
    @Test fun ibblPurchase() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 63900, balanceAfter = 199209, merchant = "GOOGLE *YouTube", channel = Channel.PURCHASE),
        parse("IBBL", "Dear IBB PLC CH\nPurchased 639.00 BDT\nat GOOGLE *YouTube, US\non 06.12.26 10:49\nCard ***5772\nAvl Bal: 1992.09 BDT\nHelp:16259\n\nPlease avoid gambling sites & illegal loan apps"),
    )

    @Test fun ibblUsd() {
        val t = txn("IBBL", "Dear IBB PLC CH\nPurchased 0.91 USD\nat STEAMGAMES.COM 4259522985, US\non 29.11.26 00:10\nCard ***5772\nAvl Bal: 2653.14 BDT\nHelp:16259")
        assertEquals(91L, t.amount); assertEquals("USD", t.currency); assertEquals(265314L, t.balanceAfter); assertEquals("STEAMGAMES.COM", t.merchant)
    }

    @Test fun ibblWithdrawn() {
        val t = txn("IBBL", "Dear IBB PLC CH\nWithdrawn 1000.00 BDT\nATM/CRM: IBBL1088\nat 06.12.26 17:44\nCard ***5772\nAvl Bal: 972.09 BDT\nHelp:16259")
        assertEquals(Channel.ATM, t.channel); assertEquals(100000L, t.amount); assertEquals(97209L, t.balanceAfter)
    }

    @Test fun ibblCredited() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 4500000, balanceAfter = 4567919, channel = Channel.DEPOSIT),
        parse("IBBL", "Dear Customer ATM Tk 45000 has been credited to A/C174**12346606 Balance Tk.45679.19 Islami Bank Help:1234561090,16259"),
    )

    @Test fun ibblCharge() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 34500, balanceAfter = 74709, channel = Channel.BANK_CHARGE, merchant = "Card Renew Charge"),
        parse("IBBL", "Dear Customer Card Renew Charge: Tk 345 has been debited from A/C174**12346606 Balance Tk.747.09 Islami Bank Help:1234561090,16259"),
    )

    @Test fun ibblCellfinOwn() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 28000, channel = Channel.TRANSFER, counterparty = "bKash ••1392", ownTarget = true),
        parse(ME, "IBBL", "CellFin\nSend Money bKash Successful.\nFrom: 1234567896606\nbKash Wallet: 01700001392\nAmount: 280.00"),
    )

    @Test fun ibblCellfinOther() {
        val t = txn("IBBL", "CellFin\nSend Money bKash Successful.\nFrom: 1234567896606\nbKash Wallet: 01700003986\nAmount: 260.00")
        assertEquals(false, t.ownTarget); assertEquals("bKash ••3986", t.counterparty)
    }

    @Test fun ibblBalanceOnly() = assertEquals(
        ParsedSms.BalanceOnly(696337),
        parse("IBBL", "Dear IBBPLC customer, Your A/C *MSA-39166* at Bhola Br., Bhola., as on 30/06/2026 at 11:59 PM Balance is 6963.37, Helpline-16259"),
    )

    @Test fun islamiOtpIgnored() = assertEquals(Ignore, parse("IslamiBank", "123456 is your OTP for your e-Com transaction using IBBL card 5772 for BDT 851.00. This OTP will expire in 5 minutes. Helpline: 16259"))
    @Test fun ibblFeedbackIgnored() = assertEquals(Ignore, parse("IBBL", "IBBPLC Contact Center feedback: 1=Excellent 2=Good. Please reply with a number (1-5). Code: ABC (30 min). Thank you."))

    // ---- bKash
    @Test fun bkashPayment() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 27900, balanceAfter = 1650, merchant = "OnnorokomWeb", channel = Channel.PAYMENT),
        parse("bKash", "Payment of Tk 279.00 to OnnorokomWeb is successful. Balance Tk 16.50. TrxID AB12CD34EF at 09/12/2026 03:04"),
    )

    @Test fun bkashPaymentFee() = assertEquals(83L, txn("bKash", "Payment of Tk 100.00 to DTCA is successful. Fee Tk 0.83. Balance Tk 16.50. TrxID AB12CD34EF at 23/11/2026 20:01").fee)

    @Test fun bkashIbanking() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 28000, balanceAfter = 29550, channel = Channel.DEPOSIT, counterparty = "Islami Bank"),
        parse("bKash", "You have received deposit from iBanking of Tk 280.00 from Islami Bank. Fee Tk 0.00. Balance Tk 295.50. TrxID AB12CD34EF at 09/12/2026 03:03"),
    )

    @Test fun bkashVisa() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 65000, balanceAfter = 79950, channel = Channel.DEPOSIT, counterparty = "VISA Card"),
        parse("bKash", "You have received deposit of Tk 650.00 from VISA Card. Fee Tk 0.00. Balance Tk 799.50. TrxID AB12CD34EF at 19/07/2026 17:55"),
    )

    @Test fun bkashReceived() = assertEquals(
        ParsedSms.Txn(debit = false, amount = 40740, balanceAfter = 41733, channel = Channel.RECEIVED, counterparty = "01700000000"),
        parse("bKash", "You have received Tk 407.40 from 01700000000. Fee Tk 0.00. Balance Tk 417.33. TrxID AB12CD34EF at 12/11/2026 17:53"),
    )

    @Test fun bkashReceivedFromCompany() =
        assertEquals("GOLD KINEN TECHNOLOGIES LTD-DM4025", txn("bKash", "You have received Tk 1,165.42 from GOLD KINEN TECHNOLOGIES LTD-DM4025. Balance Tk 1,223.52. TrxID AB12CD34EF at 27/09/2026 12:51").counterparty)

    @Test fun bkashBill() = assertEquals(
        ParsedSms.Txn(debit = true, amount = 105000, merchant = "Inspire", channel = Channel.PAYMENT),
        parse("bKash", "Bill successfully paid.\nBiller: Inspire \nMMYYYY/Contact: 112026 \nA/C: someone \nAmount: Tk 1,050.00 \nFee: Tk 0.00 \nTrxID: AB12CD34EF at 01/11/2026 13:17"),
    )

    @Test fun bkashOtpIgnored() = assertEquals(Ignore, parse("bKash", "<#> NEVER share your Verification Code and PIN with anyone. bKash never asks for these. Verification Code: 123456. Expiry: 30 seconds."))
    @Test fun bkashPromoIgnored() = assertEquals(Ignore, parse("bKash", "বিকাশ-এ ৳১,৫৪০ অ্যাড মানি করলে ৳৫০পেমেন্ট কুপন!"))

    // ---- others
    @Test fun otherSenderIgnored() = assertEquals(Ignore, parse("GP", "Tk 100 recharge successful"))
    @Test fun cityPromoSenderIgnored() = assertEquals(Ignore, parse("CITY BANK.", "Tk. 500 voucher"))

    @Test fun ownWalletNeedsTheOwnerToSayItIsTheirs() {
        val body = "CellFin\nSend Money bKash Successful.\nFrom: 1234567896606\nbKash Wallet: 01700001392\nAmount: 280.00"
        assertEquals(false, (parse("IBBL", body, Owner()) as ParsedSms.Txn).ownTarget)
        assertEquals(true, (parse(ME, "IBBL", body) as ParsedSms.Txn).ownTarget)
    }

    private fun parse(owner: Owner, sender: String, body: String) = parse(sender, body, owner)
}
