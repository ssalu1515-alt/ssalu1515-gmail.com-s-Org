package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.WaveDeckCloud
import com.example.ui.WaveDeckUiState

/**
 * WaveDeck account screen. Sign-in is Google only, through Clerk: Google verifies the account,
 * so there are no passwords stored on the phone.
 */
@Composable
fun AuthScreen(
  state: WaveDeckUiState,
  onSignInWithGoogle: ((Boolean, String) -> Unit) -> Unit,
  onSignOut: () -> Unit,
  onDeleteAccount: ((Boolean, String) -> Unit) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val account = state.settings.userAccount
  val initError by WaveDeckCloud.initError.collectAsState()
  val signInAvailable = WaveDeckCloud.isClerkConfigured && initError == null
  var isSubmitting by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { if (!isSubmitting) showDeleteConfirm = false },
      icon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
      title = { Text(stringResource(R.string.delete_your_account)) },
      text = {
        Text(
          stringResource(R.string.this_permanently_deletes_your_wavedeck_account) +
            stringResource(R.string.presets_saved_on_this_phone_stay),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            isSubmitting = true
            statusMessage = null
            onDeleteAccount { success, message ->
              isSubmitting = false
              showDeleteConfirm = false
              isError = !success
              statusMessage = message
            }
          },
          enabled = !isSubmitting,
          modifier = Modifier.testTag("auth_delete_account_confirm"),
        ) {
          if (isSubmitting) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
          } else {
            Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }, enabled = !isSubmitting) { Text(stringResource(R.string.cancel)) }
      },
    )
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
      }
      Text(
        text = stringResource(R.string.wavedeck_account),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
    }

    Spacer(Modifier.height(24.dp))

    Column(
      modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (account.isAuthenticated) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = account.displayName.ifBlank { stringResource(R.string.wavedeck_user) },
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              modifier = Modifier.testTag("auth_signed_in_name"),
            )
            Text(
              text = account.email,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_google_logo),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.signed_in_with_google),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        InfoRow(
          icon = { Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
          text = if (WaveDeckCloud.isConvexConfigured) {
            stringResource(R.string.your_eq_presets_are_backed_up)
          } else {
            stringResource(R.string.eq_preset_backup_isn_t_switched)
          },
        )

        OutlinedButton(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_sign_out_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text(stringResource(R.string.sign_out))
        }

        TextButton(
          onClick = { showDeleteConfirm = true },
          modifier = Modifier.fillMaxWidth().testTag("auth_delete_account_button"),
        ) {
          Icon(
            Icons.Rounded.DeleteForever,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.size(8.dp))
          Text(stringResource(R.string.delete_account), color = MaterialTheme.colorScheme.error)
        }
      } else {
        Text(
          text = if (BuildConfig.PLAY_STORE_BUILD) {
            stringResource(R.string.sign_in_to_back_up_your)
          } else {
            stringResource(R.string.sign_in_to_use_the_cloud)
          },
          style = MaterialTheme.typography.bodyLarge,
          textAlign = TextAlign.Center,
        )

        Button(
          onClick = {
            isSubmitting = true
            statusMessage = null
            onSignInWithGoogle { success, message ->
              isSubmitting = false
              isError = !success
              statusMessage = if (success) null else message
            }
          },
          enabled = signInAvailable && !isSubmitting,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF1F1F1F),
          ),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("auth_google_button"),
        ) {
          if (isSubmitting) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = Color(0xFF1F1F1F),
              modifier = Modifier.size(20.dp),
            )
          } else {
            Icon(
              painter = painterResource(id = R.drawable.ic_google_logo),
              contentDescription = null,
              tint = Color.Unspecified,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.size(10.dp))
            Text(stringResource(R.string.continue_with_google), fontWeight = FontWeight.SemiBold)
          }
        }

        if (!signInAvailable) {
          Text(
            text = initError ?: stringResource(R.string.sign_in_is_not_set_up),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("auth_not_configured"),
          )
        }

        InfoRow(
          icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
          text = stringResource(R.string.google_checks_your_account_wavedeck_never),
        )
      }

      statusMessage?.let { message ->
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("auth_status_message"),
        )
      }
    }
  }
}

@Composable
private fun InfoRow(icon: @Composable () -> Unit, text: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    icon()
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
