package ir.behzaaad.deviceflow.agent.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.data.DeviceFlowApi
import ir.behzaaad.deviceflow.agent.data.StatusOutbox
import org.json.JSONObject

/**
 * Receives the carrier delivery report for a sent SMS.
 * Some carriers never send this report; then the message stays "sent".
 */
class SmsDeliveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getStringExtra(SmsSender.EXTRA_MESSAGE_ID) ?: return
        val payload =
            if (resultCode == Activity.RESULT_OK) {
                JSONObject().put("status", "delivered")
            } else {
                JSONObject()
                    .put("status", "failed")
                    .put("error_code", "DELIVERY_FAILED")
                    .put("error_message", "SMS delivery error code $resultCode")
            }
        val outbox = StatusOutbox(context)
        outbox.enqueueStatus(messageId, payload)
        val prefs = AgentPreferences(context)
        val token = prefs.deviceToken
        if (token.isNullOrBlank()) return
        try {
            outbox.flush(DeviceFlowApi(prefs.serverUrl, token))
        } catch (_: Exception) {
            // The agent loop will send it again.
        }
    }
}
