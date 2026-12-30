package com.fitstore.app.feature.run

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.GlassButton

private fun Context.has(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private val Position = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun Context.locationOn() = LocationManagerCompat.isLocationEnabled(getSystemService(LocationManager::class.java))

/**
 * Asks for the location, whichever step is missing: the permission, the app's settings page after it was refused for good,
 * or the phone's location switch. [onChange] runs after each answer.
 */
@Composable
fun rememberLocationAsk(onChange: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val changed by rememberUpdatedState(onChange)
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { changed() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answer ->
        changed()
        // Android stops showing the question after two refusals. Then only the settings page helps.
        // Picking "Approximate" is an answer too, so only a full refusal leads there.
        if (answer.values.none { it } && !context.has(Manifest.permission.ACCESS_COARSE_LOCATION) && activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == false) {
            runCatching { settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
        }
    }
    return {
        if (!context.has(Manifest.permission.ACCESS_FINE_LOCATION)) permission.launch(Position)
        else if (!context.locationOn()) runCatching { settings.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
        else changed()
    }
}

/** Gives back a function that starts a run once the location may be used. Its argument runs just before the start. */
@Composable
fun rememberRunStart(onChange: () -> Unit, start: () -> Unit): (() -> Unit) -> Unit {
    val context = LocalContext.current
    val go by rememberUpdatedState(start)
    val changed by rememberUpdatedState(onChange)
    var before by remember { mutableStateOf<() -> Unit>({}) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        changed()
        // The notification is nice to have. The run needs only the exact location.
        if (context.has(Manifest.permission.ACCESS_FINE_LOCATION)) { before(); go() }
    }
    var askedToNotify by rememberSaveable { mutableStateOf(false) }
    return { first ->
        before = first
        val notify = Build.VERSION.SDK_INT >= 33 && !askedToNotify && !context.has(Manifest.permission.POST_NOTIFICATIONS)
        if (!context.has(Manifest.permission.ACCESS_FINE_LOCATION) || notify) {
            askedToNotify = true
            ask.launch(if (notify) Position + Manifest.permission.POST_NOTIFICATIONS else Position)
        } else {
            first()
            go()
        }
    }
}

/** Says why the location is missing and offers the way to fix it. */
@Composable
fun LocationHelp(access: LocationAccess, onChange: () -> Unit) {
    val ask = rememberLocationAsk(onChange)
    Text(
        if (access == LocationAccess.Off) "Location is switched off on this phone. A run needs it to measure your distance."
        else "FitStore needs your precise location to show you on the map and measure your run.",
        style = Fit.type.bodyMedium, color = Fit.colors.textMuted,
    )
    GlassButton(if (access == LocationAccess.Off) "Turn on location" else "Allow location", ask, Modifier.fillMaxWidth(), ButtonKind.Glass, FitIcons.Locate)
}
