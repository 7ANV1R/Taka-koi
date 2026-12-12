package com.takakoi.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.core.smsKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Debug only. Times the heavy paths from adb and logs under "TakaKoiPerf":
 * `adb shell am broadcast -n <pkg>/com.takakoi.app.PerfReceiver -a import|sync|add1|edit`
 */
class PerfReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TakaKoiApp
        val action = intent.action ?: return
        val pending = goAsync()
        app.scope.launch {
            val rt = Runtime.getRuntime()
            var peak = 0L
            val sampler = launch(Dispatchers.Default) { while (true) { peak = maxOf(peak, rt.totalMemory() - rt.freeMemory()); delay(10) } }
            try {
                val t0 = System.nanoTime()
                val result = when (action) {
                    "import" -> DebugTools.importDump(app)
                    "sync" -> "added ${app.repo.sync()}"
                    "add1" -> { // what the SMS receiver does for one new bank SMS: store it, rebuild everything
                        val d = System.currentTimeMillis(); val body = "Payment of Tk 120.00 to Perf Shop is successful. Balance Tk 10.00. TrxID P at 01/01/2026 10:00"
                        "added ${app.repo.importRaw(listOf(RawSms(smsKey("bKash", d, body), "bKash", d, body)))}"
                    }
                    "edit" -> {
                        val t = app.repo.txns(0, Long.MAX_VALUE).first().first().t
                        app.repo.saveEdit(TxnEdit(t.id, title = "Perf edit ${t0 % 1000}")); "edited ${t.id.take(8)}"
                    }
                    else -> "unknown action"
                }
                val ms = (System.nanoTime() - t0) / 1_000_000
                Log.i("TakaKoiPerf", "$action: $result in $ms ms, peak Java heap ${peak shr 20} MB of ${rt.maxMemory() shr 20} MB")
            } finally { sampler.cancel(); pending.finish() }
        }
    }
}
