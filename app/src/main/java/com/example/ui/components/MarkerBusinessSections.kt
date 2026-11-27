package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BusinessReview
import com.example.domain.model.BusinessSource
import com.example.domain.model.DirectoryBusiness
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun MarkerFullInfoCard(
  business: DirectoryBusiness,
  hasFirestoreDoc: Boolean,
  formattedCreatedDate: String?,
) {
  val hoursText =
    business.openingHoursRaw?.takeIf { it.isNotBlank() }
      ?: business.openingHoursSummary.joinToString(" · ").ifBlank { "no informado" }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = Modifier.fillMaxWidth().testTag("marker_sheet_info_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Schedule,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "Información del comercio",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      MarkerDetailInfoLine(label = "Teléfono", value = business.phoneNumber ?: "no informado")
      MarkerDetailInfoLine(label = "WhatsApp", value = business.whatsappNumber ?: "no informado")
      MarkerDetailInfoLine(label = "Sitio web", value = business.websiteUri ?: "no informado")
      MarkerDetailInfoLine(label = "Horarios", value = hoursText)
      MarkerDetailInfoLine(
        label = "Delivery",
        value = if (business.hasDelivery) "Disponible" else "no informado",
      )
      MarkerDetailInfoLine(
        label = stringResource(R.string.marker_sheet_source_label),
        value =
          when {
            hasFirestoreDoc || business.source == BusinessSource.USER_PUBLISHED ->
              stringResource(R.string.marker_sheet_source_firestore)
            business.source == BusinessSource.GOOGLE_MAPS ->
              stringResource(R.string.marker_sheet_source_google_maps)
            else -> stringResource(R.string.marker_sheet_source_osm)
          },
      )
      if (formattedCreatedDate != null) {
        MarkerDetailInfoLine(
          label = stringResource(R.string.marker_sheet_published_at),
          value = formattedCreatedDate,
        )
      }
    }
  }
}

@Composable
internal fun MarkerReviewsSection(
  business: DirectoryBusiness,
  reviews: List<BusinessReview>,
  currentUserId: String?,
  isSubmittingReview: Boolean,
  reviewFeedback: String?,
  isFirestoreConfigured: Boolean,
  firestoreDisabledMessage: String?,
  onSubmitReview: (Int, String) -> Unit,
  onSignInRequest: () -> Unit,
) {
  var selectedRating by remember(business.id) { mutableIntStateOf(5) }
  var reviewComment by remember(business.id) { mutableStateOf("") }

  Text(
    text = stringResource(R.string.reviews_section_title),
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurface,
  )

  Spacer(modifier = Modifier.height(10.dp))

  if (!isFirestoreConfigured) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
      modifier = Modifier.fillMaxWidth().testTag("marker_sheet_reviews_disabled_banner"),
    ) {
      Text(
        text =
          firestoreDisabledMessage
            ?: stringResource(R.string.auth_firebase_pending_notice),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.padding(14.dp),
      )
    }
  } else if (currentUserId != null) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Tu calificación:",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          for (star in 1..5) {
            val filled = star <= selectedRating
            IconButton(
              onClick = { selectedRating = star },
              modifier = Modifier.size(48.dp).testTag("marker_sheet_review_star_$star"),
            ) {
              Icon(
                imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = stringResource(R.string.cd_star_rating, star),
                tint =
                  if (filled) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp),
              )
            }
          }
        }

        OutlinedTextField(
          value = reviewComment,
          onValueChange = { reviewComment = it },
          label = { Text(stringResource(R.string.reviews_comment_label)) },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("marker_sheet_review_comment_input"),
        )

        reviewFeedback?.let { feedback ->
          Text(
            text = feedback,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Button(
          onClick = {
            if (reviewComment.trim().isNotEmpty()) {
              onSubmitReview(selectedRating, reviewComment)
              reviewComment = ""
            }
          },
          enabled = !isSubmittingReview && reviewComment.trim().isNotEmpty(),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("marker_sheet_submit_review_button"),
        ) {
          if (isSubmittingReview) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Text(stringResource(R.string.reviews_submit))
          }
        }
      }
    }
  } else {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.reviews_sign_in_prompt),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        OutlinedButton(
          onClick = onSignInRequest,
          modifier = Modifier.height(48.dp).testTag("marker_sheet_review_sign_in_button"),
        ) {
          Text(stringResource(R.string.auth_sign_in_google))
        }
      }
    }
  }

  Spacer(modifier = Modifier.height(14.dp))

  if (reviews.isEmpty()) {
    Text(
      text = stringResource(R.string.reviews_empty),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.testTag("marker_sheet_reviews_empty_text"),
    )
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      reviews.forEach { review ->
        val formattedDate =
          remember(review.createdAtMillis) {
            review.createdAtMillis?.let { millis ->
              SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(Date(millis))
            }
          }
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("marker_sheet_review_item_${review.id}"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = review.authorName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (formattedDate != null) {
                Text(
                  text = formattedDate,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              for (star in 1..5) {
                Icon(
                  imageVector =
                    if (star <= review.rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                  contentDescription = null,
                  tint =
                    if (star <= review.rating) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.outlineVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            Text(
              text = review.comment,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MarkerDetailInfoLine(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(
      text = "$label:",
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
