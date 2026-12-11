package com.takakoi.app

import com.takakoi.app.core.parseSmsDump
import java.io.File

/** Debug builds only: load an `adb shell content query` SMS dump pushed to the app's files dir. */
object DebugTools {
    const val enabled = true
    suspend fun importDump(app: TakaKoiApp): String {
        val f = File(app.getExternalFilesDir(null), "sms_inbox.txt")
        if (!f.exists()) return "No file at ${f.path}"
        val added = app.repo.importRaw(parseSmsDump(f.readText()))
        return "Imported $added new SMS"
    }
}
