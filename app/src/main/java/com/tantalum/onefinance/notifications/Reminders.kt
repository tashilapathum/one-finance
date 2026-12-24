package com.tantalum.onefinance.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import com.tantalum.onefinance.MainActivity
import com.tantalum.onefinance.R
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.BillRepository
import com.tantalum.onefinance.data.repository.LoanRepository
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Channels {
    const val DAILY = "daily_reminder"
    const val BILLS = "bills"

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(DAILY, context.getString(R.string.channel_daily), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(BILLS, context.getString(R.string.channel_bills), NotificationManager.IMPORTANCE_HIGH))
    }

    fun canPost(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, channel: String, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_notify).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build()
        @Suppress("MissingPermission") NotificationManagerCompat.from(context).notify(id, n)
    }
}

/** Schedules the daily "log your day" nudge and the morning bills check. */
class ReminderScheduler(private val context: Context) {
    private val wm get() = WorkManager.getInstance(context)

    fun apply(dailyEnabled: Boolean, minuteOfDay: Int, billsEnabled: Boolean) {
        if (dailyEnabled) scheduleDaily(minuteOfDay) else wm.cancelUniqueWork(DAILY)
        if (billsEnabled) {
            wm.enqueueUniquePeriodicWork(BILLS, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BillsWorker>(1, TimeUnit.DAYS).setInitialDelay(delayUntil(9 * 60), TimeUnit.MILLISECONDS).build())
        } else wm.cancelUniqueWork(BILLS)
    }

    fun scheduleDaily(minuteOfDay: Int) {
        wm.enqueueUniqueWork(DAILY, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DailyReminderWorker>().setInitialDelay(delayUntil(minuteOfDay), TimeUnit.MILLISECONDS).build())
    }

    private fun delayUntil(minuteOfDay: Int): Long {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    companion object {
        const val DAILY = "daily-reminder"
        const val BILLS = "bills-check"
    }
}

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val settings: SettingsRepository by inject()
    override suspend fun doWork(): Result {
        val s = settings.settings.first()
        if (!s.dailyReminder) return Result.success()
        Channels.post(applicationContext, Channels.DAILY, 1001, applicationContext.getString(R.string.daily_title), applicationContext.getString(R.string.daily_body))
        ReminderScheduler(applicationContext).scheduleDaily(s.reminderMinuteOfDay) // chain the next one at the exact time
        return Result.success()
    }
}

class BillsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val bills: BillRepository by inject()
    private val loans: LoanRepository by inject()
    override suspend fun doWork(): Result {
        val today = LocalDate.now()
        bills.bills.first().filter { it.remind && it.isDue(today) && it.dueDate != null && !it.dueDate.isAfter(today) }.forEach { b ->
            val text = if (b.dueDate!!.isBefore(today)) applicationContext.getString(R.string.bill_overdue_body, b.title)
            else applicationContext.getString(R.string.bill_due_body, b.title)
            Channels.post(applicationContext, Channels.BILLS, 2000 + b.id.toInt(), applicationContext.getString(R.string.bills), text)
        }
        loans.loans.first().filter { !it.settled && it.dueDate == today }.forEach { l ->
            Channels.post(applicationContext, Channels.BILLS, 3000 + l.id.toInt(), applicationContext.getString(R.string.loans),
                applicationContext.getString(R.string.loan_due_body, l.person))
        }
        return Result.success()
    }
}
