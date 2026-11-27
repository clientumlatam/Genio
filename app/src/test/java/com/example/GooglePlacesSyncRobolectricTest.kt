package com.example

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuiaGenioDatabase
import com.example.data.local.ImportedPlaceEntity
import com.example.data.local.OsmCacheEntity
import com.example.data.local.PublishedBusinessRepository
import com.example.data.places.GooglePlacesSyncService
import com.example.data.places.LocationTracker
import com.example.data.places.PlacesRepository
import com.example.data.remote.FirestoreDirectoryRepository
import com.example.domain.model.BusinessSource
import com.example.domain.model.BusinessStatus
import com.example.domain.model.DirectoryCategories
import com.example.domain.model.DirectoryResultsState
import com.example.domain.model.PatagonianLocalities
import com.example.ui.DirectoryViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GooglePlacesSyncRobolectricTest {

  private lateinit var database: GuiaGenioDatabase
  private lateinit var repository: PublishedBusinessRepository

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    database = Room.inMemoryDatabaseBuilder(context, GuiaGenioDatabase::class.java).build()
    repository = PublishedBusinessRepository(database.businessDao())
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `isGoogleMapsApiKeyConfigured rejects placeholders and short strings`() {
    assertFalse(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured(""))
    assertFalse(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured("MY_GOOGLE_MAPS_API_KEY"))
    assertFalse(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured("YOUR_GOOGLE_MAPS_API_KEY"))
    assertFalse(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured("REPLACE_WITH_KEY"))
    assertFalse(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured("short_key"))
    assertTrue(GooglePlacesSyncService.isGoogleMapsApiKeyConfigured("AIzaSyFakeExampleKeyValue1234567890"))
  }

  @Test
  fun `parseGooglePlacesResponse maps places JSON into DirectoryBusiness with GOOGLE_MAPS source`() {
    val json =
      """
      {
        "places": [
          {
            "id": "ChIJ_test_farmacia_1",
            "displayName": { "text": "Farmacia Patagonia Central", "languageCode": "es" },
            "shortFormattedAddress": "Av. Argentina 250, Neuquén",
            "location": { "latitude": -38.9522, "longitude": -68.0595 },
            "nationalPhoneNumber": "0299 15-555-4321",
            "internationalPhoneNumber": "+54 9 299 555-4321",
            "websiteUri": "https://farmaciapatagonia.com.ar",
            "primaryType": "pharmacy",
            "types": ["pharmacy", "health", "store"],
            "delivery": true,
            "currentOpeningHours": {
              "openNow": true,
              "weekdayDescriptions": ["lunes: 08:00–22:00", "martes: 08:00–22:00"]
            },
            "editorialSummary": { "text": "Atención farmacéutica y perfumería." }
          },
          {
            "id": "ChIJ_test_ferreteria_2",
            "displayName": { "text": "Corralón Vaca Muerta", "languageCode": "es" },
            "formattedAddress": "Ruta 7 Km 95, Añelo, Neuquén",
            "location": { "latitude": -38.3540, "longitude": -68.7850 },
            "nationalPhoneNumber": "0299 440-9000",
            "primaryType": "hardware_store",
            "types": ["hardware_store", "point_of_interest"],
            "regularOpeningHours": { "openNow": false }
          }
        ],
        "nextPageToken": "NEXT_TOKEN_ABC"
      }
      """.trimIndent()

    val page =
      GooglePlacesSyncService.parseGooglePlacesResponse(
        rawJson = json,
        locality = PatagonianLocalities.NeuquenCapital,
        fallbackCategory = DirectoryCategories.AllCategory,
      )

    assertEquals("NEXT_TOKEN_ABC", page.nextPageToken)
    assertEquals(2, page.businesses.size)

    val pharmacy = page.businesses[0]
    assertEquals("gm_ChIJ_test_farmacia_1", pharmacy.id)
    assertEquals("Farmacia Patagonia Central", pharmacy.name)
    assertEquals("salud_farmacias", pharmacy.categoryId)
    assertEquals("Av. Argentina 250, Neuquén", pharmacy.address)
    assertEquals("+5492995554321", pharmacy.whatsappNumber)
    assertEquals(true, pharmacy.isOpenNow)
    assertTrue(pharmacy.hasDelivery)
    assertEquals(BusinessSource.GOOGLE_MAPS, pharmacy.source)
    assertEquals(BusinessStatus.APPROVED, pharmacy.status)

    val hardware = page.businesses[1]
    assertEquals("gm_ChIJ_test_ferreteria_2", hardware.id)
    assertEquals("ferreterias_construccion", hardware.categoryId)
    assertEquals(false, hardware.isOpenNow)
    assertEquals(BusinessSource.GOOGLE_MAPS, hardware.source)
  }

  @Test
  fun `Room MIGRATION_5_6 creates imported_places table and persists multi-city data`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_5_6_test.db"
    context.deleteDatabase(dbName)
    val callback =
      object : SupportSQLiteOpenHelper.Callback(5) {
        override fun onCreate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_colors` (
              `colorId` TEXT NOT NULL,
              `code` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `hex` TEXT NOT NULL,
              `colorArgb` INTEGER NOT NULL,
              `category` TEXT NOT NULL,
              `savedAt` INTEGER NOT NULL,
              PRIMARY KEY(`colorId`)
            )
            """.trimIndent()
          )
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      }

    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(callback)
          .build()
      )
    val sqliteDb = helper.writableDatabase
    GuiaGenioDatabase.MIGRATION_5_6.migrate(sqliteDb)

    sqliteDb.execSQL(
      """
      INSERT INTO `imported_places`
      (`placeId`,`name`,`categoryId`,`categoryName`,`localityId`,`localityName`,`address`,`latitude`,`longitude`,`hasDelivery`,`source`,`markerColorArgb`,`syncedAtMillis`)
      VALUES ('gm_1','Parrilla El Valle','gastronomia','Gastronomía','cipolletti','Cipolletti','Roca 400',-38.93,-67.99,1,'GOOGLE_MAPS',-669205,1000)
      """.trimIndent()
    )
    sqliteDb.query("SELECT `placeId`, `localityId`, `source` FROM `imported_places`").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals("gm_1", cursor.getString(0))
      assertEquals("cipolletti", cursor.getString(1))
      assertEquals("GOOGLE_MAPS", cursor.getString(2))
    }

    helper.close()
    context.deleteDatabase(dbName)

    repository.saveImportedPlaces(
      listOf(
        ImportedPlaceEntity(
          placeId = "gm_neuquen_1",
          name = "Taller Confluencia",
          categoryId = "automotores_talleres",
          categoryName = "Automotores y Talleres",
          localityId = PatagonianLocalities.NeuquenCapital.id,
          localityName = PatagonianLocalities.NeuquenCapital.name,
          address = "Perticone 900",
          latitude = PatagonianLocalities.NeuquenCapital.latitude,
          longitude = PatagonianLocalities.NeuquenCapital.longitude,
          source = BusinessSource.GOOGLE_MAPS.name,
        )
      )
    )
    assertEquals(1, repository.importedPlacesCount.first())
    assertEquals("Taller Confluencia", repository.importedPlaces.first().first().name)
  }

  @Test
  fun `buildSanitizedPendingImportListing clamps long fields and enforces PENDING status`() {
    val entity =
      ImportedPlaceEntity(
        placeId = "gm_long_test",
        name = "A".repeat(180),
        categoryId = "gastronomia",
        categoryName = "Gastronomía",
        localityId = PatagonianLocalities.Anelo.id,
        localityName = PatagonianLocalities.Anelo.name,
        address = "B".repeat(220),
        latitude = -38.3533,
        longitude = -68.7867,
        phoneNumber = "1".repeat(60),
        whatsappNumber = "2".repeat(60),
        websiteUri = "https://example.com/" + "x".repeat(250),
        description = "D".repeat(950),
        source = BusinessSource.GOOGLE_MAPS.name,
      )

    val listing =
      FirestoreDirectoryRepository.buildSanitizedPendingImportListing(
        place = entity,
        ownerUid = "uid_owner_test",
        docId = "import_uid_owner_te_gm_long_test",
      )

    assertNotNull(listing)
    val payload = listing!!.toMap(ownerUid = "uid_owner_test", isCreate = true)
    assertEquals(BusinessStatus.PENDING.name, payload["status"])
    assertEquals(false, payload["isActive"])
    assertEquals("google_maps", payload["source"])
    assertTrue((payload["name"] as String).length <= 120)
    assertTrue((payload["address"] as String).length <= 160)
    assertTrue((payload["phoneNumber"] as String).length <= 40)
    assertTrue((payload["whatsappNumber"] as String).length <= 40)
    assertTrue((payload["websiteUri"] as String).length <= 200)
    assertTrue((payload["description"] as String).length <= 800)
  }

  @Test
  fun `DirectoryViewModel displays imported Google Maps businesses per city in resultsState`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dao = database.businessDao()
      dao.upsertCachedSearch(
        OsmCacheEntity(
          cacheKey = "-38.952_-68.059_all__false",
          payloadJson = "[]",
          cachedAtMillis = System.currentTimeMillis(),
        )
      )
      repository.saveImportedPlaces(
        listOf(
          ImportedPlaceEntity(
            placeId = "gm_nqn_cafe",
            name = "Café del Limay Maps",
            categoryId = "gastronomia",
            categoryName = "Gastronomía y Delivery",
            localityId = PatagonianLocalities.NeuquenCapital.id,
            localityName = PatagonianLocalities.NeuquenCapital.name,
            address = "Av. Olascoaga 210",
            latitude = PatagonianLocalities.NeuquenCapital.latitude,
            longitude = PatagonianLocalities.NeuquenCapital.longitude,
            phoneNumber = "2994425555",
            whatsappNumber = "+5492995555555",
            isOpenNow = true,
            hasDelivery = true,
            source = BusinessSource.GOOGLE_MAPS.name,
          )
        )
      )

      val vm =
        DirectoryViewModel(
          placesRepository = PlacesRepository(context, businessDao = dao),
          publishedRepository = repository,
          locationTracker = LocationTracker(context),
          firestoreRepository = null,
          authService = null,
        )

      var observed: DirectoryResultsState? = null
      val collectorJob =
        CoroutineScope(Dispatchers.Unconfined).launch {
          vm.resultsState.collect { state ->
            if (state is DirectoryResultsState.Success && state.businesses.isNotEmpty()) {
              observed = state
            }
          }
        }

      val deadline = System.currentTimeMillis() + 3000L
      while (observed == null && System.currentTimeMillis() < deadline) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(20L)
      }
      collectorJob.cancel()

      val success = observed as? DirectoryResultsState.Success
      assertNotNull("Expected DirectoryViewModel to emit imported Google Maps business", success)
      assertTrue(success!!.businesses.any { it.name == "Café del Limay Maps" && it.source == BusinessSource.GOOGLE_MAPS })
    }

  @Test
  fun `isGeoapifyApiKeyConfigured rejects placeholders and accepts valid keys`() {
    assertFalse(GooglePlacesSyncService.isGeoapifyApiKeyConfigured(""))
    assertFalse(GooglePlacesSyncService.isGeoapifyApiKeyConfigured("MY_GEOAPIFY_API_KEY"))
    assertFalse(GooglePlacesSyncService.isGeoapifyApiKeyConfigured("YOUR_KEY_HERE"))
    assertFalse(GooglePlacesSyncService.isGeoapifyApiKeyConfigured("too_short"))
    assertTrue(GooglePlacesSyncService.isGeoapifyApiKeyConfigured("a1b2c3d4e5f6a1b2c3d4e5f6"))
  }

  @Test
  fun `buildFullCityOverpassQuery covers commercial OSM tags and excludes benches when enabled`() {
    val bbox = PatagonianLocalities.Anelo.boundingBox()
    val query = PlacesRepository.buildFullCityOverpassQuery(bbox)
    assertTrue(query.contains("""nwr["shop"]["name"]"""))
    assertTrue(query.contains("""nwr["office"]["name"]"""))
    assertTrue(query.contains("""nwr["craft"]["name"]"""))
    assertTrue(query.contains("""nwr["industrial"]["name"]"""))
    assertTrue(query.contains("""nwr["healthcare"]["name"]"""))

    val elements =
      JSONArray(
        """
        [
          {
            "type": "node",
            "id": 1001,
            "lat": -38.353,
            "lon": -68.786,
            "tags": { "name": "Banco Plaza", "amenity": "bench" }
          },
          {
            "type": "node",
            "id": 1002,
            "lat": -38.354,
            "lon": -68.787,
            "tags": { "name": "Taller Añelo 4x4", "shop": "car_repair", "phone": "2994001122" }
          }
        ]
        """.trimIndent()
      )

    val filtered =
      PlacesRepository.parseOverpassElements(
        elements = elements,
        locality = PatagonianLocalities.Anelo,
        fallbackCategory = DirectoryCategories.AllCategory,
        referenceCenter = PatagonianLocalities.Anelo.latLng,
        excludeNonBusinessAmenities = true,
      )

    assertEquals(1, filtered.size)
    assertEquals("Taller Añelo 4x4", filtered.first().name)
    assertEquals("automotores_talleres", filtered.first().categoryId)
  }

  @Test
  fun `parseGeoapifyPlacesResponse maps GeoJSON features and inferCategoryFromGeoapifyCategories`() {
    val geoJson =
      """
      {
        "type": "FeatureCollection",
        "features": [
          {
            "type": "Feature",
            "properties": {
              "place_id": "geo_item_1",
              "name": "Parrilla Ruta 7",
              "street": "Av. Intendente",
              "housenumber": "120",
              "categories": ["catering", "catering.restaurant"],
              "website": "https://parrillaruta7.com.ar",
              "datasource": {
                "raw": {
                  "phone": "2994419999",
                  "contact:whatsapp": "+5492995112233",
                  "opening_hours": "Mo-Su 11:00-23:30",
                  "delivery": "yes"
                }
              }
            },
            "geometry": { "type": "Point", "coordinates": [-68.7855, -38.3535] }
          }
        ]
      }
      """.trimIndent()

    val parsed =
      GooglePlacesSyncService.parseGeoapifyPlacesResponse(
        rawJson = geoJson,
        locality = PatagonianLocalities.Anelo,
      )

    assertEquals(1, parsed.size)
    val item = parsed.first()
    assertEquals("geo_geo_item_1", item.id)
    assertEquals("Parrilla Ruta 7", item.name)
    assertEquals("gastronomia", item.categoryId)
    assertEquals("Av. Intendente 120", item.address)
    assertEquals("+5492995112233", item.whatsappNumber)
    assertTrue(item.hasDelivery)
    assertEquals("Mo-Su 11:00-23:30", item.openingHoursRaw)
  }

  @Test
  fun `syncAllCitiesFreeSources merges Geoapify and Google Places and persists deduplicated places`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dao = database.businessDao()
      dao.upsertCachedSearch(
        OsmCacheEntity(
          cacheKey = "full_city_anelo",
          payloadJson =
            PlacesRepository.serializeBusinesses(
              listOf(
                com.example.domain.model.DirectoryBusiness(
                  id = "osm_anelo_1",
                  name = "Ferretería Neuquina",
                  categoryId = "ferreterias_construccion",
                  categoryName = "Ferreterías y Construcción",
                  localityName = PatagonianLocalities.Anelo.name,
                  address = "Ruta 7 Km 1",
                  latitude = -38.3533,
                  longitude = -68.7867,
                )
              )
            ),
          cachedAtMillis = System.currentTimeMillis(),
        )
      )

      val fakeClient =
        OkHttpClient.Builder()
          .addInterceptor(
            Interceptor { chain ->
              val req = chain.request()
              val url = req.url.toString()
              val jsonBody =
                when {
                  url.contains("api.geoapify.com") ->
                    """
                    {
                      "type": "FeatureCollection",
                      "features": [
                        {
                          "properties": {
                            "place_id": "geo_anelo_hotel",
                            "name": "Hotel Vaca Muerta",
                            "address_line2": "Av. 1 s/n",
                            "categories": ["accommodation.hotel"]
                          },
                          "geometry": { "type": "Point", "coordinates": [-68.781, -38.351] }
                        }
                      ]
                    }
                    """.trimIndent()
                  url.contains("places.googleapis.com") ->
                    """
                    {
                      "places": [
                        {
                          "id": "g_anelo_rest",
                          "displayName": { "text": "Parrilla del Pozo" },
                          "shortFormattedAddress": "Ruta 17",
                          "location": { "latitude": -38.355, "longitude": -68.789 },
                          "primaryType": "restaurant",
                          "types": ["restaurant"]
                        }
                      ]
                    }
                    """.trimIndent()
                  else -> """{"places":[]}"""
                }
              Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(jsonBody.toResponseBody("application/json".toMediaType()))
                .build()
            }
          )
          .build()

      val service =
        GooglePlacesSyncService(
          publishedRepository = repository,
          placesRepository = PlacesRepository(context, businessDao = dao),
          client = fakeClient,
          apiKeyProvider = { "AIzaSyFakeValidGoogleKey123456" },
          geoapifyApiKeyProvider = { "geoapify_fake_valid_key_123456" },
        )

      val result = service.syncAllCitiesFreeSources(localities = listOf(PatagonianLocalities.Anelo))
      assertTrue(result.isSuccess)
      assertEquals(3, result.getOrNull())
      val saved = repository.importedPlaces.first()
      assertEquals(3, saved.size)
      assertTrue(saved.any { it.name == "Ferretería Neuquina" })
      assertTrue(saved.any { it.name == "Hotel Vaca Muerta" })
      assertTrue(saved.any { it.name == "Parrilla del Pozo" && it.source == BusinessSource.GOOGLE_MAPS.name })
    }
}
