package com.example.data.places

import com.example.BuildConfig
import com.example.data.local.ImportedPlaceEntity
import com.example.data.local.PublishedBusinessRepository
import com.example.domain.model.BusinessCategory
import com.example.domain.model.BusinessSource
import com.example.domain.model.BusinessStatus
import com.example.domain.model.DirectoryBusiness
import com.example.domain.model.DirectoryCategories
import com.example.domain.model.GeoPointCoord
import com.example.domain.model.LocalityRegion
import com.example.domain.model.PatagonianLocalities
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class CitySyncProgress(
  val isRunning: Boolean = false,
  val sourceLabel: String = "",
  val totalCities: Int = PatagonianLocalities.all.size,
  val completedCities: Int = 0,
  val currentCityName: String = "",
  val loadedPlacesCount: Int = 0,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
) {
  val fraction: Float
    get() = if (totalCities <= 0) 0f else (completedCities.toFloat() / totalCities.toFloat()).coerceIn(0f, 1f)
}

data class GooglePlacesParsedPage(
  val businesses: List<DirectoryBusiness>,
  val nextPageToken: String? = null,
)

class GooglePlacesSyncService(
  private val publishedRepository: PublishedBusinessRepository,
  private val placesRepository: PlacesRepository,
  private val client: OkHttpClient = OkHttpClient(),
  private val apiKeyProvider: () -> String = { BuildConfig.GOOGLE_MAPS_API_KEY },
) {
  private val _progress = MutableStateFlow(CitySyncProgress())
  val progress: StateFlow<CitySyncProgress> = _progress.asStateFlow()

  fun isGoogleMapsApiKeyReady(): Boolean = isGoogleMapsApiKeyConfigured(apiKeyProvider())

  /**
   * Sincroniza comercios de todas las ciudades configuradas en [PatagonianLocalities.all]
   * utilizando la API oficial de Google Places (New) (`places:searchText`) y guarda cada
   * lote en Room (`imported_places`) de forma incremental.
   */
  suspend fun syncAllCitiesGooglePlaces(
    localities: List<LocalityRegion> = PatagonianLocalities.all,
  ): Result<Int> = withContext(Dispatchers.IO) {
    val apiKey = apiKeyProvider().trim()
    if (!isGoogleMapsApiKeyConfigured(apiKey)) {
      val message =
        "Falta configurar GOOGLE_MAPS_API_KEY en el panel Secrets de AI Studio para consultar Google Places API (New)."
      _progress.value =
        CitySyncProgress(
          isRunning = false,
          sourceLabel = "Google Places API",
          totalCities = localities.size,
          errorMessage = message,
        )
      return@withContext Result.failure(IllegalStateException(message))
    }

    _progress.value =
      CitySyncProgress(
        isRunning = true,
        sourceLabel = "Google Places API (New)",
        totalCities = localities.size,
        completedCities = 0,
        currentCityName = localities.firstOrNull()?.name.orEmpty(),
        loadedPlacesCount = 0,
        statusMessage = "Iniciando carga multi-ciudad desde Google Places API…",
      )

    val uniquePlaceIds = HashSet<String>()
    var totalSaved = 0
    var failedCities = 0

    try {
      localities.forEachIndexed { index, locality ->
        _progress.value =
          _progress.value.copy(
            completedCities = index,
            currentCityName = locality.name,
            statusMessage = "Consultando ${locality.name} (${index + 1}/${localities.size})…",
          )

        val cityBusinesses = LinkedHashMap<String, DirectoryBusiness>()
        var cityHadFatalAuthError: String? = null

        for (querySeed in GOOGLE_CATEGORY_SEEDS) {
          val category = DirectoryCategories.findById(querySeed.categoryId)
          var nextPageToken: String? = null
          var pageIndex = 0

          do {
            val pageResult =
              fetchGoogleTextSearchPage(
                apiKey = apiKey,
                textQuery = "${querySeed.queryText} en ${locality.name}, ${locality.province}, Argentina",
                locality = locality,
                fallbackCategory = category,
                pageToken = nextPageToken,
              )

            if (pageResult.isFailure) {
              val errMsg = pageResult.exceptionOrNull()?.message.orEmpty()
              if (errMsg.contains("401") || errMsg.contains("403")) {
                cityHadFatalAuthError = errMsg
              }
              break
            }

            val page = pageResult.getOrThrow()
            page.businesses.forEach { business ->
              cityBusinesses.putIfAbsent(business.id, business)
            }
            nextPageToken = page.nextPageToken
            pageIndex++
            if (!nextPageToken.isNullOrBlank() && pageIndex < 2) {
              delay(150L)
            }
          } while (!nextPageToken.isNullOrBlank() && pageIndex < 2 && cityHadFatalAuthError == null)

          if (cityHadFatalAuthError != null) break
        }

        if (cityHadFatalAuthError != null) {
          val authMessage =
            "Google Places API rechazó la clave o permisos ($cityHadFatalAuthError). Verificá Places API (New) y GOOGLE_MAPS_API_KEY en Secrets."
          _progress.value =
            _progress.value.copy(
              isRunning = false,
              errorMessage = authMessage,
              statusMessage = null,
            )
          return@withContext Result.failure(IllegalStateException(authMessage))
        }

        if (cityBusinesses.isEmpty()) {
          failedCities++
        } else {
          val entities =
            cityBusinesses.values.map { business ->
              uniquePlaceIds.add(business.id)
              ImportedPlaceEntity.fromDirectoryBusiness(business, localityId = locality.id)
            }
          publishedRepository.saveImportedPlaces(entities)
          totalSaved = uniquePlaceIds.size
        }

        _progress.value =
          _progress.value.copy(
            completedCities = index + 1,
            loadedPlacesCount = totalSaved,
            statusMessage = "${locality.name} completada · $totalSaved comercios guardados",
          )
      }

      val finalMsg =
        if (totalSaved > 0) {
          "Carga finalizada: $totalSaved comercios de Google Places guardados en la base local (${localities.size} ciudades)."
        } else {
          "No se encontraron comercios nuevos para las localidades consultadas ($failedCities ciudades sin resultados)."
        }
      _progress.value =
        _progress.value.copy(
          isRunning = false,
          completedCities = localities.size,
          loadedPlacesCount = totalSaved,
          statusMessage = finalMsg,
          errorMessage = null,
        )
      Result.success(totalSaved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val msg = e.localizedMessage ?: "Error al sincronizar comercios desde Google Places API."
      _progress.value =
        _progress.value.copy(
          isRunning = false,
          errorMessage = msg,
          statusMessage = null,
        )
      Result.failure(e)
    }
  }

  /**
   * Alternativa gratuita sin clave API: recorre todas las ciudades de Guía Genio en
   * OpenStreetMap / Overpass y persiste los resultados en Room (`imported_places`).
   */
  suspend fun syncAllCitiesOpenStreetMap(
    localities: List<LocalityRegion> = PatagonianLocalities.all,
  ): Result<Int> = withContext(Dispatchers.IO) {
    _progress.value =
      CitySyncProgress(
        isRunning = true,
        sourceLabel = "OpenStreetMap Overpass",
        totalCities = localities.size,
        completedCities = 0,
        currentCityName = localities.firstOrNull()?.name.orEmpty(),
        loadedPlacesCount = 0,
        statusMessage = "Cargando comercios de las ${localities.size} ciudades desde OpenStreetMap…",
      )

    val uniquePlaceIds = HashSet<String>()
    var totalSaved = 0

    try {
      localities.forEachIndexed { index, locality ->
        _progress.value =
          _progress.value.copy(
            completedCities = index,
            currentCityName = locality.name,
            statusMessage = "Descargando ${locality.name} (${index + 1}/${localities.size})…",
          )

        val result =
          placesRepository.searchBusinesses(
            query = "",
            locality = locality,
            category = DirectoryCategories.AllCategory,
            openNowOnly = false,
            deliveryHint = false,
            searchCenterOverride = null,
          )

        result.onSuccess { list ->
          if (list.isNotEmpty()) {
            val entities =
              list.map { business ->
                uniquePlaceIds.add(business.id)
                ImportedPlaceEntity.fromDirectoryBusiness(business, localityId = locality.id)
              }
            publishedRepository.saveImportedPlaces(entities)
            totalSaved = uniquePlaceIds.size
          }
        }

        _progress.value =
          _progress.value.copy(
            completedCities = index + 1,
            loadedPlacesCount = totalSaved,
            statusMessage = "${locality.name} procesada · $totalSaved comercios guardados",
          )

        if (index < localities.lastIndex) {
          delay(250L)
        }
      }

      val finalMsg =
        "Sincronización OpenStreetMap completa: $totalSaved comercios cargados en la base local."
      _progress.value =
        _progress.value.copy(
          isRunning = false,
          completedCities = localities.size,
          loadedPlacesCount = totalSaved,
          statusMessage = finalMsg,
          errorMessage = null,
        )
      Result.success(totalSaved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val msg = e.localizedMessage ?: "Error al sincronizar comercios con OpenStreetMap."
      _progress.value =
        _progress.value.copy(
          isRunning = false,
          errorMessage = msg,
          statusMessage = null,
        )
      Result.failure(e)
    }
  }

  private fun fetchGoogleTextSearchPage(
    apiKey: String,
    textQuery: String,
    locality: LocalityRegion,
    fallbackCategory: BusinessCategory,
    pageToken: String?,
  ): Result<GooglePlacesParsedPage> = runCatching {
    val payload =
      JSONObject().apply {
        put("textQuery", textQuery)
        put("languageCode", "es-419")
        put("regionCode", "AR")
        put("pageSize", 20)
        put(
          "locationBias",
          JSONObject().apply {
            put(
              "circle",
              JSONObject().apply {
                put(
                  "center",
                  JSONObject().apply {
                    put("latitude", locality.latitude)
                    put("longitude", locality.longitude)
                  },
                )
                put("radius", locality.radiusMeters.coerceIn(2000.0, 25000.0))
              },
            )
          },
        )
        if (!pageToken.isNullOrBlank()) {
          put("pageToken", pageToken)
        }
      }

    val request =
      Request.Builder()
        .url(PLACES_TEXT_SEARCH_URL)
        .header("Content-Type", "application/json")
        .header("X-Goog-Api-Key", apiKey)
        .header("X-Goog-FieldMask", PLACES_FIELD_MASK)
        .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    client.newCall(request).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        val apiMsg =
          runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
        throw IllegalStateException("HTTP ${response.code}${if (!apiMsg.isNullOrBlank()) ": $apiMsg" else ""}")
      }
      parseGooglePlacesResponse(
        rawJson = body,
        locality = locality,
        fallbackCategory = fallbackCategory,
        referenceCenter = locality.latLng,
      )
    }
  }

  companion object {
    const val PLACES_TEXT_SEARCH_URL = "https://places.googleapis.com/v1/places:searchText"
    const val PLACES_FIELD_MASK =
      "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress,places.location,places.nationalPhoneNumber,places.internationalPhoneNumber,places.websiteUri,places.primaryType,places.types,places.regularOpeningHours,places.currentOpeningHours,places.delivery,places.editorialSummary,nextPageToken"

    private data class GoogleCategorySeed(
      val categoryId: String,
      val queryText: String,
    )

    private val GOOGLE_CATEGORY_SEEDS =
      listOf(
        GoogleCategorySeed("gastronomia", "restaurantes cafeterias parrillas pizzerias"),
        GoogleCategorySeed("salud_farmacias", "farmacias clinicas consultorios"),
        GoogleCategorySeed("ferreterias_construccion", "ferreterias corralones construccion"),
        GoogleCategorySeed("supermercados_almacenes", "supermercados almacenes mercados"),
        GoogleCategorySeed("automotores_talleres", "talleres mecanicos repuestos automotor"),
        GoogleCategorySeed("vaca_muerta_industria", "servicios petroleros empresas industriales logistica"),
        GoogleCategorySeed("servicios_profesionales", "estudios contables inmobiliarias escribanias tecnologia"),
      )

    fun isGoogleMapsApiKeyConfigured(rawKey: String = BuildConfig.GOOGLE_MAPS_API_KEY): Boolean {
      val trimmed = rawKey.trim()
      if (trimmed.length < 16) return false
      val upper = trimmed.uppercase(Locale.US)
      return upper != "MY_GOOGLE_MAPS_API_KEY" &&
        !upper.startsWith("YOUR_") &&
        !upper.startsWith("REPLACE_") &&
        !upper.contains("PLACEHOLDER") &&
        !upper.contains("TODO") &&
        !upper.contains("EXAMPLE")
    }

    fun parseGooglePlacesResponse(
      rawJson: String,
      locality: LocalityRegion,
      fallbackCategory: BusinessCategory = DirectoryCategories.AllCategory,
      referenceCenter: GeoPointCoord = locality.latLng,
    ): GooglePlacesParsedPage {
      if (rawJson.isBlank()) return GooglePlacesParsedPage(emptyList(), null)
      val root = JSONObject(rawJson)
      val placesArray = root.optJSONArray("places") ?: JSONArray()
      val nextPageToken = root.optString("nextPageToken").trim().ifBlank { null }

      val results = mutableListOf<DirectoryBusiness>()
      for (i in 0 until placesArray.length()) {
        val item = placesArray.optJSONObject(i) ?: continue
        val rawId = item.optString("id").trim()
        val displayNameObj = item.optJSONObject("displayName")
        val name = displayNameObj?.optString("text")?.trim().orEmpty()
        if (name.isBlank()) continue

        val locationObj = item.optJSONObject("location")
        val lat = locationObj?.optDouble("latitude", Double.NaN) ?: Double.NaN
        val lng = locationObj?.optDouble("longitude", Double.NaN) ?: Double.NaN
        if (lat.isNaN() || lng.isNaN()) continue

        val primaryType = item.optString("primaryType").trim().ifBlank { null }
        val typesArray = item.optJSONArray("types") ?: JSONArray()
        val types =
          buildList {
            for (t in 0 until typesArray.length()) {
              val value = typesArray.optString(t).trim()
              if (value.isNotEmpty()) add(value)
            }
          }

        val category = inferCategoryFromGoogleTypes(primaryType, types, fallbackCategory)
        val address =
          item.optString("shortFormattedAddress").trim().ifBlank {
            item.optString("formattedAddress").trim().ifBlank { locality.name }
          }

        val internationalPhone = item.optString("internationalPhoneNumber").trim().ifBlank { null }
        val nationalPhone = item.optString("nationalPhoneNumber").trim().ifBlank { null }
        val phone = nationalPhone ?: internationalPhone
        val whatsapp =
          PlacesRepository.extractArgentineWhatsAppCandidate(
            whatsappCandidate = internationalPhone,
            alternatePhone = nationalPhone,
          )
        val websiteUri = item.optString("websiteUri").trim().ifBlank { null }
        val editorialSummary =
          item.optJSONObject("editorialSummary")?.optString("text")?.trim()?.ifBlank { null }

        val currentHours = item.optJSONObject("currentOpeningHours")
        val regularHours = item.optJSONObject("regularOpeningHours")
        val isOpenNow =
          when {
            currentHours != null && currentHours.has("openNow") -> currentHours.optBoolean("openNow")
            regularHours != null && regularHours.has("openNow") -> regularHours.optBoolean("openNow")
            else -> null
          }

        val weekdayDescriptions =
          (currentHours?.optJSONArray("weekdayDescriptions")
            ?: regularHours?.optJSONArray("weekdayDescriptions"))
            ?.let { arr ->
              buildList {
                for (d in 0 until arr.length()) {
                  val text = arr.optString(d).trim()
                  if (text.isNotEmpty()) add(text)
                }
              }
            }
            .orEmpty()
        val openingHoursRaw = weekdayDescriptions.take(2).joinToString(" · ").ifBlank { null }
        val hasDelivery = item.optBoolean("delivery", false)

        val stableId =
          if (rawId.isNotBlank()) "gm_${rawId.replace("/", "_")}"
          else "gm_${locality.id}_${name.hashCode()}_${lat.toBits()}"

        results.add(
          DirectoryBusiness(
            id = stableId,
            name = name,
            categoryId = category.id,
            categoryName = category.name,
            localityName = locality.name,
            address = address,
            latitude = lat,
            longitude = lng,
            phoneNumber = phone,
            whatsappNumber = whatsapp,
            websiteUri = websiteUri,
            description = editorialSummary,
            isOpenNow = isOpenNow,
            openingHoursRaw = openingHoursRaw,
            openingHoursSummary =
              weekdayDescriptions.take(3).ifEmpty {
                when (isOpenNow) {
                  true -> listOf("Atendiendo ahora")
                  false -> listOf("Cerrado ahora")
                  null -> emptyList()
                }
              },
            hasDelivery = hasDelivery,
            source = BusinessSource.GOOGLE_MAPS,
            status = BusinessStatus.APPROVED,
            distanceMeters = haversineMeters(referenceCenter, GeoPointCoord(lat, lng)),
            markerColorArgb = category.markerColorArgb,
          )
        )
      }

      return GooglePlacesParsedPage(
        businesses = results.distinctBy { it.id },
        nextPageToken = nextPageToken,
      )
    }

    fun inferCategoryFromGoogleTypes(
      primaryType: String?,
      types: List<String>,
      fallbackCategory: BusinessCategory = DirectoryCategories.AllCategory,
    ): BusinessCategory {
      val allTypes = (listOfNotNull(primaryType) + types).map { it.lowercase(Locale.US) }.toSet()

      return when {
        allTypes.any {
          it in
            setOf(
              "restaurant",
              "cafe",
              "bakery",
              "bar",
              "fast_food_restaurant",
              "pizza_restaurant",
              "meal_delivery",
              "meal_takeaway",
              "ice_cream_shop",
              "steak_house",
            )
        } -> DirectoryCategories.findById("gastronomia")

        allTypes.any {
          it in
            setOf(
              "pharmacy",
              "drugstore",
              "hospital",
              "clinic",
              "doctor",
              "dentist",
              "veterinary_care",
              "medical_lab",
              "physiotherapist",
            )
        } -> DirectoryCategories.findById("salud_farmacias")

        allTypes.any {
          it in
            setOf(
              "hardware_store",
              "home_improvement_store",
              "building_materials_store",
              "paint_store",
            )
        } -> DirectoryCategories.findById("ferreterias_construccion")

        allTypes.any {
          it in
            setOf(
              "car_repair",
              "auto_parts_store",
              "car_dealer",
              "car_wash",
              "gas_station",
              "tire_shop",
            )
        } -> DirectoryCategories.findById("automotores_talleres")

        allTypes.any {
          it in
            setOf(
              "supermarket",
              "grocery_store",
              "convenience_store",
              "butcher_shop",
              "food_store",
              "wholesaler",
            )
        } -> DirectoryCategories.findById("supermercados_almacenes")

        allTypes.any {
          it in
            setOf(
              "electronics_store",
              "cell_phone_store",
              "computer_store",
            )
        } -> DirectoryCategories.findById("tecnologia")

        allTypes.any {
          it in setOf("clothing_store", "shoe_store", "sporting_goods_store")
        } -> DirectoryCategories.findById("indumentaria")

        allTypes.any {
          it in setOf("moving_company", "courier_service", "post_office", "truck_dealer")
        } -> DirectoryCategories.findById("transporte_logistica")

        allTypes.any {
          it in
            setOf(
              "lawyer",
              "accounting",
              "real_estate_agency",
              "insurance_agency",
              "bank",
              "consultant",
            )
        } -> DirectoryCategories.findById("servicios_profesionales")

        allTypes.any {
          it in setOf("electrician", "plumber", "furniture_store", "home_goods_store")
        } -> DirectoryCategories.findById("hogar_oficios")

        allTypes.any {
          it in setOf("school", "university", "secondary_school", "primary_school")
        } -> DirectoryCategories.findById("capacitacion")

        fallbackCategory.id != DirectoryCategories.AllCategory.id -> fallbackCategory
        else -> DirectoryCategories.findById("vaca_muerta_industria")
      }
    }

    private fun haversineMeters(a: GeoPointCoord, b: GeoPointCoord): Float {
      val earthRadius = 6_371_000.0
      val lat1 = Math.toRadians(a.latitude)
      val lat2 = Math.toRadians(b.latitude)
      val deltaLat = lat2 - lat1
      val deltaLon = Math.toRadians(b.longitude - a.longitude)
      val value =
        sin(deltaLat / 2) * sin(deltaLat / 2) +
          cos(lat1) * cos(lat2) * sin(deltaLon / 2) * sin(deltaLon / 2)
      val c = 2 * atan2(sqrt(value), sqrt(1 - value))
      return (earthRadius * c).toFloat()
    }
  }
}
