package me.lucky.silence.text

import android.app.Notification
import android.database.sqlite.SQLiteConstraintException
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.google.i18n.phonenumbers.PhoneNumberUtil
import me.lucky.silence.AllowNumber
import me.lucky.silence.AllowNumberDao
import me.lucky.silence.AppDatabase
import me.lucky.silence.Message
import me.lucky.silence.Preferences
import me.lucky.silence.Utils
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class NotificationListenerService : NotificationListenerService() {
    private val phoneNumberUtil = PhoneNumberUtil.getInstance()
    private lateinit var prefs: Preferences
    private lateinit var db: AllowNumberDao
    private val workerExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        prefs = Preferences(this)
        db = AppDatabase.getInstance(this).allowNumberDao()
    }

    override fun onDestroy() {
        workerExecutor.shutdown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || !prefs.messages.has(Message.NOTIFICATION)) return
        val extras = sbn.notification?.extras ?: return
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val combinedText = when {
            !bigText.isNullOrBlank() && !normalText.isNullOrBlank() && bigText != normalText ->
                "$bigText\n$normalText"
            !bigText.isNullOrBlank() -> bigText
            !normalText.isNullOrBlank() -> normalText
            else -> return
        }
        val ttlMinutes = prefs.messagesTtl
        val countryCode = Utils.resolveCountryIso(this)
        val appCtx = applicationContext
        workerExecutor.execute {
            var hasNumber = false
            for (number in phoneNumberUtil
                .findNumbers(combinedText, countryCode)
                .asSequence()
                .map { it.number() }
                .filter { phoneNumberUtil.getNumberType(it) == PhoneNumberUtil.PhoneNumberType.MOBILE }
                .map { AllowNumber.new(it, ttlMinutes) }
            ) {
                try {
                    db.insert(number)
                } catch (_: SQLiteConstraintException) {
                    db.update(number)
                }
                hasNumber = true
            }
            if (hasNumber) CleanupWorker.schedule(appCtx, ttlMinutes)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            migrateNotificationFilter(0, null)
    }
}
