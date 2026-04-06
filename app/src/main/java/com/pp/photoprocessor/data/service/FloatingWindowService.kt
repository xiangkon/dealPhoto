package com.pp.photoprocessor.data.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.pp.photoprocessor.R
import com.pp.photoprocessor.util.ColorUtils
import java.nio.ByteBuffer

class FloatingWindowService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var magnifierView: View
    private lateinit var infoView: View

    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var captureHandler: Handler? = null
    private var captureRunnable: Runnable? = null

    private var currentX = 0f
    private var currentY = 0f
    private var isCapturing = false

    private var onColorChanged: ((ColorUtils.ScreenColor) -> Unit)? = null
    private var currentLabColor = ColorUtils.LABColor(0.0, 0.0, 0.0)
    private var currentRgbColor = ColorUtils.RGBColor(0, 0, 0)

    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun getService(): FloatingWindowService = this@FloatingWindowService
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Color Picker Service",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PP Color Picker")
            .setContentText("Screen color picker is running")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun setMediaProjection(projection: MediaProjection) {
        mediaProjection = projection
        setupImageReader()
    }

    private fun setupImageReader() {
        try {
            val metrics = resources.displayMetrics

            imageReader?.close()
            imageReader = ImageReader.newInstance(
                metrics.widthPixels,
                metrics.heightPixels,
                PixelFormat.RGBA_8888,
                2
            )

            mediaProjection?.createVirtualDisplay(
                "ScreenCapture",
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.densityDpi,
                WindowManager.LayoutParams.FLAG_SECURE,
                imageReader?.surface,
                null,
                null
            )

            startCapture()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @SuppressLint("WrongConstant")
    private fun startCapture() {
        if (isCapturing) return
        isCapturing = true

        captureHandler = Handler(Looper.getMainLooper())
        captureRunnable = object : Runnable {
            override fun run() {
                if (!isCapturing) return

                val image = imageReader?.acquireLatestImage()
                image?.let {
                    val planes = it.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride

                    val x = currentX.toInt().coerceIn(0, it.width - 1)
                    val y = currentY.toInt().coerceIn(0, it.height - 1)

                    val offset = y * rowStride + x * pixelStride
                    if (offset + 2 < buffer.capacity()) {
                        val r = buffer.get(offset).toInt() and 0xFF
                        val g = buffer.get(offset + 1).toInt() and 0xFF
                        val b = buffer.get(offset + 2).toInt() and 0xFF

                        currentLabColor = ColorUtils.rgbToLab(r, g, b)
                        currentRgbColor = ColorUtils.RGBColor(r, g, b)
                        onColorChanged?.invoke(ColorUtils.ScreenColor(currentLabColor, currentRgbColor))

                        updateInfoView()
                        updateMagnifierView(buffer, rowStride, pixelStride, it.width, it.height)
                    }
                    it.close()
                }

                captureHandler?.postDelayed(this, 16) // ~60fps
            }
        }
        captureHandler?.post(captureRunnable!!)
    }

    private fun stopCapture() {
        isCapturing = false
        captureRunnable?.let { captureHandler?.removeCallbacks(it) }
        captureHandler = null
        captureRunnable = null
    }

    fun showFloatingWindow() {
        if (::floatingView.isInitialized) return

        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        floatingView = inflater.inflate(R.layout.floating_window, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = 100
        params.y = 300

        windowManager.addView(floatingView, params)

        setupFloatingTouchListener(params)
        setupFloatingClickListener()

        // Show info view
        showInfoView()
    }

    private fun setupFloatingTouchListener(params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isMoving = false

        floatingView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isMoving = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    currentX = event.rawX
                    currentY = event.rawY

                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY

                    if (dx * dx + dy * dy > 100) {
                        isMoving = true
                    }

                    if (isMoving) {
                        params.x = initialX + dx.toInt()
                        params.y = initialY + dy.toInt()
                        windowManager.updateViewLayout(floatingView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isMoving) {
                        floatingView.performClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun setupFloatingClickListener() {
        floatingView.setOnClickListener {
            if (::magnifierView.isInitialized && magnifierView.visibility == View.VISIBLE) {
                hideMagnifierView()
            } else {
                showMagnifierView()
            }
        }
    }

    fun showInfoView() {
        if (::infoView.isInitialized) return

        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        infoView = inflater.inflate(R.layout.color_info_window, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.END
        params.x = 20
        params.y = 100

        windowManager.addView(infoView, params)
        updateInfoView()
    }

    private fun updateInfoView() {
        if (!::infoView.isInitialized) return

        infoView.findViewById<TextView>(R.id.lab_value)?.text =
            String.format("L: %.1f\nA: %.1f\nB: %.1f", currentLabColor.l, currentLabColor.a, currentLabColor.b)
    }

    fun showMagnifierView() {
        if (::magnifierView.isInitialized) {
            magnifierView.visibility = View.VISIBLE
            return
        }

        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        magnifierView = inflater.inflate(R.layout.magnifier_window, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.RGBA_8888
        )

        params.gravity = Gravity.CENTER
        windowManager.addView(magnifierView, params)
    }

    private fun updateMagnifierView(
        buffer: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        imageWidth: Int,
        imageHeight: Int
    ) {
        if (!::magnifierView.isInitialized) return

        val magnifierSize = 150 // dp
        val zoomFactor = 5f
        val centerX = currentX.toInt()
        val centerY = currentY.toInt()

        val sampleSize = (magnifierSize / zoomFactor).toInt()
        val halfSample = sampleSize / 2

        val bitmap = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)

        for (dy in 0 until sampleSize) {
            for (dx in 0 until sampleSize) {
                val sx = (centerX - halfSample + dx).coerceIn(0, imageWidth - 1)
                val sy = (centerY - halfSample + dy).coerceIn(0, imageHeight - 1)
                val offset = sy * rowStride + sx * pixelStride

                if (offset + 2 < buffer.capacity()) {
                    val r = buffer.get(offset).toInt() and 0xFF
                    val g = buffer.get(offset + 1).toInt() and 0xFF
                    val b = buffer.get(offset + 2).toInt() and 0xFF
                    bitmap.setPixel(dx, dy, Color.argb(255, r, g, b))
                }
            }
        }

        magnifierView.findViewById<ImageView>(R.id.magnifier_image)?.setImageBitmap(bitmap)

        // Position magnifier above finger, or below if near top
        val displayMetrics = resources.displayMetrics
        val magnifierY = if (centerY < 200) {
            centerY + 200
        } else {
            centerY - 200
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.RGBA_8888
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = (centerX - magnifierSize / 2).coerceIn(0, displayMetrics.widthPixels - magnifierSize)
        params.y = magnifierY.coerceIn(0, displayMetrics.heightPixels - magnifierSize)

        windowManager.updateViewLayout(magnifierView, params)
    }

    fun hideMagnifierView() {
        if (::magnifierView.isInitialized) {
            magnifierView.visibility = View.GONE
        }
    }

    fun hideFloatingWindow() {
        if (::floatingView.isInitialized) {
            windowManager.removeView(floatingView)
        }
        if (::infoView.isInitialized) {
            windowManager.removeView(infoView)
        }
        if (::magnifierView.isInitialized) {
            windowManager.removeView(magnifierView)
        }
    }

    fun setOnColorChangedListener(listener: (ColorUtils.ScreenColor) -> Unit) {
        onColorChanged = listener
    }

    override fun onDestroy() {
        stopCapture()
        hideFloatingWindow()
        mediaProjection?.stop()
        imageReader?.close()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "color_picker_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
