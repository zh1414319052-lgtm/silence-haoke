package me.lucky.silence

import android.app.Application
import android.content.Context
import android.content.res.Configuration

class SilenceApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(base))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        NotificationManager(AppLocaleManager.wrapContext(this)).createNotificationChannels()
    }
}
