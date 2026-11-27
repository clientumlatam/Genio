package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuiaGenioDatabase
import com.example.data.local.OsmCacheEntity
import com.example.data.local.PublishedBusinessEntity
import com.example.data.local.PublishedBusinessRepository
import com.example.data.places.LocationTracker
import com.example.data.places.PlacesRepository
import com.example.domain.model.BusinessSource
import com.example.domain.model.BusinessStatus
import com.example.domain.model.DirectoryBusiness
import com.example.domain.model.DirectoryCategories
import com.example.domain.model.DirectoryResultsState
import com.example.domain.model.GeoPointCoord
import com.example.domain.model.PatagonianLocalities
import com.example.ui.AutocompleteUiState
import com.example.ui.DirectoryUiSnapshot
import com.example.ui.DirectoryViewModel
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MapScreen
import com.example.ui.theme.GuiaGenioTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapSearchAndGpsRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleBusinesses =
    listOf(
      DirectoryBusiness(
        id = "biz_gastro_1",
        name = "Parrilla El Neuquino",
        categoryId = "gastronomia",
        categoryName = "Gastronomía",
        localityName = "Neuquén Capital",
        address = "Av. Argentina 250",
        latitude = -38.9516,
        longitude = -68.0591,
        source = BusinessSource.USER_PUBLISHED,
        status = BusinessStatus.APPROVED,
      ),
      DirectoryBusiness(
        id = "biz_ferre_2",
        name = "Corralón Patagónico",
        categoryId = "ferreterias_construccion",
        categoryName = "Ferreterías y Construcción",
        localityName = "Neuquén Capital",
        address = "Perticone 1400",
        latitude = -38.9602,
        longitude = -68.0480,
        source = BusinessSource.USER_PUBLISHED,
        status = BusinessStatus.APPROVED,
      ),
    )

  @Test
  fun `filterBusinessesByQuery matches name and category insensitively to accents`() {
    val byCategoryNoAccent =
      DirectoryViewModel.filterBusinessesByQuery(sampleBusinesses, "gastronomia")
    assertEquals(listOf("biz_gastro_1"), byCategoryNoAccent.map { it.id })

    val byCategoryShortName =
      DirectoryViewModel.filterBusinessesByQuery(sampleBusinesses, "ferreteria")
    assertEquals(listOf("biz_ferre_2"), byCategoryShortName.map { it.id })

    val byNameNoAccent =
      DirectoryViewModel.filterBusinessesByQuery(sampleBusinesses, "patagonico")
    assertEquals(listOf("biz_ferre_2"), byNameNoAccent.map { it.id })
  }

  @Test
  fun `DirectoryViewModel mapFilteredBusinesses reacts to map search query for name and category`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, GuiaGenioDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      try {
        val dao = db.businessDao()
        dao.upsertCachedSearch(
          OsmCacheEntity(
            cacheKey = "-38.952_-68.059_all__false",
            payloadJson = "[]",
            cachedAtMillis = System.currentTimeMillis(),
          )
        )
        val publishedRepo = PublishedBusinessRepository(dao)
        publishedRepo.saveBusiness(
          PublishedBusinessEntity(
            name = "Café del Limay",
            categoryId = "gastronomia",
            localityId = PatagonianLocalities.NeuquenCapital.id,
            address = "Olascoaga 210",
            latitude = -38.952,
            longitude = -68.059,
            phone = "2994421111",
            whatsapp = "",
            website = "",
            description = "Café de especialidad",
            isOpenNow = true,
            hasDelivery = false,
            status = BusinessStatus.APPROVED.name,
            ownerUserId = "owner_1",
            firestoreDocId = "fs_cafe_1",
          )
        )
        publishedRepo.saveBusiness(
          PublishedBusinessEntity(
            name = "Ferretería Sur",
            categoryId = "ferreterias_construccion",
            localityId = PatagonianLocalities.NeuquenCapital.id,
            address = "Belgrano 900",
            latitude = -38.955,
            longitude = -68.062,
            phone = "2994422222",
            whatsapp = "",
            website = "",
            description = "Materiales de obra",
            isOpenNow = true,
            hasDelivery = false,
            status = BusinessStatus.APPROVED.name,
            ownerUserId = "owner_1",
            firestoreDocId = "fs_ferre_2",
          )
        )

        val vm =
          DirectoryViewModel(
            placesRepository = PlacesRepository(context, businessDao = dao),
            publishedRepository = publishedRepo,
            locationTracker = LocationTracker(context),
            firestoreRepository = null,
            authService = null,
          )

        val collected = mutableListOf<List<DirectoryBusiness>>()
        val collectJob =
          kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
            vm.mapFilteredBusinesses.collect { collected.add(it) }
          }

        fun awaitCondition(predicate: () -> Boolean) {
          val deadline = System.currentTimeMillis() + 5000L
          while (!predicate() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25L)
          }
          assertTrue("Timed out waiting for condition; latest=${collected.lastOrNull()}", predicate())
        }

        awaitCondition { (collected.lastOrNull()?.size ?: 0) == 2 }

        vm.onMapSearchQueryChange("gastronomia")
        awaitCondition {
          val latest = collected.lastOrNull().orEmpty()
          latest.size == 1 && latest.first().name == "Café del Limay"
        }

        vm.onMapSearchQueryChange("sur")
        awaitCondition {
          val latest = collected.lastOrNull().orEmpty()
          latest.size == 1 && latest.first().name == "Ferretería Sur"
        }

        collectJob.cancel()
      } finally {
        db.close()
      }
    }

  @Test
  fun `MapScreen search bar filters visible markers and GPS FAB triggers location request`() {
    var gpsRequestedCount = 0

    composeTestRule.setContent {
      GuiaGenioTheme {
        var query by remember { mutableStateOf("") }
        var gpsCoord by remember { mutableStateOf<GeoPointCoord?>(null) }
        var gpsNonce by remember { mutableIntStateOf(0) }

        val visibleBusinesses =
          remember(query) {
            DirectoryViewModel.filterBusinessesByQuery(sampleBusinesses, query)
          }

        MapScreen(
          uiControl = DirectoryUiSnapshot(),
          resultsState = DirectoryResultsState.Success(sampleBusinesses),
          mapSearchQuery = query,
          filteredBusinesses = visibleBusinesses,
          approvedFirestoreBusinesses = sampleBusinesses,
          userGpsCoordinate = gpsCoord,
          gpsCenterRequestNonce = gpsNonce,
          onMapSearchQueryChange = { query = it },
          onSelectLocality = {},
          onToggleOpenNow = {},
          onToggleDelivery = {},
          onToggleWhatsApp = {},
          onBusinessClick = {},
          onSearchInArea = {},
          onRequestMyLocation = {
            gpsRequestedCount += 1
            gpsCoord = GeoPointCoord(-38.9516, -68.0591)
            gpsNonce += 1
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("approved_businesses_search_bar").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 pines", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("map_gps_fab").assertIsDisplayed()

    // Filter visible markers by category (accent-insensitive)
    composeTestRule.onNodeWithTag("approved_search_input").performTextInput("ferreteria")
    composeTestRule.onNodeWithTag("approved_search_input").performImeAction()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("1 pines", substring = true).assertIsDisplayed()

    // Tap GPS FAB to center map on user's location
    composeTestRule.onNodeWithTag("map_gps_fab").performClick()
    composeTestRule.waitForIdle()
    assertTrue(gpsRequestedCount == 1)
  }

  @Test
  fun `ExploreScreen and MapScreen CategorySelectorBar dynamically filters map markers`() {
    val diverseBusinesses =
      listOf(
        DirectoryBusiness(
          id = "rest_1",
          name = "Parrilla Limay",
          categoryId = "gastronomia",
          categoryName = "Gastronomía y Delivery",
          localityName = "Neuquén Capital",
          address = "Av. Argentina 150",
          latitude = -38.9516,
          longitude = -68.0591,
          source = BusinessSource.GOOGLE_MAPS,
          status = BusinessStatus.APPROVED,
        ),
        DirectoryBusiness(
          id = "taller_2",
          name = "Taller Mecánico Sur",
          categoryId = "automotores_talleres",
          categoryName = "Automotores y Talleres",
          localityName = "Neuquén Capital",
          address = "Perticone 780",
          latitude = -38.9602,
          longitude = -68.0480,
          source = BusinessSource.GOOGLE_MAPS,
          status = BusinessStatus.APPROVED,
        ),
        DirectoryBusiness(
          id = "ind_3",
          name = "Servicios Petroleros Neuquén",
          categoryId = "vaca_muerta_industria",
          categoryName = "Industria y Vaca Muerta",
          localityName = "Neuquén Capital",
          address = "Parque Industrial Oeste",
          latitude = -38.9120,
          longitude = -68.1200,
          source = BusinessSource.USER_PUBLISHED,
          status = BusinessStatus.APPROVED,
        ),
      )

    composeTestRule.setContent {
      GuiaGenioTheme {
        var selectedCategory by remember { mutableStateOf(DirectoryCategories.AllCategory) }
        val filtered =
          remember(selectedCategory) {
            if (selectedCategory.id == DirectoryCategories.AllCategory.id) {
              diverseBusinesses
            } else {
              diverseBusinesses.filter { it.categoryId == selectedCategory.id }
            }
          }

        ExploreScreen(
          uiControl = DirectoryUiSnapshot(selectedCategory = selectedCategory),
          resultsState = DirectoryResultsState.Success(filtered),
          autocompleteState = AutocompleteUiState(),
          focusedMapBusiness = null,
          favoriteIds = emptySet(),
          onSearchQueryChange = {},
          onSelectAutocompleteCategory = {},
          onSelectAutocompletePrediction = {},
          onDismissAutocomplete = {},
          onClearFocusedMapBusiness = {},
          onSelectCategory = { selectedCategory = it },
          onToggleOpenNow = {},
          onToggleDelivery = {},
          onToggleWhatsApp = {},
          onToggleUserPublished = {},
          onClearFilters = {},
          onViewModeChange = {},
          onRetry = {},
          onBusinessClick = {},
          onToggleFavorite = {},
          onSearchInArea = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Restaurantes").assertIsDisplayed()
    composeTestRule.onNodeWithText("Talleres").assertIsDisplayed()
    composeTestRule.onNodeWithText("Servicios Industriales").assertIsDisplayed()
    composeTestRule.onNodeWithText("3 en mapa", substring = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("category_chip_automotores_talleres").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Talleres • 1 en mapa", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Taller Mecánico Sur").assertIsDisplayed()

    composeTestRule.onNodeWithTag("category_chip_vaca_muerta_industria").performClick()
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithText("Servicios Industriales • 1 en mapa", substring = true)
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Servicios Petroleros Neuquén").assertIsDisplayed()

    composeTestRule.onNodeWithTag("category_chip_gastronomia").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Restaurantes • 1 en mapa", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Parrilla Limay").assertIsDisplayed()
  }
}
