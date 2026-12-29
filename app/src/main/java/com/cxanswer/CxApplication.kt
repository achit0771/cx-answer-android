package com.cxanswer

import android.app.Application
import com.cxanswer.ui.AppSettings

class CxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppSettings.start(this)
    }
}
