package com.miqat.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Switch
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MainActivity : Activity() {
    private val zone = TimeZone.getTimeZone("Africa/Cairo")
    private val refreshHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val cities = listOf(
        City("المنصورة - الدقهلية", 31.0409, 31.3785),
        City("القاهرة - القاهرة", 30.0444, 31.2357),
        City("الإسكندرية - الإسكندرية", 31.2001, 29.9187),
        City("طنطا - الغربية", 30.7865, 31.0004),
        City("الزقازيق - الشرقية", 30.5877, 31.5020),
        City("دمياط - دمياط", 31.4165, 31.8133),
        City("الجيزة - الجيزة", 30.0131, 31.2089),
        City("أسيوط - أسيوط", 27.1783, 31.1859),
        City("سوهاج - سوهاج", 26.5591, 31.6957),
        City("الأقصر - الأقصر", 25.6872, 32.6396),
        City("أسوان - أسوان", 24.0889, 32.8998),
        City("شبين الكوم - المنوفية", 30.5526, 31.0090),
        City("كفر الشيخ - كفر الشيخ", 31.1117, 30.9399),
        City("دمنهور - البحيرة", 31.0341, 30.4682),
        City("بورسعيد - بورسعيد", 31.2653, 32.3019),
        City("الإسماعيلية - الإسماعيلية", 30.5965, 32.2715),
        City("السويس - السويس", 29.9668, 32.5498),
        City("بني سويف - بني سويف", 29.0661, 31.0994),
        City("الفيوم - الفيوم", 29.3084, 30.8428),
        City("المنيا - المنيا", 28.0871, 30.7618),
        City("قنا - قنا", 26.1551, 32.7160),
        City("الخارجة - الوادي الجديد", 25.4390, 30.5586),
        City("الغردقة - البحر الأحمر", 27.2579, 33.8116),
        City("العريش - شمال سيناء", 31.1316, 33.7984),
        City("الطور - جنوب سيناء", 28.2393, 33.6211),
        City("مرسى مطروح - مطروح", 31.3543, 27.2373),
        City("بنها - القليوبية", 30.4667, 31.1833)
    )

    private lateinit var countdown: TextView
    private lateinit var nextName: TextView
    private lateinit var prayerList: LinearLayout
    private lateinit var citySelect: Spinner
    private lateinit var hanafi: Switch
    private val ticker = object : Runnable {
        override fun run() {
            if (::countdown.isInitialized) updateCountdown()
            refreshHandler.postDelayed(this, 1000L)
        }
    }

    data class City(val label: String, val latitude: Double, val longitude: Double)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("miqat_settings", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 44, 32, 32)
            setBackgroundColor(Color.rgb(16, 62, 54))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        root.addView(text("ميقات", 34f, Color.rgb(229, 194, 122)).apply { gravity = Gravity.CENTER })
        root.addView(text("مواقيت الصلاة في مصر", 17f).apply { gravity = Gravity.CENTER })
        root.addView(text("اختر المحافظة والمدينة", 17f))
        citySelect = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cities.map { it.label })
            setBackgroundColor(Color.WHITE)
            setSelection(prefs.getInt("city", 0).coerceIn(0, cities.lastIndex))
        }
        root.addView(citySelect)
        hanafi = Switch(this).apply {
            text = "حساب العصر: المذهب الحنفي"
            textSize = 16f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("hanafi", false)
        }
        root.addView(hanafi)
        nextName = text("الصلاة القادمة", 22f, Color.rgb(229, 194, 122)).apply { gravity = Gravity.CENTER }
        root.addView(nextName)
        countdown = text("--:--:--", 36f).apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(countdown)
        root.addView(text("المواقيت محسوبة فلكيًا وفق طريقة الهيئة المصرية للمساحة", 13f))
        prayerList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(prayerList)
        citySelect.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putInt("city", position).apply()
                showTimes()
            }
        }
        hanafi.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("hanafi", checked).apply()
            showTimes()
        }
        showTimes()
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(8, 16, 8, 16)
    }

    private fun schedule(date: Calendar): List<Pair<String, Date>> {
        val city = cities[citySelect.selectedItemPosition.coerceIn(0, cities.lastIndex)]
        val params = CalculationMethod.EGYPTIAN.parameters
        params.madhab = if (hanafi.isChecked) Madhab.HANAFI else Madhab.SHAFI
        val dateParts = DateComponents(date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH))
        val p = PrayerTimes(Coordinates(city.latitude, city.longitude), dateParts, params)
        return listOf("الفجر" to p.fajr, "الشروق" to p.sunrise, "الظهر" to p.dhuhr,
            "العصر" to p.asr, "المغرب" to p.maghrib, "العشاء" to p.isha)
    }

    private fun updateCountdown() {
        if (!::citySelect.isInitialized || !::hanafi.isInitialized) return
        val today = Calendar.getInstance(zone)
        val prayers = schedule(today).filterNot { it.first == "الشروق" }
        val now = System.currentTimeMillis()
        val next = prayers.firstOrNull { it.second.time > now } ?: run {
            today.add(Calendar.DAY_OF_MONTH, 1)
            schedule(today).first()
        }
        val remaining = ((next.second.time - now) / 1000L).coerceAtLeast(0L)
        nextName.text = "الصلاة القادمة: ${next.first}"
        countdown.text = String.format(Locale.US, "%02d:%02d:%02d",
            remaining / 3600L, (remaining / 60L) % 60L, remaining % 60L)
        val marker = next.second.time
        if (marker != lastNextPrayerTime) {
            lastNextPrayerTime = marker
            showTimes()
        }
    }

    private var lastNextPrayerTime: Long = -1L

    private fun showTimes() {
        if (!::prayerList.isInitialized || !::citySelect.isInitialized || !::hanafi.isInitialized) return
        val date = Calendar.getInstance(zone)
        val fmt = SimpleDateFormat("hh:mm a", Locale("ar", "EG")).apply { timeZone = zone }
        prayerList.removeAllViews()
        schedule(date).forEach { (name, time) ->
            prayerList.addView(text("$name     ${fmt.format(time)}", 23f))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHandler.removeCallbacks(ticker)
        refreshHandler.post(ticker)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(ticker)
        super.onPause()
    }
}
