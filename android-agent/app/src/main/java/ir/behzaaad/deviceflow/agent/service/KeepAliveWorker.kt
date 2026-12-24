package ir.behzaaad.deviceflow.agent.service

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Second wake-up path beside the keep-alive alarm. Runs every 15 minutes. */
class KeepAliveWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        AgentKeepAlive.ensureRunning(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "deviceflow_keepalive"

        fun schedule(context: Context) {
            try {
                val request =
                    PeriodicWorkRequestBuilder<KeepAliveWorker>(15, TimeUnit.MINUTES).build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request,
                    )
            } catch (_: Exception) {
                // WorkManager can be unavailable in direct boot; the alarm still works.
            }
        }

        fun cancel(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            } catch (_: Exception) {
            }
        }
    }
}
