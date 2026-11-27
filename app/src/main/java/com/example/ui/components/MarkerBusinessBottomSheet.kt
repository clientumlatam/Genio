package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.FirestoreDirectoryRepository
import com.example.domain.model.BusinessReview
import com.example.domain.model.BusinessSource
import com.example.domain.model.DirectoryBusiness
import com.example.domain.model.DirectoryCategories
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow

/**
 * Bottom sheet desplegado al tocar un marcador en el mapa de osmdroid.
 * Muestra la ficha completa del comercio sincronizada en vivo desde Firestore.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarkerBusinessBottomSheet(
  business: DirectoryBusiness,
  isFavorite: Boolean,
  currentUserId: String? = null,
  initialReviews: List<BusinessReview> = emptyList(),
  isSubmittingReview: Boolean = false,
  reviewFeedback: String? = null,
  isFirestoreConfigured: Boolean = true,
  firestoreDisabledMessage: String? = null,
  observeBusinessFromFirestore: ((DirectoryBusiness) -> Flow<Result<DirectoryBusiness?>>)? = null,
  observeReviewsFromFirestore: ((DirectoryBusiness) -> Flow<List<BusinessReview>>)? = null,
  onToggleFavorite: () -> Unit = {},
  onEditBusiness: ((DirectoryBusiness) -> Unit)? = null,
  onSubmitReview: (DirectoryBusiness, Int, String) -> Unit = { _, _, _ -> },
  onSignInRequest: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val hasFirestoreDoc = remember(business.id, business.firestoreDocId) {
    FirestoreDirectoryRepository.resolveFirestoreDocId(business) != null
  }

  var resolvedBusiness by remember(business.id) { mutableStateOf(business) }
  var isSyncingFromFirestore by remember(business.id) {
    mutableStateOf(hasFirestoreDoc && isFirestoreConfigured && observeBusinessFromFirestore != null)
  }
  var isSyncedLive by remember(business.id) { mutableStateOf(false) }
  var syncError by remember(business.id) { mutableStateOf<String?>(null) }
  var liveReviews by remember(business.id) { mutableStateOf(initialReviews) }

  LaunchedEffect(business, observeBusinessFromFirestore, isFirestoreConfigured) {
    resolvedBusiness = business
    if (!isFirestoreConfigured || !hasFirestoreDoc || observeBusinessFromFirestore == null) {
      isSyncingFromFirestore = false
      return@LaunchedEffect
    }
    isSyncingFromFirestore = true
    syncError = null
    observeBusinessFromFirestore(business).collect { result ->
      isSyncingFromFirestore = false
      result.fold(
        onSuccess = { remote ->
          if (remote != null) {
            resolvedBusiness =
              remote.copy(distanceMeters = remote.distanceMeters ?: business.distanceMeters)
            isSyncedLive = true
          }
          syncError = null
        },
        onFailure = { err ->
          syncError = err.localizedMessage
        },
      )
    }
  }

  LaunchedEffect(business.id, business.firestoreDocId, observeReviewsFromFirestore) {
    if (observeReviewsFromFirestore != null) {
      observeReviewsFromFirestore(business).collect { list ->
        liveReviews = list
      }
    }
  }

  val category = DirectoryCategories.findById(resolvedBusiness.categoryId)
  val isOwner =
    currentUserId != null &&
      !resolvedBusiness.ownerUserId.isNullOrBlank() &&
      resolvedBusiness.ownerUserId == currentUserId

  val averageRating =
    remember(liveReviews) {
      if (liveReviews.isEmpty()) null else liveReviews.map { it.rating }.average()
    }
  val formattedCreatedDate =
    remember(resolvedBusiness.createdAtMillis) {
      resolvedBusiness.createdAtMillis?.let { millis ->
        SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(Date(millis))
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 32.dp)
          .testTag("marker_business_bottom_sheet")
    ) {
      // Category Identity Header
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(144.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
              Brush.linearGradient(
                listOf(category.accentColor, MaterialTheme.colorScheme.primary)
              )
            )
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          if (category.id == "vaca_muerta_industria") {
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.94f)) {
              Image(
                painter = painterResource(id = R.drawable.ic_vaca_muerta_seal),
                contentDescription = category.name,
                modifier = Modifier.size(80.dp).padding(10.dp),
              )
            }
          } else {
            Icon(
              imageVector = category.icon,
              contentDescription = category.name,
              tint = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(60.dp),
            )
          }
        }

        // Top-left Close button
        Surface(
          shape = RoundedCornerShape(50),
          color = Color.Black.copy(alpha = 0.45f),
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("marker_sheet_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.marker_sheet_close_cd),
              tint = Color.White,
            )
          }
        }

        // Top-right Favorite & Share buttons
        Row(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.size(48.dp).testTag("marker_sheet_favorite_button"),
            ) {
              Icon(
                imageVector =
                  if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = stringResource(R.string.cd_favorite_toggle),
                tint = Color.White,
              )
            }
          }
          Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
            IconButton(
              onClick = { BusinessIntents.shareBusiness(context, resolvedBusiness) },
              modifier = Modifier.size(48.dp).testTag("marker_sheet_share_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.action_share),
                tint = Color.White,
              )
            }
          }
        }

        if (hasFirestoreDoc && isFirestoreConfigured) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.50f),
            modifier =
              Modifier.align(Alignment.BottomStart)
                .padding(10.dp)
                .testTag("marker_sheet_firestore_badge"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CloudDone,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text =
                  if (isSyncedLive) stringResource(R.string.marker_sheet_sync_live)
                  else stringResource(R.string.marker_sheet_source_firestore),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
              )
            }
          }
        }
      }

      if (isSyncingFromFirestore) {
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().testTag("marker_sheet_sync_progress")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.marker_sheet_syncing),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else if (!syncError.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = syncError!!,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.testTag("marker_sheet_sync_error"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = resolvedBusiness.categoryName.uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f).testTag("marker_sheet_category"),
        )
        if (averageRating != null) {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("marker_sheet_rating_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  String.format(Locale.getDefault(), "%.1f (%d)", averageRating, liveReviews.size),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = resolvedBusiness.name,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("marker_sheet_title"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        when (resolvedBusiness.isOpenNow) {
          true ->
            StatusPill(
              text = stringResource(R.string.badge_open),
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          false ->
            StatusPill(
              text = stringResource(R.string.badge_closed),
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
          null ->
            StatusPill(
              text = "Horario: no informado",
              containerColor = MaterialTheme.colorScheme.surfaceVariant,
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (resolvedBusiness.hasDelivery) {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeliveryDining,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.badge_delivery),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }

        if (resolvedBusiness.source == BusinessSource.USER_PUBLISHED) {
          BusinessModerationStatusPill(status = resolvedBusiness.status)
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.badge_published),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      if (isOwner && onEditBusiness != null) {
        Spacer(modifier = Modifier.height(14.dp))
        FilledTonalButton(
          onClick = { onEditBusiness(resolvedBusiness) },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("marker_sheet_edit_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.action_edit))
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Primary Direct Action Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (resolvedBusiness.hasWhatsApp) {
          Button(
            onClick = {
              BusinessIntents.openWhatsApp(
                context,
                resolvedBusiness.whatsappNumber!!,
                resolvedBusiness.name,
              )
            },
            modifier = Modifier.weight(1f).height(50.dp).testTag("marker_sheet_whatsapp_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
              ),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.Chat,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_whatsapp), maxLines = 1)
          }
        }

        Button(
          onClick = { BusinessIntents.openDirections(context, resolvedBusiness) },
          modifier = Modifier.weight(1f).height(50.dp).testTag("marker_sheet_directions_button"),
        ) {
          Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_directions), maxLines = 1)
        }
      }

      if (resolvedBusiness.hasPhone || !resolvedBusiness.websiteUri.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (resolvedBusiness.hasPhone) {
            OutlinedButton(
              onClick = { BusinessIntents.dialPhone(context, resolvedBusiness.phoneNumber!!) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("marker_sheet_call_button"),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = resolvedBusiness.phoneNumber ?: stringResource(R.string.action_call),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (!resolvedBusiness.websiteUri.isNullOrBlank()) {
            FilledTonalButton(
              onClick = { BusinessIntents.openWebsite(context, resolvedBusiness.websiteUri!!) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("marker_sheet_website_button"),
            ) {
              Icon(
                Icons.Rounded.Language,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_website), maxLines = 1)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(16.dp))

      // Full Address & Coordinates
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.LocationOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "${resolvedBusiness.address.ifBlank { "no informado" }}, ${resolvedBusiness.localityName}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("marker_sheet_address"),
          )
          BusinessIntents.formatDistance(resolvedBusiness.distanceMeters)?.let { dist ->
            Text(
              text = "A $dist de tu punto de referencia",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text =
              "${stringResource(R.string.marker_sheet_coordinates)}: " +
                String.format(
                  Locale.US,
                  "%.5f, %.5f",
                  resolvedBusiness.latitude,
                  resolvedBusiness.longitude,
                ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("marker_sheet_coordinates"),
          )
        }
      }

      if (!resolvedBusiness.description.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = resolvedBusiness.description!!,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("marker_sheet_description"),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
      MarkerFullInfoCard(
        business = resolvedBusiness,
        hasFirestoreDoc = hasFirestoreDoc,
        formattedCreatedDate = formattedCreatedDate,
      )

      Spacer(modifier = Modifier.height(20.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(16.dp))

      MarkerReviewsSection(
        business = resolvedBusiness,
        reviews = liveReviews,
        currentUserId = currentUserId,
        isSubmittingReview = isSubmittingReview,
        reviewFeedback = reviewFeedback,
        isFirestoreConfigured = isFirestoreConfigured,
        firestoreDisabledMessage = firestoreDisabledMessage,
        onSubmitReview = { rating, comment -> onSubmitReview(resolvedBusiness, rating, comment) },
        onSignInRequest = onSignInRequest,
      )
    }
  }
}
