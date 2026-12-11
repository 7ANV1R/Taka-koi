package com.takakoi.app

import android.app.Application
import com.takakoi.app.data.AppDatabase
import com.takakoi.app.data.Repository
import com.takakoi.app.data.SmsSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class TakaKoiApp : Application() {
    val scope = CoroutineScope(SupervisorJob())
    val repo by lazy { Repository(AppDatabase.open(this), SmsSource(this), getSharedPreferences("settings", MODE_PRIVATE)) }
}
