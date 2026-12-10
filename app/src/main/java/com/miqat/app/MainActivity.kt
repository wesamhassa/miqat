package com.miqat.app
import android.app.Activity
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import com.batoulapps.adhan.*
import com.batoulapps.adhan.data.DateComponents
import java.text.SimpleDateFormat
import java.util.*
class MainActivity: Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
 super.onCreate(savedInstanceState)
 val root=LinearLayout(this).apply { orientation=1; setPadding(32,48,32,32); setBackgroundColor(Color.rgb(16,62,54)); layoutDirection=android.view.View.LAYOUT_DIRECTION_RTL }
 val scroll=ScrollView(this); scroll.addView(root); setContentView(scroll)
 fun label(s:String,size:Float):TextView = TextView(this).apply { text=s; textSize=size; setTextColor(Color.WHITE); setPadding(8,16,8,16) }
 root.addView(label("ميقات",32f))
 root.addView(label("المنصورة، مصر — موقع افتراضي",18f))
 val toggle=Switch(this).apply { text="العصر الحنفي"; setTextColor(Color.WHITE) }; root.addView(toggle)
 val times=LinearLayout(this).apply { orientation=1 }; root.addView(times)
 fun refresh() {
 times.removeAllViews()
 val zone=TimeZone.getTimeZone("Africa/Cairo")
 val cal=Calendar.getInstance(zone)
 val params=CalculationMethod.EGYPTIAN.parameters
 params.madhab=if(toggle.isChecked) Madhab.HANAFI else Madhab.SHAFI
 val p=PrayerTimes(Coordinates(31.04,31.38),DateComponents(cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1,cal.get(Calendar.DAY_OF_MONTH)),params)
 val fmt=SimpleDateFormat("HH:mm",Locale("ar","EG")).apply { timeZone=zone }
 listOf("الفجر" to p.fajr,"الشروق" to p.sunrise,"الظهر" to p.dhuhr,"العصر" to p.asr,"المغرب" to p.maghrib,"العشاء" to p.isha).forEach { times.addView(label(it.first+"     "+fmt.format(it.second),24f)) }
 }
 toggle.setOnCheckedChangeListener { _,_ -> refresh() }; refresh()
 }
}
