package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.WaveDeckUiState

@Composable
fun AuthScreen(
  state: WaveDeckUiState,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var isSignUp by remember { mutableStateOf(false) }
  var emailText by remember { mutableStateOf("") }
  var passwordText by remember { mutableStateOf("") }
  var nameText by remember { mutableStateOf("") }
  var signedInUser by remember { mutableStateOf<String?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 520.dp)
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
            text = if (signedInUser != null) {
              "Welcome, $signedInUser!"
            } else if (isSignUp) {
              "Create WaveDeck Account"
            } else {
              "Sign In to WaveDeck"
            },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
          )

          if (signedInUser != null) {
            Text(
              text = "You are successfully authenticated and synced with WaveDeck cloud cloud profile.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = { signedInUser = null },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button"),
            ) {
              Text("Sign Out")
            }
          } else {
            if (isSignUp) {
              OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("Full Name") },
                leadingIcon = {
                  Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("auth_name_input"),
              )
            }

            OutlinedTextField(
              value = emailText,
              onValueChange = { emailText = it },
              label = { Text("Email Address") },
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Mail, contentDescription = null)
              },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input"),
            )

            OutlinedTextField(
              value = passwordText,
              onValueChange = { passwordText = it },
              label = { Text("Password") },
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
              },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input"),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
              onClick = {
                val user = if (nameText.isNotBlank()) nameText else emailText.substringBefore('@').ifBlank { "Driver" }
                signedInUser = user
              },
              enabled = emailText.contains("@") && passwordText.length >= 4,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("auth_submit_button"),
            ) {
              Text(if (isSignUp) "Sign Up" else "Sign In")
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
                onClick = { isSignUp = !isSignUp },
                modifier = Modifier.testTag("toggle_auth_mode_button"),
              ) {
                Text(if (isSignUp) "Sign In" else "Sign Up")
              }
            }
          }
        }
      }
    }
  }
}
