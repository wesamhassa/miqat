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
 override fun onReceive(c: Context,i: Intent) {
 if(i.action != "miqat.SNOOZE") CustomAlarm.schedule(c)
 if(i.action !in listOf("miqat.ALARM","miqat.SNOOZE") || !CustomAlarm.prefs(c).getBoolean("enabled",false)) return
 try { c.startForegroundService(Intent(c,AlarmSoundService::class.java).putExtra("sound",CustomAlarm.prefs(c).getString("sound",null)).putExtra("personal",true)) } catch (_: Exception) {
 val nm=c.getSystemService(NotificationManager::class.java)
 nm.createNotificationChannel(NotificationChannel("alarm_fallback","تنبيه المنبه",NotificationManager.IMPORTANCE_HIGH))
 nm.notify(700,Notification.Builder(c,"alarm_fallback").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("حان موعد المنبه").build())
 }
 }
}
