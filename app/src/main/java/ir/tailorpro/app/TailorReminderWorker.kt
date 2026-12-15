package ir.tailorpro.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.ibm.icu.util.PersianCalendar
import com.ibm.icu.util.Calendar
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val REMINDER_CHANNEL_ID = "tailorpro_order_reminders"
private const val REMINDER_WORK_NAME = "tailorpro_order_reminders_periodic"

object TailorReminderScheduler {
    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        manager.enqueueUniqueWork(
            "tailorpro_order_reminders_initial",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<TailorReminderWorker>()
                .setInitialDelay(20, TimeUnit.SECONDS)
                .build()
        )
        manager.enqueueUniquePeriodicWork(
            REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<TailorReminderWorker>(12, TimeUnit.HOURS).build()
        )
    }
}

class TailorReminderWorker(
    context: Context,
    parameters: WorkerParameters
) : Worker(context, parameters) {

    override fun doWork(): Result {
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        return try {
            val database = TailorDatabase(applicationContext)
            val today = PersianCalendar().apply { time = Date(); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            val todayKey = dateKey(today)
            val prefs = applicationContext.getSharedPreferences("tailorpro_reminders", Context.MODE_PRIVATE)

            database.getOrders()
                .filter { it.status != "تحویل‌شده" && it.status != "لغوشده" }
                .forEach { order ->
                    val due = parsePersianDate(order.dueDate) ?: return@forEach
                    val dayDiff = due.get(Calendar.JULIAN_DAY) - today.get(Calendar.JULIAN_DAY)
                    val category = when {
                        dayDiff < 0 -> "overdue"
                        dayDiff == 0 -> "today"
                        dayDiff <= 2 -> "soon"
                        else -> return@forEach
                    }
                    val key = "order_${order.id}_${todayKey}_${category}"
                    if (prefs.getBoolean(key, false)) return@forEach

                    val title = when (category) {
                        "overdue" -> "سفارش از موعد تحویل گذشته"
                        "today" -> "موعد تحویل سفارش امروز است"
                        else -> "موعد تحویل سفارش نزدیک است"
                    }
                    val dateText = order.dueDate.ifBlank { "بدون تاریخ" }
                    val body = "${order.garmentType} • ${order.customerName} • موعد: ${dateText}"
                    val openApp = PendingIntent.getActivity(
                        applicationContext,
                        order.id.toInt(),
                        Intent(applicationContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val notification = NotificationCompat.Builder(applicationContext, REMINDER_CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                        .setContentIntent(openApp)
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .build()
                    NotificationManagerCompat.from(applicationContext).notify(order.id.toInt(), notification)
                    prefs.edit().putBoolean(key, true).apply()
                }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "یادآوری سفارش‌های خیاطی",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "یادآوری موعد تحویل و سفارش‌های عقب‌افتاده"
            }
            applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun parsePersianDate(value: String): PersianCalendar? {
        val digits = value.map { ch ->
            when (ch) {
                in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                else -> ch
            }
        }.joinToString("")
        val parts = digits.split('/', '-', '.', ' ').filter { it.isNotBlank() }
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (year !in 1300..1500 || month !in 1..12 || day !in 1..31) return null
        val parsed = PersianCalendar(Locale("fa", "IR")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return parsed.takeIf {
            it.get(Calendar.YEAR) == year &&
                it.get(Calendar.MONTH) == month - 1 &&
                it.get(Calendar.DAY_OF_MONTH) == day
        }
    }

    private fun dateKey(calendar: PersianCalendar): String =
        "%04d/%02d/%02d".format(Locale.ROOT, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
}
