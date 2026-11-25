package com.vibeledger

import android.app.Application
import com.vibeledger.diagnostics.OfflineErrorLogger

class VibeLedgerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OfflineErrorLogger.install(this)
    }
}
