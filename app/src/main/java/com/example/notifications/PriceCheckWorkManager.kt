package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.EShopRadarApplication
import com.example.MainActivity
import com.example.R
import com.example.domain.AppPreferences
import com.example.domain.PriceChangeType
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Ultra battery-friendly WorkManager worker that checks live prices for favorited eShop-Prices games:
 * - Respects Android Power Save Mode (smart defer for background runs)
 * - Uses WorkManager flex windows & Doze batching (zero WakeLocks, zero ForegroundService)
 * - Automatically cancels periodic background work when no trackable favorites remain
 * - Posts native Android notifications with the game's current price when drops or rises happen
 */
class PriceCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? EShopRadarApplication ?: return Result.success()
        val container = app.container

        val prefs = container.userPreferencesRepository.preferences.first()
        val isManualRun = inputData.getBoolean(KEY_FORCE_REFRESH, false)
        val targetGameId = inputData.getLong(KEY_TARGET_GAME_ID, -1L).takeIf { it > 0L }

        // If user disabled automatic tracking and this is a scheduled background wakeup, exit cleanly
        if (!isManualRun && targetGameId == null && !prefs.priceAlertsEnabled) {
            container.priceCheckScheduler.cancelPeriodicWork()
            return Result.success()
        }

        // Smart Battery Saver Deferral: skip scheduled background wakeups while Power Saver is active
        if (!isManualRun && targetGameId == null && prefs.batterySaverSmartDefer) {
            val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager?.isPowerSaveMode == true) {
                container.userPreferencesRepository.recordSyncTelemetry(
                    timestampMs = System.currentTimeMillis(),
                    summary = "Pil Tasarrufu aktif — kontrol ertelendi"
                )
                return Result.success()
            }
        }

        val favorites = container.database.favoriteGameDao().getAllFavoritesSnapshot()
        val hasTrackableFavorites = favorites.any { it.toDomain().isTrackable }

        // Zero wasted wakeups: if no trackable favorites exist, cancel background schedule
        if (!hasTrackableFavorites) {
            if (!isManualRun) {
                container.priceCheckScheduler.cancelPeriodicWork()
            }
            return Result.success()
        }

        val summary = container.priceMonitorEngine.runCheck(
            preferences = prefs,
            targetGameId = targetGameId,
            forceRefresh = isManualRun,
            onAlertCreated = { dispatch ->
                postSystemPriceNotification(dispatch, prefs.vibrationEnabled)
            }
        )

        container.userPreferencesRepository.recordSyncTelemetry(
            timestampMs = System.currentTimeMillis(),
            summary = summary.summaryText
        )

        return if (summary.stoppedByCircuitBreaker && !isManualRun && runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private fun postSystemPriceNotification(
        dispatch: PriceAlertDispatch,
        vibrationEnabled: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            dispatch.notificationId.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIcon = R.mipmap.ic_launcher
        val priority = when (dispatch.changeType) {
            PriceChangeType.TARGET_HIT, PriceChangeType.PRICE_DROP -> NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(
            applicationContext,
            PriceCheckScheduler.CHANNEL_PRICE_ALERTS
        )
            .setSmallIcon(smallIcon)
            .setContentTitle(dispatch.title)
            .setContentText(dispatch.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(dispatch.message))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!vibrationEnabled) {
            builder.setVibrate(longArrayOf(0L))
        }

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(dispatch.notificationId.toInt(), builder.build())
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "eshop_radar_smart_price_monitor"
        const val UNIQUE_MANUAL_WORK_NAME = "eshop_radar_manual_price_check"
        const val KEY_FORCE_REFRESH = "force_refresh"
        const val KEY_TARGET_GAME_ID = "target_game_id"
    }
}

/**
 * Coordinates battery-optimized WorkManager scheduling with Doze-friendly flex intervals,
 * Wi-Fi / battery constraints, automatic zero-wakeup cancellation, and per-game baseline triggers.
 */
class PriceCheckScheduler(
    private val context: Context
) {
    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_PRICE_ALERTS,
                "Fiyat Uyarıları",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Favori oyunların fiyat düşüşü ve fiyat artışı bildirimleri."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun syncSchedule(
        preferences: AppPreferences,
        hasTrackableFavorites: Boolean
    ) {
        val workManager = WorkManager.getInstance(context)
        if (!preferences.priceAlertsEnabled || !hasTrackableFavorites) {
            workManager.cancelUniqueWork(PriceCheckWorker.UNIQUE_PERIODIC_WORK_NAME)
            return
        }

        val networkType = if (preferences.wifiOnlySync) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .setRequiresBatteryNotLow(preferences.batterySaverSmartDefer)
            .build()

        val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(
            repeatInterval = preferences.syncInterval.hours,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
            flexTimeInterval = preferences.syncInterval.flexMinutes,
            flexTimeIntervalUnit = TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.MINUTES
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            PriceCheckWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelPeriodicWork() {
        WorkManager.getInstance(context).cancelUniqueWork(PriceCheckWorker.UNIQUE_PERIODIC_WORK_NAME)
    }

    /**
     * Immediately fetches the initial baseline price for a newly added favorite game
     * using a single constrained lightweight WorkManager task.
     */
    fun scheduleSingleGameCheck(gameId: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val input = Data.Builder()
            .putLong(PriceCheckWorker.KEY_TARGET_GAME_ID, gameId)
            .putBoolean(PriceCheckWorker.KEY_FORCE_REFRESH, true)
            .build()

        val request = OneTimeWorkRequestBuilder<PriceCheckWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "eshop_radar_baseline_game_$gameId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun triggerManualCheckNow() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val input = Data.Builder()
            .putBoolean(PriceCheckWorker.KEY_FORCE_REFRESH, true)
            .build()

        val request = OneTimeWorkRequestBuilder<PriceCheckWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            PriceCheckWorker.UNIQUE_MANUAL_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    companion object {
        const val CHANNEL_PRICE_ALERTS = "eshop_radar_price_alerts"
    }
}
