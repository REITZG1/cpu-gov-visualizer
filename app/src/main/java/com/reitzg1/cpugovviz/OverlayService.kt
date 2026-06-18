package com.reitzg1.cpugovviz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.*
import java.text.DecimalFormat

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var overlayView: View
    private lateinit var freqText: TextView
    private lateinit var govText: TextView
    private var job: Job? = null
    private val df = DecimalFormat("#0.0")

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "cpu_gov_overlay"
            val channel = NotificationChannel(
                channelId, "CPU Monitor", NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)

            val notification = Notification.Builder(this, channelId)
                .setContentTitle("CPU Monitor Active")
                .setContentText("Monitoring CPU frequency & governor")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()

            startForeground(1, notification)
        }

        showOverlay()
        startMonitoring()
        return START_STICKY
    }

    override fun onDestroy() {
        job?.cancel()
        try { wm.removeView(overlayView) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showOverlay() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 200
        }

        val density = resources.displayMetrics.density
        val padPx = (12 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padPx, padPx, padPx, padPx)
            setBackgroundColor(Color.argb(204, 7, 17, 31))
        }

        freqText = TextView(this).apply {
            setTextColor(Color.parseColor("#59E2C2"))
            textSize = 11f
        }

        govText = TextView(this).apply {
            setTextColor(Color.parseColor("#A9B8CC"))
            textSize = 10f
        }

        container.addView(freqText)
        container.addView(govText)
        overlayView = container

        overlayView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        wm.updateViewLayout(overlayView, params)
                        return true
                    }
                }
                return false
            }
        })

        wm.addView(overlayView, params)
    }

    private fun startMonitoring() {
        job = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val info = CpuReader.readCpuInfo()
                    val online = info.cores.filter { it.online }

                    val fpsText = if (info.fps > 0) "FPS: ${info.fps.toInt()}" else ""
                    val gpuText = if (info.gpuFreq > 0) "GPU: ${info.gpuFreq / 1000}MHz ${info.gpuLoad}%" else ""

                    val freqLine = buildString {
                        append(online.joinToString(" | ") { core ->
                            "${df.format(core.freqMhz)}GHz"
                        })
                        if (fpsText.isNotEmpty()) append("  |  $fpsText")
                    }

                    val govLine = buildString {
                        append(online.groupBy { it.governor }
                            .map { (gov, cores) ->
                                val indices = cores.joinToString(",") { it.index.toString() }
                                "$gov (CPU$indices)"
                            }
                            .joinToString("  "))
                        if (gpuText.isNotEmpty()) append("  |  $gpuText")
                    }

                    withContext(Dispatchers.Main) {
                        freqText.text = freqLine
                        govText.text = govLine
                    }
                } catch (_: Exception) {}

                delay(600)
            }
        }
    }
}
