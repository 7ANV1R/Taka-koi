package com.takakoi.app

import android.app.Application
import com.takakoi.app.data.AppDatabase
import com.takakoi.app.data.Repository
import com.takakoi.app.data.SmsSource
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class TakaKoiApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + CoroutineExceptionHandler { _, e -> Log.e("TakaKoi", "background work failed", e) })
    val repo by lazy { Repository(AppDatabase.open(this), SmsSource(this), getSharedPreferences("settings", MODE_PRIVATE)) }
}
