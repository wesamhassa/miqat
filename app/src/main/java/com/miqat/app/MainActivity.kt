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
    private var preview: android.media.MediaPlayer? = null
    private var themeIndex = 0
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

    private var gpsCity: City? = null
    private lateinit var locationStatus: TextView
    private var locationSignal: android.os.CancellationSignal? = null
    private lateinit var countdown: TextView
    private lateinit var nextName: TextView
    private lateinit var prayerList: LinearLayout
    private lateinit var citySelect: Spinner
    private lateinit var hanafi: Switch
    private lateinit var alertsSwitch: Switch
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
        themeIndex = prefs.getInt("theme_style", 0).coerceIn(0, 3)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 44, 32, 32)
            setBackgroundColor(MiqatPalette.backgrounds[themeIndex])
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        root.addView(text("ميقات", 34f, MiqatPalette.primary[themeIndex]).apply { gravity = Gravity.CENTER })
        root.addView(text("مواقيت الصلاة في مصر", 17f).apply { gravity = Gravity.CENTER })
        root.addView(text("مظهر التطبيق", 17f))
        root.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, MiqatPalette.names)
            setBackgroundColor(Color.WHITE)
            setSelection(themeIndex)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (position != themeIndex) {
                        prefs.edit().putInt("theme_style", position).apply()
                        recreate()
                    }
                }
            }
        })
        root.addView(text("اختر المحافظة والمدينة", 17f))
        citySelect = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cities.map { it.label })
            setBackgroundColor(Color.WHITE)
            setSelection(prefs.getInt("city", 0).coerceIn(0, cities.lastIndex))
        }
        root.addView(citySelect)
        locationStatus = text("الموقع: اختيار يدوي", 15f)
        root.addView(locationStatus)
        if (prefs.getBoolean("gps_enabled", false)) {
            gpsCity = City("موقعي", prefs.getFloat("gps_lat", 0f).toDouble(), prefs.getFloat("gps_lon", 0f).toDouble())
            locationStatus.text = "الموقع: آخر موقع محفوظ"
        }
        root.addView(android.widget.Button(this).apply {
            text = "حدد موقعي تلقائيًا"
            setOnClickListener { locate() }
        })
        root.addView(android.widget.Button(this).apply {
            text = "العودة إلى المحافظة المختارة"
            setOnClickListener {
                locationSignal?.cancel()
                gpsCity = null
                locationStatus.text = "الموقع: اختيار يدوي"
                prefs.edit().putBoolean("gps_enabled", false).apply()
                saveCityCoordinates()
                PrayerAlerts.reschedule(this@MainActivity)
                showTimes()
            }
        })
        hanafi = Switch(this).apply {
            text = "حساب العصر: المذهب الحنفي"
            textSize = 16f
            setTextColor(MiqatPalette.primary[themeIndex])
            isChecked = prefs.getBoolean("hanafi", false)
        }
        root.addView(hanafi)
        alertsSwitch = Switch(this).apply {
            text = "تنبيهات الصلوات الخمس"
            textSize = 16f
            setTextColor(MiqatPalette.primary[themeIndex])
            isChecked = prefs.getBoolean("alerts_enabled", false)
        }
        root.addView(alertsSwitch)
        root.addView(text("فعّل صلاحية المنبه الدقيق لضبط موعد الرنين. قد يتأخر التنبيه دونها.", 13f))
        alertsSwitch.setOnCheckedChangeListener { _, enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED) {
                alertsSwitch.isChecked = false
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42)
            } else {
                prefs.edit().putBoolean("alerts_enabled", enabled).apply()
                PrayerAlerts.reschedule(this@MainActivity)
            }
        }
        for ((code, label, key) in listOf(52 to "أذان الفجر",53 to "أذان بقية الصلوات").map { Triple(it.first,it.second,if(it.first==52) "fajr_sound" else "prayer_sound") }) {
            root.addView(android.widget.Button(this).apply {
                text = "اختيار " + label
                setOnClickListener {
                    startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                        type = "audio/*"
                        addCategory(android.content.Intent.CATEGORY_OPENABLE)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    },code)
                }
            })
            root.addView(android.widget.Button(this).apply {
                text = "اختبار " + label
                setOnClickListener {
                    startForegroundService(android.content.Intent(this@MainActivity,AlarmSoundService::class.java).putExtra("adhan",true).putExtra("sound",prefs.getString(key,null)).putExtra("title",label))
                }
            })
        }
        PrayerAlerts.createChannel(this)
        val alarmPrefs = CustomAlarm.prefs(this)
        root.addView(text("المنبه الشخصي", 24f))
        root.addView(android.widget.Button(this).apply {
            text = String.format(Locale.US, "وقت المنبه %02d:%02d", alarmPrefs.getInt("hour",5), alarmPrefs.getInt("minute",0))
            setOnClickListener {
                android.app.TimePickerDialog(this@MainActivity, { _, h, m ->
                    alarmPrefs.edit().putInt("hour",h).putInt("minute",m).apply()
                    text = String.format(Locale.US, "وقت المنبه %02d:%02d",h,m)
                    CustomAlarm.schedule(this@MainActivity)
                }, alarmPrefs.getInt("hour",5),alarmPrefs.getInt("minute",0),true).show()
            }
        })
        root.addView(android.widget.Button(this).apply {
            text = "اختيار صوت من الهاتف"
            setOnClickListener {
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                    type = "audio/*"
                    addCategory(android.content.Intent.CATEGORY_OPENABLE)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }, 51)
            }
        })
        root.addView(android.widget.Button(this).apply {
            text = "معاينة الصوت / إيقاف"
            setOnClickListener {
                if (preview != null) { preview?.release(); preview = null }
                else try {
                    val uri = alarmPrefs.getString("sound",null)?.let { android.net.Uri.parse(it) } ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                    preview = android.media.MediaPlayer.create(this@MainActivity,uri)
                    preview?.setOnCompletionListener { it.release(); preview = null }
                    preview?.start()
                } catch (_: Exception) { preview?.release(); preview = null }
            }
        })
        root.addView(Switch(this).apply {
            text = "تفعيل المنبه اليومي"
            setTextColor(MiqatPalette.primary[themeIndex])
            isChecked = alarmPrefs.getBoolean("enabled",false)
            setOnCheckedChangeListener { _, enabled ->
                alarmPrefs.edit().putBoolean("enabled",enabled).apply()
                CustomAlarm.schedule(this@MainActivity)
                if (enabled && android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),43)
            }
        })
        root.addView(android.widget.Button(this).apply {
            text = "السماح بالمنبه الدقيق"
            setOnClickListener {
                if (android.os.Build.VERSION.SDK_INT >= 31) startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + packageName)))
            }
        })
        root.addView(android.widget.Button(this).apply {
            text = "اختبار الرنين الآن"
            setOnClickListener {
                startForegroundService(android.content.Intent(this@MainActivity,AlarmSoundService::class.java).putExtra("sound",alarmPrefs.getString("sound",null)).putExtra("title","اختبار الرنين"))
            }
        })
        root.addView(android.widget.Button(this).apply {
            text = "إيقاف الرنين"
            setOnClickListener { stopService(android.content.Intent(this@MainActivity,AlarmSoundService::class.java)) }
        })
        nextName = text("الصلاة القادمة", 22f, MiqatPalette.primary[themeIndex]).apply { gravity = Gravity.CENTER }
        root.addView(nextName)
        countdown = text("--:--:--", 36f).apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(countdown)
        root.addView(text("المواقيت محسوبة فلكيًا وفق طريقة الهيئة المصرية للمساحة", 13f))
        prayerList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(prayerList)
        WorshipTools.add(this, root, MiqatPalette.primary[themeIndex]) {
            val city = gpsCity ?: cities[citySelect.selectedItemPosition.coerceIn(0, cities.lastIndex)]
            city.latitude to city.longitude
        }
        citySelect.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putInt("city", position).apply()
                if (gpsCity == null) {
                    saveCityCoordinates()
                    PrayerAlerts.reschedule(this@MainActivity)
                }
                showTimes()
            }
        }
        hanafi.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("hanafi", checked).apply()
            PrayerAlerts.reschedule(this@MainActivity)
            showTimes()
        }
        saveCityCoordinates()
        PrayerAlerts.reschedule(this@MainActivity)
        showTimes()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode in 52..53 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                getSharedPreferences("miqat_settings",MODE_PRIVATE).edit().putString(if(requestCode==52) "fajr_sound" else "prayer_sound",uri.toString()).apply()
                android.widget.Toast.makeText(this,"تم حفظ صوت الأذان",android.widget.Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { android.widget.Toast.makeText(this,"تعذر حفظ الصوت",android.widget.Toast.LENGTH_SHORT).show() }
        }
        if (requestCode == 51 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                CustomAlarm.prefs(this).edit().putString("sound",uri.toString()).apply()
                android.widget.Toast.makeText(this,"تم حفظ الصوت",android.widget.Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                android.widget.Toast.makeText(this,"تعذر حفظ الصوت",android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveCityCoordinates() {
        val city = cities[citySelect.selectedItemPosition.coerceIn(0, cities.lastIndex)]
        getSharedPreferences("miqat_settings", MODE_PRIVATE).edit()
            .putFloat("selected_lat", city.latitude.toFloat())
            .putFloat("selected_lon", city.longitude.toFloat())
            .apply()
    }

    private fun locate() {
        val fine = android.Manifest.permission.ACCESS_FINE_LOCATION
        val coarse = android.Manifest.permission.ACCESS_COARSE_LOCATION
        if (checkSelfPermission(fine) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(coarse) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(fine, coarse), 41)
            return
        }
        val manager = getSystemService(android.location.LocationManager::class.java)
        val provider = if (checkSelfPermission(fine) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
            manager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER))
            android.location.LocationManager.GPS_PROVIDER
        else android.location.LocationManager.NETWORK_PROVIDER
        if (!manager.isProviderEnabled(provider)) {
            locationStatus.text = "فعّل الموقع في إعدادات الهاتف ثم حاول مجددًا"
            return
        }
        locationStatus.text = "جارٍ تحديد الموقع..."
        locationSignal?.cancel()
        val signal = android.os.CancellationSignal()
        locationSignal = signal
        fun accept(location: android.location.Location?) {
            if (signal.isCanceled || isDestroyed) return
            if (location == null) {
                locationStatus.text = "تعذر تحديد الموقع؛ اختر المحافظة أو حاول مجددًا"
                return
            }
            gpsCity = City("موقعي", location.latitude, location.longitude)
            getSharedPreferences("miqat_settings", MODE_PRIVATE).edit()
                .putBoolean("gps_enabled", true)
                .putFloat("gps_lat", location.latitude.toFloat())
                .putFloat("gps_lon", location.longitude.toFloat())
                .apply()
            PrayerAlerts.reschedule(this@MainActivity)
            locationStatus.text = String.format(Locale.US, "الموقع: %.4f, %.4f", location.latitude, location.longitude)
            showTimes()
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                manager.getCurrentLocation(provider, signal, mainExecutor) { accept(it) }
            } else {
                val listener = object : android.location.LocationListener {
                    override fun onLocationChanged(location: android.location.Location) {
                        manager.removeUpdates(this)
                        accept(location)
                    }
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                }
                signal.setOnCancelListener { manager.removeUpdates(listener) }
                manager.requestSingleUpdate(provider, listener, android.os.Looper.getMainLooper())
            }
            refreshHandler.postDelayed({
                if (!signal.isCanceled && locationSignal === signal &&
                    locationStatus.text == "جارٍ تحديد الموقع...") {
                    signal.cancel()
                    locationStatus.text = "انتهت مهلة تحديد الموقع؛ حاول مجددًا"
                }
            }, 30000L)
        } catch (e: SecurityException) {
            locationStatus.text = "لم يتم منح إذن الموقع"
        } catch (e: IllegalArgumentException) {
            locationStatus.text = "خدمة الموقع غير متاحة"
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.any { it == android.content.pm.PackageManager.PERMISSION_GRANTED }) locate()
            else locationStatus.text = "يمكنك اختيار المحافظة يدويًا دون إذن الموقع"
        } else if (requestCode == 42) {
            val granted = grantResults.any { it == android.content.pm.PackageManager.PERMISSION_GRANTED }
            getSharedPreferences("miqat_settings", MODE_PRIVATE).edit()
                .putBoolean("alerts_enabled", granted).apply()
            alertsSwitch.isChecked = granted
            PrayerAlerts.reschedule(this@MainActivity)
            if (!granted) android.widget.Toast.makeText(this,
                "يمكنك تفعيل التنبيهات لاحقًا من إعدادات التطبيق والهاتف",
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        locationSignal?.cancel()
        preview?.release()
        preview = null
        refreshHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun text(value: String, size: Float, color: Int = MiqatPalette.primary[themeIndex]) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(8, 16, 8, 16)
    }

    private fun schedule(date: Calendar): List<Pair<String, Date>> {
        val city = gpsCity ?: cities[citySelect.selectedItemPosition.coerceIn(0, cities.lastIndex)]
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
        CustomAlarm.schedule(this)
        PrayerAlerts.reschedule(this)
        refreshHandler.removeCallbacks(ticker)
        refreshHandler.post(ticker)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(ticker)
        super.onPause()
    }
}
