package com.miqat.app

import android.content.Context
import android.widget.*
import android.view.View
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

object WorshipTools {
    fun bearing(lat: Double, lon: Double): Double {
        val a = Math.toRadians(lat)
        val b = Math.toRadians(21.4225)
        val d = Math.toRadians(39.8262 - lon)
        return (Math.toDegrees(atan2(sin(d), cos(a)*tan(b)-sin(a)*cos(d))) + 360.0) % 360.0
    }
    fun add(context: Context, root: LinearLayout, color: Int, coordinates: () -> Pair<Double,Double>) {
        val prefs = context.getSharedPreferences("worship_tools", Context.MODE_PRIVATE)
        fun label(s: String, size: Float = 18f) = TextView(context).apply {
            text = s; textSize = size; setTextColor(color); setPadding(8,12,8,12)
        }
        root.addView(label("التقويم الهجري",24f))
        val today = LocalDate.now(ZoneId.of("Africa/Cairo"))
        val hijri = runCatching { HijrahDate.from(today).format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale("ar"))) }.getOrDefault("غير متاح")
        root.addView(label(hijri + " هـ — تقريبي، قد يختلف عن الرؤية الشرعية"))
        root.addView(label("اتجاه القبلة",24f))
        val direction = label("")
        fun update() {
            val (lat,lon) = coordinates()
            direction.text = String.format(Locale.US,"%.1f°",bearing(lat,lon)) + " من الشمال الحقيقي باتجاه عقارب الساعة"
        }
        update()
        root.addView(direction)
        root.addView(Button(context).apply { text = "تحديث اتجاه القبلة"; setOnClickListener { update() } })
        root.addView(Button(context).apply {
            text = "فتح بوصلة القبلة"
            setOnClickListener {
                val (lat,lon) = coordinates()
                context.startActivity(android.content.Intent(context,QiblaActivity::class.java).putExtra("lat",lat).putExtra("lon",lon))
            }
        })
        root.addView(label("السبحة الإلكترونية",24f))
        val count = label(prefs.getInt("count",0).toString(),36f)
        root.addView(count)
        root.addView(Button(context).apply { text = "سبحان الله"; setOnClickListener {
            val n = (prefs.getInt("count",0)+1).coerceAtMost(999999)
            prefs.edit().putInt("count",n).apply(); count.text = n.toString()
        } })
        root.addView(Button(context).apply { text = "تصفير العداد"; setOnClickListener {
            prefs.edit().putInt("count",0).apply(); count.text = "0"
        } })
        root.addView(label("أذكار مختارة",24f))
        root.addView(label("سبحان الله وبحمده — مائة مرة\nسبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر\nأستغفر الله وأتوب إليه"))
    }
}
