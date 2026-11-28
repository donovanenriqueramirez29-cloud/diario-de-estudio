package com.boveda.app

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
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

/**
 * Recordatorio semanal de ahorro.
 *
 * WorkManager ejecuta trabajos aunque la app esté cerrada o el teléfono se
 * reinicie. Programamos uno PERIÓDICO (cada 7 días) cuyo primer disparo es el
 * próximo día elegido a las 7:00 p. m.
 *
 * La notificación NO muestra montos ni nombres de metas: la app puede estar
 * bloqueada y la pantalla de bloqueo del teléfono la vería cualquiera.
 */
object SavingsReminder {

    private const val CHANNEL_ID = "savings_reminder"
    private const val WORK_NAME = "savings_weekly_reminder"
    private const val HOUR = 19

    val DAY_LABELS = listOf("L", "M", "Mi", "J", "V", "S", "D")

    fun schedule(context: Context, dayOfWeek: Int) {
        val now = LocalDateTime.now()
        var next = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(dayOfWeek)))
            .withHour(HOUR).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusWeeks(1)
        val delay = Duration.between(now, next).toMinutes()

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        // UPDATE: si ya existía, lo reemplaza con el nuevo día.
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(context: Context) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Recordatorio de ahorro", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Un aviso por semana para separar tu ahorro" }
        )
        val name = (context.applicationContext as BovedaApp).settings.userName.value.trim().substringBefore(' ')
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("🐷 Hora de ahorrar")
            .setContentText(
                (if (name.isNotEmpty()) "$name, " else "") + "¿ya separaste algo para tus metas esta semana? Cada aporte cuenta."
            )
            .setStyle(NotificationCompat.BigTextStyle())
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1001, notification)
        } catch (e: SecurityException) {
            // Permiso revocado justo ahora: no hacemos nada.
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        SavingsReminder.show(applicationContext)
        return Result.success()
    }
}
