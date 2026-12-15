package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.WaveDeckUiState

data class StreamingServiceItem(
  val id: String,
  val name: String,
  val category: String,
  val description: String,
  val webUrl: String,
  val searchUrl: String,
  val artworkResId: Int,
  val badgeColor: Color,
)

@Composable
fun StreamingSyncHubScreen(
  state: WaveDeckUiState,
  onNavigateToAuth: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current

  // Simulated sign up check (in real app or user session)
  // For demonstration, if user has typed in auth or we treat as signed in when user taps sign up.
  // We can let user tap "Sign Up & Link Account" directly from here if not authenticated.
  val isAuthenticated = false // User can link or authenticate

  val services = listOf(
    StreamingServiceItem(
      id = "youtube",
      name = "YouTube Music & Video",
      category = "Google Streaming",
      description = "Official YouTube offline and online audio, video playlists, and high-definition streams.",
      webUrl = "https://music.youtube.com",
      searchUrl = "https://www.youtube.com/results?search_query=wavedeck+car+music",
      artworkResId = R.drawable.img_deck_hero,
      badgeColor = Color(0xFFFF0000),
    ),
    StreamingServiceItem(
      id = "spotify",
      name = "Spotify Music & Podcasts",
      category = "Global Audio",
      description = "Stream millions of songs, albums, and customized road trip playlists with gapless playback.",
      webUrl = "https://open.spotify.com",
      searchUrl = "https://open.spotify.com/search",
      artworkResId = R.drawable.img_album_neon,
      badgeColor = Color(0xFF1DB954),
    ),
    StreamingServiceItem(
      id = "soundcloud",
      name = "SoundCloud Creator Stream",
      category = "Independent & Remixes",
      description = "Discover underground sets, DJ mixes, electronic beats, and independent artist tracks.",
      webUrl = "https://soundcloud.com",
      searchUrl = "https://soundcloud.com/search?q=car%20mix",
      artworkResId = R.drawable.img_album_desert,
      badgeColor = Color(0xFFFF5500),
    ),
    StreamingServiceItem(
      id = "apple_music",
      name = "Apple Music Hi-Fi",
      category = "Lossless Audio",
      description = "Spatial audio, lossless streaming, curated station broadcasts, and personal library sync.",
      webUrl = "https://music.apple.com",
      searchUrl = "https://music.apple.com/us/search",
      artworkResId = R.drawable.img_album_acoustic,
      badgeColor = Color(0xFFFA243C),
    ),
  )

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Header banner
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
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
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(54.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(30.dp),
              )
            }
          }
          Text(
            text = "Cloud Streaming & Account Hub",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Connect and run YouTube, Spotify, SoundCloud, and Apple Music directly inside WaveDeck. Secure account linking required for online streaming sync.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          Button(
            onClick = onNavigateToAuth,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("streaming_hub_signup_button"),
          ) {
            Icon(imageVector = Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign Up / Sign In Required")
          }
        }
      }
    }

    // Streaming Services List
    items(services, key = { it.id }) { service ->
      StreamingServiceCard(
        service = service,
        onLaunch = {
          openServiceInBrowser(context, service.webUrl)
        },
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }
  }
}

@Composable
private fun StreamingServiceCard(
  service: StreamingServiceItem,
  onLaunch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(MaterialTheme.shapes.medium)
          .background(Color.Black),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = service.artworkResId),
          contentDescription = service.name,
          contentScale = ContentScale.Crop,
          alpha = 0.8f,
          modifier = Modifier.fillMaxSize(),
        )
        Surface(
          color = service.badgeColor,
          shape = CircleShape,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(4.dp)
            .size(14.dp),
        ) {}
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Surface(
          color = service.badgeColor.copy(alpha = 0.2f),
          shape = CircleShape,
        ) {
          Text(
            text = service.category,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = service.badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
        Text(
          text = service.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = service.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Button(
        onClick = onLaunch,
        modifier = Modifier
          .height(44.dp)
          .testTag("launch_${service.id}_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Play")
      }
    }
  }
}

private fun openServiceInBrowser(context: Context, urlStr: String) {
  try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlStr)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    // Fallback or ignore
  }
}
