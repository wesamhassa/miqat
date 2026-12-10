package com.miqat.app
import android.app.*
import android.content.*
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import java.util.Calendar

object CustomAlarm {
    fun prefs(c: Context) = c.getSharedPreferences("personal_alarm", Context.MODE_PRIVATE)
    fun pending(c: Context) = PendingIntent.getBroadcast(c, 700, Intent(c, CustomAlarmReceiver::class.java).setAction("miqat.ALARM"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(c: Context) {
        val a = c.getSystemService(AlarmManager::class.java)
        a.cancel(pending(c))
        val p = prefs(c)
        if (!p.getBoolean("enabled", false)) return
        val t = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, p.getInt("hour", 5))
            set(Calendar.MINUTE, p.getInt("minute", 0))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) {
            try { a.setAlarmClock(AlarmManager.AlarmClockInfo(t.timeInMillis, PendingIntent.getActivity(c, 701, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)), pending(c)); return } catch (_: SecurityException) {}
        }
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.timeInMillis, pending(c))
    }
}
class CustomAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        CustomAlarm.schedule(c)
        if (i.action != "miqat.ALARM" || !CustomAlarm.prefs(c).getBoolean("enabled", false)) return
        val p = CustomAlarm.prefs(c)
        val uri = p.getString("sound", null)?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val nm = c.getSystemService(NotificationManager::class.java)
        val channelId = "personal_alarm_" + uri.toString().hashCode()
        val channel = NotificationChannel(channelId, "منبه ميقات", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(uri, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build())
        nm.createNotificationChannel(channel)
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        nm.notify(700, Notification.Builder(c, channelId).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("منبه ميقات").setContentText("حان موعد المنبه اليومي").setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).build())
    }
}
