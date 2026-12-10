package com.miqat.app
import android.app.Activity
import android.os.Bundle
import android.hardware.*
import android.graphics.*
import android.view.View
import android.widget.*
import kotlin.math.*

class QiblaActivity : Activity(), SensorEventListener {
    private lateinit var manager: SensorManager
    private lateinit var status: TextView
    private lateinit var dial: Dial
    private var target = 0.0
    private var declination = 0f
    private var heading = 0f
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lat = intent.getDoubleExtra("lat",30.0444)
        val lon = intent.getDoubleExtra("lon",31.2357)
        target = WorshipTools.bearing(lat,lon)
        declination = GeomagneticField(lat.toFloat(),lon.toFloat(),0f,System.currentTimeMillis()).declination
        manager = getSystemService(SensorManager::class.java)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,48,24,24); setBackgroundColor(0xFFFAF9F6.toInt()) }
        status = TextView(this).apply { textSize = 20f; setTextColor(0xFF0F5132.toInt()); text = "ضع الهاتف أفقيًا بعيدًا عن المعادن" }
        root.addView(status)
        dial = Dial()
        root.addView(dial,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(Button(this).apply { text = "العودة"; setOnClickListener { finish() } })
        setContentView(root)
    }
    override fun onResume() {
        super.onResume()
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null || !manager.registerListener(this,sensor,SensorManager.SENSOR_DELAY_UI)) {
            status.text = "البوصلة غير متاحة. اتجاه القبلة من الشمال الحقيقي: " + target.toInt() + "°"
        }
    }
    override fun onPause() { manager.unregisterListener(this); super.onPause() }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onSensorChanged(event: SensorEvent) {
        val matrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix,event.values)
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix,orientation)
        heading = ((Math.toDegrees(orientation[0].toDouble()).toFloat()+declination)%360+360)%360
        val delta = ((target-heading+540)%360)-180
        status.text = if (abs(delta)<5) "أنت في اتجاه القبلة تقريبًا" else "اتجه " + abs(delta).toInt() + "° " + if(delta>0) "يمينًا" else "يسارًا"
        dial.invalidate()
    }
    inner class Dial : View(this@QiblaActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val x=width/2f; val y=height/2f; val r=min(x,y)*0.8f
            p.color=0xFF0F5132.toInt(); p.style=Paint.Style.STROKE; p.strokeWidth=5f
            c.drawCircle(x,y,r,p)
            p.style=Paint.Style.FILL; p.textSize=32f; p.textAlign=Paint.Align.CENTER
            c.drawText("↑",x,y-r+35,p)
            c.save(); c.rotate((target-heading).toFloat(),x,y)
            p.color=0xFF805F08.toInt()
            val path=Path().apply { moveTo(x,y-r*0.85f); lineTo(x-r*0.17f,y+r*0.25f); lineTo(x,y+r*0.1f); lineTo(x+r*0.17f,y+r*0.25f); close() }
            c.drawPath(path,p); c.restore()
        }
    }
}
