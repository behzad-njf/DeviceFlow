package ir.behzaaad.deviceflow.agent.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads an APK from the backend release URL, verifies its checksum, and
 * hands it to the system PackageInstaller (the user confirms installation).
 */
object OtaUpdater {
    data class UpdateRequest(
        val version: String,
        val downloadUrl: String,
        val checksumSha256: String = "",
    )

    fun parse(params: Map<String, Any?>): UpdateRequest? {
        val version = params["version"]?.toString() ?: return null
        val url = params["download_url"]?.toString() ?: return null
        return UpdateRequest(
            version = version,
            downloadUrl = url,
            checksumSha256 = params["checksum_sha256"]?.toString().orEmpty(),
        )
    }

    fun install(context: Context, params: JSONObject): JSONObject {
        val action = "install_update"
        val version = params.optString("version").trim()
        val url = params.optString("download_url").trim()
        val checksum = params.optString("checksum_sha256").trim().lowercase()
        if (url.isBlank()) {
            return JSONObject()
                .put("action", action)
                .put("handled", false)
                .put("error", "missing_download_url")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            try {
                val settings = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settings)
            } catch (_: Exception) {
            }
            return JSONObject()
                .put("action", action)
                .put("handled", false)
                .put("error", "install_permission_required")
        }

        return try {
            val apk = File(context.cacheDir, "update-${safeName(version)}.apk")
            download(url, apk)
            if (checksum.isNotBlank()) {
                val actual = sha256(apk)
                if (!actual.equals(checksum, ignoreCase = true)) {
                    apk.delete()
                    return JSONObject()
                        .put("action", action)
                        .put("handled", false)
                        .put("error", "checksum_mismatch")
                        .put("expected", checksum)
                        .put("actual", actual)
                }
            }

            val installer = context.packageManager.packageInstaller
            val sessionParams =
                PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                    .apply { setSize(apk.length()) }
            val sessionId = installer.createSession(sessionParams)
            val resultIntent =
                Intent(ACTION_INSTALL_RESULT)
                    .setPackage(context.packageName)
                    .putExtra(EXTRA_VERSION, version)
            val pendingResult = PendingIntent.getBroadcast(
                context,
                sessionId,
                resultIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    FileInputStream(apk).use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
                session.commit(pendingResult.intentSender)
            }
            JSONObject()
                .put("action", action)
                .put("handled", true)
                .put("installing", true)
                .put("version", version)
        } catch (ex: Exception) {
            JSONObject()
                .put("action", action)
                .put("handled", false)
                .put("error", ex.message ?: "install_failed")
        }
    }

    private fun download(url: String, target: File) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code downloading update")
            }
            conn.inputStream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }

    const val ACTION_INSTALL_RESULT = "ir.behzaaad.deviceflow.agent.INSTALL_RESULT"
    const val EXTRA_VERSION = "version"
}
