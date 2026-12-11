package com.takakoi.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.takakoi.app.TakaKoiApp
import com.takakoi.app.core.Bank
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Wakes only for bank senders. The inbox is the single source, so this just triggers a read of it. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val fromBank = Telephony.Sms.Intents.getMessagesFromIntent(intent).any { it.originatingAddress in Bank.allSenders }
        if (!fromBank) return
        val app = context.applicationContext as TakaKoiApp
        val pending = goAsync()
        app.scope.launch {
            try {
                // The default SMS app writes the inbox row after this broadcast; give it a moment.
                // ponytail: 4 tries over ~8 s (goAsync allows ~10 s); anything later is caught by the sync on app open.
                repeat(4) { if (app.repo.sync() > 0) return@launch; delay(2000) }
            } finally {
                pending.finish()
            }
        }
    }
}
