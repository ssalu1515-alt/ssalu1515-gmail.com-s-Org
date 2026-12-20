package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.UpdateCheckResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateSheet(
  savedFeedUrl: String,
  updateResult: UpdateCheckResult,
  onSaveAndCheckFeed: (String) -> Unit,
  onOpenPlayStore: () -> Unit,
  onOpenDownloadUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var feedUrlInput by remember(savedFeedUrl) { mutableStateOf(savedFeedUrl) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.SystemUpdate,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(26.dp),
        )
        Column {
          Text(
            text = "App Updates",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Google Play Store Update Button
      Button(
        onClick = onOpenPlayStore,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("open_play_store_update_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Shop,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Check Google Play for Updates")
      }

      // Custom Release JSON Feed Check (for direct APK / GitHub distribution).
      // Not in Play builds: Play apps must update through Play only.
      if (!BuildConfig.PLAY_STORE_BUILD) Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Direct Update Feed (Optional)",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "Host a JSON file (versionCode, versionName, notes, downloadUrl) so users can check for new builds in one tap.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = feedUrlInput,
            onValueChange = { feedUrlInput = it },
            label = { Text("Update JSON URL") },
            placeholder = { Text("https://example.com/wavedeck-version.json") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("update_feed_url_input"),
          )
          FilledTonalButton(
            onClick = { onSaveAndCheckFeed(feedUrlInput) },
            enabled = updateResult !is UpdateCheckResult.Checking && feedUrlInput.trim().isNotEmpty(),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("check_update_feed_button"),
          ) {
            if (updateResult is UpdateCheckResult.Checking) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Checking...")
            } else {
              Text("Check Update Feed")
            }
          }
        }
      }

      // Status Feedback Card
      when (updateResult) {
        is UpdateCheckResult.UpToDate -> {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
              )
              Text(
                text = "You are on the latest version (v${updateResult.currentVersion}).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        }

        is UpdateCheckResult.UpdateAvailable -> {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Update Available: v${updateResult.versionName} (Build ${updateResult.versionCode})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (updateResult.releaseNotes.isNotEmpty()) {
                Text(
                  text = updateResult.releaseNotes,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              if (updateResult.downloadUrl.isNotEmpty()) {
                Button(
                  onClick = { onOpenDownloadUrl(updateResult.downloadUrl) },
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("download_update_browser_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Open Update in Browser")
                }
              }
            }
          }
        }

        is UpdateCheckResult.Error -> {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = updateResult.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        UpdateCheckResult.Idle,
        UpdateCheckResult.Checking -> Unit
      }

      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("close_update_sheet_button"),
      ) {
        Text("Close")
      }
    }
  }
}
