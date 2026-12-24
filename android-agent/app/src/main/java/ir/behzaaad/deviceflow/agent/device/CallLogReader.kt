package ir.behzaaad.deviceflow.agent.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

object CallLogReader {
    fun read(context: Context, limit: Int = 100): JSONObject {
        if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return JSONObject()
                .put("ok", false)
                .put("error", "call_log_permission_denied")
                .put("calls", JSONArray())
        }
        val safeLimit = limit.coerceIn(1, 500)
        val calls = JSONArray()
        val projection =
            arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.CACHED_NAME,
            )
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { cursor ->
                val numberIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                while (cursor.moveToNext() && calls.length() < safeLimit) {
                    calls.put(
                        JSONObject()
                            .put("number", if (numberIdx >= 0) cursor.getString(numberIdx).orEmpty() else "")
                            .put("type", if (typeIdx >= 0) cursor.getInt(typeIdx) else 0)
                            .put("date_ms", if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L)
                            .put("duration_sec", if (durIdx >= 0) cursor.getLong(durIdx) else 0L)
                            .put("name", if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""),
                    )
                }
            }
        } catch (ex: SecurityException) {
            return JSONObject()
                .put("ok", false)
                .put("error", "call_log_permission_denied")
                .put("calls", JSONArray())
        } catch (ex: Exception) {
            return JSONObject()
                .put("ok", false)
                .put("error", ex.message ?: "call_log_read_failed")
                .put("calls", JSONArray())
        }
        return JSONObject()
            .put("ok", true)
            .put("calls", calls)
            .put("count", calls.length())
    }
}
