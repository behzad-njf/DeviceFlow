package ir.behzaaad.deviceflow.agent.sms

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class SmsSender(private val context: Context) {
    fun send(to: String, text: String, simSlot: Int?, messageId: String? = null): Result<Unit> {
        return try {
            val smsManager = resolveSmsManager(simSlot)
            val parts = smsManager.divideMessage(text)
            if (parts.isNullOrEmpty()) {
                Result.failure(IllegalStateException("Empty SMS"))
            } else {
                dispatch(smsManager, to, parts, messageId)
            }
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    private fun dispatch(
        smsManager: SmsManager,
        to: String,
        parts: ArrayList<String>,
        messageId: String?,
    ): Result<Unit> {
        val appCtx = context.applicationContext
        val action = "${appCtx.packageName}.SMS_SENT_${System.nanoTime()}"
        val remaining = AtomicInteger(parts.size)
        val failed = AtomicBoolean(false)
        val failureMessage = arrayOfNulls<String>(1)
        val latch = CountDownLatch(1)
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent == null || intent.action != action) return
                    if (intent.getIntExtra(EXTRA_TOTAL, 0) != parts.size) return
                    if (resultCode != Activity.RESULT_OK) {
                        failed.set(true)
                        failureMessage[0] = "SMS error code $resultCode"
                    }
                    if (remaining.decrementAndGet() <= 0) latch.countDown()
                }
            }
        // SmsManager delivers the sent PendingIntent from the telephony/system
        // process, so this dynamic receiver must be exported to receive it.
        ContextCompat.registerReceiver(
            appCtx,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_EXPORTED,
        )
        try {
            val sentIntents =
                ArrayList<PendingIntent>(parts.size).also { list ->
                    for (i in parts.indices) {
                        val intent =
                            Intent(action)
                                .setPackage(appCtx.packageName)
                                .putExtra(EXTRA_PART, i)
                                .putExtra(EXTRA_TOTAL, parts.size)
                        list.add(
                            PendingIntent.getBroadcast(
                                appCtx,
                                i,
                                intent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                            ),
                        )
                    }
                }
            val deliveryIntents =
                if (messageId.isNullOrBlank()) {
                    null
                } else {
                    ArrayList<PendingIntent>(parts.size).also { list ->
                        for (i in parts.indices) {
                            val intent =
                                Intent(appCtx, SmsDeliveryReceiver::class.java)
                                    .setData(
                                        Uri.parse("deviceflow://delivery/${Uri.encode(messageId)}/$i"),
                                    )
                                    .putExtra(EXTRA_MESSAGE_ID, messageId)
                            list.add(
                                PendingIntent.getBroadcast(
                                    appCtx,
                                    i,
                                    intent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                                ),
                            )
                        }
                    }
                }
            if (parts.size == 1) {
                smsManager.sendTextMessage(
                    to,
                    null,
                    parts[0],
                    sentIntents[0],
                    deliveryIntents?.get(0),
                )
            } else {
                smsManager.sendMultipartTextMessage(
                    to,
                    null,
                    parts,
                    sentIntents,
                    deliveryIntents,
                )
            }
            val done = latch.await(SEND_TIMEOUT_SEC, TimeUnit.SECONDS)
            if (!done) {
                return Result.failure(IllegalStateException("SMS send timed out"))
            }
            if (failed.get()) {
                return Result.failure(IllegalStateException(failureMessage[0] ?: "SMS send failed"))
            }
            return Result.success(Unit)
        } finally {
            try {
                appCtx.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveSmsManager(simSlot: Int?): SmsManager {
        if (simSlot == null) {
            return SmsManager.getDefault()
        }
        val subManager = context.getSystemService(SubscriptionManager::class.java)
        val list =
            try {
                subManager?.activeSubscriptionInfoList ?: emptyList()
            } catch (_: SecurityException) {
                emptyList()
            }
        val info = list.firstOrNull { it.simSlotIndex + 1 == simSlot } ?: list.firstOrNull()
        return if (info != null) {
            SmsManager.getSmsManagerForSubscriptionId(info.subscriptionId)
        } else {
            SmsManager.getDefault()
        }
    }

    companion object {
        private const val EXTRA_PART = "part"
        private const val EXTRA_TOTAL = "total"
        const val EXTRA_MESSAGE_ID = "message_id"
        private const val SEND_TIMEOUT_SEC = 30L

        fun hasSmsPermission(context: Context): Boolean {
            val send = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
            val receive = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS)
            return send == PackageManager.PERMISSION_GRANTED &&
                receive == PackageManager.PERMISSION_GRANTED
        }
    }
}
