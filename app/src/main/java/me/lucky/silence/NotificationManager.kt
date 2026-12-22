package me.lucky.silence

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person

class NotificationManager(private val ctx: Context) {
    companion object {
        private const val CHANNEL_BLOCKED_CALLS_ID = "blocked_calls"
        private const val GROUP_BLOCKED_CALLS_KEY = "blocked"
    }

    private val manager = NotificationManagerCompat.from(ctx)

    private fun localizedContext(): Context = AppLocaleManager.wrapContext(ctx)

    fun createNotificationChannels() {
        val lctx = localizedContext()
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(
                CHANNEL_BLOCKED_CALLS_ID,
                NotificationManagerCompat.IMPORTANCE_DEFAULT,
            ).setName(lctx.getString(R.string.notification_channel)).build()
        )
    }

    fun resolveContactName(phoneNumber: String): String? {
        if (phoneNumber.isBlank()) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber),
        )
        val cursor = try {
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                if (idx >= 0) it.getString(idx)?.takeIf { name -> name.isNotBlank() } else null
            } else {
                null
            }
        }
    }

    fun notifyBlockedCall(tel: String, sim: Sim?, preResolvedContactName: String? = null) {
        val lctx = localizedContext()
        var title = lctx.getString(R.string.notification_title)
        if (sim != null) {
            val simLabel = when (sim) {
                Sim.SIM_1 -> lctx.getString(R.string.sim_1)
                Sim.SIM_2 -> lctx.getString(R.string.sim_2)
            }
            title = "$title ($simLabel)"
        }
        val contactName = preResolvedContactName ?: resolveContactName(tel)
        val displayText = if (contactName != null && contactName != tel) {
            "$contactName ($tel)"
        } else {
            tel
        }
        try {
            manager.notify(
                SystemClock.uptimeMillis().toInt(),
                NotificationCompat.Builder(lctx, CHANNEL_BLOCKED_CALLS_ID)
                    .setSmallIcon(R.drawable.ic_tile)
                    .setContentTitle(title)
                    .setContentText(displayText)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .addPerson(Person.Builder().setUri("tel:$tel").build())
                    .setGroup(GROUP_BLOCKED_CALLS_KEY)
                    .build(),
            )
        } catch (_: SecurityException) {}
    }
}
