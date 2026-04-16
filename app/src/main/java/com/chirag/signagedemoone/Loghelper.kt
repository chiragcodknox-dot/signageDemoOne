package com.chirag.signagedemoone

import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * LogHelper sends structured log broadcasts from App 1 → App 2.
 *
 * App 2 listens for action [ACTION_LOG] and reads:
 *   - [EXTRA_TYPE]      : one of the TYPE_* constants
 *   - [EXTRA_MESSAGE]   : human-readable description
 *   - [EXTRA_TIMESTAMP] : System.currentTimeMillis()
 */
object LogHelper {

    const val ACTION_LOG = "com.chirag.LOG"

    const val EXTRA_TYPE      = "type"
    const val EXTRA_MESSAGE   = "message"
    const val EXTRA_TIMESTAMP = "timestamp"

    // Log type constants
    const val TYPE_APP_START       = "APP_START"
    const val TYPE_APP_STOP        = "APP_STOP"
    const val TYPE_VIDEO_START     = "VIDEO_START"
    const val TYPE_VIDEO_STOP      = "VIDEO_STOP"
    const val TYPE_VIDEO_CHANGE    = "VIDEO_CHANGE"
    const val TYPE_CAMERA_START    = "CAMERA_START"
    const val TYPE_CAMERA_STOP     = "CAMERA_STOP"
    const val TYPE_SETTINGS_APPLIED = "SETTINGS_APPLIED"
    const val TYPE_ERROR           = "ERROR"

    private const val TAG = "SignageLogHelper"

    /**
     * Broadcast a log event. This is picked up by App 2's LogReceiver.
     */
    fun log(context: Context, type: String, message: String) {
        Log.d(TAG, "[$type] $message")
        val intent = Intent(ACTION_LOG).apply {
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())
            // Make broadcast visible across app boundaries
            setPackage("com.chirag.controller")
        }
        context.sendBroadcast(intent)
    }
}