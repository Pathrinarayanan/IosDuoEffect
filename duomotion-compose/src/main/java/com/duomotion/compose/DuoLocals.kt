package com.duomotion.compose

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.duomotion.core.config.DuoConfig

/**
 * The motion state supplied by an enclosing [DuoScene], if there is one.
 *
 * Nested effects join the scene they are inside rather than starting a second sensor
 * subscription and a second, slightly-out-of-step spring.
 */
public val LocalDuoMotion: androidx.compose.runtime.ProvidableCompositionLocal<DuoMotionState?> =
    compositionLocalOf { null }

/**
 * The configuration effects inherit when they are not given one.
 *
 * Provide it around a subtree — or your whole app — to set a house style once instead of
 * repeating the same arguments at every call site.
 */
public val LocalDuoConfig: androidx.compose.runtime.ProvidableCompositionLocal<DuoConfig> =
    staticCompositionLocalOf { DuoConfig.Default }
