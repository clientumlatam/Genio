package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthUiState
import com.example.data.local.GuiaGenioDatabase
import com.example.data.local.PublishedBusinessRepository
import com.example.domain.model.ColorCodeCatalog
import com.example.ui.ColorGuideViewModel
import com.example.ui.screens.ColorGuideScreen
import com.example.ui.screens.FavoritesScreen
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
class ColorGuideAndFavoritesRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `predictive search prioritizes exact and prefix matches in codes and names`() {
    // Code exact/prefix match ("RAL 5005") ranks first
    val byCode = ColorCodeCatalog.searchPredictive("ral 5005")
    assertEquals("ral_5005", byCode.first().id)

    // Compact HEX match without '#' ("1546a6") ranks GG-101 first
    val byHex = ColorCodeCatalog.searchPredictive("1546a6")
    assertEquals("gg_101", byHex.first().id)

    // Name prefix match ("azul") ranks items starting with "Azul..." before items that only mention "azul" in usageNote
    val byName = ColorCodeCatalog.searchPredictive("azul")
    assertTrue(byName.take(4).all { it.name.startsWith("Azul", ignoreCase = true) })

    // Accent-insensitive name search ("ambar") matches "Ámbar Vaca Muerta"
    val byAccentInsensitive = ColorCodeCatalog.searchPredictive("ambar")
    assertEquals("gg_103", byAccentInsensitive.first().id)
  }

  @Test
  fun `favorite colors persist in local Room database across reopen`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "color_favorites_persistence_test.db"
    context.deleteDatabase(dbName)

    val targetColor = ColorCodeCatalog.findById("ral_5005")!!

    val db1 =
      Room.databaseBuilder(context, GuiaGenioDatabase::class.java, dbName)
        .allowMainThreadQueries()
        .addMigrations(
          GuiaGenioDatabase.MIGRATION_1_2,
          GuiaGenioDatabase.MIGRATION_2_3,
          GuiaGenioDatabase.MIGRATION_3_4,
          GuiaGenioDatabase.MIGRATION_4_5,
        )
        .build()

    try {
      val repo1 = PublishedBusinessRepository(db1.businessDao())
      repo1.toggleFavoriteColor(targetColor, currentlyFavorite = false)
    } finally {
      db1.close()
    }

    // Reopen database (simulates app reload/restart) and confirm saved favorite persists
    val db2 =
      Room.databaseBuilder(context, GuiaGenioDatabase::class.java, dbName)
        .allowMainThreadQueries()
        .addMigrations(
          GuiaGenioDatabase.MIGRATION_1_2,
          GuiaGenioDatabase.MIGRATION_2_3,
          GuiaGenioDatabase.MIGRATION_3_4,
          GuiaGenioDatabase.MIGRATION_4_5,
        )
        .build()

    try {
      val vm = ColorGuideViewModel(PublishedBusinessRepository(db2.businessDao()))
      val collectedIds = mutableListOf<Set<String>>()
      val job =
        kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
          vm.favoriteColorIds.collect { collectedIds.add(it) }
        }

      val deadline = System.currentTimeMillis() + 5000L
      while (collectedIds.lastOrNull()?.contains("ral_5005") != true && System.currentTimeMillis() < deadline) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(20L)
      }
      assertTrue(collectedIds.lastOrNull()?.contains("ral_5005") == true)
      job.cancel()
    } finally {
      db2.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `ColorGuideScreen filters in real time and heart icon saves to dedicated favorites section`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db =
      Room.inMemoryDatabaseBuilder(context, GuiaGenioDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val vm = ColorGuideViewModel(PublishedBusinessRepository(db.businessDao()))

    try {
      composeTestRule.setContent {
        GuiaGenioTheme {
          val query by vm.searchQuery.collectAsStateWithLifecycle()
          val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
          val showFavoritesOnly by vm.showFavoritesOnly.collectAsStateWithLifecycle()
          val filteredColors by vm.filteredColors.collectAsStateWithLifecycle()
          val suggestions by vm.predictiveSuggestions.collectAsStateWithLifecycle()
          val favoriteIds by vm.favoriteColorIds.collectAsStateWithLifecycle()
          val favoriteColors by vm.favoriteColors.collectAsStateWithLifecycle()

          ColorGuideScreen(
            searchQuery = query,
            selectedCategory = selectedCategory,
            showFavoritesOnly = showFavoritesOnly,
            filteredColors = filteredColors,
            predictiveSuggestions = suggestions,
            favoriteColorIds = favoriteIds,
            favoriteCount = favoriteColors.size,
            onSearchQueryChange = vm::onSearchQueryChange,
            onClearSearch = vm::clearSearch,
            onSelectCategory = vm::selectCategory,
            onShowFavoritesOnlyChange = vm::setShowFavoritesOnly,
            onToggleFavorite = vm::toggleFavorite,
            onCopyCode = vm::notifyCodeCopied,
          )
        }
      }

      // Real-time predictive search by code
      composeTestRule.onNodeWithTag("color_search_input").performTextInput("RAL 5005")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("color_predictive_suggestions").assertIsDisplayed()
      composeTestRule.onNodeWithTag("color_card_ral_5005").assertIsDisplayed()
      composeTestRule.onNodeWithTag("color_card_gg_101").assertDoesNotExist()

      // Tap heart icon to save color locally
      composeTestRule.onNodeWithTag("color_heart_button_ral_5005").performClick()
      composeTestRule.waitForIdle()

      // Clear search and switch to dedicated Favorites tab
      composeTestRule.onNodeWithTag("color_search_clear").performClick()
      composeTestRule.onNodeWithTag("colors_tab_favorites").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("color_card_ral_5005").assertIsDisplayed()
      composeTestRule.onNodeWithTag("color_card_gg_101").assertDoesNotExist()
    } finally {
      db.close()
    }
  }

  @Test
  fun `FavoritesScreen displays saved colors section even when user is not signed in`() {
    val savedColor = ColorCodeCatalog.findById("gg_103")!!
    var removedClicked = false

    composeTestRule.setContent {
      GuiaGenioTheme {
        FavoritesScreen(
          authState = AuthUiState(currentUser = null, isFirebaseConfigured = false),
          favorites = emptyList(),
          onGoogleSignIn = {},
          onBusinessClick = {},
          onToggleFavorite = {},
          onExploreClick = {},
          favoriteColors = listOf(savedColor),
          onToggleFavoriteColor = { removedClicked = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("favorites_colors_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("color_card_gg_103").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ámbar Vaca Muerta").assertIsDisplayed()

    composeTestRule.onNodeWithTag("favorites_section_heart_gg_103").performClick()
    assertTrue(removedClicked)
  }
}
