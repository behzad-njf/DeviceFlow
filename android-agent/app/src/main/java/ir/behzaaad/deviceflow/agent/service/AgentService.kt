package ir.behzaaad.deviceflow.agent.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import ir.behzaaad.deviceflow.agent.BuildConfig
import ir.behzaaad.deviceflow.agent.MainActivity
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.data.AgentSocket
import ir.behzaaad.deviceflow.agent.data.DeviceFlowApi
import ir.behzaaad.deviceflow.agent.data.StatusOutbox
import ir.behzaaad.deviceflow.agent.device.DeviceHealth
import ir.behzaaad.deviceflow.agent.device.DeviceLocation
import ir.behzaaad.deviceflow.agent.security.LauncherVisibility
import ir.behzaaad.deviceflow.agent.sms.SmsSender
import ir.behzaaad.deviceflow.agent.ussd.UssdRunner
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class AgentService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    private val backgroundExecutor = Executors.newCachedThreadPool()
    private val smsExecutor = Executors.newSingleThreadExecutor()
    private val wakeSignal = Semaphore(1)

    @Volatile private var socket: AgentSocket? = null

    @Volatile private var socketKey: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRequested.set(true)
            AgentKeepAlive.cancel(this)
            stopSocket()
            running.set(false)
            stopSelf()
            return START_NOT_STICKY
        }
        stopRequested.set(false)
        if (!ensureForeground()) {
            // Could not enter foreground (for example started from background on Android 12+).
            // Do not crash; the watchdog will try again later.
            running.set(false)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            DeviceLocation.start(this)
        } catch (ex: Exception) {
            Log.w(TAG, "location start failed", ex)
        }
        val prefs = AgentPreferences(this)
        try {
            LauncherVisibility.apply(this, prefs)
        } catch (ex: Exception) {
            Log.w(TAG, "launcher visibility apply failed", ex)
        }
        AgentKeepAlive.schedule(this)
        if (running.compareAndSet(false, true)) {
            executor.execute { loop() }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Swiping the task away must not kill the gateway when still paired.
        if (!stopRequested.get() && AgentPreferences(this).isPaired) {
            AgentKeepAlive.ensureRunning(applicationContext)
        }
    }

    override fun onDestroy() {
        val shouldRestart = !stopRequested.get() && AgentPreferences(this).isPaired
        running.set(false)
        stopSocket()
        DeviceLocation.stop(this)
        executor.shutdownNow()
        backgroundExecutor.shutdownNow()
        smsExecutor.shutdownNow()
        super.onDestroy()
        if (shouldRestart) {
            AgentKeepAlive.ensureRunning(applicationContext)
        }
    }

    private fun loop() {
        val prefs = AgentPreferences(this)
        val sender = SmsSender(this)
        val outbox = StatusOutbox(this)
        while (running.get()) {
            val token = prefs.deviceToken
            if (token.isNullOrBlank()) {
                stopSocket()
                wakeSignal.tryAcquire(3000, TimeUnit.MILLISECONDS)
                continue
            }
            ensureSocket(prefs.serverUrl, token)
            wakeSignal.drainPermits()
            var commandCount = 0
            try {
                val api = DeviceFlowApi(prefs.serverUrl, token)
                // Send status reports that could not reach the backend before.
                try {
                    outbox.flush(api)
                } catch (ex: Exception) {
                    if (prefs.verboseLogs) Log.w(TAG, "outbox flush failed", ex)
                }
                val commands = api.pendingCommands()
                commandCount = commands.length()
                val snapshot = DeviceHealth.snapshot(this)
                val queueSize = outbox.count() + commands.length()
                val heartbeat =
                    snapshot.toHeartbeatExtras()
                        .put("queue_size", queueSize)
                        .put("agent_version", BuildConfig.VERSION_NAME)
                        .put("capabilities", JSONArray(AGENT_CAPABILITIES))
                        .put("launcher_hidden", prefs.launcherHidden)
                        .put("ui_locked", prefs.uiLocked)
                        .put("passcode_set", prefs.passcodeSet)
                        .put("dialer_code", prefs.dialerCode)
                api.heartbeat(heartbeat)
                prefs.markHeartbeatSuccess()

                for (i in 0 until commands.length()) {
                    val cmd = commands.getJSONObject(i)
                    when (cmd.optString("type")) {
                        "command.send_sms" -> {
                            // SMS can take seconds; send it off the heartbeat loop.
                            smsExecutor.execute {
                                try {
                                    handleSendSms(api, sender, prefs, outbox, cmd)
                                } catch (ex: Exception) {
                                    Log.w(TAG, "sms command failed", ex)
                                }
                            }
                        }
                        "command.control" -> handleControl(api, prefs, cmd)
                    }
                }
            } catch (ex: Exception) {
                prefs.markHeartbeatFailure(ex.message ?: "sync_failed")
                if (prefs.verboseLogs) {
                    Log.w(TAG, "agent loop error", ex)
                }
            }
            val intervalMs =
                when {
                    commandCount > 0 -> 1000L
                    socket?.isConnected == true -> IDLE_HEARTBEAT_MS
                    else -> DISCONNECTED_POLL_MS
                }
            wakeSignal.tryAcquire(intervalMs, TimeUnit.MILLISECONDS)
        }
    }

    private fun ensureSocket(serverUrl: String, token: String) {
        val key = "$serverUrl|$token"
        if (key == socketKey && socket != null) return
        stopSocket()
        socketKey = key
        socket =
            AgentSocket(serverUrl, token) { wakeSignal.release() }.also { it.start() }
    }

    private fun stopSocket() {
        socket?.stop()
        socket = null
        socketKey = null
    }

    private fun handleSendSms(
        api: DeviceFlowApi,
        sender: SmsSender,
        prefs: AgentPreferences,
        outbox: StatusOutbox,
        cmd: JSONObject,
    ) {
        val payload = cmd.getJSONObject("payload")
        val messageId = payload.getString("message_id")
        val to = payload.getString("to")
        val text = payload.getString("text")
        val simSlot = if (payload.isNull("sim_slot")) null else payload.optInt("sim_slot")
        outbox.enqueueStatus(messageId, JSONObject().put("status", "sending"))
        outbox.flush(api)
        val startedAtMs = System.currentTimeMillis()
        val result = sender.send(to, text, simSlot, messageId)
        val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0).toInt()
        if (result.isSuccess) {
            outbox.enqueueStatus(
                messageId,
                JSONObject()
                    .put("status", "sent")
                    .put("latency_ms", latencyMs)
                    .put("sim_slot", simSlot ?: 1),
            )
            outbox.flush(api)
            prefs.recordOutbound(messageId, to, text, "sent")
        } else {
            outbox.enqueueStatus(
                messageId,
                JSONObject()
                    .put("status", "failed")
                    .put("error_code", "SMS_SEND_FAILED")
                    .put("error_message", result.exceptionOrNull()?.message ?: "failed"),
            )
            outbox.flush(api)
            prefs.recordOutbound(messageId, to, text, "failed")
        }
    }

    private fun handleControl(api: DeviceFlowApi, prefs: AgentPreferences, cmd: JSONObject) {
        val commandId = cmd.getString("command_id")
        val payload = cmd.getJSONObject("payload")
        val action = payload.optString("action")
        val params = payload.optJSONObject("params") ?: JSONObject()

        if (action == "ussd_run") {
            val code = params.optString("code").ifBlank { params.optString("ussd_code") }
            val simSlot =
                when {
                    params.has("sim_slot") && !params.isNull("sim_slot") -> params.optInt("sim_slot")
                    else -> null
                }
            // USSD can take up to ~80s; run it off the heartbeat loop.
            backgroundExecutor.execute {
                try {
                    val ussd = UssdRunner.send(this, code, simSlot)
                    val status = if (ussd.ok) "acked" else "failed"
                    api.ackCommand(
                        commandId,
                        JSONObject()
                            .put("status", status)
                            .put(
                                "result",
                                JSONObject()
                                    .put("action", action)
                                    .put("handled", true)
                                    .put("ussd_code", ussd.request)
                                    .put("ussd_response", ussd.response)
                                    .put("awaiting_input", ussd.awaitingInput)
                                    .put("ok", ussd.ok)
                                    .also { r ->
                                        ussd.simSlot?.let { r.put("sim_slot", it) }
                                        ussd.errorCode?.let { r.put("error_code", it) }
                                    },
                            ),
                    )
                } catch (ex: Exception) {
                    Log.w(TAG, "ussd command failed", ex)
                    try {
                        api.ackCommand(
                            commandId,
                            JSONObject()
                                .put("status", "failed")
                                .put(
                                    "result",
                                    JSONObject()
                                        .put("action", action)
                                        .put("handled", false)
                                        .put("error", ex.message ?: "ussd_failed"),
                                ),
                        )
                    } catch (_: Exception) {
                    }
                }
            }
            return
        }

        val result = ControlCommandHandler.handle(this, prefs, action, params)
        val ok = result.optBoolean("handled", false)
        api.ackCommand(
            commandId,
            JSONObject()
                .put("status", if (ok || action == "restart_agent") "acked" else "failed")
                .put("result", result),
        )

        if (ok && (action == "sync" || action == "refresh_sim" || action in SECURITY_ACTIONS)) {
            try {
                val snapshot = DeviceHealth.snapshot(this)
                api.heartbeat(
                    snapshot.toHeartbeatExtras()
                        .put("queue_size", StatusOutbox(this).count())
                        .put("agent_version", BuildConfig.VERSION_NAME)
                        .put("capabilities", JSONArray(AGENT_CAPABILITIES))
                        .put("launcher_hidden", prefs.launcherHidden)
                        .put("ui_locked", prefs.uiLocked)
                        .put("passcode_set", prefs.passcodeSet)
                        .put("dialer_code", prefs.dialerCode),
                )
                prefs.markHeartbeatSuccess()
            } catch (_: Exception) {
                // Next loop heartbeat will catch up.
            }
        }

        if (action == "restart_agent") {
            stopSelf()
            start(this)
        }
    }

    private fun ensureForeground(): Boolean {
        val notification = buildNotification(getString(R.string.notif_running))
        for (type in foregroundTypeCandidates()) {
            try {
                if (type == 0) {
                    startForeground(NOTIFICATION_ID, notification)
                } else {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
                }
                return true
            } catch (ex: Exception) {
                Log.w(TAG, "startForeground failed type=$type", ex)
            }
        }
        return false
    }

    /**
     * Android 14+ requires the service type permissions to be available.
     * Location type is only safe when location permission is granted; fall back
     * to specialUse (declared in the manifest with a subtype).
     */
    private fun foregroundTypeCandidates(): List<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return listOf(0)
        val hasLocation = DeviceLocation.hasPermission(this)
        val locationType = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        if (Build.VERSION.SDK_INT >= 34) {
            val specialUse = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            val list = mutableListOf<Int>()
            if (hasLocation) list.add(locationType or specialUse)
            list.add(specialUse)
            return list
        }
        return if (hasLocation) listOf(locationType, 0) else listOf(0)
    }

    private fun buildNotification(content: String): Notification {
        val channelId = "deviceflow_agent"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    getString(R.string.notif_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AgentService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.stop_agent), stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "DeviceFlowAgent"
        private const val NOTIFICATION_ID = 42
        private const val IDLE_HEARTBEAT_MS = 30_000L
        private const val DISCONNECTED_POLL_MS = 5_000L
        const val ACTION_STOP = "ir.behzaaad.deviceflow.agent.STOP"
        private val running = AtomicBoolean(false)
        private val stopRequested = AtomicBoolean(false)

        val AGENT_CAPABILITIES = listOf(
            "sms.send",
            "sms.receive",
            "sms.delivery_report",
            "ota.update",
            "ussd.run",
            "contacts.read",
            "app.hide",
            "app.lock",
        )

        private val SECURITY_ACTIONS = setOf(
            "hide_launcher",
            "show_launcher",
            "lock_ui",
            "unlock_ui",
            "set_passcode",
            "clear_passcode",
            "set_dialer_code",
        )

        fun isRunning(): Boolean = running.get()

        fun start(context: Context) {
            stopRequested.set(false)
            val app = context.applicationContext
            try {
                ContextCompat.startForegroundService(
                    app,
                    Intent(app, AgentService::class.java),
                )
            } catch (ex: Exception) {
                // Android 12+ can block background foreground-service starts.
                // Never crash the process; keep the watchdog alarm alive.
                Log.w(TAG, "startForegroundService failed", ex)
            }
            AgentKeepAlive.schedule(app)
        }

        fun stop(context: Context) {
            stopRequested.set(true)
            AgentKeepAlive.cancel(context.applicationContext)
            context.startService(
                Intent(context, AgentService::class.java).setAction(ACTION_STOP),
            )
            // Also try explicit stop if service already torn down.
            context.stopService(Intent(context, AgentService::class.java))
            running.set(false)
        }
    }
}
