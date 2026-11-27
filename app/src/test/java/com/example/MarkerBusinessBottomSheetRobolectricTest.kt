package com.example

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.BusinessReview
import com.example.domain.model.BusinessSource
import com.example.domain.model.BusinessStatus
import com.example.domain.model.DirectoryBusiness
import com.example.ui.components.MarkerBusinessBottomSheet
import com.example.ui.screens.addFirestoreBusinessMarkers
import com.example.ui.theme.GuiaGenioTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.config.Configuration
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MarkerBusinessBottomSheetRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val firestoreSummaryBusiness =
    DirectoryBusiness(
      id = "fs_doc_101",
      firestoreDocId = "fs_doc_101",
      name = "Bodega Alto Limay",
      categoryId = "gastronomia",
      categoryName = "Gastronomía",
      localityName = "Neuquén Capital",
      address = "Av. Argentina 850",
      latitude = -38.9516,
      longitude = -68.0591,
      phoneNumber = "+54 299 442-1100",
      whatsappNumber = "+5492995550101",
      websiteUri = "https://altolimay.com.ar",
      description = "Resumen inicial del comercio",
      isOpenNow = true,
      openingHoursRaw = "Lun-Dom 11:00-23:30",
      hasDelivery = true,
      source = BusinessSource.USER_PUBLISHED,
      status = BusinessStatus.APPROVED,
      ownerUserId = "owner_uid_1",
      createdAtMillis = 1_730_000_000_000L,
    )

  @Test
  fun `clicking osmdroid marker triggers selection and bottom sheet displays live Firestore details`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    Configuration.getInstance().userAgentValue = "GuiaGenioTest/1.0"
    val mapView = MapView(context)
    val iconCache = mutableMapOf<Int, Drawable>()

    var selectedFromMarker by mutableStateOf<DirectoryBusiness?>(null)

    addFirestoreBusinessMarkers(
      mapView = mapView,
      businesses = listOf(firestoreSummaryBusiness),
      iconCache = iconCache,
      isCompactPreview = false,
      onBusinessClick = {},
      onPinBusiness = { business -> selectedFromMarker = business },
    )

    val marker = mapView.overlays.filterIsInstance<Marker>().first()
    assertEquals("Bodega Alto Limay", marker.title)
    assertEquals("Gastronomía • Av. Argentina 850", marker.snippet)

    val liveFlow =
      MutableStateFlow(
        Result.success(
          firestoreSummaryBusiness.copy(
            description = "Detalle completo actualizado desde Firestore con cava patagónica.",
            phoneNumber = "+54 299 442-9999",
          )
        )
      )
    val sampleReviews =
      listOf(
        BusinessReview(
          id = "rev_1",
          businessId = "fs_doc_101",
          userId = "user_2",
          authorName = "Lucía M.",
          rating = 5,
          comment = "Excelente atención y productos regionales.",
          createdAtMillis = 1_730_500_000_000L,
        )
      )

    var favoriteToggled = false
    var editClicked = false

    composeTestRule.setContent {
      GuiaGenioTheme {
        selectedFromMarker?.let { clicked ->
          MarkerBusinessBottomSheet(
            business = clicked,
            isFavorite = false,
            currentUserId = "owner_uid_1",
            isFirestoreConfigured = true,
            observeBusinessFromFirestore = { liveFlow },
            observeReviewsFromFirestore = { flowOf(sampleReviews) },
            onToggleFavorite = { favoriteToggled = true },
            onEditBusiness = { editClicked = true },
            onDismiss = { selectedFromMarker = null },
          )
        }
      }
    }

    // Initially sheet is hidden before marker click
    composeTestRule.onNodeWithTag("marker_business_bottom_sheet").assertDoesNotExist()

    // Simulate user clicking the osmdroid marker registered by addFirestoreBusinessMarkers
    composeTestRule.runOnUiThread {
      val listenerField = Marker::class.java.getDeclaredField("mOnMarkerClickListener")
      listenerField.isAccessible = true
      val listener = listenerField.get(marker) as Marker.OnMarkerClickListener
      val handled = listener.onMarkerClick(marker, mapView)
      assertTrue(handled)
    }

    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("marker_business_bottom_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("marker_sheet_title").assertTextContains("Bodega Alto Limay")
    composeTestRule.onNodeWithTag("marker_sheet_category").assertTextContains("GASTRONOMÍA")
    composeTestRule.onNodeWithTag("marker_sheet_rating_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("5.0 (1)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("marker_sheet_firestore_badge").assertIsDisplayed()

    composeTestRule.onNodeWithTag("marker_sheet_description")
      .performScrollTo()
      .assertTextContains("Detalle completo actualizado desde Firestore con cava patagónica.")
    composeTestRule.onNodeWithTag("marker_sheet_address")
      .performScrollTo()
      .assertTextContains("Av. Argentina 850", substring = true)
    composeTestRule.onNodeWithTag("marker_sheet_coordinates")
      .performScrollTo()
      .assertTextContains("-38.95160, -68.05910", substring = true)

    composeTestRule.onNodeWithTag("marker_sheet_favorite_button").performScrollTo().performClick()
    assertTrue(favoriteToggled)

    composeTestRule.onNodeWithTag("marker_sheet_edit_button").performScrollTo().performClick()
    assertTrue(editClicked)

    composeTestRule.onNodeWithTag("marker_sheet_close_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("marker_business_bottom_sheet").assertDoesNotExist()
  }
}
