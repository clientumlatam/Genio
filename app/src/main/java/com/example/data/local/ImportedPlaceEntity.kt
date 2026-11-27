package com.example.data.local

import android.location.Location
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.BusinessSource
import com.example.domain.model.BusinessStatus
import com.example.domain.model.DirectoryBusiness
import com.example.domain.model.GeoPointCoord

@Entity(tableName = "imported_places")
data class ImportedPlaceEntity(
  @PrimaryKey val placeId: String,
  val name: String,
  val categoryId: String,
  val categoryName: String,
  val localityId: String,
  val localityName: String,
  val address: String,
  val latitude: Double,
  val longitude: Double,
  val phoneNumber: String? = null,
  val whatsappNumber: String? = null,
  val websiteUri: String? = null,
  val description: String? = null,
  val isOpenNow: Boolean? = null,
  val openingHoursRaw: String? = null,
  val hasDelivery: Boolean = false,
  val source: String = BusinessSource.GOOGLE_MAPS.name,
  val markerColorArgb: Int = 0xFF1546A6.toInt(),
  val syncedAtMillis: Long = System.currentTimeMillis(),
) {
  fun toDirectoryBusiness(referenceCenter: GeoPointCoord? = null): DirectoryBusiness {
    val distance =
      referenceCenter?.let { center ->
        val out = FloatArray(1)
        Location.distanceBetween(center.latitude, center.longitude, latitude, longitude, out)
        out[0]
      }
    val parsedSource =
      runCatching { BusinessSource.valueOf(source) }.getOrElse { BusinessSource.OPENSTREETMAP }
    return DirectoryBusiness(
      id = placeId,
      name = name,
      categoryId = categoryId,
      categoryName = categoryName,
      localityName = localityName,
      address = address,
      latitude = latitude,
      longitude = longitude,
      phoneNumber = phoneNumber,
      whatsappNumber = whatsappNumber,
      websiteUri = websiteUri,
      description = description,
      isOpenNow = isOpenNow,
      openingHoursRaw = openingHoursRaw,
      hasDelivery = hasDelivery,
      source = parsedSource,
      status = BusinessStatus.APPROVED,
      distanceMeters = distance,
      markerColorArgb = markerColorArgb,
    )
  }

  companion object {
    fun fromDirectoryBusiness(
      business: DirectoryBusiness,
      localityId: String,
    ): ImportedPlaceEntity =
      ImportedPlaceEntity(
        placeId = business.id,
        name = business.name,
        categoryId = business.categoryId,
        categoryName = business.categoryName,
        localityId = localityId,
        localityName = business.localityName,
        address = business.address,
        latitude = business.latitude,
        longitude = business.longitude,
        phoneNumber = business.phoneNumber,
        whatsappNumber = business.whatsappNumber,
        websiteUri = business.websiteUri,
        description = business.description,
        isOpenNow = business.isOpenNow,
        openingHoursRaw = business.openingHoursRaw,
        hasDelivery = business.hasDelivery,
        source = business.source.name,
        markerColorArgb = business.markerColorArgb,
      )
  }
}
