package com.pp.photoprocessor.ui.colorpicker

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.projection.MediaProjection
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import com.pp.photoprocessor.data.service.FloatingWindowService
import com.pp.photoprocessor.util.ColorUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ColorPickerViewModel(application: Application) : AndroidViewModel(application) {

    private val _hasOverlayPermission = MutableStateFlow(false)
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _hasMediaProjection = MutableStateFlow(false)
    val hasMediaProjection: StateFlow<Boolean> = _hasMediaProjection.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _currentLabColor = MutableStateFlow(ColorUtils.LABColor(0.0, 0.0, 0.0))
    val currentLabColor: StateFlow<ColorUtils.LABColor> = _currentLabColor.asStateFlow()

    private val _zoomLevel = MutableStateFlow(5f)
    val zoomLevel: StateFlow<Float> = _zoomLevel.asStateFlow()

    private var floatingService: FloatingWindowService? = null
    private var serviceBound = false
    private var pendingProjection: MediaProjection? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as FloatingWindowService.LocalBinder
            floatingService = binder.getService()
            serviceBound = true
            _isServiceRunning.value = true

            floatingService?.setOnColorChangedListener { screenColor ->
                _currentLabColor.value = screenColor.lab
            }

            // Apply pending projection if any
            pendingProjection?.let {
                floatingService?.setMediaProjection(it)
                _hasMediaProjection.value = true
                pendingProjection = null
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            floatingService = null
            serviceBound = false
            _isServiceRunning.value = false
        }
    }

    fun checkOverlayPermission(): Boolean {
        val context = getApplication<Application>()
        return android.provider.Settings.canDrawOverlays(context)
    }

    fun updateOverlayPermission() {
        _hasOverlayPermission.value = checkOverlayPermission()
    }

    fun startServiceWithProjection(context: Context, projection: MediaProjection) {
        pendingProjection = projection

        if (serviceBound && floatingService != null) {
            // Service already bound, apply projection directly
            floatingService?.setMediaProjection(projection)
            _hasMediaProjection.value = true
            pendingProjection = null
        } else {
            // Need to start and bind service
            val intent = Intent(context, FloatingWindowService::class.java)
            context.startForegroundService(intent)
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            // Projection will be applied in onServiceConnected
        }
    }

    fun startService(context: Context) {
        if (!serviceBound) {
            val intent = Intent(context, FloatingWindowService::class.java)
            context.startForegroundService(intent)
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    fun stopService(context: Context) {
        if (serviceBound) {
            floatingService?.hideFloatingWindow()
            context.unbindService(serviceConnection)
            serviceBound = false
        }
        val intent = Intent(context, FloatingWindowService::class.java)
        context.stopService(intent)
        _isServiceRunning.value = false
    }

    fun setMediaProjection(projection: MediaProjection) {
        if (serviceBound && floatingService != null) {
            floatingService?.setMediaProjection(projection)
            _hasMediaProjection.value = true
        } else {
            // Service not ready yet, store for later
            pendingProjection = projection
        }
    }

    fun showFloatingWindow() {
        floatingService?.showFloatingWindow()
        floatingService?.showInfoView()
    }

    fun hideFloatingWindow() {
        floatingService?.hideFloatingWindow()
    }

    fun updateZoomLevel(level: Float) {
        _zoomLevel.value = level.coerceIn(1f, 5f)
    }
}
