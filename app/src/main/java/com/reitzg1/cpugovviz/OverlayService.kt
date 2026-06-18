package com.reitzg1.cpugovviz

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlinx.coroutines.*
import java.text.DecimalFormat

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var overlayView: View
    private var job: Job? = null
    private val df = DecimalFormat("#0.0")

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "cpu_gov_overlay"
            val channel = android.app.NotificationChannel(
                channelId,
                "CPU Monitor",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.createNotificationChannel(channel)

            val notification = android.app.Notification.Builder(this, channelId)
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
        val inflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayView = inflater.inflate(android.R.layout.simple_list_item_2, null)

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

        overlayView.setBackgroundColor(0xCC07111F.toInt())
        overlayView.setPadding(12, 8, 12, 8)

        overlayView.findViewById<android.R.id.text1>?.let {
            it.setTextColor(0xFF59E2C2.toInt())
            it.textSize = 11f
        }

        overlayView.findViewById<android.R.id.text2>?.let {
            it.setTextColor(0xFFA9B8CC.toInt())
            it.textSize = 10f
        }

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

                    val fpsText = if (info.fps > 0) "FPS: ${info.fps.roundToInt()}" else ""
                    val gpuText = if (info.gpuFreq > 0) "GPU: ${info.gpuFreq / 1000}MHz ${info.gpuLoad}%" else ""

                    val freqStr = buildString {
                        append(online.joinToString(" | ") { core ->
                            "${df.format(core.freqMhz)}GHz"
                        })
                        if (fpsText.isNotEmpty()) append("  |  $fpsText")
                    }

                    val govStr = buildString {
                        append(online.groupBy { it.governor }
                            .map { (gov, cores) ->
                                val indices = cores.joinToString(",") { it.index.toString() }
                                "$gov (CPU$indices)"
                            }
                            .joinToString("  "))
                        if (gpuText.isNotEmpty()) append("  |  $gpuText")
                    }

                    withContext(Dispatchers.Main) {
                        overlayView.findViewById<android.R.id.text1>?.let {
                            (it as TextView).text = freqStr
                        }
                        overlayView.findViewById<android.R.id.text2>?.let {
                            (it as TextView).text = govStr
                        }
                    }
                } catch (_: Exception) {}

                delay(600)
            }
        }
    }
}
