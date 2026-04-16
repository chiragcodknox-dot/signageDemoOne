package com.chirag.signagedemoone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalLensFacing
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService

/**
 * CameraOverlayService
 *
 * A foreground LifecycleService that:
 *  1. Creates a floating WindowManager overlay (like a PiP window)
 *  2. Binds CameraX to itself (LifecycleService = LifecycleOwner)
 *  3. Renders the front/back camera feed into a small PreviewView
 *  4. Supports drag-to-reposition and show/hide commands from App 2
 */
class CameraOverlayService : LifecycleService() {

    companion object {
        const val ACTION_SHOW_OVERLAY = "com.chirag.signagedemoone.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.chirag.signagedemoone.HIDE_OVERLAY"
        const val EXTRA_CAMERA_POSITION = "camera_position"

        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "signage_camera_channel"
        private const val OVERLAY_WIDTH_DP = 220
        private const val OVERLAY_HEIGHT_DP = 160
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null



    private lateinit var previewView: PreviewView
    private var cameraProvider: ProcessCameraProvider? = null

    // Current overlay position (gravity + offsets)
    private var overlayGravity = Gravity.TOP or Gravity.END
    private var overlayX = 24
    private var overlayY = 24

    // Drag state
    private var dragInitialX = 0
    private var dragInitialY = 0
    private var dragTouchStartX = 0f
    private var dragTouchStartY = 0f

    // ───────────────────────────────────────────────────
    // Lifecycle
    // ───────────────────────────────────────────────────

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
//        } catch (e: Exception) {
//            LogHelper.log(
//                this,
//                LogHelper.TYPE_ERROR,
//                "Failed to start foreground service: ${e.message}"
//            )
//            // On some Android 14+ devices, starting camera FGS from background is strictly forbidden
//            // even with exemptions. We stop the service to avoid a crash.
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
//                stopSelf()
//                return
//            }
//        }
        } catch (e: Exception) {
            LogHelper.log(
                this,
                LogHelper.TYPE_ERROR,
                "Failed to start foreground service: ${e.message}"
            )
            // Only bail on Android 14+ where camera FGS start from background
            // is a hard crash. On 12/13 the exception is non-fatal — continue.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                stopSelf()
                return
            }
            // On Android 12/13 startForeground may throw but the service still runs —
            // fall through and let onCreate() finish so overlay + camera start normally
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createOverlayWindow()
        startCamera()
        LogHelper.log(this, LogHelper.TYPE_CAMERA_START, "Camera overlay service started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_SHOW_OVERLAY -> showOverlay()
            ACTION_HIDE_OVERLAY -> hideOverlay()
        }
        intent?.getStringExtra("camera_position")?.let { applyPosition(it) }
        return START_STICKY
    }
    private fun applyPosition(position: String) {
        val view = overlayView ?: return
        if (view.windowToken == null) return

        val params = view.layoutParams as WindowManager.LayoutParams
        params.gravity = when (position) {
            "top_left"     -> Gravity.TOP or Gravity.START
            "top_right"    -> Gravity.TOP or Gravity.END
            "bottom_left"  -> Gravity.BOTTOM or Gravity.START
            "bottom_right" -> Gravity.BOTTOM or Gravity.END
            else           -> Gravity.TOP or Gravity.END
        }
        params.x = 24
        params.y = 24
        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            LogHelper.log(this, LogHelper.TYPE_ERROR, "Position update failed: ${e.message}")
        }
    }
    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraProvider?.unbindAll()
        removeOverlayWindow()
        LogHelper.log(this, LogHelper.TYPE_CAMERA_STOP, "Camera overlay service stopped")
    }

    // ───────────────────────────────────────────────────
    // Overlay Window
    // ───────────────────────────────────────────────────

    private fun createOverlayWindow() {
        val density = resources.displayMetrics.density
        val width = (OVERLAY_WIDTH_DP * density).toInt()
        val height = (OVERLAY_HEIGHT_DP * density).toInt()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            width, height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = overlayGravity
            x = overlayX
            y = overlayY
        }

        // Build overlay view hierarchy
        val container = FrameLayout(this)
        previewView = PreviewView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // Rounded corners via outline clip
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, 20f)
                }
            }
        }
        container.addView(previewView)
        container.elevation = 8f

        // Touch listener for drag-to-reposition
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragInitialX = params.x
                    dragInitialY = params.y
                    dragTouchStartX = event.rawX
                    dragTouchStartY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = dragInitialX + (event.rawX - dragTouchStartX).toInt()
                    params.y = dragInitialY + (event.rawY - dragTouchStartY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }

                else -> false
            }
        }

        windowManager.addView(container, params)
        overlayView = container
    }

    private fun removeOverlayWindow() {
        overlayView?.let {
            windowManager.removeView(it)
            overlayView = null
        }
    }

    private fun showOverlay() {
        overlayView?.visibility = View.VISIBLE
    }
//private fun showOverlay(){
//    overlayView?.let {
//        if (it.windowToken != null) it.visibility = View.VISIBLE
//    }
//}

    private fun hideOverlay() {
        overlayView?.visibility = View.GONE
//        overlayView?.let {
//            if (it.windowToken != null) it.visibility = View.GONE
//        }
    }

    // ───────────────────────────────────────────────────
    // CameraX
    // ───────────────────────────────────────────────────

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            cameraProvider = providerFuture.get()
            bindCameraPreview()
        }, ContextCompat.getMainExecutor(this))
    }

//    private fun bindCameraPreview() {
//        val provider = cameraProvider ?: return
//
//        val preview = Preview.Builder().build().also {
//            it.setSurfaceProvider(previewView.surfaceProvider)
//        }
//
//        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
//
//        try {
//            provider.unbindAll()
//            provider.bindToLifecycle(
//                this,          // LifecycleService implements LifecycleOwner
//                cameraSelector,
//                preview
//            )
//        } catch (e: Exception) {
//            LogHelper.log(
//                this, LogHelper.TYPE_ERROR,
//                "Camera bind failed: ${e.message}"
//            )
//        }
//    }
@OptIn(ExperimentalLensFacing::class)
private fun bindCameraPreview() {
    val provider = cameraProvider ?: return

    val preview = Preview.Builder().build().also {
        it.setSurfaceProvider(previewView.surfaceProvider)
    }

    val cameraSelector = when {
        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
            CameraSelector.DEFAULT_FRONT_CAMERA
        }
        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        else -> {
            // Fallback to external camera (USB)
            CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_EXTERNAL)
                .build()
        }
    }

    try {
        provider.unbindAll()
        provider.bindToLifecycle(
            this,
            cameraSelector,
            preview
        )
    } catch (e: Exception) {
        LogHelper.log(
            this, LogHelper.TYPE_ERROR,
            "Camera bind failed: ${e.message}"
        )
    }
}

    // ───────────────────────────────────────────────────
    // Notification (required for foreground service)
    // ───────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Camera Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Signage camera overlay running"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Signage Player")
            .setContentText("Camera overlay active")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()
    }
}