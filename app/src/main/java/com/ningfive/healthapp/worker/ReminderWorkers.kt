package com.ningfive.healthapp.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ningfive.healthapp.R
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object NotificationHelper {
    const val CHANNEL_FASTING = "fasting_reminders"
    const val CHANNEL_WATER = "water_reminders"
    private const val FASTING_WORK_NAME = "fasting_goal_reminder"
    private const val WATER_WORK_NAME = "water_periodic_reminder"

    fun ensureChannels(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FASTING,
                "轻断食提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "轻断食到达目标时长时通知提醒"
            }
        )
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_WATER,
                "喝水提醒",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "白天定时提醒补充水分"
            }
        )
    }

    fun showNotification(context: Context, channelId: String, id: Int, title: String, content: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notif)
    }

    fun scheduleFastingEndReminder(context: Context, plannedEndTimeMillis: Long, planCode: String) {
        val delayMillis = plannedEndTimeMillis - System.currentTimeMillis()
        if (delayMillis <= 0L) return
        val request = OneTimeWorkRequestBuilder<FastingReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("plan_code" to planCode))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            FASTING_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelFastingEndReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(FASTING_WORK_NAME)
    }

    fun updateWaterReminder(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WATER_WORK_NAME)
            return
        }
        val req = PeriodicWorkRequestBuilder<WaterReminderWorker>(2, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            WATER_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }
}

class FastingReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val planCode = inputData.getString("plan_code") ?: "轻断食"
        NotificationHelper.showNotification(
            context = applicationContext,
            channelId = NotificationHelper.CHANNEL_FASTING,
            id = 2001,
            title = "轻断食目标已达成！",
            content = "你已完成本次 $planCode 断食计划，现在可以进入进食窗口啦。"
        )
        return Result.success()
    }
}

class WaterReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val hour = LocalTime.now().hour
        if (hour in 9..21) {
            NotificationHelper.showNotification(
                context = applicationContext,
                channelId = NotificationHelper.CHANNEL_WATER,
                id = 2002,
                title = "该喝水啦",
                content = "补充一杯温水有助于维持代谢，记得来轻卡健康打卡哦。"
            )
        }
        return Result.success()
    }
}
