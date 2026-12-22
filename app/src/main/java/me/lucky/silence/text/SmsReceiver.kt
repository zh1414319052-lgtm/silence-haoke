package me.lucky.silence.text

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import android.provider.Telephony
import android.telephony.SmsMessage
import com.google.i18n.phonenumbers.PhoneNumberUtil
import me.lucky.silence.AllowNumber
import me.lucky.silence.AppDatabase
import me.lucky.silence.Message
import me.lucky.silence.Preferences
import me.lucky.silence.Utils

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val appCtx = context?.applicationContext ?: return
        val prefs = Preferences(appCtx)
        if (!prefs.messages.has(Message.SMS)) return
        Thread(Runner(appCtx, intent, prefs, goAsync())).start()
    }

    private class Runner(
        private val ctx: Context,
        private val intent: Intent,
        private val prefs: Preferences,
        private val pendingResult: PendingResult,
    ) : Runnable {
        private val phoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

        override fun run() {
            try {
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
                val groupedBodies = LinkedHashMap<String, StringBuilder>()
                for (msg in messages) {
                    val sender = msg.originatingAddress ?: continue
                    if (
                        msg.isStatusReportMessage ||
                        msg.isCphsMwiMessage ||
                        msg.isMWIClearMessage ||
                        msg.isMWISetMessage ||
                        msg.isMwiDontStore ||
                        msg.isReplace ||
                        (
                            msg.messageClass != SmsMessage.MessageClass.CLASS_1
                            && msg.messageClass != SmsMessage.MessageClass.UNKNOWN
                        )
                    ) continue
                    val body = msg.messageBody ?: continue
                    groupedBodies.getOrPut(sender) { StringBuilder() }.append(body)
                }
                if (groupedBodies.isEmpty()) return

                val countryCode = Utils.resolveCountryIso(ctx)
                val db = AppDatabase.getInstance(ctx).allowNumberDao()
                var hasNumber = false
                for (fullBody in groupedBodies.values) {
                    for (number in phoneNumberUtil
                        .findNumbers(fullBody.toString(), countryCode)
                        .asSequence()
                        .map { it.number() }
                        .filter {
                            phoneNumberUtil.getNumberType(it) == PhoneNumberUtil.PhoneNumberType.MOBILE
                        }
                        .map { AllowNumber.new(it, prefs.messagesTtl) }
                    ) {
                        try {
                            db.insert(number)
                        } catch (_: SQLiteConstraintException) {
                            db.update(number)
                        }
                        hasNumber = true
                    }
                }
                if (hasNumber) CleanupWorker.schedule(ctx, prefs.messagesTtl)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
