package com.vrock.navigationexample

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vrock.navigation.core.NavigationCoordinate
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull

// A two-minute cache is enough for the planner's city-scale camera.
private const val CACHED_LOCATION_MAX_AGE_NANOS = 120_000_000_000L
private const val LIVE_LOCATION_MAX_AGE_NANOS = 30_000_000_000L

internal data class PlannerLocation(
    val center: NavigationCoordinate?,
    val loading: Boolean,
)

@Composable
internal fun rememberPlannerLocation(enabled: Boolean): PlannerLocation {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var center by rememberSaveable { mutableStateOf<NavigationCoordinate?>(null) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var permissionAnswered by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionAnswered = true
    }

    LaunchedEffect(context, lifecycle, enabled, permissionAnswered, center) {
        if (!enabled || center != null) return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (context.hasLocationPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
                context.hasLocationPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            ) {
                loading = true
                try {
                    center = context.awaitPlannerLocation()
                } finally {
                    loading = false
                }
            } else if (!requested) {
                requested = true
                permission.launch(arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ))
            }
        }
    }

    return PlannerLocation(center, loading = enabled && loading)
}

private fun Context.hasLocationPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private suspend fun Context.awaitPlannerLocation(): NavigationCoordinate? {
    val manager = getSystemService(LocationManager::class.java) ?: return null
    val providers = manager.getProviders(false)
    val recent = providers.mapNotNull { provider ->
        try {
            manager.getLastKnownLocation(provider)
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }.filter { it.isWithinAge(CACHED_LOCATION_MAX_AGE_NANOS) }.maxByOrNull { it.elapsedRealtimeNanos }
    if (recent != null) return recent.toNavigationCoordinate()

    val executor = ContextCompat.getMainExecutor(this)
    val request = LocationRequestCompat.Builder(0L)
        .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
        .build()
    return callbackFlow {
        val listener = LocationListenerCompat { location ->
            if (location.isWithinAge(LIVE_LOCATION_MAX_AGE_NANOS)) {
                trySend(location.toNavigationCoordinate())
            }
        }
        var subscribed = false
        for (provider in providers) {
            if (provider == LocationManager.PASSIVE_PROVIDER) continue
            try {
                LocationManagerCompat.requestLocationUpdates(manager, provider, request, executor, listener)
                subscribed = true
            } catch (_: SecurityException) {
                // Approximate permission may limit the available providers.
            } catch (_: IllegalArgumentException) {
                // The provider may have disappeared while the app was opening.
            }
        }
        if (!subscribed) close()
        // Stop listening as soon as the first fresh fix is consumed.
        awaitClose { LocationManagerCompat.removeUpdates(manager, listener) }
    }.firstOrNull()
}

private fun Location.isWithinAge(maxAgeNanos: Long): Boolean =
    SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos in 0..maxAgeNanos

private fun Location.toNavigationCoordinate(): NavigationCoordinate =
    NavigationCoordinate(latitude, longitude)
