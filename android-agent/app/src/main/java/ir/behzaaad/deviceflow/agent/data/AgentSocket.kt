package ir.behzaaad.deviceflow.agent.data

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps a WebSocket to the backend. Incoming events are only a wake signal:
 * the agent still fetches commands over the normal HTTP call.
 */
class AgentSocket(
    private val serverUrl: String,
    private val token: String,
    private val onWake: () -> Unit,
) {
    private val running = AtomicBoolean(false)
    private val reconnectScheduled = AtomicBoolean(false)

    @Volatile private var socket: WebSocket? = null
    @Volatile private var connected = false
    @Volatile private var retryDelayMs = 2_000L

    private val client =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()

    val isConnected: Boolean
        get() = connected

    fun start() {
        if (!running.compareAndSet(false, true)) return
        connect()
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        connected = false
        socket?.cancel()
        socket = null
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun connect() {
        if (!running.get()) return
        val request =
            try {
                Request.Builder().url(wsUrl(serverUrl, token)).build()
            } catch (ex: Exception) {
                Log.w(TAG, "bad ws url", ex)
                return
            }
        socket =
            client.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        connected = true
                        reconnectScheduled.set(false)
                        retryDelayMs = 2_000L
                        onWake()
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val type =
                            try {
                                JSONObject(text).optString("type")
                            } catch (_: Exception) {
                                ""
                            }
                        if (type == "command.available" || type == "command.control") {
                            onWake()
                        }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(1000, null)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                        scheduleReconnect()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        connected = false
                        if (running.get()) {
                            if (Log.isLoggable(TAG, Log.DEBUG)) {
                                Log.d(TAG, "ws closed: ${t.message}")
                            }
                            scheduleReconnect()
                        }
                    }
                },
            )
    }

    private fun scheduleReconnect() {
        if (!running.get()) return
        if (!reconnectScheduled.compareAndSet(false, true)) return
        val delay = retryDelayMs
        retryDelayMs = minOf(delay * 2, 30_000L)
        val thread =
            Thread {
                try {
                    Thread.sleep(delay)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                reconnectScheduled.set(false)
                if (running.get()) connect()
            }
        thread.name = "agent-ws-reconnect"
        thread.start()
    }

    companion object {
        private const val TAG = "AgentSocket"

        fun wsUrl(serverUrl: String, token: String): String {
            val trimmed = serverUrl.trim().trimEnd('/')
            val base =
                if (trimmed.endsWith("/api/v1")) {
                    trimmed.removeSuffix("/api/v1")
                } else {
                    trimmed
                }
            val wsBase =
                when {
                    base.startsWith("https://") -> "wss://" + base.removePrefix("https://")
                    base.startsWith("http://") -> "ws://" + base.removePrefix("http://")
                    else -> base
                }
            val encodedToken = URLEncoder.encode(token, "UTF-8")
            return "$wsBase/ws/agent/?token=$encodedToken"
        }
    }
}
