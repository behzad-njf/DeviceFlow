package ir.behzaaad.deviceflow.agent.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.data.DeviceFlowApi
import ir.behzaaad.deviceflow.agent.data.StatusOutbox
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Receives the carrier delivery report for a sent SMS.
 * Some carriers never send this report; then the message stays "sent".
 *
 * BroadcastReceiver.onReceive runs on the main thread, while Room forbids
 * synchronous DAO work there and DeviceFlowApi performs network I/O. Do both
 * on a worker thread via goAsync() so the agent process is not killed by an
 * IllegalStateException right after an SMS is sent.
 */
class SmsDeliveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getStringExtra(SmsSender.EXTRA_MESSAGE_ID) ?: return
        val deliveryResult = resultCode
        val payload =
            if (deliveryResult == Activity.RESULT_OK) {
                JSONObject().put("status", "delivered")
            } else {
                JSONObject()
                    .put("status", "failed")
                    .put("error_code", "DELIVERY_FAILED")
                    .put("error_message", "SMS delivery error code $deliveryResult")
            }
        val appContext = context.applicationContext
        val pending = goAsync()
        EXECUTOR.execute {
            try {
                val outbox = StatusOutbox(appContext)
                outbox.enqueueStatus(messageId, payload)
                val prefs = AgentPreferences(appContext)
                val token = prefs.deviceToken
                if (!token.isNullOrBlank()) {
                    try {
                        outbox.flush(DeviceFlowApi(prefs.serverUrl, token))
                    } catch (_: Exception) {
                        // The agent loop will send it again.
                    }
                }
            } catch (ex: Exception) {
                Log.w(TAG, "failed to record SMS delivery status", ex)
            } finally {
                try {
                    pending.finish()
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        private const val TAG = "SmsDeliveryReceiver"
        private val EXECUTOR =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "deviceflow-sms-delivery").apply { isDaemon = true }
            }
    }
}
