package ru.schoolbooks.reader

import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay

private fun android.content.Context.systemAutoRotateOff(): Boolean =
    Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0

/**
 * Rotation itself is left to the system. If its own auto-rotate switch is off the screen will not turn,
 * so the user is told once, with a dialog the user confirms: when the option is switched on, or when the tablet is turned and nothing happens.
 */
@Composable
fun RotationHint(model: AppViewModel) {
    val context = LocalContext.current
    val message = stringResource(R.string.system_rotation_off)
    var told by remember { mutableStateOf(false) }
    var held by remember { mutableIntStateOf(-1) }
    var first by remember { mutableStateOf(true) }

    var showing by remember { mutableStateOf(false) }

    fun tell() {
        if (told) return
        told = true
        showing = true
    }

    // A new situation is worth a new reminder: the option was switched, or the system switch was changed.
    LaunchedEffect(model.autoRotate) {
        told = false
        if (first) { first = false; return@LaunchedEffect }
        if (model.autoRotate && context.systemAutoRotateOff()) tell()
    }
    DisposableEffect(Unit) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { told = false }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    // The option was on already: the device is held in another orientation than the screen shows.
    DisposableEffect(model.autoRotate) {
        if (!model.autoRotate) return@DisposableEffect onDispose { }
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                val rotation = when {
                    degrees >= 335 || degrees < 25 -> Surface.ROTATION_0
                    degrees in 65..115 -> Surface.ROTATION_270
                    degrees in 155..205 -> Surface.ROTATION_180
                    degrees in 245..295 -> Surface.ROTATION_90
                    else -> return
                }
                held = rotation
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable(); held = -1 }
    }
    LaunchedEffect(held) {
        if (held < 0 || told) return@LaunchedEffect
        @Suppress("DEPRECATION")
        val shown = context.findActivity()?.windowManager?.defaultDisplay?.rotation ?: return@LaunchedEffect
        if (held == shown) return@LaunchedEffect
        delay(1200) // held steadily, not just passing through
        @Suppress("DEPRECATION")
        val now = context.findActivity()?.windowManager?.defaultDisplay?.rotation
        if (now == shown && context.systemAutoRotateOff()) tell()
    }

    if (showing) {
        AppDialog(
            onDismissRequest = { showing = false },
            title = { Text(stringResource(R.string.auto_rotate)) },
            text = { Text(message) },
            confirmButton = { SciTextButton(onClick = { showing = false }) { Text(stringResource(R.string.done)) } },
        )
    }
}
