package ru.schoolbooks.reader

import android.content.res.Configuration
import android.view.OrientationEventListener
import android.view.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints

/**
 * Turns the interface to match how the tablet is really held, using the accelerometer directly.
 * Large screens on Android 16 ignore an app's orientation requests and the system auto-rotate switch
 * may be off, so the window stays as the system has it and the content is rotated inside it.
 * The configuration seen by the content is adjusted to match, so layouts think the screen was rotated.
 */
@Composable
fun SoftRotation(enabled: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    var target by remember { mutableIntStateOf(-1) }

    DisposableEffect(enabled) {
        if (!enabled) {
            target = -1
            return@DisposableEffect onDispose { }
        }
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                // Sensor angle is the device turned clockwise; the display rotation is the opposite way round.
                val rotation = when {
                    degrees >= 335 || degrees < 25 -> Surface.ROTATION_0
                    degrees in 65..115 -> Surface.ROTATION_270
                    degrees in 155..205 -> Surface.ROTATION_180
                    degrees in 245..295 -> Surface.ROTATION_90
                    else -> return
                }
                if (target != rotation) target = rotation
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }

    // Where the system itself has put the window; configuration changes tell us when it moves.
    @Suppress("DEPRECATION")
    val systemRotation = remember(config) { context.findActivity()?.windowManager?.defaultDisplay?.rotation ?: 0 }
    val turns = if (target < 0) 0 else (target - systemRotation + 4) % 4
    val angle = when (turns) { 1 -> 90f; 2 -> 180f; 3 -> -90f; else -> 0f }
    val sideways = turns % 2 == 1

    val seen = if (!sideways) config else remember(config) {
        Configuration(config).apply {
            screenWidthDp = config.screenHeightDp
            screenHeightDp = config.screenWidthDp
            orientation = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                Configuration.ORIENTATION_PORTRAIT
            } else {
                Configuration.ORIENTATION_LANDSCAPE
            }
        }
    }
    CompositionLocalProvider(LocalConfiguration provides seen) {
        Box(
            Modifier.fillMaxSize().layout { measurable, c ->
                val w = c.maxWidth
                val h = c.maxHeight
                val placeable = measurable.measure(if (sideways) Constraints.fixed(h, w) else Constraints.fixed(w, h))
                layout(w, h) {
                    placeable.placeWithLayer((w - placeable.width) / 2, (h - placeable.height) / 2) { rotationZ = angle }
                }
            },
        ) { content() }
    }
}
