package com.example.data.places

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.example.domain.model.GeoPointCoord
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class LocationTracker(context: Context) {
  private val appContext = context.applicationContext
  private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)

  @SuppressLint("MissingPermission")
  suspend fun getCurrentLatLng(): GeoPointCoord? = suspendCancellableCoroutine { cont ->
    val hasFineLocation =
      ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val hasCoarseLocation =
      ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    if (!hasFineLocation && !hasCoarseLocation) {
      if (cont.isActive) cont.resume(null)
      return@suspendCancellableCoroutine
    }

    val priority =
      if (hasFineLocation) Priority.PRIORITY_HIGH_ACCURACY
      else Priority.PRIORITY_BALANCED_POWER_ACCURACY

    val cts = CancellationTokenSource()
    cont.invokeOnCancellation { cts.cancel() }

    fun resumeSafely(coord: GeoPointCoord?) {
      if (cont.isActive) cont.resume(coord)
    }

    fun fallbackToLastLocation() {
      try {
        fusedClient.lastLocation
          .addOnSuccessListener { last ->
            resumeSafely(last?.let { GeoPointCoord(it.latitude, it.longitude) })
          }
          .addOnFailureListener { resumeSafely(null) }
      } catch (_: SecurityException) {
        resumeSafely(null)
      }
    }

    try {
      fusedClient
        .getCurrentLocation(priority, cts.token)
        .addOnSuccessListener { location: Location? ->
          if (location != null) {
            resumeSafely(GeoPointCoord(location.latitude, location.longitude))
          } else {
            fallbackToLastLocation()
          }
        }
        .addOnFailureListener { fallbackToLastLocation() }
    } catch (_: SecurityException) {
      resumeSafely(null)
    }
  }
}
