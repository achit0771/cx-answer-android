package com.cxanswer

import android.app.Application
import com.cxanswer.db.AppDatabase
import com.cxanswer.ui.AppSettings

class CxApplication : Application() {
    val database by lazy { AppDatabase.open(this) }

    override fun onCreate() {
        super.onCreate()
        AppSettings.start(this)
    }
}
