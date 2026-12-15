package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.WaveDeckUiState

@Composable
fun AuthScreen(
  state: WaveDeckUiState,
  onSignUp: (String, String, String, (Boolean, String) -> Unit) -> Unit,
  onSignIn: (String, String, (Boolean, String) -> Unit) -> Unit,
  onSignInWithGoogle: (String, String, (Boolean, String) -> Unit) -> Unit,
  onSignInWithApple: (String, String, (Boolean, String) -> Unit) -> Unit,
  onSignOut: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val userAccount = state.settings.userAccount
  val isAuthenticated = userAccount.isAuthenticated

  var isSignUp by remember { mutableStateOf(!isAuthenticated) }
  var nameText by remember { mutableStateOf("") }
  var emailText by remember { mutableStateOf("") }
  var passwordText by remember { mutableStateOf("") }
  var confirmPasswordText by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }

  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }

  // Social Auth Dialog States
  var showGoogleDialog by remember { mutableStateOf(false) }
  var showAppleDialog by remember { mutableStateOf(false) }
  var googleNameInput by remember { mutableStateOf("WaveDeck Driver") }
  var googleEmailInput by remember { mutableStateOf("ssalu1515@gmail.com") }
  var appleNameInput by remember { mutableStateOf("Apple User") }
  var appleEmailInput by remember { mutableStateOf("driver@icloud.com") }
  var appleHideEmail by remember { mutableStateOf(false) }

  fun executeSubmit() {
    if (isSignUp) {
      if (nameText.trim().length < 2) {
        statusMessage = "Full name must be at least 2 characters"
        isError = true
        return
      }
      if (!emailText.contains("@") || !emailText.contains(".")) {
        statusMessage = "Please enter a valid email address"
        isError = true
        return
      }
      if (passwordText.length < 4) {
        statusMessage = "Password must be at least 4 characters"
        isError = true
        return
      }
      if (passwordText != confirmPasswordText) {
        statusMessage = "Passwords do not match"
        isError = true
        return
      }

      isSubmitting = true
      statusMessage = null
      onSignUp(nameText, emailText, passwordText) { success, msg ->
        isSubmitting = false
        statusMessage = msg
        isError = !success
        if (success) {
          passwordText = ""
          confirmPasswordText = ""
        }
      }
    } else {
      if (emailText.isBlank() || !emailText.contains("@")) {
        statusMessage = "Please enter a valid email address"
        isError = true
        return
      }
      if (passwordText.isBlank()) {
        statusMessage = "Please enter your password"
        isError = true
        return
      }

      isSubmitting = true
      statusMessage = null
      onSignIn(emailText, passwordText) { success, msg ->
        isSubmitting = false
        statusMessage = msg
        isError = !success
        if (success) {
          passwordText = ""
          confirmPasswordText = ""
        }
      }
    }
  }

  // Google Sign-In / Sign-Up Dialog
  if (showGoogleDialog) {
    AlertDialog(
      onDismissRequest = { showGoogleDialog = false },
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_google_logo),
            contentDescription = "Google Logo",
            modifier = Modifier.size(24.dp),
          )
          Text(
            text = if (isSignUp) "Sign up with Gmail" else "Sign in with Google",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Connect securely with your Google / Gmail account to sync cloud streaming and cockpit preferences.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          // Quick fill pill
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                googleEmailInput = "ssalu1515@gmail.com"
                googleNameInput = "Driver"
              },
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Column {
                Text(
                  text = "Use ssalu1515@gmail.com",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text = "Tap to autofill default Google account",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          OutlinedTextField(
            value = googleNameInput,
            onValueChange = { googleNameInput = it },
            label = { Text("Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("google_name_input"),
          )

          OutlinedTextField(
            value = googleEmailInput,
            onValueChange = { googleEmailInput = it },
            label = { Text("Gmail / Google Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("google_email_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showGoogleDialog = false
            isSubmitting = true
            onSignInWithGoogle(googleNameInput, googleEmailInput) { success, msg ->
              isSubmitting = false
              statusMessage = msg
              isError = !success
            }
          },
          enabled = googleEmailInput.contains("@"),
          modifier = Modifier.testTag("google_confirm_button"),
        ) {
          Text("Continue with Google")
        }
      },
      dismissButton = {
        TextButton(onClick = { showGoogleDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  // Apple Sign-In / Sign-Up Dialog
  if (showAppleDialog) {
    AlertDialog(
      onDismissRequest = { showAppleDialog = false },
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = Color.Black,
            shape = CircleShape,
            modifier = Modifier.size(28.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Image(
                painter = painterResource(id = R.drawable.ic_apple_logo),
                contentDescription = "Apple Logo",
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Text(
            text = if (isSignUp) "Sign up with Apple" else "Sign in with Apple",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Authenticate with your Apple ID. You can share your personal email or use Apple's private relay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = appleNameInput,
            onValueChange = { appleNameInput = it },
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("apple_name_input"),
          )

          OutlinedTextField(
            value = if (appleHideEmail) "privaterelay@appleid.com" else appleEmailInput,
            onValueChange = { if (!appleHideEmail) appleEmailInput = it },
            enabled = !appleHideEmail,
            label = { Text("Apple ID Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("apple_email_input"),
          )

          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { appleHideEmail = !appleHideEmail },
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (appleHideEmail) "Hide My Email (Relay Active)" else "Share My Email (driver@icloud.com)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showAppleDialog = false
            val chosenEmail = if (appleHideEmail) "driver_relay@privaterelay.appleid.com" else appleEmailInput
            isSubmitting = true
            onSignInWithApple(appleNameInput, chosenEmail) { success, msg ->
              isSubmitting = false
              statusMessage = msg
              isError = !success
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = Color.Black,
            contentColor = Color.White,
          ),
          modifier = Modifier.testTag("apple_confirm_button"),
        ) {
          Text("Continue with Apple")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAppleDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (isAuthenticated) {
      // Authenticated User Profile Card
      item {
        Card(
          modifier = Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Surface(
              color = when (userAccount.authProvider) {
                "google" -> MaterialTheme.colorScheme.surfaceContainerHighest
                "apple" -> Color.Black
                else -> MaterialTheme.colorScheme.primaryContainer
              },
              shape = CircleShape,
              modifier = Modifier.size(72.dp),
            ) {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
              ) {
                when (userAccount.authProvider) {
                  "google" -> {
                    Image(
                      painter = painterResource(id = R.drawable.ic_google_logo),
                      contentDescription = "Google Account",
                      modifier = Modifier.size(36.dp),
                    )
                  }
                  "apple" -> {
                    Image(
                      painter = painterResource(id = R.drawable.ic_apple_logo),
                      contentDescription = "Apple ID",
                      modifier = Modifier.size(36.dp),
                    )
                  }
                  else -> {
                    Icon(
                      imageVector = Icons.Rounded.AccountCircle,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(48.dp),
                    )
                  }
                }
              }
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = userAccount.displayName.ifBlank { "WaveDeck Driver" },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
              )
              Text(
                text = userAccount.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }

            // Auth provider badge
            Surface(
              color = when (userAccount.authProvider) {
                "google" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                "apple" -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
              },
              shape = MaterialTheme.shapes.medium,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CloudDone,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = when (userAccount.authProvider) {
                    "google" -> "Google Account Active · Gmail Cloud Sync"
                    "apple" -> "Apple ID Active · Apple Music Sync"
                    else -> "WaveDeck Account Active · Cloud Sync"
                  },
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                  text = "Unlocked Cloud Features",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Stream,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "YouTube, Spotify, SoundCloud & Apple Music stream hub",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Personal FM AzuraCast / Icecast station key sync",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Encrypted credentials stored safely on device Keystore",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
              onClick = onBack,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("continue_to_app_button"),
            ) {
              Text("Back to App")
            }

            OutlinedButton(
              onClick = {
                onSignOut()
                statusMessage = "Signed out"
                isError = false
              },
              colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button"),
            ) {
              Icon(imageVector = Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Sign Out")
            }
          }
        }
      }
    } else {
      // Unauthenticated: Social Sign-In / Sign-Up & Password Form
      item {
        Card(
          modifier = Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
              modifier = Modifier.size(64.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccountCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(38.dp),
                )
              }
            }

            Text(
              text = if (isSignUp) "Create WaveDeck Account" else "Sign In to WaveDeck",
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )

            Text(
              text = if (isSignUp) {
                "Sign up with Gmail, Apple, or email to unlock cloud streaming, vehicle presets, and live radio sync."
              } else {
                "Sign in to your WaveDeck account to access live streaming platforms and cloud cockpit features."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            // Mode Selector: Sign In vs Sign Up
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = !isSignUp,
                onClick = {
                  isSignUp = false
                  statusMessage = null
                },
                label = { Text("Sign In") },
                modifier = Modifier.testTag("tab_sign_in"),
                colors = FilterChipDefaults.filterChipColors(),
              )
              Spacer(modifier = Modifier.width(12.dp))
              FilterChip(
                selected = isSignUp,
                onClick = {
                  isSignUp = true
                  statusMessage = null
                },
                label = { Text("Sign Up") },
                modifier = Modifier.testTag("tab_sign_up"),
                colors = FilterChipDefaults.filterChipColors(),
              )
            }

            // Status message
            if (statusMessage != null) {
              Surface(
                color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = statusMessage ?: "",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }

            // ---------------- SOCIAL SIGN IN / SIGN UP BUTTONS ----------------
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              // Google / Gmail Button
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("google_auth_button")
                  .clickable {
                    showGoogleDialog = true
                    statusMessage = null
                  },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              ) {
                Row(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.ic_google_logo),
                    contentDescription = "Google Logo",
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = if (isSignUp) "Sign up with Gmail" else "Sign in with Google",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }

              // Apple ID Button
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("apple_auth_button")
                  .clickable {
                    showAppleDialog = true
                    statusMessage = null
                  },
                shape = RoundedCornerShape(24.dp),
                color = Color.Black,
                border = BorderStroke(1.dp, Color(0xFF333333)),
              ) {
                Row(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.ic_apple_logo),
                    contentDescription = "Apple Logo",
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = if (isSignUp) "Sign up with Apple" else "Sign in with Apple",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                }
              }
            }

            // Divider "OR CONTINUE WITH EMAIL"
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              HorizontalDivider(modifier = Modifier.weight(1f))
              Text(
                text = "OR WITH EMAIL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp),
              )
              HorizontalDivider(modifier = Modifier.weight(1f))
            }

            // ---------------- EMAIL / PASSWORD FORM ----------------
            if (isSignUp) {
              OutlinedTextField(
                value = nameText,
                onValueChange = {
                  nameText = it
                  statusMessage = null
                },
                label = { Text("Full Name") },
                leadingIcon = {
                  Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("auth_name_input"),
              )
            }

            OutlinedTextField(
              value = emailText,
              onValueChange = {
                emailText = it
                statusMessage = null
              },
              label = { Text("Email Address") },
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Mail, contentDescription = null)
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input"),
            )

            OutlinedTextField(
              value = passwordText,
              onValueChange = {
                passwordText = it
                statusMessage = null
              },
              label = { Text("Password (min 4 characters)") },
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
              },
              trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                  Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                  )
                }
              },
              visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(
                onDone = { if (!isSignUp) executeSubmit() },
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input"),
            )

            if (isSignUp) {
              OutlinedTextField(
                value = confirmPasswordText,
                onValueChange = {
                  confirmPasswordText = it
                  statusMessage = null
                },
                label = { Text("Confirm Password") },
                leadingIcon = {
                  Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                  onDone = { executeSubmit() },
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("auth_confirm_password_input"),
              )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
              onClick = { executeSubmit() },
              enabled = !isSubmitting && emailText.isNotBlank() && passwordText.length >= 4,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("auth_submit_button"),
            ) {
              if (isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(if (isSignUp) "Sign Up with Email" else "Sign In with Email")
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isSignUp) "Already have an account?" else "Don't have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.width(4.dp))
              OutlinedButton(
                onClick = {
                  isSignUp = !isSignUp
                  statusMessage = null
                },
                modifier = Modifier.testTag("toggle_auth_mode_button"),
              ) {
                Text(if (isSignUp) "Sign In" else "Sign Up")
              }
            }
          }
        }
      }

      // Feature preview card
      item {
        Card(
          modifier = Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Why connect a WaveDeck account?",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "• Instant 1-tap sign in using Gmail or Apple ID.\n• Unlock cloud streaming for YouTube Music, Spotify, SoundCloud & Apple Music.\n• Securely store AzuraCast broadcast station credentials on encrypted Keystore.\n• Keep favorites and cockpit configuration ready for your daily commute.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
