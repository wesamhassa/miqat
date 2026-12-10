package com.miqat.app

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.TimeZone

/**
 * Local prayer notifications. Does not download or bundle recordings.
 * Schedules five prayers for two days and refreshes at midnight/boot.
 */
object PrayerAlerts {
    private const val CHANNEL_ID = "prayer_notifications"
    private const val PREFS = "miqat_settings"
    private const val ACTION_PRAYER = "com.miqat.app.PRAYER_ALERT"
    private const val ACTION_REFRESH = "com.miqat.app.REFRESH_ALERTS"
    private val zone = TimeZone.getTimeZone("Africa/Cairo")
    private val names = arrayOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "تنبيهات الصلاة", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "تنبيهات دخول أوقات الصلاة"
        nm.createNotificationChannel(channel)
    }

    fun reschedule(context: Context) {
        createChannel(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val manager = context.getSystemService(AlarmManager::class.java)
        // Always cancel stale alarms if notification preference or coordinates change.
        for (offset in 0..1) for (i in names.indices) {
            manager.cancel(prayerPending(context, offset * 5 + i))
        }
        manager.cancel(refreshPending(context))
        if (!prefs.getBoolean("alerts_enabled", false)) return

        val lat = if (prefs.getBoolean("gps_enabled", false))
            prefs.getFloat("gps_lat", 0f).toDouble()
        else prefs.getFloat("selected_lat", 31.0409f).toDouble()
        val lon = if (prefs.getBoolean("gps_enabled", false))
            prefs.getFloat("gps_lon", 0f).toDouble()
        else prefs.getFloat("selected_lon", 31.3785f).toDouble()
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) return

        val now = System.currentTimeMillis()
        for (offset in 0..1) {
            val day = Calendar.getInstance(zone).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val params = CalculationMethod.EGYPTIAN.parameters
            params.madhab = if (prefs.getBoolean("hanafi", false)) Madhab.HANAFI else Madhab.SHAFI
            val date = DateComponents(day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH))
            val p = PrayerTimes(Coordinates(lat, lon), date, params)
            val prayers = arrayOf(p.fajr, p.dhuhr, p.asr, p.maghrib, p.isha)
            for (i in names.indices) {
                val at = prayers[i].time
                if (at > now) schedule(manager, prayerPending(context, offset * 5 + i, names[i], at), at)
            }
        }
        val tomorrow = Calendar.getInstance(zone).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        schedule(manager, refreshPending(context), tomorrow.timeInMillis)
    }

    private fun schedule(manager: AlarmManager, intent: PendingIntent, at: Long) {
        if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
            try { manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent); return } catch (_: SecurityException) {}
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    private fun prayerPending(context: Context, requestCode: Int, name: String = "", at: Long = 0L): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_PRAYER
            putExtra("prayer_name", name)
            putExtra("request_code", requestCode)
            putExtra("scheduled_at", at)
        }
        return PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun refreshPending(context: Context): PendingIntent =
        PendingIntent.getBroadcast(context, 100, Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_REFRESH
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun handle(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_REFRESH, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> reschedule(context)
            ACTION_PRAYER -> {
                if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getBoolean("alerts_enabled", false)) return
                val name = intent.getStringExtra("prayer_name") ?: return
                if (name !in names) return
                val scheduledAt = intent.getLongExtra("scheduled_at", 0L)
                val now = System.currentTimeMillis()
                // Avoid playing stale or early alarms after clock changes or delayed delivery.
                if (scheduledAt <= 0L || now < scheduledAt || now - scheduledAt > 10 * 60_000L) {
                    reschedule(context)
                    return
                }
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val deliveredKey = "delivered_$name"
                if (prefs.getLong(deliveredKey, 0L) == scheduledAt) return
                prefs.edit().putLong(deliveredKey, scheduledAt).apply()
                try {
                    context.startForegroundService(Intent(context, AlarmSoundService::class.java).putExtra("adhan",true).putExtra("title", "حان وقت صلاة $name").putExtra("sound", context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(if (name == "الفجر") "fajr_sound" else "prayer_sound", null)))
                    return
                } catch (_: Exception) {}
                if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
                createChannel(context)
                val notification = Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("حان وقت صلاة $name")
                    .setContentText("ميقات — موعد الصلاة حسب موقعك المختار")
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .build()
                context.getSystemService(NotificationManager::class.java)
                    .notify(intent.getIntExtra("request_code", 0), notification)
            }
        }
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerAlerts.handle(context, intent)
    }
}
