package com.chirag.signagedemoone

import android.Manifest
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * MainActivity — the only Activity in App 1.
 *
 * Pure Compose: calls [setContent] and drives [SignagePlayerScreen] with
 * two observable state values:
 *   • [player]         — the live [ExoPlayer] (null while starting up)
 *   • [noVideoMessage] — non-empty when no videos are found
 *
 * All ExoPlayer and service logic stays here in the Activity; the
 * composable is a dumb display layer.
 */
class MainActivity : ComponentActivity() {

    // ── Compose state (drives recomposition) ────────────────────────────
    private var player by mutableStateOf<ExoPlayer?>(null)
    private var noVideoMessage by mutableStateOf("")

    private lateinit var settingsReceiver: SettingsReceiver

    // ── Permission launchers ─────────────────────────────────────────────

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val denied = results.filterValues { !it }.keys
        initPlayer()
        if (denied.contains(Manifest.permission.CAMERA)) {
            LogHelper.log(this, LogHelper.TYPE_ERROR, "Camera permission denied — overlay disabled")
        } else {
            checkOverlayPermission()
        }
    }

    private val overlayLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(this)) startCameraService()
        else LogHelper.log(this, LogHelper.TYPE_ERROR, "SYSTEM_ALERT_WINDOW denied")
    }

    // ── Lifecycle ────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hand the entire UI to Compose — no XML layout, no setContentView
        setContent {
            SignagePlayerScreen(
                player = player,
                noVideoMessage = noVideoMessage
            )
        }

        setupKioskWindow()
        setupSettingsReceiver()
        requestRequiredPermissions()

        LogHelper.log(
            this, LogHelper.TYPE_APP_START,
            "SignagePlayer started — Android ${Build.VERSION.RELEASE}"
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUI()
    }

    override fun onResume() {
        super.onResume()
        player?.play()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(settingsReceiver)
        releasePlayer()
        stopService(Intent(this, CameraOverlayService::class.java))
        LogHelper.log(this, LogHelper.TYPE_APP_STOP, "SignagePlayer stopped")
    }


    private fun setupKioskWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemUI()
    }

    private fun hideSystemUI() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }


    private fun requestRequiredPermissions() {
        val required = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                add(Manifest.permission.READ_MEDIA_VIDEO)
            else
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = required.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            initPlayer(); checkOverlayPermission()
        } else permLauncher.launch(missing.toTypedArray())
    }

    private fun checkOverlayPermission() {
        if (Settings.canDrawOverlays(this)) startCameraService()
        else overlayLauncher.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
        )
    }


    private fun initPlayer() {
        val exo = ExoPlayer.Builder(this).build()
        val items = loadMediaItems()

        if (items.isEmpty()) {
            noVideoMessage =
                "No videos found.\n\nAdd .mp4 files to:\n" +
                        "/Movies/  or  Android/data/com.chirag.signagedemoone/files/Movies/"
            LogHelper.log(this, LogHelper.TYPE_ERROR, "No videos found")
        } else {
            exo.setMediaItems(items)
            exo.repeatMode = Player.REPEAT_MODE_ALL
            exo.shuffleModeEnabled = false
            exo.addListener(playerListener)
            exo.prepare()
            exo.play()
            LogHelper.log(
                this, LogHelper.TYPE_VIDEO_START,
                "Loaded ${items.size} video(s) — starting playback"
            )
        }

        // Assigning to the state var triggers recomposition → AndroidView gets the player
        player = exo
    }

    private fun loadMediaItems(): List<MediaItem> {
        val items = mutableListOf<MediaItem>()

        // 1. Load from res/raw dynamically
        try {
            val rawFields = R.raw::class.java.fields
            for (field in rawFields) {
                try {
                    val resId = field.getInt(null)
                    val uri = Uri.parse("android.resource://$packageName/$resId")
                    items += MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId("raw_${field.name}")
                        .build()
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
        }

        // 2. Load from storage
        val videoExtensions = setOf("mp4", "mkv", "mov", "avi", "webm")

        // Public Movies directory
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            .listFiles { f -> f.extension.lowercase() in videoExtensions }
            ?.sortedBy { it.name }
            ?.forEach {
                items += MediaItem.Builder().setUri(Uri.fromFile(it)).setMediaId(it.name).build()
            }

        // App-private external Movies
        if (items.isEmpty()) {
            getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?.listFiles { f -> f.extension.lowercase() in videoExtensions }
                ?.sortedBy { it.name }
                ?.forEach {
                    items += MediaItem.Builder().setUri(Uri.fromFile(it)).setMediaId(it.name)
                        .build()
                }
        }

        return items
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val type = if (isPlaying) LogHelper.TYPE_VIDEO_START else LogHelper.TYPE_VIDEO_STOP
            LogHelper.log(
                this@MainActivity, type,
                if (isPlaying) "Playback resumed" else "Playback paused"
            )
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            LogHelper.log(
                this@MainActivity, LogHelper.TYPE_VIDEO_CHANGE,
                "Now playing: ${mediaItem?.mediaId ?: "unknown"}"
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            LogHelper.log(this@MainActivity, LogHelper.TYPE_ERROR, "Player error: ${error.message}")
            if (player?.mediaItemCount == 1) {
                noVideoMessage = "Playback error: ${error.localizedMessage}"
            } else {
                player?.seekToNextMediaItem()
                player?.play()
            }
        }
    }

    private fun releasePlayer() {
        player?.removeListener(playerListener)
        player?.release()
        player = null
    }

    // ── Camera Service ───────────────────────────────────────────────────

    private fun startCameraService() =
        ContextCompat.startForegroundService(
            this,
            Intent(this, CameraOverlayService::class.java)
        )

    // ── Settings from App 2 ──────────────────────────────────────────────

    private fun setupSettingsReceiver() {
        settingsReceiver = SettingsReceiver { settings ->
            val speed = settings.getFloat(SettingsReceiver.EXTRA_PLAYBACK_SPEED, 1.0f)
            val volume = settings.getFloat(SettingsReceiver.EXTRA_VOLUME, 1.0f)
            val cameraVis = settings.getBoolean(SettingsReceiver.EXTRA_CAMERA_VISIBLE, true)
            val loop = settings.getBoolean(SettingsReceiver.EXTRA_VIDEO_LOOP, true)

            player?.setPlaybackSpeed(speed)
            player?.volume = volume
            player?.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF

            startService(Intent(this, CameraOverlayService::class.java).apply {
                action = if (cameraVis) CameraOverlayService.ACTION_SHOW_OVERLAY
                else CameraOverlayService.ACTION_HIDE_OVERLAY
            })

            LogHelper.log(
                this, LogHelper.TYPE_SETTINGS_APPLIED,
                "speed=$speed vol=$volume cam=$cameraVis loop=$loop"
            )
        }

        val filter = IntentFilter(SettingsReceiver.ACTION_APPLY_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            registerReceiver(settingsReceiver, filter, RECEIVER_EXPORTED)
        else
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(settingsReceiver, filter)
    }

    override fun onStart() {
        super.onStart()
        startService(Intent(this, CameraOverlayService::class.java).apply {
            action = CameraOverlayService.ACTION_SHOW_OVERLAY
        })
    }

    override fun onStop() {
        super.onStop()
        startService(Intent(this, CameraOverlayService::class.java).apply {
            action = CameraOverlayService.ACTION_HIDE_OVERLAY
        })
    }
}