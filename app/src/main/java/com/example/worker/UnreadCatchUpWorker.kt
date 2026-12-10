package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.ForegroundAppState
import com.example.data.PushTokenRepository
import com.example.data.UserPreferences
import com.example.notifications.CallNotificationManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class UnreadCatchUpWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (ForegroundAppState.isAppInForeground.value) {
            return Result.success()
        }
        val prefs = UserPreferences(applicationContext)
        val user = Firebase.auth.currentUser
        if (user == null) {
            prefs.recordCatchUpResult(System.currentTimeMillis(), "Skipped (signed out)")
            return Result.success()
        }

        return try {
            val previousCheckMs = prefs.getLastCatchUpTimestampMs()
            val repo = PushTokenRepository(applicationContext)
            val summaryResult = repo.fetchUnreadSummary(user.uid, previousCheckMs)
            val now = System.currentTimeMillis()
            summaryResult.fold(
                onSuccess = { summary ->
                    if (summary.unreadCount > 0) {
                        CallNotificationManager.showCatchUpNotification(
                            context = applicationContext,
                            unreadCount = summary.unreadCount,
                            preview = summary.lastMessagePreview
                        )
                        prefs.recordCatchUpResult(now, "${summary.unreadCount} unread update(s) found")
                    } else {
                        prefs.recordCatchUpResult(now, "All caught up (0 unread)")
                    }
                    Result.success()
                },
                onFailure = { error ->
                    Log.w(TAG, "Catch-up check failed cleanly: ${error.message}")
                    prefs.recordCatchUpResult(now, "Checked (${error::class.java.simpleName})")
                    Result.retry()
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected catch-up worker error", e)
            prefs.recordCatchUpResult(System.currentTimeMillis(), "Error: ${e.localizedMessage ?: e.message}")
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "UnreadCatchUpWorker"
    }
}

object UnreadCatchUpScheduler {
    private const val PERIODIC_WORK_NAME = "airhub_hourly_unread_catchup"
    private const val IMMEDIATE_WORK_NAME = "airhub_immediate_unread_catchup"

    fun ensureHourlyScheduled(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<UnreadCatchUpWorker>(1, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun runImmediateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<UnreadCatchUpWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
