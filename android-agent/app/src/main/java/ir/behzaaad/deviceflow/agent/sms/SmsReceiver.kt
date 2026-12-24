package ir.behzaaad.deviceflow.agent.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.data.DeviceFlowApi
import org.json.JSONObject

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val prefs = AgentPreferences(context)
        val token = prefs.deviceToken ?: return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val from = messages.firstOrNull()?.displayOriginatingAddress ?: return
        val body = messages.joinToString(separator = "") { it.displayMessageBody ?: "" }
        // Some devices include the raw slot index (0-based) in the SMS intent.
        val rawSlot = intent.getIntExtra("slot", -1)
        val simSlot = if (rawSlot >= 0) rawSlot + 1 else 1
        val appContext = context.applicationContext
        val pending = goAsync()
        INBOUND_EXECUTOR.execute {
            try {
                val api = DeviceFlowApi(prefs.serverUrl, token)
                api.postInbound(
                    JSONObject()
                        .put("from", from)
                        .put("body", body)
                        .put("sim_slot", simSlot),
                )
                prefs.recordInbound(from, body)
            } catch (_: Exception) {
                // Inbound will be retried in a later phase via local queue.
            } finally {
                try {
                    pending.finish()
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        // One shared worker thread for inbound SMS instead of one leaked executor per SMS.
        private val INBOUND_EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "deviceflow-inbound-sms").apply { isDaemon = true }
            }
    }
}
