package com.chirag.signagedemoone


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * SettingsReceiver listens for settings pushed from App 2 (SignageController).
 *
 * Broadcast action: [ACTION_APPLY_SETTINGS]
 *
 * Extras:
 *   [EXTRA_PLAYBACK_SPEED]   Float   1.0 = normal speed
 *   [EXTRA_VOLUME]           Float   0.0–1.0
 *   [EXTRA_CAMERA_VISIBLE]   Boolean show/hide camera overlay
 *   [EXTRA_CAMERA_POSITION]  String  "top_left" | "top_right" | "bottom_left" | "bottom_right"
 *   [EXTRA_VIDEO_LOOP]       Boolean loop all videos
 */
class SettingsReceiver(
    private val onSettings: (Bundle) -> Unit
) : BroadcastReceiver() {

    companion object {
        const val ACTION_APPLY_SETTINGS = "com.chirag.SETTINGS"

        const val EXTRA_PLAYBACK_SPEED  = "playback_speed"
        const val EXTRA_VOLUME          = "volume"
        const val EXTRA_CAMERA_VISIBLE  = "camera_visible"
        const val EXTRA_CAMERA_POSITION = "camera_position"
        const val EXTRA_VIDEO_LOOP      = "video_loop"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_APPLY_SETTINGS) return

        val bundle = Bundle().apply {
            putFloat(EXTRA_PLAYBACK_SPEED,
                intent.getFloatExtra(EXTRA_PLAYBACK_SPEED, 1.0f))
            putFloat(EXTRA_VOLUME,
                intent.getFloatExtra(EXTRA_VOLUME, 1.0f))
            putBoolean(EXTRA_CAMERA_VISIBLE,
                intent.getBooleanExtra(EXTRA_CAMERA_VISIBLE, true))
            putString(EXTRA_CAMERA_POSITION,
                intent.getStringExtra(EXTRA_CAMERA_POSITION) ?: "top_right")
            putBoolean(EXTRA_VIDEO_LOOP,
                intent.getBooleanExtra(EXTRA_VIDEO_LOOP, true))
        }
        onSettings(bundle)
    }
}