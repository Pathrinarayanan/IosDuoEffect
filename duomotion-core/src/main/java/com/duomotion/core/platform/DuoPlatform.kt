package com.duomotion.core.platform

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Surface
import android.view.WindowManager

/** Reads the user's motion-sensitivity preference. */
public object DuoAccessibility {

    /**
     * Whether the user has asked for animations to be removed.
     *
     * Android exposes no direct equivalent of iOS's Reduce Motion. The animator duration
     * scale is the closest signal available: the "Remove animations" accessibility toggle
     * and Developer Options both set it to zero, and it is what the platform's own
     * animation APIs consult.
     */
    public fun isReduceMotionEnabled(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    /** The URI to observe so a change to the setting takes effect without a restart. */
    public fun reduceMotionSettingUri(): android.net.Uri? =
        Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
}

/** Reads the current display rotation. */
public object DuoDisplay {

    /**
     * Display rotation as quarter turns, 0..3.
     *
     * Read fresh every frame rather than cached. An orientation change is just a different
     * number here, so motion stays correct from the user's point of view without anything
     * having to be torn down and rebuilt.
     */
    public fun quarterTurns(context: Context): Int {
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
