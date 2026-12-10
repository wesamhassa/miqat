package com.miqat.app
import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.*

class AlarmSoundService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == "snooze") {
            val alarm = getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(this, 702, Intent(this, CustomAlarmReceiver::class.java).setAction("miqat.SNOOZE"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val at = System.currentTimeMillis()+300000
            if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
                try { alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi) } catch (_: SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi) }
            } else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi)
            stopSelf(); return START_NOT_STICKY
        }
        val title = intent?.getStringExtra("title") ?: "منبه ميقات"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("alarm_playback_v1","تشغيل المنبه",NotificationManager.IMPORTANCE_HIGH).apply { setSound(null,null) })
        fun action(name: String, code: Int) = PendingIntent.getService(this,code,Intent(this,AlarmSoundService::class.java).setAction(name),PendingIntent.FLAG_IMMUTABLE)
        val builder = Notification.Builder(this,"alarm_playback_v1").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setOngoing(true).setCategory(Notification.CATEGORY_ALARM).addAction(Notification.Action.Builder(null,"إيقاف",action("stop",710)).build())
        if (intent?.getBooleanExtra("personal",false)==true) builder.addAction(Notification.Action.Builder(null,"غفوة 5 دقائق",action("snooze",711)).build())
        startForeground(710,builder.build())
        handler.removeCallbacksAndMessages(null)
        player?.release(); player=null
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val fullAdhan = intent?.getBooleanExtra("adhan",false) == true && intent.getStringExtra("sound") != null
        val chosen = intent?.getStringExtra("sound")?.let { Uri.parse(it) } ?: fallback
        for (uri in listOf(chosen,fallback).distinct()) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK)
                p.setDataSource(this,uri)
                p.isLooping = !fullAdhan
                p.setOnCompletionListener { stopSelf() }
                p.setOnPreparedListener { it.start() }
                p.setOnErrorListener { _,_,_ -> stopSelf(); true }
                p.prepareAsync(); player=p; break
            } catch (_: Exception) { p.release() }
        }
        handler.postDelayed({stopSelf()},if(fullAdhan) 900000L else 120000L)
        return START_NOT_STICKY
    }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); player?.release(); player=null; stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy() }
}
