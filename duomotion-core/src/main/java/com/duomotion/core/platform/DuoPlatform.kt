package com.duomotion.core.platform

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Surface
import android.view.WindowManager

object DuoAccessibility {

    fun isReduceMotionEnabled(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    fun reduceMotionSettingUri(): android.net.Uri? =
        Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
}

object DuoDisplay {

    fun quarterTurns(context: Context): Int {
        val rotation = displayOf(context)?.rotation ?: Surface.ROTATION_0
        return when (rotation) {
            Surface.ROTATION_90 -> 1
            Surface.ROTATION_180 -> 2
            Surface.ROTATION_270 -> 3
            else -> 0
        }
    }

    @Suppress("DEPRECATION")
    private fun displayOf(context: Context): Display? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        }
    }.getOrNull()
}
